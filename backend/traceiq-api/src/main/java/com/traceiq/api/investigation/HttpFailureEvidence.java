package com.traceiq.api.investigation;

import org.springframework.http.HttpStatus;

/** HTTP evidence establishes the reported failure category, not its precise runtime cause. */
final class HttpFailureEvidence {
    private HttpFailureEvidence() {}

    record Guidance(String cause, String check, String missing) {}

    static Guidance interpret(int status) {
        return switch (status) {
            case 400 -> new Guidance("The server reported a bad request.", "Compare the request body, content type, parameters and validation rules with the endpoint contract.", "Provide the validation or request parsing error and the request contract.");
            case 401 -> new Guidance("The request was rejected because valid authentication was required.", "Check whether authentication was supplied, expired or rejected. Sign in again if appropriate.", "Provide redacted authentication decision logs or the authentication challenge; omit credentials.");
            case 402 -> new Guidance("The server reported a payment-required response.", "Check the application's payment requirements and payment state.", "Provide the payment error code and payment contract.");
            case 403 -> new Guidance("The server refused access to the requested operation.", "Check roles, permissions, scopes and access rules for this operation.", "Provide the redacted authorization decision and expected access policy.");
            case 404 -> new Guidance("The server reported that the requested resource was not found.", "Check the endpoint, HTTP method, resource ID and routing configuration.", "Provide the requested resource identifier and routing or lookup evidence.");
            case 405 -> new Guidance("The server rejected the HTTP method for this resource.", "Compare the HTTP method with the supported route and Allow header.", "Provide the Allow header or route configuration.");
            case 409 -> new Guidance("The request conflicts with the current resource state.", "Check for duplicate values, state transitions and concurrent updates.", "Provide the conflict details and expected state or uniqueness rules.");
            case 415 -> new Guidance("The server rejected the request media type.", "Check Content-Type and supported request formats.", "Provide redacted request headers and the endpoint's accepted media types.");
            case 422 -> new Guidance("The server could not process the supplied request content.", "Check validation and business rules for the submitted values.", "Provide the field or business-rule rejection details.");
            case 429 -> new Guidance("The server reported too many requests.", "Check rate-limit policy and retry timing.", "Provide the Retry-After header and rate-limit evidence.");
            case 500 -> new Guidance("The server reported an internal processing failure.", "Inspect the matching application exception and execution path before changing code.", "Provide the stack trace or specific application error from the failing request.");
            case 502 -> new Guidance("The server reported an invalid upstream response.", "Check upstream service readiness, protocol and proxy configuration.", "Provide correlated upstream and gateway logs.");
            case 503 -> new Guidance("The server reported service unavailability.", "Check service readiness, capacity and dependencies.", "Provide readiness checks, dependency errors and capacity evidence.");
            case 504 -> new Guidance("The gateway reported an upstream timeout.", "Check upstream latency, connectivity and timeout settings.", "Provide correlated gateway and upstream timings and logs.");
            default -> {
                var known = HttpStatus.resolve(status);
                yield new Guidance("The server reported HTTP " + status + (known == null ? "." : " " + known.getReasonPhrase() + "."),
                        "Check the response details, relevant source and the endpoint contract.",
                        "Provide a specific error message or matching runtime evidence.");
            }
        };
    }
}
