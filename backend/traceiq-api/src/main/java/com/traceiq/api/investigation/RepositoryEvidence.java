package com.traceiq.api.investigation;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.traceiq.api.codebase.model.JavaFileMetadata;
import com.traceiq.api.codebase.model.MethodMetadata;
import com.traceiq.api.codebase.model.RepositoryIndex;
import com.traceiq.api.investigation.model.SourceMatch;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;

@Component
public class RepositoryEvidence {
    public record MethodRef(String file, String className, String signature, int startLine, int endLine,
                            String code) {}
    public record CallEdge(MethodRef caller, String call, List<MethodRef> candidates) {}
    public record SourceCandidate(int candidate, String file, int line, String statement, String reason, int score) {}
    public record ValidationCondition(int candidate, String file, int line, String condition, String input,
                                      boolean rejectionConditionTrue) {}
    public record BoundaryCorrection(ValidationCondition evidence, String replacement) {}

    public Optional<BoundaryCorrection> positiveBoundaryCorrection(List<MethodRef> methods,
            List<ValidationCondition> conditions, Integer status) {
        if (status == null || status < 200 || status >= 300) return Optional.empty();
        for (var condition : conditions) {
            var method = methods.get(condition.candidate() - 1);
            if (condition.rejectionConditionTrue() || !condition.input().endsWith(" = 0")
                    || !condition.condition().endsWith(" < 0")
                    || method.code().lines().noneMatch(line -> line.stripLeading().startsWith("//")
                            && line.toLowerCase(Locale.ROOT).contains("requires a strictly positive"))) {
                continue;
            }
            var parsed = parser().parseMethodDeclaration(method.code()).getResult();
            if (parsed.isEmpty() || parsed.get().getBody().isEmpty()) continue;
            var match = parsed.get().findAll(IfStmt.class).stream()
                    .filter(branch -> branch.getBegin().orElseThrow().line + method.startLine() - 1 == condition.line())
                    .filter(branch -> branch.getCondition().toString().equals(condition.condition()))
                    .findFirst();
            if (match.isPresent()) {
                match.get().getCondition().asBinaryExpr().setOperator(BinaryExpr.Operator.LESS_EQUALS);
                return Optional.of(new BoundaryCorrection(condition, parsed.get().getBody().orElseThrow().toString()));
            }
        }
        return Optional.empty();
    }

    public List<ValidationCondition> validationConditions(List<MethodRef> methods, JsonNode request) {
        if (request == null || !request.isObject()) return List.of();
        List<ValidationCondition> results = new ArrayList<>();
        for (int i = 0; i < methods.size(); i++) {
            var ref = methods.get(i);
            var parsed = parser().parseMethodDeclaration(ref.code()).getResult();
            if (parsed.isEmpty()) continue;
            var method = parsed.get();
            for (IfStmt branch : method.findAll(IfStmt.class)) {
                if (branch.getThenStmt().findAll(ThrowStmt.class).isEmpty() || !branch.getCondition().isBinaryExpr()) continue;
                BinaryExpr comparison = branch.getCondition().asBinaryExpr();
                if (!comparison.getLeft().isNameExpr() || !comparison.getRight().isIntegerLiteralExpr()) continue;
                String name = comparison.getLeft().asNameExpr().getNameAsString();
                if (method.getParameterByName(name).isEmpty() || !request.path(name).isIntegralNumber()
                        || !request.path(name).canConvertToLong()) continue;
                long actual = request.path(name).longValue();
                long limit = comparison.getRight().asIntegerLiteralExpr().asNumber().longValue();
                Boolean matches = switch (comparison.getOperator()) {
                    case LESS -> actual < limit;
                    case LESS_EQUALS -> actual <= limit;
                    case GREATER -> actual > limit;
                    case GREATER_EQUALS -> actual >= limit;
                    case EQUALS -> actual == limit;
                    case NOT_EQUALS -> actual != limit;
                    default -> null;
                };
                if (matches != null) results.add(new ValidationCondition(i + 1, ref.file(),
                        ref.startLine() + branch.getBegin().orElseThrow().line - 1,
                        comparison.toString(), name + " = " + actual, matches));
            }
        }
        return List.copyOf(results);
    }

