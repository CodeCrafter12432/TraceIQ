package com.traceiq.api.investigation;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The model selects an evidence-backed claim. The server owns every displayed assertion. */
final class EvidenceSelection {
    record Claim(String hypothesis, String file, String method, int line, List<String> supportingEvidence,
                 List<String> contradictoryEvidence, String missingEvidence, String confidence, String suggestedFix) {}

    private EvidenceSelection() {}

    static Map<String, Object> schema(List<Claim> allowed) {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("hypothesis", Map.of("enum", allowed.stream().map(Claim::hypothesis).distinct().toList()));
        properties.put("file", Map.of("enum", allowed.stream().map(Claim::file).distinct().toList()));
        properties.put("method", Map.of("enum", allowed.stream().map(Claim::method).distinct().toList()));
        properties.put("line", Map.of("enum", allowed.stream().map(Claim::line).distinct().toList()));
        properties.put("supportingEvidence", Map.of("type", "array", "items", Map.of("type", "string"), "maxItems", 1));
        properties.put("contradictoryEvidence", Map.of("type", "array", "items", Map.of("type", "string")));
        properties.put("missingEvidence", Map.of("enum", allowed.stream().map(Claim::missingEvidence).distinct().toList()));
        properties.put("confidence", Map.of("enum", allowed.stream().map(Claim::confidence).distinct().toList()));
        properties.put("suggestedFix", Map.of("enum", List.of("")));
        return Map.of("type", "object", "properties", properties, "required", properties.keySet(),
                "additionalProperties", false);
    }

    static Claim validate(ObjectMapper json, String raw, List<Claim> allowed) throws IOException {
        if (raw == null || raw.length() > 8000) throw new IOException("Missing or oversized model selection");
        var tree = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(raw);
        // Compare the complete JSON tree. This rejects coercions, extra prose, bad references and mixed tuples.
        return allowed.stream().filter(claim -> tree.equals(json.valueToTree(claim))).findFirst()
                .orElseThrow(() -> new IOException("Model selection contradicts the allowed source or evidence facts"));
    }
}
