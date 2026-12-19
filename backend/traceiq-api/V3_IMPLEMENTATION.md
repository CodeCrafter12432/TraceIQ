# TraceIQ V3 implementation

V3 accepts evidence from an independent Java application. A local operator configures an approved parent directory and an account allowed to authorize projects. That account can connect, re-index and disconnect projects from the dashboard. Signed-in accounts may select and investigate approved catalog projects, while investigation history remains owner-scoped. Connected projects persist in PostgreSQL, and investigations bind to the selected project ID. The legacy configured-project path remains available to the operator. V3 reads Java source without invoking project builds or modifying files.

## API

| Request | Purpose |
| --- | --- |
| POST /api/v1/users/login | Authenticate and obtain a bearer token |
| GET /api/v3/investigations/project | Index the approved project and get counts |
| GET or POST /api/v3/investigations/projects | List approved catalog projects or approve and index a local directory as the operator |
| POST /api/v3/investigations/projects/{id}/index | Re-index and update counts |
| DELETE /api/v3/investigations/projects/{id} | Remove the registration and retain investigation history |
| POST /api/v3/investigations | Queue an investigation and return HTTP 202 with its ID |
| GET /api/v3/investigations?page=0 | List the signed-in user's investigations |
| GET /api/v3/investigations/{id} | Read an owned investigation |

The input accepts logs, an API response, an optional request payload, an HTTP method, an endpoint, an HTTP status and an optional deployed version label. A status-only request produces insufficient evidence. Use the dashboard for interactive sign-in and submission.

API mode requires real HTTP method and endpoint values. The server reduces URLs to path evidence and makes no network request for them. A generic HTTP 500 yields a candidate call graph and ranked source locations even when the request includes a payload. The report leaves the exact cause open when the evidence contains no distinguishing error details. The dashboard also reads small .log or .txt files into the evidence field. Persisted stage messages report the worker's current activity.

For HTTP-only failures, V3 describes the reported status category and suggests targeted checks. A 400 can also compare JSON field names against a uniquely indexed simple request record. Absent or extra fields are source observations; they may be optional or permitted by the deployed contract. JSON redaction masks sensitive values while preserving valid request and response structure. Masked or missing runtime evidence cannot establish an exact failing statement or validate a correction.

For supported simple Java records, V3 propagates request fields through uniquely resolved calls. It can identify a literal string guard whose explicit HTTP rejection matches the submitted status and suggest the permitted value when the field is visible and the guard would reject it. When runtime evidence is absent, direct String operations on known non-null request values receive lower null-dereference scores, and explicit rejection statements can rank ahead of generic chained-call candidates. Multiple possible branches remain uncertain. A mapped explicit exception with a matching literal message can describe its enclosing rejection condition. Resolved HTTP exceptions preserve their logged rejection reasons, and supported JVM null-accessor messages can identify the receiver. These findings do not establish business correctness without the relevant contract or prove that a candidate fix has been tested.

Ranked statements point to potential dereferences, absence handling and validation checks along the candidate graph. The numeric boundary check compares a supplied integer to a simple indexed rejection condition. It identifies the observed synthetic zero boundary when a source comment explicitly requires a strictly positive value. The assessment concerns the local source and supplied evidence.

## Java components

| File | Purpose and important methods |
| --- | --- |
| InvestigationController.java | Spring REST controller for project access and owner-scoped investigation submission and reads. Its submission method returns HTTP 202. |
| InvestigationInput.java | Record with Bean Validation constraints for input shape and size. Its sanitized method prepares a bounded request for storage and inference. |
| InvestigationRedaction.java | Removes common labelled credentials, JWTs and email addresses before sharing text with the local model. |
| SourceMapper.java | Matches frames against fully qualified class names, filenames and JavaParser method ranges. It reads the original line from the indexed method excerpt and reports ambiguous or missing matches. |
| RepositoryEvidence.java | Finds literal Spring MVC routes and business-error text, and inspects calls on typed receivers. Its bounded traversal keeps ambiguous or unresolved calls visible. |
| InvestigationProcessor.java | Enforces the configured owner, prepares evidence, invokes loopback Ollama where needed and validates candidate IDs and JSON fields. JavaParser screens replacement syntax. When a mapped JVM message identifies the null receiver and the source documents a single String fallback, the worker can construct a guard directly and preserve the original operation for a present receiver. |
| ProjectIntegrationService.java | Pins the approved canonical root on first use and detects a redirected root on subsequent requests. |
| ConnectedProject.java, ConnectedProjectRepository.java, ConnectedProjects.java | Persist locally approved projects by owner, check the canonical parent and directory on each use, and index Java files on request. |
| RepositoryIndexService.java | Rechecks canonical source paths and enforces an aggregate source size budget before reading Java files. |
| LogParser.java | Extended the previous parser to recognize module-qualified Java frames and missing line numbers. Existing parsed exception fields remain available. |
| Analysis.java | Adds nullable JSON columns for V3 input and reports. |
| AnalysisRepository.java | Adds an owner-filtered V3 history query. |
| AnalysisService.java | Persists pending requests, publishes analysis IDs, and returns owner-scoped V3 views. |
| AnalysisProducer.java | Publishes IDs keyed by ID and supports a configurable topic for isolated demo deployments. |
| AnalysisConsumer.java | Routes V3 work to the investigation processor on the existing worker path. Existing records select their original V1 or V2 processor. |
| SecurityConfig.java | Serves the dashboard shell publicly. Investigation APIs still require authentication. |
| InvestigationEvidenceTest.java | Exercises source ranges, overloads, duplicate classes, route mapping, graph resolution, authorization, redaction and structured output checks. |
| DiagnosticsTest.java | Supplies a mock V3 processor when constructing the existing V2 worker test. |

