# TraceIQ

TraceIQ V3 helps developers investigate errors in local Java and Spring Boot projects. Connect an approved repository, provide a stack trace or API failure, and see the source methods and evidence behind a diagnosis. Earlier releases support API failure descriptions and automatic runtime exception capture.

## Why TraceIQ

An API error often identifies the route while leaving the failing method unclear. TraceIQ uses the route, Java source and any available stack frames to narrow the search. The report shows confirmed frame evidence separately from candidate locations, model explanations and suggested code.

| Version | Evidence | Workflow |
| --- | --- | --- |
| V1 | Failed API request description | Queue and analyze the request |
| V2 | Captured Spring MVC exception | Match the runtime frame to an approved source snapshot |
| V3 | Uploaded log, pasted stack trace or API failure | Investigate a selected local repository without changing the target application |

## Architecture

```mermaid
flowchart LR
  D[Dashboard] -->|JWT and evidence| S[Spring Boot API]
  S --> P[(PostgreSQL)]
  S -->|Investigation ID| K[Kafka]
  K --> W[Worker]
  W --> J[JavaParser index and call evidence]
  W -->|Selected evidence| O[Local Ollama]
  W -->|Progress and report| P
  P --> S
```

The project uses Java 21, Spring Boot 3.5, Kafka, PostgreSQL, JavaParser, Maven, Spring Security and JWT. The dashboard uses HTML, CSS and JavaScript. Local Ollama handles model-assisted reasoning when the evidence warrants it.

## Run the local demo

1. Install Java 21, Maven, PostgreSQL, Kafka and Ollama. Start the local services and prepare a database and demo owner as shown in the [demo guide](backend/traceiq-api/DEMO_GUIDE.md).
2. In `backend/traceiq-api`, set the documented environment variables, including the database, Kafka broker, approved project parent and owner. Start V3 on port 8083 with `mvn spring-boot:run`.
3. Open the [repository investigation dashboard](http://127.0.0.1:8083/investigations.html), sign in, connect a directory under the approved parent, and select it.
4. Upload a `.log` or `.txt` file, paste a trace, or provide an API method and route. Start the investigation and open the saved report.
5. Inspect the call paths, ranked source, explanation and any suggested Java. Read the validation status before applying a change.

## Example results

| Evidence | Example result |
| --- | --- |
| Banking HTTP 500 without a trace | 13 candidate call edges. The top candidate is `AccountService.paymentTier`, line 17. |
| Banking trace with JVM null-receiver detail | The mapped statement dereferences the result of `account.tier()`. The suggestion keeps the normal uppercase conversion and applies the documented fallback for null. |
| Zero-amount payment accepted | `TransactionService.validate`, line 9, rejects negative values while allowing zero. The suggestion changes the guard to `cents <= 0`. |

## Security and boundaries

Project operations are owner-scoped. The backend checks canonical paths and scans limited portions of approved source. Submitted URLs supply route evidence. TraceIQ reads source without running target code or applying patches. The model receives bounded, redacted evidence locally, and suggested code remains `NOT_VALIDATED` unless independently verified outside the report.

The call graph uses bounded static analysis and can leave dynamic calls unresolved. A frame can match the local file while the deployed source version remains unknown. Redaction covers recognized patterns and cannot find all sensitive information in free-form inputs.

## Verification and learning

The clean Maven verification ran 78 tests with zero failures, errors or skips, including V1 and V2 regressions. See the [V3 test report](backend/traceiq-api/V3_TEST_REPORT.md) for actual browser checks, fixture reports and isolated fix results.

- [Local demo guide](backend/traceiq-api/DEMO_GUIDE.md)
- [Architecture](backend/traceiq-api/ARCHITECTURE.md)
- [V3 implementation](backend/traceiq-api/V3_IMPLEMENTATION.md)
- [Learning guide and 34 interview questions](backend/traceiq-api/V3_LEARNING_GUIDE.md)
- [VS Code extension](backend/traceiq-api/vscode-traceiq/README.md)
