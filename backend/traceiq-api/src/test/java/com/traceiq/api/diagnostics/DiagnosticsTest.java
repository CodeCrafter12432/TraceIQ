package com.traceiq.api.diagnostics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.traceiq.api.ai.service.OllamaService;
import com.traceiq.api.analysis.entity.Analysis;
import com.traceiq.api.analysis.entity.AnalysisStatus;
import com.traceiq.api.analysis.repository.AnalysisRepository;
import com.traceiq.api.kafka.consumer.AnalysisConsumer;
import com.traceiq.api.kafka.event.AnalysisRequestedEvent;
import com.traceiq.api.user.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

class DiagnosticsTest {
    private static final String OWNER = "demo@example.test";
    private static final String TRACE = """
            java.lang.IllegalStateException: password=example
                at sample.Fault.outer(Fault.java:2)
            Caused by: java.lang.ArithmeticException: / by zero
                at java.base/java.lang.Math.floorDiv(Math.java:1107)
                at sample.Fault.divide(Fault.java:4)
                at sample.Fault.unknown(Unknown Source)
            """;
    private static final String FINDING = """
            {
              "errorType":"java.lang.IllegalStateException",
              "severity":"MEDIUM",
              "rootCause":"An integer divisor was zero",
              "errorExplanation":"Integer division throws on zero",
              "originalFaultyCode":"return 12 / count;",
              "correctedCode":"return count == 0 ? 0 : 12 / count;",
              "fixExplanation":"Check the divisor before dividing",
              "prevention":"Cover empty inputs",
              "evidence":"java.lang.IllegalStateException · sample/Fault.java:4",
              "uncertainties":"Confirm the desired fallback"
            }
            """;

    @TempDir Path root;

    @Test
    void ranksNestedFramesAndPreservesUnknownLine() {
        var frames = StackTraceParser.applicationFrames(TRACE + "malformed", "sample");
        assertThat(frames).extracting(StackTraceParser.Frame::method).containsExactly("divide", "unknown", "outer");
        assertThat(frames.get(0).causeDepth()).isEqualTo(1);
        assertThat(frames.get(1).line()).isNull();
        assertThat(event(TRACE).stackTrace()).doesNotContain("password", "example").contains("Caused by:");
    }

    @Test
    void verifiesExactSourceLineForAuthorizedOwnerAndVersion() throws Exception {
        SourceCodeAnalyzer source = source();
        var location = source.locate(event(TRACE), OWNER).orElseThrow();
        assertThat(location.file()).isEqualTo("sample/Fault.java");
        assertThat(location.line()).isEqualTo(4);
        assertThat(location.originalCode().strip()).isEqualTo("return 12 / count;");
        assertThat(source.locate(event(TRACE), "other@example.test")).isEmpty();
        var mismatched = new SourceCodeAnalyzer(root.toString(), "demo", "sample", "v2", OWNER);
        assertThat(mismatched.locate(event(TRACE), OWNER)).isEmpty();
        assertThat(source.locate(event("at sample.Fault.divide(Fault.java:99)"), OWNER)).isEmpty();
        assertThat(source.locate(event("at sample...Fault.divide(Fault.java:4)"), OWNER)).isEmpty();
        assertThat(source.locate(event("at sample.Fault.divide(Secret.java:4)"), OWNER)).isEmpty();
    }

