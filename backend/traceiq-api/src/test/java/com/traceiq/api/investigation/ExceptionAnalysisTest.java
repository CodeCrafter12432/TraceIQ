package com.traceiq.api.investigation;

import com.fasterxml.jackson.databind.node.IntNode;
import com.traceiq.api.investigation.parser.LogParser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExceptionAnalysisTest {
    @Test
    void explainsTheNullAccessorForASingleLocalInitializerWhenJvmEvidenceMatches() {
        var log = new LogParser().parse("java.lang.NullPointerException: Cannot invoke \"String.strip()\" because the return value of \"example.Request.label()\" is null");
        assertThat(ExceptionAnalysis.diagnose(log, "String label = request.label().strip();", List.of(), 4))
                .hasValueSatisfying(result -> assertThat(result.cause()).contains("request.label() returned null"));
        assertThat(ExceptionAnalysis.diagnose(log, "String label = request.other().strip();", List.of(), 4))
                .hasValueSatisfying(result -> assertThat(result.cause()).doesNotContain("request.other()"));
    }
    @Test
    void explainsAnExplicitGuardedRejectionOnlyWhenTheLiteralExceptionMatches() {
        var source = new RepositoryEvidence.MethodRef("Dispatch.java", "Dispatch", "send(String,String)", 10, 15, """
                void send(String requested, String expected) {
                    if (!expected.equals(requested)) {
                        throw new IllegalStateException("Destination mismatch");
                    }
                }
                """);
        var parser = new LogParser();
        assertThat(ExceptionAnalysis.explicitRejection(parser.parse("java.lang.IllegalStateException: Destination mismatch] with root cause"),
                source, 12)).hasValueSatisfying(result -> {
                    assertThat(result.cause()).contains("Destination mismatch", "!expected.equals(requested)");
                    assertThat(result.guidance()).contains("appropriate HTTP response", "accepted and rejected inputs");
                });
        assertThat(ExceptionAnalysis.explicitRejection(parser.parse("java.lang.IllegalStateException: Other"), source, 12)).isEmpty();
        assertThat(ExceptionAnalysis.explicitRejection(parser.parse("java.lang.IllegalArgumentException: Destination mismatch"), source, 12)).isEmpty();
        assertThat(ExceptionAnalysis.explicitRejection(parser.parse("java.lang.IllegalStateException: Destination mismatch"), source, 11)).isEmpty();
    }

    @Test
    void identifiesIntegerDivisionWithALocalOperandAndKeepsLexicalScope() {
        var local = new RepositoryEvidence.MethodRef("Billing.java", "Billing", "split(int)", 12, 16, """
                long split(int count) {
                    long subtotal = calculate();
                    return subtotal / count;
                }
                """);
        var operations = ExceptionAnalysis.arithmetic(local, Map.of());
        assertThat(operations).singleElement().satisfies(operation -> {
            assertThat(operation.line()).isEqualTo(14);
            assertThat(operation.divisor()).isEqualTo("count");
            assertThat(operation.knownZero()).isFalse();
        });
        var log = new LogParser().parse("java.lang.ArithmeticException: / by zero");
        assertThat(ExceptionAnalysis.diagnose(log, "", operations, 14)).hasValueSatisfying(result ->
                assertThat(result.cause()).contains("count was zero"));

        for (String body : List.of(
                "double subtotal = calculate(); return subtotal / count;",
                "{ long subtotal = 10L; } return subtotal / count;")) {
            var unsupported = new RepositoryEvidence.MethodRef("Billing.java", "Billing", "split(int)", 1, 1,
                    "double split(int count) { " + body + " }");
            assertThat(ExceptionAnalysis.arithmetic(unsupported, Map.of())).isEmpty();
        }
    }

    @Test
    void followsIntegralZeroAndDistinguishesFloatingPointAndReassignments() {
        for (String token : List.of("/", "%")) {
            var method = new RepositoryEvidence.MethodRef("Math.java", "Math", "run(int,int)", 12, 14,
                    "int run(int value, int input) {\n return value " + token + " input;\n}");
            var operations = ExceptionAnalysis.arithmetic(method, Map.of("input", IntNode.valueOf(0)));
            assertThat(operations).singleElement().satisfies(operation -> {
                assertThat(operation.line()).isEqualTo(13);
                assertThat(operation.knownZero()).isTrue();
            });
            var log = new LogParser().parse("java.lang.ArithmeticException: / by zero");
            assertThat(ExceptionAnalysis.diagnose(log, "", operations, 13)).hasValueSatisfying(result ->
                    assertThat(result.cause()).contains(token.equals("/") ? "division" : "remainder", "input was zero"));
        }
        var floating = new RepositoryEvidence.MethodRef("Math.java", "Math", "run(double,int)", 1, 1,
                "double run(double value, int input) { return value / input; }");
        assertThat(ExceptionAnalysis.arithmetic(floating, Map.of("input", IntNode.valueOf(0)))).isEmpty();
        var reassigned = new RepositoryEvidence.MethodRef("Math.java", "Math", "run(int,int)", 1, 1,
                "int run(int value, int input) { input++; return value / input; }");
        assertThat(ExceptionAnalysis.arithmetic(reassigned, Map.of("input", IntNode.valueOf(0))))
                .singleElement().satisfies(operation -> assertThat(operation.knownZero()).isFalse());
    }

    @Test
    void interpretsRecognizedRuntimeEvidenceAndAbstainsOnUnsupportedMessages() {
        var parser = new LogParser();
        for (String message : List.of("NullPointerException: receiver is null",
                "ArrayIndexOutOfBoundsException: Index 4 out of bounds", "IndexOutOfBoundsException: Index 5 out of bounds",
                "NumberFormatException: For input string: \"ten\"", "NoSuchElementException: No value present",
                "IllegalArgumentException: Invalid option", "ClassCastException: String cannot be cast to Integer")) {
            assertThat(ExceptionAnalysis.diagnose(parser.parse("java.lang." + message),
                    "throw new IllegalArgumentException(\"Invalid option\");", List.of(), 1)).isPresent();
        }
        assertThat(ExceptionAnalysis.diagnose(parser.parse("java.lang.IllegalStateException: unknown"),
                "call();", List.of(), 1)).isEmpty();
    }
}