    public List<SourceCandidate> rank(List<MethodRef> methods, List<SourceMatch> frames) {
        List<SourceCandidate> results = new ArrayList<>();
        for (int i = 0; i < methods.size(); i++) {
            var method = methods.get(i);
            var frame = frames.stream().filter(f -> f.filePath().equals(method.file())
                    && f.methodStartLine() == method.startLine() && f.failingLine() != null).findFirst();
            if (frame.isPresent()) {
                var source = frame.get();
                results.add(new SourceCandidate(i + 1, method.file(), source.lineNumber(), source.failingLine(),
                        "Reported stack frame (" + source.matchStatus() + ")", 100));
                continue;
            }
            var lines = method.code().lines().toList();
            SourceCandidate best = new SourceCandidate(i + 1, method.file(), method.startLine(), "",
                    "Method found along an endpoint, error-text or dependency search", 1);
            for (int n = 0; n < lines.size(); n++) {
                String text = lines.get(n).strip();
                if (text.startsWith("//") || text.startsWith("*")) continue;
                boolean dereference = text.matches(".*\\)\\s*\\.\\s*\\w+\\(.*") && !text.contains(".orElse");
                boolean validation = text.startsWith("if (") || text.contains("throw new ");
                boolean optional = text.contains(".get()") || text.contains(".orElseThrow(");
                int score = dereference ? 30 : validation ? 20 : optional ? 15 : 1;
                if (score > best.score()) {
                    best = new SourceCandidate(i + 1, method.file(), method.startLine() + n, text,
                            dereference ? "Chained call may dereference a missing value"
                            : validation ? "Validation or explicit exception path" : "Optional or missing-record path", score);
                }
            }
            results.add(best);
        }
        return results.stream().sorted(Comparator.comparingInt(SourceCandidate::score).reversed()).toList();
    }

    public List<MethodRef> matchingErrorText(RepositoryIndex index, List<String> messages) {
        if (messages.isEmpty()) return List.of();
        return index.classes().values().stream().flatMap(List::stream).distinct()
                .flatMap(file -> file.methods().stream()
                        .filter(method -> messages.stream().anyMatch(method.sourceCode()::contains))
                        .map(method -> ref(index, file, method)))
                .limit(8).toList();
    }

    public List<MethodRef> endpoints(RepositoryIndex index, String verb, String endpoint) {
        if (endpoint == null || endpoint.isBlank()) return List.of();
        String path = endpoint.split("\\?", 2)[0];
        List<MethodRef> matches = new ArrayList<>();
        for (var file : index.classes().values().stream().flatMap(List::stream).distinct().toList()) {
            if (file.methods().stream().noneMatch(m -> m.annotations().stream().anyMatch(a -> a.contains("Mapping")))) {
                continue;
            }
            for (var type : types(index, file)) {
                for (var method : type.getMethods()) {
                    for (var annotation : method.getAnnotations()) {
                        String mapping = annotation.getName().getIdentifier();
                        if (!Set.of("GetMapping", "PostMapping", "PutMapping", "DeleteMapping", "PatchMapping",
                                "RequestMapping").contains(mapping)) continue;
                        if (verb != null && !verb.isBlank() && !mapping.equals("RequestMapping")
                                && !mapping.equalsIgnoreCase(verb + "Mapping")) continue;
                        if ("RequestMapping".equals(mapping) && verb != null && !verb.isBlank()
                                && annotation.toString().contains("method")
                                && !annotation.toString().contains("RequestMethod." + verb.toUpperCase(Locale.ROOT))) continue;
                        List<String> prefixes = type.getAnnotationByName("RequestMapping")
                                .map(this::paths).orElse(List.of(""));
                        if (prefixes.stream().anyMatch(prefix -> paths(annotation).stream()
                                .anyMatch(suffix -> matchesRoute(prefix, suffix, path)))) {
                            file.methods().stream().filter(m -> m.startLine() == method.getBegin().orElseThrow().line)
                                    .findFirst().map(m -> ref(index, file, m)).ifPresent(matches::add);
                        }
                    }
                }
            }
        }
        return matches.stream().distinct().limit(12).toList();
    }

