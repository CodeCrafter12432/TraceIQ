# TraceIQ V3

TraceIQ helps developers investigate failures in local Java and Spring Boot applications. Connect an approved repository, submit error evidence, and inspect the source, hypotheses and uncertainty behind an investigation.

## Problem and evolution

An HTTP error identifies a symptom. A stack trace can point to a statement while leaving the relevant request values and surrounding call path unclear. TraceIQ combines these clues in a saved, evidence-linked report.

| Version | Input | Result |
| --- | --- | --- |
| V1 | Failed API request description | Asynchronous, model-assisted API analysis |
| V2 | Spring MVC runtime exception event | Frame mapping and a diagnostic report against an approved snapshot |
| V3 | API details, pasted trace or uploaded log | Owner-scoped repository investigation with source candidates, call paths, evidence and conditional suggestions |

## Architecture

```mermaid
flowchart LR
  UI[Dashboard] -->|JWT and evidence| API[Spring Boot API]
  UI -->|Connect approved path| API
  API -->|Save pending record| DB[(PostgreSQL)]
  API -->|Publish investigation ID| K[Kafka]
  K --> W[Analysis worker]
  W -->|Read source| J[JavaParser index]
  J --> E[Routes, frames, call paths and request values]
  E --> R[Evidence rules and exception analysis]
  R -->|Allowed structured claims when needed| O[Loopback Ollama]
  O -->|Validate selection| R
  R -->|Progress and report| DB
  DB -->|Owner-scoped history| API
```

The backend uses Java 21, Spring Boot 3.5, Spring Security, JWT, PostgreSQL, Kafka and JavaParser. Maven builds the applications. The dashboard uses HTML, CSS and JavaScript. V3 model selection uses a local Ollama instance.

## Investigation workflow

1. Sign in and connect an absolute project directory under the operator-approved parent. Approve read-only access, index the project and select it from the dashboard.
2. Enter an HTTP method, route and response, or paste a stack trace or upload a small log file. Include both API and runtime evidence when available.
3. Submission saves a pending investigation and returns HTTP 202. Kafka carries the record ID. The worker updates progress and persists the final result. Existing retry and dead-letter handling is shared with earlier versions.
4. JavaParser indexes method signatures, line ranges, Spring MVC mappings and available receiver types. V3 matches route templates or JVM frames and follows a bounded set of candidate calls. Direct arguments from supported record DTOs can be propagated to simple guards, integer operations and a narrow class of literal lookups.
5. The dashboard shows locations, relevant excerpts, call paths and source-version uncertainty. Inspect the evidence before using any suggested Java.

Repository operations are owner-scoped, with canonical path containment and scanner limits. Investigations read local source and do not execute the inspected repository or send a request to the submitted URL.

## Exception analysis and model safeguards

Mapped JVM evidence takes priority. The exception rules use the message and indexed statement to explain supported cases. They distinguish integer division and remainder from floating-point arithmetic in supported patterns. A generic HTTP 500 can rank a source location without establishing the exact runtime cause.

When the worker uses Ollama, it supplies allowed claims containing candidate locations, evidence references, contradictions, missing evidence and confidence. The server checks the complete response against those claims, rejects incomplete output, and can retry or return a deterministic fallback. Source comments, logs and payloads are diagnostic data. Recognized sensitive patterns are redacted, with limits described below.

These exception families were tested with real synthetic JVM evidence:

- `NullPointerException`
- `ArithmeticException` for integer division and remainder by zero
- `ArrayIndexOutOfBoundsException` and `IndexOutOfBoundsException`
- `NumberFormatException`
- `NoSuchElementException` from an empty `Optional`
- `IllegalArgumentException` from an explicit rejection
- `ClassCastException`

Unsupported exceptions receive a generic explanation with available message and source evidence. Fixes are offered when supported by the source and evidence. The product reports them as `NOT_VALIDATED`. An isolated build or HTTP test is independent verification and does not change that status.

## Setup and startup

Install Java 21, Maven, PostgreSQL, Kafka and Ollama with the local `llama3.2` model. Configure the local database, broker, approved project directory and demo user as described in the [demo guide](backend/traceiq-api/DEMO_GUIDE.md). The Windows scripts reuse the configured stores and keep credentials in an ignored local directory with DPAPI protection.

From `backend/traceiq-api` in PowerShell:

```powershell
.\start-traceiq.ps1
.\status-traceiq.ps1
```

Startup opens the [V3 dashboard](http://127.0.0.1:8083/investigations.html) and starts the banking fixture on port 8082. To run the separate orders fixture, use `mvn -f orders-demo/pom.xml spring-boot:run` from the same directory. It listens on port 8086. Use `.\stop-traceiq.ps1` to stop the managed V3 and banking processes.

This demo's recovered PostgreSQL and Kafka data directories live under `target`. Use `mvn test` for regression in this checkout. Avoid `mvn clean` until those stores have been moved or backed up.

## Verification and example reports

| Case | Observed result |
| --- | --- |
| Banking API-only #120 and #121 | Ranked the possible null dereference at `AccountService.paymentTier`, line 17, without claiming an exact cause. |
| Banking stack trace #116 | The JVM and source identified the null tier. The exact suggested fallback compiled in an isolated copy, and the failing request changed from HTTP 500 to 200. |
| Orders API-only #117 | Traced zero to the integer divisor at `PricingService.split`, line 13, and ranked it as a candidate. |
| Orders trace #118 and #119 | Explained division by zero from the reported frame and JVM message. The reports supplied conditional guidance because the intended zero behavior was unknown. |
| Orders contract and shipping fixes | Suggestions compiled in separate copies and passed HTTP checks for corrected and preserved behavior. |
| Regression | 83 Maven tests passed with zero failures, errors or skips, including V1, V2 and V3. |

See the [final verification report](backend/traceiq-api/V3_FINAL_VERIFICATION.md) for actual requests, reports, known misses and tested proposals.

## Limitations and future improvements

- Static traversal is bounded and can miss dynamic dispatch, transformations, state changes and exact failure lines. A generic 500 may yield only a candidate or insufficient evidence.
- Local source alignment is separate from deployed build identity. Redaction recognizes common patterns and can miss sensitive free-form data.
- Source analysis does not execute the target application. The product has no automatic fix execution or validation.
- Future work could improve type and data-flow resolution, connect runtime build identity, and record results from a separately controlled test environment.

## Documentation

- [Architecture](backend/traceiq-api/ARCHITECTURE.md) · [Implementation](backend/traceiq-api/V3_IMPLEMENTATION.md) · [Test report](backend/traceiq-api/V3_TEST_REPORT.md)
- [Learning guide](backend/traceiq-api/V3_LEARNING_GUIDE.md) · [File-by-file guide](backend/traceiq-api/V3_FILE_BY_FILE_GUIDE.md) · [Interview questions](backend/traceiq-api/V3_INTERVIEW_QUESTIONS.md)
- [VS Code extension](backend/traceiq-api/vscode-traceiq/README.md)
