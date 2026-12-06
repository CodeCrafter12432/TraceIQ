package com.traceiq.api.diagnostics;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.*;

public record DiagnosticEvent(
        @NotBlank @Pattern(regexp = "[\\w.-]{1,100}") String application,
        @NotBlank @Pattern(regexp = "/[A-Za-z0-9_/{}.-]{0,999}") String endpoint,
        @NotBlank @Pattern(regexp = "[A-Z]{1,16}") String method,
        @Min(100) @Max(599) int status,
        @NotBlank @Pattern(regexp = "[\\w.$]{1,200}") String exceptionType,
        @Size(max = 2000) String message,
        @NotBlank @Size(max = 180000) String stackTrace,
        @NotNull Instant timestamp,
        @NotNull UUID correlationId,
        @Pattern(regexp = "[\\w.+-]{1,100}") String version) {

    public DiagnosticEvent sanitized() {
        // Free-form exception messages can contain credentials or customer data.
        String safeMessage = "/ by zero".equals(message) ? message : null;
        String safeEndpoint = endpoint.replaceAll(
                "(?<=/)(?:\\d+|[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"
                + "|eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+)(?=/|$)", "{redacted}");
        return new DiagnosticEvent(application, safeEndpoint, method, status, exceptionType, safeMessage,
                StackTraceParser.sanitize(stackTrace), timestamp, correlationId, version);
    }
}
