package com.traceiq.api.investigation;

import java.util.regex.Pattern;

final class InvestigationRedaction {
    private static final Pattern SECRET = Pattern.compile(
            "(?i)([\"']?[\\w-]*(?:password|passwd|api[_-]?key|secret|token|authorization|cookie|accountNumber|customerId|ssn)"
            + "[\\w-]*[\"']?\\s*[:=]\\s*)(?:\"[^\"\\r\\n]*\"|'[^'\\r\\n]*'|[^,}\\r\\n;]+)");
    private static final Pattern JWT = Pattern.compile("\\beyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.%+-]+@[\\w.-]+\\.[A-Za-z]{2,}");

    static String text(String value) {
        if (value == null) return null;
        return EMAIL.matcher(JWT.matcher(SECRET.matcher(value).replaceAll("$1[REDACTED]"))
                .replaceAll("[REDACTED]")).replaceAll("[REDACTED]");
    }

    private InvestigationRedaction() {}
}