The independent demo starts through BankingApplication. PaymentController routes requests. PaymentService delegates to TransactionService for amount validation and to AccountService for account policy. AccountRepository supplies synthetic fixtures. AccountService contains the null tier and unguarded Optional defects. Account, PaymentRequest and PaymentReceipt are immutable records. PaymentException and PaymentExceptionHandler turn known business errors into API responses without a stack trace.

## Boundaries

### Exception-specific evidence

`ExceptionAnalysis` interprets JVM messages after source mapping. The processor uses a usable mapped frame before constrained model selection and keeps the source-version label. The established null-receiver correction still requires a matching JVM message, the mapped method and one documented fallback. Other rule results explain the observed failure and give conditional guidance when the correct behavior depends on the application's contract. Unknown or unrecognized messages retain the frame and exception details without a speculative correction.

The arithmetic rule finds integer division and remainder in indexed Java statements. It uses literal numbers or known request arguments propagated through the existing bounded call graph. The rule avoids promoting floating-point division and treats request-only arithmetic as a candidate. A mapped JVM `/ by zero` message can identify the failing operation even without a request payload. If multiple operations share the same source line, the result preserves ambiguity.

### Evidence validation after investigation 59

Generic server errors, including `500 Internal Server Error`, produce a source-based hypothesis and an explicit runtime-evidence gap. The server follows unique direct arguments from a Spring request body using simple record accessors. It evaluates supported integer guards with those bindings and excludes definitively false rejection branches from the candidate ranking. For an immutable literal lookup returning a simple record, it can also identify a null component in the indexed source. These are conclusions about the indexed code and supplied input.

For model-assisted cases, the backend supplies complete allowed claims. Each contains a candidate file, method and line, support and contradiction references, missing evidence, confidence and a fix field. The response must exactly match an allowed claim as JSON. The backend retries once with the conflicting evidence and then shows the deterministic ranking and missing evidence. The dashboard explanations are composed from validated facts and are not bounded by the former 130-character model fields. The inference wrapper rejects incomplete Ollama responses. Java suggestions are generated only by the existing source-grounded correction paths and retain `NOT_VALIDATED`.

This analysis is bounded. It does not resolve arbitrary DTO transformations, aliases, dynamic dispatch, database reads or the deployed build from request text. Investigation 59 predates this policy and remains in history for comparison.

Source versions are compared using optional operator and evidence labels. A label match is not cryptographic proof of the deployed source. Call resolution is a bounded JavaParser-based approximation using the source index. Same-arity overloads and duplicate classes remain candidates. Dynamic dispatch, deep data flow and configuration indexing are not complete. Package-private and external-library calls can be unresolved.

Redaction recognizes common credential formats and fields. It cannot identify arbitrary private data in free-form source or logs. Use synthetic or reviewed inputs. The model cannot run commands or apply edits. V3 reports code as suggested and unvalidated. Automated multi-file patch application, isolated external builds and regression execution are not implemented. Run approved external tests only in a separate copy with explicit authorization.

PostgreSQL persists investigation status. Kafka retries and dead-letter handling reuse the existing listener configuration. A crash between database commit and publish can leave pending work. The current pipeline does not include an outbox or automatic dead-letter replay. Completed IDs are skipped on re-delivery.

## Files changed for dynamic project investigations

| Area | Files |
| --- | --- |
| Project registration | `src/main/java/com/traceiq/api/codebase/integration/ConnectedProject.java`, `ConnectedProjectRepository.java`, `ConnectedProjects.java` |
| Investigation workflow | `src/main/java/com/traceiq/api/investigation/InvestigationController.java`, `InvestigationInput.java`, `InvestigationProcessor.java`, `RepositoryEvidence.java` |
| Persistence and worker | `src/main/java/com/traceiq/api/analysis/entity/Analysis.java`, `src/main/java/com/traceiq/api/analysis/service/AnalysisService.java`, `src/main/java/com/traceiq/api/kafka/consumer/AnalysisConsumer.java` |
| Configuration and dashboard | `src/main/resources/application.properties`, `src/main/resources/static/investigations.html` |
| Automated checks | `src/test/java/com/traceiq/api/codebase/integration/ConnectedProjectsTest.java`, `src/test/java/com/traceiq/api/investigation/InvestigationEvidenceTest.java` |
| Independent inventory fixture | `inventory-demo/pom.xml`, `inventory-demo/src/main/resources/application.properties`, `inventory-demo/src/main/java/com/example/inventory/InventoryApplication.java`, `StockController.java`, `StockService.java` |
| Documentation | `README.md`, `DEMO_GUIDE.md`, `INTERVIEW_NOTES.md`, `V3_IMPLEMENTATION.md`, `V3_TEST_REPORT.md` |
