package com.traceiq.api.investigation;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.traceiq.api.investigation.model.ParsedLog;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Small, evidence-gated rules for interpreting a mapped JVM frame or a known input. */
final class ExceptionAnalysis {
    record Arithmetic(int line, String statement, String operation, String divisor, boolean knownZero) {}
    record Diagnosis(String cause, String guidance, String confidence) {}
    private record Rule(String signal, String explanation, String guidance) {}

    private static final Set<String> INTEGRAL = Set.of("byte", "short", "char", "int", "long");
    private static final Map<String, Rule> RULES = Map.of(
            "NullPointerException", new Rule("null", "The JVM reported a null dereference.",
                    "Determine whether a missing value should be rejected or handled with a documented default."),
            "ArrayIndexOutOfBoundsException", new Rule("index", "The array access used an index outside its valid range.",
                    "Check the index against the actual array length before access."),
            "IndexOutOfBoundsException", new Rule("index", "The operation used a position outside the valid range.",
                    "Check the requested position against the collection or string size."),
            "NumberFormatException", new Rule("for input string", "Numeric parsing rejected the input shown in the JVM message.",
                    "Validate the accepted numeric format at the input boundary and report invalid input."),
            "NoSuchElementException", new Rule("no value present", "The operation tried to unwrap an empty value.",
                    "Handle the empty result according to the method's missing-data contract."),
            "ClassCastException", new Rule("cannot be cast", "The JVM rejected a cast between the types shown in the exception message.",
                    "Check the runtime type and choose the conversion or rejection required by the contract."));

    private ExceptionAnalysis() {}

    static List<Arithmetic> arithmetic(RepositoryEvidence.MethodRef source, Map<String, JsonNode> bindings) {
        var parser = new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
        var method = parser.parseMethodDeclaration(source.code()).getResult();
        if (method.isEmpty()) return List.of();
        var declaration = method.get();
        return declaration.findAll(BinaryExpr.class).stream()
                .filter(expr -> expr.getOperator() == BinaryExpr.Operator.DIVIDE || expr.getOperator() == BinaryExpr.Operator.REMAINDER)
                .filter(expr -> expr.findAncestor(MethodDeclaration.class).orElse(null) == declaration
                        && expr.findAncestor(TypeDeclaration.class).isEmpty()
                        && expr.findAncestor(ObjectCreationExpr.class).filter(call -> call.getAnonymousClassBody().isPresent()).isEmpty())
                .filter(expr -> integral(declaration, expr.getLeft()) && integral(declaration, expr.getRight()))
                .map(expr -> {
                    var right = expr.getRight();
                    var value = right.isNameExpr() && declaration.getParameterByName(right.toString()).isPresent()
                            && stable(declaration, right.toString()) ? bindings.get(right.toString()) : null;
                    boolean zero = right.isIntegerLiteralExpr() && right.asIntegerLiteralExpr().asNumber().longValue() == 0
                            || right.isLongLiteralExpr() && right.asLongLiteralExpr().asNumber().longValue() == 0
                            || value != null && value.isIntegralNumber() && value.bigIntegerValue().signum() == 0;
                    return new Arithmetic(source.startLine() + expr.getBegin().orElseThrow().line - 1, expr.toString(),
                            expr.getOperator() == BinaryExpr.Operator.DIVIDE ? "division" : "remainder", right.toString(), zero);
                }).toList();
    }

    private static boolean integral(MethodDeclaration method, Expression expr) {
        if (expr.isIntegerLiteralExpr() || expr.isLongLiteralExpr() || expr.isCharLiteralExpr()) return true;
        if (!expr.isNameExpr()) return false;
        String name = expr.asNameExpr().getNameAsString();
        var parameter = method.getParameterByName(name);
        if (parameter.isPresent()) return INTEGRAL.contains(parameter.get().getTypeAsString());

        // A preceding declaration in an enclosing block establishes the local's static type.
        // Stop at scopes that may introduce a separate binding, such as lambda or catch parameters.
        Node child = expr;
        while (child.getParentNode().isPresent() && child != method) {
            Node parent = child.getParentNode().orElseThrow();
            if (parent instanceof BlockStmt block) {
                for (var statement : block.getStatements()) {
                    if (statement == child) break;
                    if (statement.isExpressionStmt() && statement.asExpressionStmt().getExpression().isVariableDeclarationExpr()) {
                        var variables = statement.asExpressionStmt().getExpression().asVariableDeclarationExpr().getVariables();
                        var local = variables.stream().filter(variable -> variable.getNameAsString().equals(name)).findFirst();
                        if (local.isPresent()) return INTEGRAL.contains(local.get().getTypeAsString());
                    }
                }
            } else if (parent instanceof LambdaExpr || parent instanceof CatchClause
                    || parent instanceof ForStmt || parent instanceof ForEachStmt) {
                return false;
            }
            child = parent;
        }
        return false;
    }

    private static boolean stable(MethodDeclaration method, String name) {
        return method.findAll(AssignExpr.class).stream().noneMatch(expr -> expr.getTarget().toString().equals(name))
                && method.findAll(UnaryExpr.class).stream().noneMatch(expr -> expr.getExpression().toString().equals(name)
                        && Set.of(UnaryExpr.Operator.POSTFIX_INCREMENT, UnaryExpr.Operator.POSTFIX_DECREMENT,
                                UnaryExpr.Operator.PREFIX_INCREMENT, UnaryExpr.Operator.PREFIX_DECREMENT).contains(expr.getOperator()));
    }

