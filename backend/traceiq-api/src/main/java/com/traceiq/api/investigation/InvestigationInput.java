package com.traceiq.api.investigation;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.net.URI;
import java.util.UUID;

public record InvestigationInput(
        @Size(max = 18000) String logs,
        @Size(max = 5000) String response,
        @Size(max = 5000) String requestPayload,
        @Pattern(regexp = "GET|HEAD|POST|PUT|PATCH|DELETE|OPTIONS") String method,
        @Size(max = 500) String endpoint,
        @Min(100) @Max(599) Integer httpStatus,
        @Pattern(regexp = "[A-Za-z0-9_.-]{1,100}") String deployedVersion,
        UUID projectId,
        @Pattern(regexp = "API|LOGS") String mode,
        @Size(max = 1500) String description) {
    public InvestigationInput(String logs, String response, String requestPayload, String method,
                              String endpoint, Integer httpStatus, String deployedVersion) {
        this(logs, response, requestPayload, method, endpoint, httpStatus, deployedVersion, null, null, null);
    }

    @AssertTrue(message = "Provide logs, a response, an endpoint or an HTTP status")
    @JsonIgnore
    public boolean isEvidencePresent() {
        return present(logs) || present(response) || present(endpoint) || present(description) || httpStatus != null;
    }

    @AssertTrue(message = "API mode requires a method and endpoint; logs mode requires logs or a stack trace")
    @JsonIgnore
    public boolean isModeComplete() {
        if ("API".equals(mode)) return present(method) && present(endpoint);
        return !"LOGS".equals(mode) || present(logs);
    }

    @AssertTrue(message = "Enter an absolute endpoint path or an HTTP(S) URL")
    @JsonIgnore
    public boolean isEndpointValid() {
        if (!present(endpoint)) return true;
        try { return endpointPath(endpoint).matches("/[a-zA-Z0-9/_.{}%~-]{0,249}"); }
        catch (IllegalArgumentException e) { return false; }
    }

    static String endpointPath(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) return null;
        String value = endpoint.strip();
        if (value.startsWith("/") && !value.startsWith("//")) return value.split("[?#]", 2)[0];
        URI parsed = URI.create(value);
        if (parsed.getHost() == null || parsed.getUserInfo() != null
                || !("http".equalsIgnoreCase(parsed.getScheme()) || "https".equalsIgnoreCase(parsed.getScheme()))) {
            throw new IllegalArgumentException("Invalid endpoint");
        }
        return parsed.getRawPath().isEmpty() ? "/" : parsed.getRawPath();
    }

    private boolean present(String value) { return value != null && !value.isBlank(); }

    public InvestigationInput sanitized() {
        return new InvestigationInput(InvestigationRedaction.text(logs), InvestigationRedaction.payload(response),
                InvestigationRedaction.payload(requestPayload), method, endpointPath(endpoint), httpStatus, deployedVersion,
                projectId, mode, InvestigationRedaction.text(description));
    }
}