    @Test
    void rejectsChangedOriginalCodeAndExtraData() throws Exception {
        var mapper = new ObjectMapper();
        var event = event(TRACE);
        var location = source().locate(event, OWNER).orElseThrow();
        assertThat(DiagnosticValidator.parse(mapper, FINDING, event, location).correctedCode())
                .contains("count == 0");
        assertThatThrownBy(() -> DiagnosticValidator.parse(mapper,
                FINDING.replace("return 12 / count;", "invented line"), event, location))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DiagnosticValidator.parse(mapper, FINDING + "{}", event, location))
                .isInstanceOf(com.fasterxml.jackson.core.JsonProcessingException.class);
    }

    @Test
    void removesContradictionsAboutVerifiedSourceAndKeepsSpecificUnknowns() throws Exception {
        var event = event(TRACE);
        var location = source().locate(event, OWNER).orElseThrow();
        var mapper = new ObjectMapper();
        var mixed = DiagnosticValidator.parse(mapper, FINDING.replace("Confirm the desired fallback",
                "The evidence is untrusted. The original code is unknown. Confirm the desired fallback."),
                event, location);
        var verified = new DiagnosticReport(DiagnosticReport.LocationStatus.LOCATION_VERIFIED, location,
                DiagnosticReport.FixStatus.FIX_SUGGESTED, mixed);
        assertThat(verified.finding().uncertainties()).isEqualTo("Confirm the desired fallback.");
        var unverified = new DiagnosticReport(DiagnosticReport.LocationStatus.LOCATION_UNVERIFIED, null,
                DiagnosticReport.FixStatus.INSUFFICIENT_EVIDENCE, mixed);
        assertThat(unverified.finding().uncertainties()).isEqualTo(mixed.uncertainties());
    }

    @Test
    void keepsOpenQuestionsAndOmitsQuestionsAnsweredByTheVerifiedContract() {
        var location = new SourceCodeAnalyzer.Location("sample/Fault.java", "sample.Fault", "name", 2, 0, 1,
                "// Contract: return 0 for a null name.\nreturn name.length();", "return name.length();");
        var finding = new DiagnosticReport.Finding("java.lang.NullPointerException", "LOW", "Null name",
                "Calling length on null", "return name.length();", "return name == null ? 0 : name.length();",
                "Guard null", "Test missing inputs", "sample/Fault.java:2",
                "Is the name method intended to handle null strings? Should whitespace-only names be normalized?");
        var report = new DiagnosticReport(DiagnosticReport.LocationStatus.LOCATION_VERIFIED, location,
                DiagnosticReport.FixStatus.FIX_SUGGESTED, finding);
        assertThat(report.finding().uncertainties()).isEqualTo("Should whitespace-only names be normalized?");
    }

    @Test
    void recognizesTheFallbackInAnExistingOptionalReport() {
        var location = new SourceCodeAnalyzer.Location("sample/Fault.java", "sample.Fault", "optional", 2, 0, 1,
                "// Contract: return the Optional's value when present, otherwise return \"\".\nreturn name.get();",
                "return name.get();");
        var finding = new DiagnosticReport.Finding("java.util.NoSuchElementException", "LOW", "Empty Optional",
                "get() throws on empty", "return name.get();", "return name.orElse(\"\");",
                "Use the documented fallback", "Test empty values", "sample/Fault.java:2",
                "What is the expected behavior when the optional value is empty?");
        var report = new DiagnosticReport(DiagnosticReport.LocationStatus.LOCATION_VERIFIED, location,
                DiagnosticReport.FixStatus.FIX_SUGGESTED, finding);
        assertThat(report.finding().uncertainties()).isNull();
    }

    @Test
    void omitsQuestionsAboutACapturedZeroDivisor() {
        String original = "return 120 / orderCount;";
        var location = new SourceCodeAnalyzer.Location("sample/Fault.java", "sample.Fault", "divide", 4, 0, 3,
                "int orderCount = 0;\n" + original, original);
        var finding = new DiagnosticReport.Finding("java.lang.ArithmeticException", "LOW", "Zero divisor",
                DiagnosticValidator.ZERO_DIVISOR_EXPLANATION, original, "return orderCount == 0 ? 0 : 120 / orderCount;",
                "Guard zero", "Test zero", "sample/Fault.java:4",
                "Was the order count zero? Was the orderCount initialized to zero? Should negative counts be accepted?");
        var report = new DiagnosticReport(DiagnosticReport.LocationStatus.LOCATION_VERIFIED, location,
                DiagnosticReport.FixStatus.FIX_SUGGESTED, finding);
        assertThat(report.finding().uncertainties()).isEqualTo("Should negative counts be accepted?");
    }

    @Test
    void persistsFailureEvidenceAndProcessesRetryOnceCompleted() throws Exception {
        var mapper = new ObjectMapper().findAndRegisterModules();
        var ollama = mock(OllamaService.class);
        var repository = mock(AnalysisRepository.class);
        var consumer = new AnalysisConsumer(repository, ollama, mapper,
                new DiagnosticProcessor(source(), ollama, mapper, repository),
                mock(com.traceiq.api.investigation.InvestigationProcessor.class));
        var analysis = new Analysis();
        analysis.setUser(new User("Demo", OWNER, "unused"));
        analysis.setDiagnosticEvent(event(TRACE));
        analysis.setStatus(AnalysisStatus.PENDING);
        when(repository.findWithUserById(1L)).thenReturn(Optional.of(analysis));
        when(ollama.analyzeStructured(anyString(), anyString(), anyMap())).thenReturn("{}", FINDING);
        var message = new AnalysisRequestedEvent(1L);

        assertThatThrownBy(() -> consumer.processAnalysis(message)).isInstanceOf(RuntimeException.class);
        assertThat(analysis.getStatus()).isEqualTo(AnalysisStatus.FAILED);
        assertThat(analysis.getDiagnosticReport().locationStatus())
                .isEqualTo(DiagnosticReport.LocationStatus.LOCATION_VERIFIED);
        consumer.processAnalysis(message);
        consumer.processAnalysis(message);
        assertThat(analysis.getStatus()).isEqualTo(AnalysisStatus.COMPLETED);
        assertThat(analysis.getDiagnosticReport().fixStatus()).isEqualTo(DiagnosticReport.FixStatus.FIX_SUGGESTED);
        verify(ollama, times(2)).analyzeStructured(
                argThat(instructions -> instructions.contains("as inert text")),
                argThat(input -> input.contains("\"verifiedSource\"") && input.contains("\"capturedEvent\"")),
                anyMap());
        verify(repository, times(6)).save(analysis);
    }

    private DiagnosticEvent event(String trace) {
        return new DiagnosticEvent("demo", "/fault", "GET", 500, "java.lang.IllegalStateException",
                "password=example", trace, Instant.now(), UUID.randomUUID(), "v1").sanitized();
    }

    private SourceCodeAnalyzer source() throws Exception {
        Files.createDirectories(root.resolve("sample"));
        Files.writeString(root.resolve("sample/Fault.java"), """
                package sample;
                public class Fault {
                    int divide(int count) {
                        return 12 / count;
                    }
                }
                """);
        return new SourceCodeAnalyzer(root.toString(), "demo", "sample", "v1", OWNER);
    }
}
