package com.traceiq.api.investigation;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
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
    record RequestRejection(int candidate, int line, String condition, String field, String expected, String message) {}

    Optional<RequestRejection> literalRequestRejection(RepositoryIndex index, List<MethodRef> methods,
            Map<MethodRef, Map<String, JsonNode>> bindings, int status) {
        var http = org.springframework.http.HttpStatus.resolve(status);
        if (http == null) return Optional.empty();
        List<RequestRejection> matches = new ArrayList<>();
        for (int i = 0; i < methods.size(); i++) {
            var method = methods.get(i);
            var values = bindings.entrySet().stream().filter(entry -> entry.getKey().file().equals(method.file())
                    && entry.getKey().startLine() == method.startLine()).map(Map.Entry::getValue).findFirst().orElse(Map.of());
            var parsed = parser().parseMethodDeclaration(method.code()).getResult();
            if (values.isEmpty() || parsed.isEmpty() || parsed.get().getBody().isEmpty()) continue;
            for (var statement : parsed.get().getBody().get().getStatements()) {
                if (!statement.isIfStmt()) continue;
                var branch = statement.asIfStmt();
                var condition = branch.getCondition();
                if (!condition.isUnaryExpr() || condition.asUnaryExpr().getOperator() != UnaryExpr.Operator.LOGICAL_COMPLEMENT
                        || !condition.asUnaryExpr().getExpression().isMethodCallExpr()) continue;
                var equals = condition.asUnaryExpr().getExpression().asMethodCallExpr();
                if (!equals.getNameAsString().equals("equals") || equals.getScope().filter(scope -> scope.isStringLiteralExpr()).isEmpty()
                        || equals.getArguments().size() != 1 || !equals.getArgument(0).isMethodCallExpr()) continue;
                var accessor = equals.getArgument(0).asMethodCallExpr();
                if (!accessor.getArguments().isEmpty() || accessor.getScope().filter(scope -> scope.isNameExpr()).isEmpty()) continue;
                String parameter = accessor.getScope().orElseThrow().asNameExpr().getNameAsString();
                String field = accessor.getNameAsString();
                var dto = values.get(parameter);
                String expected = equals.getScope().orElseThrow().asStringLiteralExpr().asString();
                if (dto == null || !dto.isObject() || !stable(parsed.get(), parameter)
                        || InvestigationRedaction.text(field + "=\"" + expected + "\"").contains("[REDACTED]")
                        || parsed.get().getParameterByName(parameter).flatMap(p -> simpleRecord(index, p.getTypeAsString()))
                                .filter(record -> record.getParameters().stream().anyMatch(p -> p.getNameAsString().equals(field)
                                        && p.getTypeAsString().equals("String"))).isEmpty()) continue;
                var supplied = dto.get(field);
                if (supplied != null && !supplied.isNull()
                        && (!supplied.isTextual() || supplied.asText().contains("[REDACTED]") || supplied.asText().equals(expected))) continue;
                var body = branch.getThenStmt();
                if (body.isBlockStmt() && body.asBlockStmt().getStatements().size() == 1) body = body.asBlockStmt().getStatement(0);
                if (!body.isThrowStmt() || !body.asThrowStmt().getExpression().isObjectCreationExpr()) continue;
                var thrown = body.asThrowStmt().getExpression().asObjectCreationExpr();
                if (!thrown.getType().getNameAsString().equals("ResponseStatusException") || thrown.getArguments().size() != 2
                        || !thrown.getArgument(0).toString().equals("HttpStatus." + http.name())
                        || !thrown.getArgument(1).isStringLiteralExpr()) continue;
                matches.add(new RequestRejection(i + 1, method.startLine() + body.getBegin().orElseThrow().line - 1,
                        condition.toString(), field, expected, thrown.getArgument(1).asStringLiteralExpr().asString()));
            }
        }
        return matches.size() == 1 ? Optional.of(matches.getFirst()) : Optional.empty();
    }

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
        return validationConditions(methods, Collections.nCopies(methods.size(), request));
    }

    List<ValidationCondition> validationConditions(List<MethodRef> methods, List<JsonNode> requests) {
        List<ValidationCondition> results = new ArrayList<>();
        for (int i = 0; i < methods.size(); i++) {
            JsonNode request = requests.get(i);
            if (request == null || !request.isObject()) continue;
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

    /** Propagate explicit request bindings along unique calls. Unknown transformations stay unknown. */
    Map<MethodRef, Map<String, JsonNode>> requestBindings(RepositoryIndex index, List<MethodRef> endpoints,
            List<CallEdge> edges, JsonNode request) {
        if (request == null || !request.isObject() || endpoints.size() != 1) return Map.of();
        var root = endpoints.getFirst();
        var declarations = new HashMap<MethodRef, MethodDeclaration>();
        var values = new LinkedHashMap<MethodRef, Map<String, JsonNode>>();
        var routes = parser().parseMethodDeclaration(root.code()).getResult();
        if (routes.isEmpty()) return Map.of();
        declarations.put(root, routes.get());
        var parameters = new HashMap<String, JsonNode>();
        routes.get().getParameters().stream().filter(parameter ->
                parameter.getAnnotationByName("RequestBody").isPresent()
                        && simpleRecord(index, parameter.getTypeAsString()).isPresent()).forEach(parameter ->
                        parameters.put(parameter.getNameAsString(), request));
        if (parameters.isEmpty()) return Map.of();
        values.put(root, parameters);
        for (var edge : edges) {
            var source = values.get(edge.caller());
            if (source == null || edge.candidates().size() != 1) continue;
            var target = edge.candidates().getFirst();
            if (values.containsKey(target) || edges.stream().filter(other -> other.candidates().contains(target)).count() != 1) continue;
            var caller = declarations.get(edge.caller());
            var callee = parser().parseMethodDeclaration(target.code()).getResult().orElse(null);
            if (callee == null) continue;
            var matching = caller.findAll(MethodCallExpr.class).stream().filter(call ->
                    call.getNameAsString().equals(edge.call()) && call.getArguments().size() == callee.getParameters().size()).toList();
            if (matching.size() != 1) continue;
            var arguments = new HashMap<String, JsonNode>();
            for (int i = 0; i < callee.getParameters().size(); i++) {
                var expression = matching.getFirst().getArgument(i);
                JsonNode value = null;
                if (expression.isNameExpr()) {
                    String name = expression.asNameExpr().getNameAsString();
                    if (stable(caller, name)) value = source.get(name);
                } else if (expression.isMethodCallExpr()) {
                    var accessor = expression.asMethodCallExpr();
                    var scope = accessor.getScope().filter(valueScope -> valueScope.isNameExpr());
                    if (scope.isPresent() && accessor.getArguments().isEmpty()) {
                        String name = scope.get().asNameExpr().getNameAsString();
                        var dto = source.get(name);
                        if (dto != null && dto.isObject() && stable(caller, name) && caller.getParameterByName(name)
                                .flatMap(parameter -> simpleRecord(index, parameter.getTypeAsString()))
                                .filter(record -> record.getParameters().stream().anyMatch(parameter ->
                                        parameter.getNameAsString().equals(accessor.getNameAsString()))).isPresent()) {
                            value = dto.get(accessor.getNameAsString());
                        }
                    }
                }
                String parameter = callee.getParameter(i).getNameAsString();
                if (value != null && stable(callee, parameter)) arguments.put(parameter, value);
            }
            if (!arguments.isEmpty()) {
                values.put(target, arguments);
                declarations.put(target, callee);
            }
        }
        return values;
    }

    private boolean stable(MethodDeclaration method, String name) {
        return method.findAll(AssignExpr.class).stream().noneMatch(assign -> assign.getTarget().toString().equals(name))
                && method.findAll(UnaryExpr.class).stream().noneMatch(operator ->
                        operator.getExpression().toString().equals(name) && Set.of(UnaryExpr.Operator.PREFIX_INCREMENT,
                                UnaryExpr.Operator.PREFIX_DECREMENT, UnaryExpr.Operator.POSTFIX_INCREMENT,
                                UnaryExpr.Operator.POSTFIX_DECREMENT).contains(operator.getOperator()));
    }

    private Optional<RecordDeclaration> simpleRecord(RepositoryIndex index, String name) {
        String simpleName = name.substring(name.lastIndexOf('.') + 1);
        var files = index.classes().entrySet().stream().filter(entry ->
                entry.getKey().equals(simpleName) || entry.getKey().endsWith("." + simpleName))
                .flatMap(entry -> entry.getValue().stream()).distinct().toList();
        if (files.size() != 1) return Optional.empty();
        return unit(index, files.getFirst()).stream().flatMap(unit -> unit.findAll(RecordDeclaration.class).stream())
                .filter(record -> simpleName.equals(record.getNameAsString()))
                .filter(record -> !name.contains(".") || record.getFullyQualifiedName()
                        .filter(qualified -> qualified.equals(name) || qualified.endsWith("." + name)).isPresent())
                .filter(record -> record.getAnnotations().isEmpty() && record.getMethods().isEmpty()
                        && record.getConstructors().isEmpty() && record.getCompactConstructors().isEmpty()
                        && record.getParameters().stream().allMatch(parameter -> parameter.getAnnotations().isEmpty()))
                .findFirst();
    }

    String requestShape(RepositoryIndex index, List<MethodRef> endpoints, JsonNode request) {
        if (request == null || !request.isObject() || endpoints.size() != 1) return "";
        var method = parser().parseMethodDeclaration(endpoints.getFirst().code()).getResult();
        if (method.isEmpty()) return "";
        var body = method.get().getParameters().stream()
                .filter(parameter -> parameter.getAnnotationByName("RequestBody").isPresent()).toList();
        if (body.size() != 1) return "";
        String type = body.getFirst().getTypeAsString();
        String simple = type.substring(type.lastIndexOf('.') + 1);
        var record = simpleRecord(index, simple);
        if (record.isEmpty() || (type.contains(".") && record.get().getFullyQualifiedName()
                .filter(name -> name.equals(type) || name.endsWith("." + type)).isEmpty())) return "";
        var expected = record.get().getParameters().stream().map(parameter -> parameter.getNameAsString()).toList();
        var missing = expected.stream().filter(name -> !request.has(name)).toList();
        var unknown = new ArrayList<String>();
        request.fieldNames().forEachRemaining(name -> {
            if (!expected.contains(name)) unknown.add(name);
        });
        if (missing.isEmpty() && unknown.isEmpty()) return "";
        return "Indexed request record " + type + " has fields " + String.join(", ", expected)
                + ". Absent fields: " + (missing.isEmpty() ? "none" : String.join(", ", missing))
                + ". Extra fields: " + (unknown.isEmpty() ? "none" : String.join(", ", unknown))
                + ". Check whether these differences are permitted by the deployed API contract.";
    }

    /** Recognize immutable literal lookups, without simulating database or external calls. */
    Optional<String> literalNullReceiver(RepositoryIndex index, MethodRef method, String statement,
            List<CallEdge> edges, Map<MethodRef, Map<String, JsonNode>> bindings) {
        var expression = parser().parseStatement(statement).getResult().filter(ReturnStmt.class::isInstance)
                .map(ReturnStmt.class::cast).flatMap(ReturnStmt::getExpression);
        if (expression.isEmpty() || !expression.get().isMethodCallExpr()) return Optional.empty();
        var accessor = expression.get().asMethodCallExpr().getScope().filter(scope -> scope.isMethodCallExpr())
                .map(scope -> scope.asMethodCallExpr()).orElse(null);
        if (accessor == null || !accessor.getArguments().isEmpty() || accessor.getScope().isEmpty()
                || !accessor.getScope().get().isNameExpr()) return Optional.empty();
        String variable = accessor.getScope().get().asNameExpr().getNameAsString();
        var parsed = parser().parseMethodDeclaration(method.code()).getResult();
        if (parsed.isEmpty() || !stable(parsed.get(), variable)) return Optional.empty();
        var declarations = parsed.get().findAll(VariableDeclarator.class).stream()
                .filter(local -> local.getNameAsString().equals(variable)).toList();
        if (declarations.size() != 1) return Optional.empty();
        var initializer = declarations.getFirst().getInitializer().filter(value -> value.isMethodCallExpr())
                .map(value -> value.asMethodCallExpr()).orElse(null);
        if (initializer == null || !initializer.getNameAsString().equals("orElseThrow")) return Optional.empty();
        var lookup = initializer.getScope().filter(scope -> scope.isMethodCallExpr()).map(scope -> scope.asMethodCallExpr()).orElse(null);
        if (lookup == null || lookup.getArguments().size() != 1 || !lookup.getArgument(0).isNameExpr()) return Optional.empty();
        var matches = edges.stream().filter(edge -> edge.caller().file().equals(method.file())
                && edge.caller().startLine() == method.startLine() && edge.call().equals(lookup.getNameAsString())).toList();
        if (matches.size() != 1 || matches.getFirst().candidates().size() != 1) return Optional.empty();
        var target = matches.getFirst().candidates().getFirst();
        var getter = parser().parseMethodDeclaration(target.code()).getResult().orElse(null);
        if (getter == null || getter.getParameters().size() != 1 || getter.getBody().isEmpty()
                || getter.getBody().get().getStatements().size() != 1) return Optional.empty();
        String parameter = getter.getParameter(0).getNameAsString();
        var key = bindings.getOrDefault(target, Map.of()).get(parameter);
        if (key == null || !key.isTextual()) return Optional.empty();
        var returned = getter.getBody().get().getStatement(0);
        if (!returned.isReturnStmt()) return Optional.empty();
        var returns = returned.asReturnStmt().getExpression().filter(value -> value.isMethodCallExpr())
                .map(value -> value.asMethodCallExpr()).orElse(null);
        if (returns == null || !returns.getNameAsString().equals("ofNullable") || returns.getArguments().size() != 1
                || !returns.getScope().map(Object::toString).orElse("").equals("Optional")
                || !returns.getArgument(0).isMethodCallExpr()) return Optional.empty();
        var get = returns.getArgument(0).asMethodCallExpr();
        if (!get.getNameAsString().equals("get") || get.getArguments().size() != 1
                || !get.getArgument(0).toString().equals(parameter) || get.getScope().isEmpty()
                || !get.getScope().get().isNameExpr()) return Optional.empty();
        String fieldName = get.getScope().get().asNameExpr().getNameAsString();
        var files = index.classes().getOrDefault(target.className(), List.of());
        if (files.size() != 1 || !files.getFirst().imports().containsAll(List.of("import java.util.Map;", "import java.util.Optional;"))) return Optional.empty();
        String simpleClass = target.className().substring(target.className().lastIndexOf('.') + 1);
        var maps = types(index, files.getFirst()).stream().filter(type -> type.getNameAsString().equals(simpleClass))
                .flatMap(type -> type.getFields().stream()).filter(field -> field.isPrivate() && field.isFinal())
                .flatMap(field -> field.getVariables().stream()).filter(field -> field.getNameAsString().equals(fieldName))
                .flatMap(field -> field.getInitializer().stream()).filter(value -> value.isMethodCallExpr())
                .map(value -> value.asMethodCallExpr()).filter(call -> call.getNameAsString().equals("of")
                        && call.getScope().map(Object::toString).orElse("").equals("Map")).toList();
        if (maps.size() != 1) return Optional.empty();
        var entries = maps.getFirst().getArguments();
        for (int i = 0; i + 1 < entries.size(); i += 2) {
            if (!entries.get(i).isStringLiteralExpr() || !entries.get(i).asStringLiteralExpr().asString().equals(key.asText())
                    || !entries.get(i + 1).isObjectCreationExpr()) continue;
            var constructor = entries.get(i + 1).asObjectCreationExpr();
            var record = simpleRecord(index, constructor.getTypeAsString()).orElse(null);
            if (record == null || constructor.getArguments().size() != record.getParameters().size()) return Optional.empty();
            for (int component = 0; component < record.getParameters().size(); component++) {
                if (record.getParameter(component).getNameAsString().equals(accessor.getNameAsString())
                        && constructor.getArgument(component).isNullLiteralExpr()) {
                    return Optional.of("The submitted value follows the indexed call path to " + target.file()
                            + ":" + target.startLine() + ". Its literal lookup initializes the record component read by "
                            + accessor + " to null. This is source evidence for the candidate.");
                }
            }
        }
        return Optional.empty();
    }

    public List<SourceCandidate> rank(List<MethodRef> methods, List<SourceMatch> frames) {
        return rank(methods, frames, List.of());
    }

    public List<SourceCandidate> rank(List<MethodRef> methods, List<SourceMatch> frames,
            List<ValidationCondition> conditions) {
        return rank(methods, frames, conditions, Map.of());
    }

    List<SourceCandidate> rank(List<MethodRef> methods, List<SourceMatch> frames,
            List<ValidationCondition> conditions, Map<Integer, Set<Integer>> nonNullLines) {
        return rank(methods, frames, conditions, nonNullLines, false);
    }

    List<SourceCandidate> rank(List<MethodRef> methods, List<SourceMatch> frames,
            List<ValidationCondition> conditions, Map<Integer, Set<Integer>> nonNullLines, boolean preferExplicitRejections) {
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
            int candidate = i + 1;
            var excluded = new HashSet<Integer>();
            parser().parseMethodDeclaration(method.code()).getResult().ifPresent(parsed -> {
                for (var branch : parsed.findAll(IfStmt.class)) {
                    int start = method.startLine() + branch.getBegin().orElseThrow().line - 1;
                    if (conditions.stream().anyMatch(condition -> condition.candidate() == candidate
                            && condition.line() == start && !condition.rejectionConditionTrue())) {
                        int end = method.startLine() + branch.getThenStmt().getEnd().orElseThrow().line - 1;
                        for (int line = start; line <= end; line++) excluded.add(line);
                    }
                }
            });
            var lines = method.code().lines().toList();
            SourceCandidate best = new SourceCandidate(i + 1, method.file(), method.startLine(), "",
                    "Method found along an endpoint, error-text or dependency search", 1);
            for (int n = 0; n < lines.size(); n++) {
                if (excluded.contains(method.startLine() + n)) continue;
                String text = lines.get(n).strip();
                if (text.startsWith("//") || text.startsWith("*")) continue;
                boolean dereference = text.matches(".*\\)\\s*\\.\\s*\\w+\\(.*") && !text.contains(".orElse")
                        && !nonNullLines.getOrDefault(candidate, Set.of()).contains(method.startLine() + n);
                boolean validation = text.startsWith("if (") || text.contains("throw new ");
                boolean optional = text.contains(".get()") || text.contains(".orElseThrow(");
                int score = dereference ? 30 : validation ? 20 : optional ? 15 : 1;
                if (score > best.score()) {
                    best = new SourceCandidate(i + 1, method.file(), method.startLine() + n, text,
                            dereference ? "Chained call may dereference a missing value"
                            : validation ? "Validation or explicit exception path" : "Optional or missing-record path", score);
                }
            }
            if (preferExplicitRejections) {
                var explicit = explicitRejectionCandidate(method, candidate, excluded);
                if (explicit.isPresent() && explicit.get().score() > best.score()) best = explicit.get();
            }
            if (excluded.isEmpty() || best.score() > 1) results.add(best);
        }
        return results.stream().sorted(Comparator.comparingInt(SourceCandidate::score).reversed()).toList();
    }

    private Optional<SourceCandidate> explicitRejectionCandidate(MethodRef method, int candidate, Set<Integer> excluded) {
        var parsed = parser().parseMethodDeclaration(method.code()).getResult();
        if (parsed.isEmpty() || parsed.get().getBody().isEmpty()) return Optional.empty();
        List<SourceCandidate> choices = new ArrayList<>();
        for (var statement : parsed.get().getBody().get().getStatements()) {
            if (!statement.isIfStmt()) continue;
            var branch = statement.asIfStmt();
            var body = branch.getThenStmt();
            if (body.isBlockStmt() && body.asBlockStmt().getStatements().size() == 1) body = body.asBlockStmt().getStatement(0);
            if (!body.isThrowStmt() || !body.asThrowStmt().getExpression().isObjectCreationExpr()) continue;
            var thrown = body.asThrowStmt().getExpression().asObjectCreationExpr();
            int line = method.startLine() + body.getBegin().orElseThrow().line - 1;
            if (excluded.contains(line) || !thrown.getType().getNameAsString().endsWith("Exception")
                    || thrown.getArguments().size() != 1 || !thrown.getArgument(0).isStringLiteralExpr()) continue;
            choices.add(new SourceCandidate(candidate, method.file(), line, body.toString(),
                    "Explicit exception under indexed condition `" + branch.getCondition() + "`; runtime branch is unknown", 35));
        }
        if (choices.isEmpty()) return Optional.empty();
        var first = choices.getFirst();
        if (choices.size() == 1) return Optional.of(first);
        return Optional.of(new SourceCandidate(candidate, first.file(), first.line(), first.statement(),
                first.reason() + ". Other explicit rejection lines in this method: "
                        + choices.stream().skip(1).map(choice -> Integer.toString(choice.line())).collect(java.util.stream.Collectors.joining(", ")),
                first.score()));
    }

    Set<Integer> knownNonNullStringAccess(RepositoryIndex index, MethodRef method, Map<String, JsonNode> values) {
        var declaration = parser().parseMethodDeclaration(method.code()).getResult();
        if (declaration.isEmpty()) return Set.of();
        Set<Integer> lines = new HashSet<>();
        for (var statement : declaration.get().findAll(com.github.javaparser.ast.stmt.Statement.class)) {
            // Restrict to a simple return or local initializer whose entire expression is a null-safe String operation.
            Optional<com.github.javaparser.ast.expr.Expression> expression = Optional.empty();
            if (statement.isReturnStmt()) expression = statement.asReturnStmt().getExpression();
            else if (statement.isExpressionStmt() && statement.asExpressionStmt().getExpression().isVariableDeclarationExpr()) {
                var vars = statement.asExpressionStmt().getExpression().asVariableDeclarationExpr().getVariables();
                if (vars.size() == 1) expression = vars.get(0).getInitializer();
            }
            if (expression.isEmpty() || !expression.get().isMethodCallExpr()) continue;
            var call = expression.get().asMethodCallExpr();
            if (!Set.of("strip", "trim", "length", "isEmpty", "isBlank").contains(call.getNameAsString())
                    || !call.getArguments().isEmpty() || call.getScope().isEmpty()
                    || !call.getScope().get().isMethodCallExpr()) continue;
            var accessor = call.getScope().get().asMethodCallExpr();
            if (!accessor.getArguments().isEmpty() || accessor.getScope().isEmpty() || !accessor.getScope().get().isNameExpr()) continue;
            String name = accessor.getScope().get().asNameExpr().getNameAsString();
            String field = accessor.getNameAsString();
            var value = values.get(name);
            if (value == null || !value.isObject() || !stable(declaration.get(), name)
                    || !value.path(field).isTextual() || value.path(field).asText().contains("[REDACTED]")) continue;
            if (declaration.get().getParameterByName(name).flatMap(p -> simpleRecord(index, p.getTypeAsString()))
                    .filter(record -> record.getParameters().stream().anyMatch(p -> p.getNameAsString().equals(field)
                            && p.getTypeAsString().equals("String"))).isEmpty()) continue;
            if (statement.getBegin().orElseThrow().line == statement.getEnd().orElseThrow().line
                    && statement.findAncestor(MethodDeclaration.class).orElse(null) == declaration.get()) {
                lines.add(method.startLine() + statement.getBegin().orElseThrow().line - 1);
            }
        }
        return lines;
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
        return unit(index, file).map(unit -> unit.findAll(ClassOrInterfaceDeclaration.class)).orElse(List.of());
    }

    private Optional<com.github.javaparser.ast.CompilationUnit> unit(RepositoryIndex index, JavaFileMetadata file) {
        Path root = Path.of(index.projectRoot());
        try {
            Path original = Path.of(file.filePath());
            Path actual = original.toRealPath();
            if (!actual.equals(original) || !actual.startsWith(root) || Files.size(actual) > 250_000) return Optional.empty();
            return parser().parse(actual).getResult();
        } catch (IOException e) {
            return Optional.empty();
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
