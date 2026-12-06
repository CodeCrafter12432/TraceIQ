package com.traceiq.api.diagnostics;

import java.util.Set;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class DiagnosticValidator {
    static final String ZERO_DIVISOR_EXPLANATION =
            "Java raised ArithmeticException because the divisor in an integer operation was zero.";
    private static final List<String> FIELDS = List.of("errorType", "severity", "evidence", "rootCause",
            "errorExplanation", "uncertainties", "originalFaultyCode", "fixExplanation", "correctedCode", "prevention");

    private DiagnosticValidator() {}

    public static Map<String, Object> schema(DiagnosticEvent event, SourceCodeAnalyzer.Location location) {
        Map<String, Object> properties = new LinkedHashMap<>();
        FIELDS.forEach(field -> properties.put(field, Map.of("type", "string", "minLength", 1,
                "maxLength", "correctedCode".equals(field) ? 640 : 140)));
        properties.put("errorType", Map.of("enum", Set.of(event.exceptionType())));
        properties.put("originalFaultyCode", Map.of("enum", Set.of(location.originalCode().strip())));
        properties.put("severity", Map.of("enum", Set.of("LOW", "MEDIUM", "HIGH")));
        properties.put("evidence", Map.of("enum", Set.of(evidence(event, location))));
        if (isZeroDivisor(event)) {
            properties.put("errorExplanation", Map.of("enum", Set.of(ZERO_DIVISOR_EXPLANATION)));
        }
        return Map.of("type", "object", "properties", properties,
                "required", properties.keySet(), "additionalProperties", false);
    }

    private static String evidence(DiagnosticEvent event, SourceCodeAnalyzer.Location location) {
        return event.exceptionType() + " · " + location.file() + ":" + location.line();
    }

    private static boolean isZeroDivisor(DiagnosticEvent event) {
        return "java.lang.ArithmeticException".equals(event.exceptionType())
                && "/ by zero".equals(event.message());
    }

    public static DiagnosticReport.Finding parse(ObjectMapper mapper, String json,
            DiagnosticEvent event, SourceCodeAnalyzer.Location location) throws JsonProcessingException {
        if (json == null || json.isBlank() || json.length() > 18000) {
            throw new IllegalArgumentException("Invalid diagnostic response size");
        }
        JsonNode response = mapper.reader()
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                .readTree(json);
        if (!response.isObject() || response.size() != FIELDS.size()
                || FIELDS.stream().anyMatch(field -> !response.path(field).isTextual()
                        || response.path(field).asText().isBlank())) {
            throw new IllegalArgumentException("Invalid diagnostic response fields");
        }
        var finding = mapper.treeToValue(response, DiagnosticReport.Finding.class);
        if (!event.exceptionType().equals(finding.errorType())
                || !Set.of("LOW", "MEDIUM", "HIGH").contains(finding.severity())
                || !location.originalCode().strip().equals(finding.originalFaultyCode().strip())
                || !evidence(event, location).equals(finding.evidence())
                || (isZeroDivisor(event) && !ZERO_DIVISOR_EXPLANATION.equals(finding.errorExplanation()))
                || location.context().contains(finding.correctedCode().strip())) {
            throw new IllegalArgumentException("Diagnostic response does not match source evidence");
        }
        return finding;
    }
}