    public List<CallEdge> calls(RepositoryIndex index, List<MethodRef> seeds) {
        var queue = new ArrayDeque<>(seeds);
        var visited = new HashSet<String>();
        var edges = new ArrayList<CallEdge>();
        var parser = parser();
        while (!queue.isEmpty() && visited.size() < 10 && edges.size() < 18) {
            MethodRef caller = queue.remove();
            if (!visited.add(caller.file() + ":" + caller.startLine())) continue;
            String simple = caller.className().substring(caller.className().lastIndexOf('.') + 1);
            var file = index.classes().getOrDefault(caller.className(), List.of()).stream()
                    .filter(f -> relative(index, f).equals(caller.file())).findFirst().orElse(null);
            if (file == null) continue;
            Map<String, String> receivers = new HashMap<>();
            types(index, file).stream().filter(t -> t.getNameAsString().equals(simple)).findFirst().ifPresent(t ->
                    t.getFields().forEach(field -> field.getVariables().forEach(variable ->
                            receivers.put(variable.getNameAsString(), variable.getType().asString()))));
            var unit = parser.parse("class TraceIqExcerpt {\n" + caller.code() + "\n}").getResult();
            if (unit.isEmpty()) continue;
            unit.get().findAll(MethodDeclaration.class).stream().findFirst().ifPresent(method ->
                    method.getParameters().forEach(parameter ->
                            receivers.put(parameter.getNameAsString(), parameter.getType().asString())));
            unit.get().findAll(VariableDeclarator.class).forEach(variable ->
                    receivers.putIfAbsent(variable.getNameAsString(), variable.getType().asString()));
            for (var call : unit.get().findAll(MethodCallExpr.class)) {
                String scope = call.getScope().map(Object::toString).orElse("this");
                String receiver = scope.equals("this") ? simple : receivers.getOrDefault(scope.replaceFirst("^this\\.", ""), scope);
                String receiverClass = receiver.substring(receiver.lastIndexOf('.') + 1);
                var candidates = index.classes().entrySet().stream()
                        .filter(e -> scope.equals("this") ? e.getKey().equals(caller.className())
                                : e.getKey().equals(receiver) || e.getKey().endsWith("." + receiver))
                        .flatMap(e -> e.getValue().stream())
                        .flatMap(f -> f.methods().stream().filter(m -> m.className().equals(receiverClass)
                                && m.methodName().equals(call.getNameAsString())
                                && paramCount(m.signature()) == call.getArguments().size()).map(m -> ref(index, f, m)))
                        .distinct().limit(6).toList();
                edges.add(new CallEdge(caller, call.getNameAsString(), candidates));
                if (candidates.size() == 1) queue.add(candidates.getFirst());
                if (edges.size() == 18) break;
            }
        }
        return List.copyOf(edges);
    }

    public MethodRef ref(RepositoryIndex index, JavaFileMetadata file, MethodMetadata method) {
        String name = file.packageName().isEmpty() ? method.className() : file.packageName() + "." + method.className();
        return new MethodRef(relative(index, file), name, method.signature(), method.startLine(), method.endLine(),
                method.sourceCode());
    }

    private String relative(RepositoryIndex index, JavaFileMetadata file) {
        return Path.of(index.projectRoot()).relativize(Path.of(file.filePath())).toString().replace('\\', '/');
    }

    private List<ClassOrInterfaceDeclaration> types(RepositoryIndex index, JavaFileMetadata file) {
        Path root = Path.of(index.projectRoot());
        try {
            Path original = Path.of(file.filePath());
            Path actual = original.toRealPath();
            if (!actual.equals(original) || !actual.startsWith(root) || Files.size(actual) > 250_000) return List.of();
            return parser().parse(actual).getResult().map(unit -> unit.findAll(ClassOrInterfaceDeclaration.class))
                    .orElse(List.of());
        } catch (IOException e) {
            return List.of();
        }
    }

    private JavaParser parser() {
        return new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
    }

    private int paramCount(String signature) {
        String parameters = signature.substring(signature.indexOf('(') + 1, signature.lastIndexOf(')'));
        if (parameters.isBlank()) return 0;
        int count = 1;
        int nesting = 0;
        for (char ch : parameters.toCharArray()) {
            if (ch == '<') nesting++;
            if (ch == '>') nesting--;
            if (ch == ',' && nesting == 0) count++;
        }
        return count;
    }

    private List<String> paths(com.github.javaparser.ast.expr.AnnotationExpr annotation) {
        if (annotation.isMarkerAnnotationExpr()) return List.of("");
        var values = annotation.isSingleMemberAnnotationExpr()
                ? List.of(annotation.asSingleMemberAnnotationExpr().getMemberValue())
                : annotation.asNormalAnnotationExpr().getPairs().stream()
                        .filter(p -> Set.of("path", "value").contains(p.getNameAsString())).map(p -> p.getValue()).toList();
        if (values.isEmpty()) return List.of("");
        return values.stream().flatMap(value -> value.findAll(StringLiteralExpr.class).stream())
                .map(StringLiteralExpr::asString).toList();
    }

    private boolean matchesRoute(String prefix, String suffix, String path) {
        String[] routeParts = (prefix + "/" + suffix).replaceAll("/+", "/").split("/");
        String[] pathParts = path.split("/");
        if (routeParts.length != pathParts.length) return false;
        for (int i = 0; i < routeParts.length; i++) {
            if (!routeParts[i].equals(pathParts[i]) && !routeParts[i].matches("\\{[\\w]+}")) return false;
        }
        return true;
    }
}
