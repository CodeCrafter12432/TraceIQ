package com.traceiq.api.investigation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.regex.Pattern;

final class InvestigationRedaction {
    private static final Pattern SECRET = Pattern.compile(
            "(?i)([\"']?[\\w-]*(?:password|passwd|api[_-]?key|secret|token|authorization|cookie|accountNumber|customerId|ssn)"
            + "[\\w-]*[\"']?\\s*[:=]\\s*)(?:\"[^\"\\r\\n]*\"|'[^'\\r\\n]*'|[^,}\\r\\n;]+)");
    private static final Pattern JWT = Pattern.compile("\\beyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.%+-]+@[\\w.-]+\\.[A-Za-z]{2,}");
    private static final Pattern SECRET_FIELD = Pattern.compile(
            "(?i).*(password|passwd|api[_-]?key|secret|token|authorization|cookie|accountNumber|customerId|ssn).*");
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);

    static String text(String value) {
        if (value == null) return null;
        return EMAIL.matcher(JWT.matcher(SECRET.matcher(value).replaceAll("$1[REDACTED]"))
                .replaceAll("[REDACTED]")).replaceAll("[REDACTED]");
    }

    static String payload(String value) {
        if (value == null || value.isBlank()) return value;
        try {
            var parsed = JSON.readTree(value);
            return parsed == null ? text(value) : JSON.writeValueAsString(redactJson(parsed));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return text(value);
        }
    }

    private static JsonNode redactJson(JsonNode node) {
        if (node.isObject()) {
            var result = JSON.createObjectNode();
            node.fields().forEachRemaining(field -> result.set(text(field.getKey()),
                    SECRET_FIELD.matcher(field.getKey()).matches() ? TextNode.valueOf("[REDACTED]")
                            : redactJson(field.getValue())));
            return result;
        }
        if (node.isArray()) {
            var result = JSON.createArrayNode();
            node.forEach(item -> result.add(redactJson(item)));
            return result;
        }
        return node.isTextual() ? TextNode.valueOf(text(node.asText())) : node;
    }

    private InvestigationRedaction() {}
}
