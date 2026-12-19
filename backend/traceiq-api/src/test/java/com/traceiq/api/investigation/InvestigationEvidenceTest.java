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
    void followsNestedRequestRecordsToRejectingGuardsAndDiscountsKnownNonNullStringAccess() throws Exception {
        write("example/Controller.java", """
                package example;
                @RestController
                class Controller {
                    private Handler handler;
                    @PostMapping("/dispatch")
                    void send(@RequestBody Handler.Dispatch body) { handler.send(body); }
                }
                """);
        write("example/Handler.java", """
                package example;
                class Handler {
                    record Dispatch(String agent, String note) {}
                    void send(Dispatch body) {
                        if (!"A".equals(body.agent())) {
                            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown agent");
                        }
                        String text = body.note().strip();
                    }
                }
                """);
        var index = indexing.buildIndex(root);
        var endpoints = evidence.endpoints(index, "POST", "/dispatch");
        var edges = evidence.calls(index, endpoints);
        var methods = edges.stream().flatMap(edge -> edge.candidates().stream()).distinct().toList();
        assertThat(methods).hasSize(1);
        var method = methods.getFirst();
        var mapper = new ObjectMapper();
        var bindings = evidence.requestBindings(index, endpoints, edges, mapper.readTree("{\"note\":\"Ready\"}"));
        assertThat(evidence.literalRequestRejection(index, methods, bindings, 400)).hasValueSatisfying(guard -> {
            assertThat(guard.field()).isEqualTo("agent");
            assertThat(guard.expected()).isEqualTo("A");
            assertThat(guard.message()).isEqualTo("Unknown agent");
        });
        assertThat(evidence.literalRequestRejection(index, methods, bindings, 409)).isEmpty();
        var nonNull = evidence.knownNonNullStringAccess(index, method, bindings.get(method));
        assertThat(nonNull).containsExactly(8);
        assertThat(evidence.rank(methods, java.util.List.of(), java.util.List.of(), java.util.Map.of(1, nonNull)))
                .singleElement().satisfies(candidate -> assertThat(candidate.line()).isNotEqualTo(8));
        var valid = evidence.requestBindings(index, endpoints, edges, mapper.readTree("{\"agent\":\"A\",\"note\":null}"));
        assertThat(evidence.literalRequestRejection(index, methods, valid, 400)).isEmpty();
        assertThat(evidence.knownNonNullStringAccess(index, method, valid.get(method))).isEmpty();
    }

    @Test
    void prioritizesExplicitRejectionCandidatesWithoutClaimingWhichGuardRan() {
        var methods = java.util.List.of(
                new RepositoryEvidence.MethodRef("Lookup.java", "Lookup", "find()", 1, 3,
                        "String find() {\nreturn repository.get().name();\n}"),
                new RepositoryEvidence.MethodRef("Dispatch.java", "Dispatch", "verify(String,String)", 10, 18, """
                        void verify(String destination, String actual) {
                            if (!destination.equals(actual)) {
                                throw new IllegalStateException("Mismatch");
                            }
                            if (actual.isBlank()) {
                                throw new IllegalArgumentException("Blank");
                            }
                        }
                        """));
        assertThat(evidence.rank(methods, java.util.List.of(), java.util.List.of(), java.util.Map.of(), true))
                .first().satisfies(candidate -> {
                    assertThat(candidate.file()).isEqualTo("Dispatch.java");
                    assertThat(candidate.line()).isEqualTo(12);
                    assertThat(candidate.reason()).contains("runtime branch is unknown", "Other explicit rejection lines", "15");
                });
    }

    @Test
    void comparesIncomingJsonAgainstAnUnambiguousNestedRequestRecord() throws Exception {
        write("example/Controller.java", """
                package example;
                @RestController
                class Controller {
                    @PostMapping("/dispatch")
                    void send(@RequestBody Requests.Dispatch body) { }
                }
                """);
        write("example/Requests.java", """
                package example;
                class Requests {
                    record Dispatch(String recipient, String address, String note) {}
                }
                """);
        var index = indexing.buildIndex(root);
        var endpoints = evidence.endpoints(index, "POST", "/dispatch");
        var mapper = new ObjectMapper();
        assertThat(evidence.requestShape(index, endpoints, mapper.readTree("{\"recipient\":\"A\",\"quantity\":1}")))
                .contains("Absent fields: address, note", "Extra fields: quantity", "whether these differences are permitted");
        assertThat(evidence.requestShape(index, endpoints, mapper.readTree("{\"recipient\":\"A\",\"address\":\"B\",\"note\":\"\"}")))
                .isEmpty();
        assertThat(evidence.requestShape(index, java.util.List.of(), mapper.readTree("{}"))).isEmpty();
    }

    @Test
    void preservesRequestJsonStructureWhenRedactingSensitiveFields() throws Exception {
        var input = new InvestigationInput(null, null,
                "{\"customerId\":\"private-id\",\"quantity\":1,\"nested\":{\"password\":\"private-password\"}}",
                "POST", "/dispatch", 400, null).sanitized();
        var payload = new ObjectMapper().readTree(input.requestPayload());
        assertThat(payload.path("customerId").asText()).isEqualTo("[REDACTED]");
        assertThat(payload.path("nested").path("password").asText()).isEqualTo("[REDACTED]");
        assertThat(payload.path("quantity").asInt()).isEqualTo(1);
        assertThat(input.requestPayload()).doesNotContain("private-id", "private-password");
    }

    @Test
    void describesHttpFailureCategoriesWithoutClaimingExactRuntimeCauses() {
        assertThat(HttpFailureEvidence.interpret(401).cause()).contains("authentication");
        assertThat(HttpFailureEvidence.interpret(403).check()).contains("permissions");
        assertThat(HttpFailureEvidence.interpret(402).missing()).contains("payment");
        assertThat(HttpFailureEvidence.interpret(400).check()).contains("request body");
        assertThat(HttpFailureEvidence.interpret(409).check()).contains("state");
        assertThat(HttpFailureEvidence.interpret(504).cause()).contains("timeout");
        assertThat(HttpFailureEvidence.interpret(499).cause()).contains("499");
    }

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
        var statusText = new InvestigationInput(null, "500 Internal Server Error", "{\"cents\":1000}",
                "POST", "/api/payments", 500, null);
        assertThat(InvestigationProcessor.routeOnlyFailure(statusText, logs.parse(statusText.response()))).isTrue();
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

    @Test
    void rejectsClaimsThatAreOutsideTheEvidenceContract() throws IOException {
        var mapper = new ObjectMapper();
        var claim = new EvidenceSelection.Claim("POSSIBLE_SOURCE_FAILURE", "src/Storage.java", "read()", 17,
                java.util.List.of("source:1"), java.util.List.of("guard:2:9"), "RUNTIME_TRACE", "LOW", "");
        var allowed = java.util.List.of(claim);
        String valid = mapper.writeValueAsString(claim);
        assertThat(EvidenceSelection.validate(mapper, valid, allowed)).isEqualTo(claim);
        for (String invalid : java.util.List.of(
                valid.replace("POSSIBLE_SOURCE_FAILURE", "1000 is less than 0"),
                valid.replace("guard:2:9", "guard:2:8"),
                valid.replace("src/Storage.java", "src/Unrelated.java"),
                valid.replace("read()", "other()"), valid.replace(":17", ":18"),
                valid.replace("LOW", "HIGH"), valid.replace("RUNTIME_TRACE", ""),
                valid.substring(0, valid.length() - 3), valid + "{}")) {
            assertThatThrownBy(() -> EvidenceSelection.validate(mapper, invalid, allowed)).isInstanceOf(IOException.class);
        }
    }

    @Test
    void retriesInvalidModelOutputWithContradictionAndFallsBackSafely() {
        var model = org.mockito.Mockito.mock(com.traceiq.api.ai.service.OllamaService.class);
        var processor = new InvestigationProcessor(null, logs, mapper, evidence, model, new ObjectMapper(),
                "owner@example.test", "", URI.create("http://127.0.0.1:11434"), null, null);
        var abstain = new EvidenceSelection.Claim("INSUFFICIENT_EVIDENCE", "", "", 0,
                java.util.List.of(), java.util.List.of("guard:1:9"), "RUNTIME_TRACE", "LOW", "");
        var guard = new RepositoryEvidence.ValidationCondition(1, "Service.java", 9, "amount < 0", "amount = 1000", false);
        var log = logs.parse("Internal Server Error");
        var match = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.when(model.selectInvestigationEvidence(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyMap()))
                .thenReturn("{\"hypothesis\":\"1000 is less than 0\"}", "{\"hypothesis\":");
        assertThat(processor.selectEvidence(java.util.List.of(abstain), java.util.List.of(),
                java.util.List.of(guard), log, java.util.List.of())).isEqualTo(abstain);
        org.mockito.Mockito.verify(model, org.mockito.Mockito.times(2)).selectInvestigationEvidence(
                org.mockito.ArgumentMatchers.anyString(), match.capture(), org.mockito.ArgumentMatchers.anyMap());
        assertThat(match.getAllValues().getLast()).contains("Previous output was invalid", "amount = 1000", "amount < 0");
    }

    @Test
    void forwardsRequestValuesThroughBankingCallsAndRanksAnIndependentProject() throws IOException {
        var index = indexing.buildIndex(Path.of("banking-demo").toRealPath());
        var endpoints = evidence.endpoints(index, "POST", "/api/payments");
        var edges = evidence.calls(index, endpoints);
        var json = new ObjectMapper();
        for (int amount : new int[]{-1, 0, 1000}) {
            var bindings = evidence.requestBindings(index, endpoints, edges,
                    json.readTree("{\"account\":\"SYNTH-01\",\"cents\":" + amount + "}"));
            var methods = bindings.keySet().stream().toList();
            var conditions = evidence.validationConditions(methods, methods.stream().map(method ->
                    (com.fasterxml.jackson.databind.JsonNode) json.valueToTree(bindings.get(method))).toList());
            assertThat(conditions).singleElement().satisfies(condition -> {
                assertThat(condition.input()).isEqualTo("cents = " + amount);
                assertThat(condition.rejectionConditionTrue()).isEqualTo(amount < 0);
            });
            assertThat(bindings.entrySet()).anySatisfy(binding -> {
                assertThat(binding.getKey().signature()).isEqualTo("find(String)");
                assertThat(binding.getValue().get("reference").asText()).isEqualTo("SYNTH-01");
            });
            if (amount > 0) {
                var ranked = evidence.rank(methods, java.util.List.of(), conditions);
                assertThat(ranked).noneMatch(candidate -> candidate.file().endsWith("TransactionService.java"));
                var first = ranked.getFirst();
                assertThat(first.file()).endsWith("AccountService.java");
                assertThat(evidence.literalNullReceiver(index, methods.get(first.candidate() - 1), first.statement(), edges, bindings))
                        .hasValueSatisfying(proof -> assertThat(proof).contains("AccountRepository.java", "to null"));
            }
        }
        var inventory = indexing.buildIndex(Path.of("inventory-demo").toRealPath());
        var stock = evidence.endpoints(inventory, "GET", "/api/stock/UNKNOWN");
        assertThat(evidence.calls(inventory, stock)).anySatisfy(edge -> assertThat(edge.candidates())
                .anyMatch(method -> method.file().endsWith("StockService.java")));
    }

    private void write(String name, String source) throws IOException {
        var file = root.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
    }
}
