package com.traceiq.api.investigation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceiq.api.codebase.parser.JavaSourceParser;
import com.traceiq.api.codebase.scanner.RepositoryScanner;
import com.traceiq.api.codebase.service.RepositoryIndexService;
import com.traceiq.api.investigation.parser.LogParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class InvestigationEvidenceTest {
    @Test
    void apiModeRequiresARealRouteAndUrlIsReducedToEvidencePath() {
        assertThat(new InvestigationInput(null, "Internal Server Error", null, null, null, 500,
                null, null, "API", null).isModeComplete()).isFalse();
        var submitted = new InvestigationInput(null, "Internal Server Error", null, "POST",
                "https://example.test/api/payments?token=secret", 500, null, null, "API", null);
        assertThat(submitted.isModeComplete()).isTrue();
        assertThat(submitted.sanitized().endpoint()).isEqualTo("/api/payments");
    }

    @Test
    void genericServerResponseCanSeedCandidatesWithoutClaimingAThrownException() {
        var generic = new InvestigationInput(null, "{\"status\":500,\"error\":\"Internal Server Error\"}",
                "{\"cents\":1000}", "POST", "/api/payments", 500, null);
        assertThat(InvestigationProcessor.routeOnlyFailure(generic, logs.parse(generic.response()))).isTrue();
        assertThat(InvestigationProcessor.routeOnlyFailure(generic, logs.parse("""
                java.lang.NullPointerException
                    at sample.Service.pay(Service.java:31)
                """))).isFalse();
    }

    @TempDir Path root;
    private final RepositoryIndexService indexing = new RepositoryIndexService(new RepositoryScanner(), new JavaSourceParser());
    private final RepositoryEvidence evidence = new RepositoryEvidence();
    private final SourceMapper mapper = new SourceMapper();
    private final LogParser logs = new LogParser();

    @Test
    void mapsRawLinesAndKeepsVersionKnowledgeSeparate() throws IOException {
        write("src/Payments.java", """
                package example;
                class Payments {
                    int pay() {
                        return 42 / 0;
                    }
                    int pay(int argument) { return argument; }
                }
                """);
        var index = indexing.buildIndex(root);
        var log = logs.parse("""
                java.lang.IllegalStateException
                Caused by: java.lang.ArithmeticException: / by zero
                  at app@1/example.Payments.pay(Payments.java:4)
                  at example.Payments.pay(Unknown Source)
                """);
        assertThat(mapper.map(index, log, "build-2", "build-1")).first().satisfies(result -> {
            assertThat(result.failingLine()).isEqualTo("        return 42 / 0;");
            assertThat(result.filePath()).isEqualTo("src/Payments.java");
            assertThat(result.matchStatus()).isEqualTo("SOURCE_VERSION_MISMATCH");
        });
        assertThat(mapper.map(index, log, null, "build-1")).extracting("matchStatus")
                .containsExactly("SOURCE_VERSION_UNKNOWN", "AMBIGUOUS_SOURCE", "AMBIGUOUS_SOURCE");
    }

    @Test
    void doesNotResolveDuplicateClassesOrInventInvalidLines() throws IOException {
        String source = "package example;\nclass Same { int read() { return 1; } }";
        write("one/Same.java", source);
        write("two/Same.java", source);
        var parsed = logs.parse("at example.Same.read(Same.java:999)");
        assertThat(mapper.map(indexing.buildIndex(root), parsed, null, null)).hasSize(2)
                .allSatisfy(match -> {
                    assertThat(match.matchStatus()).isEqualTo("AMBIGUOUS_SOURCE");
                    assertThat(match.failingLine()).isNull();
                });
    }

    @Test
    void mapsEndpointAndTraversesInjectedFieldsWithoutGuessingOverloads() throws IOException {
        write("PaymentController.java", """
                package example;
                @RestController
                @RequestMapping("/payments")
                class PaymentController {
                    private PaymentService payments;
                    @GetMapping("/{reference}")
                    int get(String reference) { return payments.lookup(reference); }
                }
                """);
        write("PaymentService.java", """
                package example;
                class PaymentService {
                    int lookup(String reference) { return 1; }
                    int lookup(String reference, int index) { return index; }
                }
                """);
        var index = indexing.buildIndex(root);
        var matches = evidence.endpoints(index, "GET", "/payments/ONE");
        assertThat(matches).singleElement().extracting(RepositoryEvidence.MethodRef::signature).isEqualTo("get(String)");
        assertThat(evidence.endpoints(index, "POST", "/payments/ONE")).isEmpty();
        assertThat(evidence.calls(index, matches)).singleElement().satisfies(edge ->
                assertThat(edge.candidates()).singleElement().extracting(RepositoryEvidence.MethodRef::signature)
                        .isEqualTo("lookup(String)"));
    }

    @Test
    void findsLiteralBusinessErrorsWithoutAnEndpoint() throws IOException {
        write("BusinessRule.java", """
                package example;
                class BusinessRule {
                    void validate() { throw new IllegalArgumentException("PAYMENT_OVER_LIMIT"); }
                }
                """);
        var index = indexing.buildIndex(root);
        assertThat(evidence.matchingErrorText(index, java.util.List.of("PAYMENT_OVER_LIMIT")))
                .singleElement().extracting(RepositoryEvidence.MethodRef::signature).isEqualTo("validate()");
        assertThat(evidence.matchingErrorText(index, java.util.List.of("UNRELATED_RESPONSE"))).isEmpty();
    }

    @Test
    void findsClassLevelPostRouteAndExplainsZeroBoundaryWithoutAStackTrace() throws Exception {
        write("web/src/PaymentController.java", """
                package example;
                @RestController
                @RequestMapping("/api/payments")
                class PaymentController {
                    private PaymentService payments;
                    @PostMapping
                    int post(int cents) { return payments.validate(cents); }
                }
                """);
        write("service/src/PaymentService.java", """
                package example;
                class PaymentService {
                    int validate(int cents) {
                        // The contract requires a strictly positive amount.
                        if (cents < 0) { throw new IllegalArgumentException("INVALID_AMOUNT"); }
                        return cents;
                    }
                }
                """);
        var index = indexing.buildIndex(root);
        var seeds = evidence.endpoints(index, "POST", "/api/payments");
        assertThat(seeds).singleElement().extracting(RepositoryEvidence.MethodRef::signature)
                .isEqualTo("post(int)");
        var methods = evidence.calls(index, seeds).stream().flatMap(edge -> edge.candidates().stream()).toList();
        assertThat(methods).singleElement().extracting(RepositoryEvidence.MethodRef::signature)
                .isEqualTo("validate(int)");
        var json = new ObjectMapper();
        assertThat(evidence.validationConditions(methods, json.readTree("{\"cents\":0}")))
                .singleElement().extracting(RepositoryEvidence.ValidationCondition::rejectionConditionTrue)
                .isEqualTo(false);
        assertThat(evidence.validationConditions(methods, json.readTree("{\"cents\":-1}")))
                .singleElement().extracting(RepositoryEvidence.ValidationCondition::rejectionConditionTrue)
                .isEqualTo(true);
        var condition = evidence.validationConditions(methods, json.readTree("{\"cents\":0}"));
        assertThat(evidence.positiveBoundaryCorrection(methods, condition, 200))
                .hasValueSatisfying(fix -> assertThat(fix.replacement()).contains("cents <= 0", "return cents;"));
        assertThat(evidence.positiveBoundaryCorrection(methods, condition, 400)).isEmpty();
    }

    @Test
    void checksOwnerAndStructuredEvidenceAndRedactsCommonCredentials() throws IOException {
        var processor = new InvestigationProcessor(null, logs, mapper, evidence, null, new ObjectMapper(),
                "owner@example.test", "", URI.create("http://127.0.0.1:11434"), null, null);
        assertThatThrownBy(() -> processor.authorize("other@example.test")).isInstanceOf(ResponseStatusException.class);
        assertThatCode(() -> processor.authorize("owner@example.test")).doesNotThrowAnyException();
        assertThat(new InvestigationInput("password: hunter2", "{\"accountNumber\":\"XYZ\"}",
                "email=dev@example.test", null, null, null, null).sanitized().toString())
                .doesNotContain("hunter2", "XYZ", "dev@example.test");
        String response = """
                {"candidate":1,"cause":"Null tier","evidence":"Tier accessor","confidence":"LOW",
                "justification":"One frame","replacement":"return STANDARD;","fixExplanation":"Fallback",
                "alternatives":"","missingEvidence":"Contract","prevention":"Test missing tier"}
                """;
        assertThat(processor.validate(response, 1).candidate()).isEqualTo(1);
        assertThatThrownBy(() -> processor.validate(response, 0)).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> processor.validate(response + "{}", 1)).isInstanceOf(IOException.class);
        assertThat(InvestigationProcessor.isJavaBody("{ return value == null ? 0 : value.length(); }")).isTrue();
        assertThat(InvestigationProcessor.isJavaBody("Replace with an @ExceptionHandler")).isFalse();
        assertThat(InvestigationProcessor.replaceStatement(
                "int length(String value) {\nreturn value.length();\n}", 1,
                "return value == null ? 0 : value.length();")).contains("value == null");
        assertThat(InvestigationProcessor.replaceStatement("int length() { return 1; }", 2, "return 2;")).isEmpty();
        String statement = "return account.tier().toUpperCase();";
        assertThat(InvestigationProcessor.guardNullReturn(
                "String tier() {\n" + statement + "\n}", statement, 1,
                "Cannot invoke because the return value of \"Account.tier()\" is null", "STANDARD"))
                .contains("var traceiqReceiver = account.tier();", "\"STANDARD\"", "traceiqReceiver.toUpperCase()");
    }

    private void write(String name, String source) throws IOException {
        var file = root.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
    }
}