    static Optional<Diagnosis> diagnose(ParsedLog log, String statement, List<Arithmetic> operations, int line) {
        String type = log.exceptionType().substring(log.exceptionType().lastIndexOf('.') + 1);
        String details = log.exceptionMessage().toLowerCase(java.util.Locale.ROOT);
        if (type.equals("NullPointerException")) {
            var receiver = nullAccessor(statement, log.exceptionMessage());
            if (receiver.isPresent()) {
                return Optional.of(new Diagnosis(receiver.get() + " returned null before the chained method call.",
                        "If the value is optional, handle absence before dereferencing it. If it is required, validate it at the input boundary and reject missing values with the appropriate error. Test both missing and present values.",
                        "MEDIUM"));
            }
        }
        if (type.equals("ArithmeticException") && details.contains("/ by zero")) {
            var matches = operations.stream().filter(operation -> operation.line() == line).toList();
            if (matches.size() == 1) {
                var operation = matches.getFirst();
                return Optional.of(new Diagnosis("Integer " + operation.operation() + " failed because divisor "
                        + operation.divisor() + " was zero.", arithmeticGuidance(), "HIGH"));
            }
            return Optional.of(new Diagnosis("The JVM reported division or remainder by zero. The indexed line does not isolate a single integer operation.",
                    arithmeticGuidance(), "MEDIUM"));
        }
        if (type.equals("IllegalArgumentException") && statement.strip().matches(
                "throw\\s+new\\s+(?:java\\.lang\\.)?IllegalArgumentException\\s*\\(.*") && !details.isBlank()) {
            return Optional.of(new Diagnosis("The mapped source explicitly rejects an argument with IllegalArgumentException.",
                    "Check whether the rejection matches the input contract before changing it.", "HIGH"));
        }
        var rule = RULES.get(type);
        if (rule != null && details.contains(rule.signal())) {
            return Optional.of(new Diagnosis(rule.explanation(), rule.guidance(), "MEDIUM"));
        }
        return Optional.empty();
    }

    private static Optional<String> nullAccessor(String statement, String message) {
        if (!message.contains("the return value of") || !message.contains("is null")) return Optional.empty();
        var parsed = new JavaParser().parseStatement(statement).getResult();
        if (parsed.isEmpty()) return Optional.empty();
        var body = parsed.get();
        Optional<Expression> expression = Optional.empty();
        if (body.isReturnStmt()) expression = body.asReturnStmt().getExpression();
        else if (body.isExpressionStmt() && body.asExpressionStmt().getExpression().isVariableDeclarationExpr()) {
            var variables = body.asExpressionStmt().getExpression().asVariableDeclarationExpr().getVariables();
            if (variables.size() == 1) expression = variables.get(0).getInitializer();
        }
        return expression.filter(Expression::isMethodCallExpr).map(Expression::asMethodCallExpr)
                .filter(call -> message.contains("." + call.getNameAsString() + "("))
                .flatMap(call -> call.getScope().filter(Expression::isMethodCallExpr).map(Expression::asMethodCallExpr))
                .filter(receiver -> receiver.getArguments().isEmpty()
                        && message.contains("." + receiver.getNameAsString() + "()\""))
                .map(Object::toString);
    }

    static Optional<Diagnosis> explicitRejection(ParsedLog log, RepositoryEvidence.MethodRef source, int line) {
        var parser = new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
        var method = parser.parseMethodDeclaration(source.code()).getResult();
        if (method.isEmpty() || log.exceptionMessage().isBlank()) return Optional.empty();
        String type = log.exceptionType().substring(log.exceptionType().lastIndexOf('.') + 1);
        var throwsAtLine = method.get().findAll(ThrowStmt.class).stream()
                .filter(statement -> statement.findAncestor(MethodDeclaration.class).orElse(null) == method.get())
                .filter(statement -> statement.getBegin().orElseThrow().line + source.startLine() - 1 == line)
                .toList();
        if (throwsAtLine.size() != 1 || !throwsAtLine.getFirst().getExpression().isObjectCreationExpr()) return Optional.empty();
        var statement = throwsAtLine.getFirst();
        var thrown = statement.getExpression().asObjectCreationExpr();
        if (!thrown.getType().getNameAsString().equals(type) || thrown.getArguments().size() != 1
                || !thrown.getArgument(0).isStringLiteralExpr()) return Optional.empty();
        String message = thrown.getArgument(0).asStringLiteralExpr().asString();
        String runtimeMessage = log.exceptionMessage().replaceFirst("\\] with root cause\\s*$", "");
        if (message.isBlank() || !runtimeMessage.equals(message)) return Optional.empty();
        var branch = statement.findAncestor(IfStmt.class);
        String condition = branch.filter(guard -> guard.getThenStmt() == statement
                || guard.getThenStmt().isBlockStmt() && guard.getThenStmt().asBlockStmt().getStatements().contains(statement))
                .map(guard -> " The indexed rejection condition is `" + guard.getCondition() + "`.").orElse("");
        return Optional.of(new Diagnosis("The application explicitly rejected the operation: " + message + "." + condition,
                "Check the values used by this rejection condition against the expected contract. If the rejection is an expected client or business error, map it to the contract's appropriate HTTP response; if the condition is incorrect, correct the comparison. Test both accepted and rejected inputs.",
                "MEDIUM"));
    }

    static String arithmeticGuidance() {
        return "If zero is invalid, reject it at the input boundary. If zero is allowed, define the expected behavior before changing the computation.";
    }
}
