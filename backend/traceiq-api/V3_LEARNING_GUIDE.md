# TraceIQ V3 learning guide

For the complete release source index and 57 technical questions, see the [file-by-file guide](V3_FILE_BY_FILE_GUIDE.md) and [interview questions](V3_INTERVIEW_QUESTIONS.md). The [verification report](V3_FINAL_VERIFICATION.md) records the 83-test regression, live exception reports, missed API-only rankings and independently tested suggestions.

The exception follow-up adds `ExceptionAnalysis`. The worker uses an indexed, mapped JVM frame before asking the model to select a generic hypothesis. For arithmetic, the rule distinguishes supported primitive integer operations from floating-point division. Request-only evidence can rank a zero divisor that follows through known arguments, while a parsed `/ by zero` JVM message and a matching source expression explain the reported failure. A rule can provide conditional guidance when the application has no documented behavior to justify a patch.

## Follow one investigation

Start with a failed synthetic POST to `/api/payments`. In V3 the investigated application runs independently. TraceIQ receives evidence from the developer through the dashboard. It never calls the submitted URL. Spring Security authenticates the bearer token, the controller validates the evidence and project ownership, and PostgreSQL stores the pending investigation. The submission returns HTTP 202. Kafka carries the analysis ID, and the consumer loads the saved row. The worker indexes the selected source tree, finds the route or matching stack frames, and traces possible calls. It saves stages as processing advances. When the evidence warrants model inference, the worker sends a limited set of candidates to local Ollama. The dashboard reads the owner-scoped report and renders the source, confidence, uncertainty and suggested correction.

## Source code map

| Class or record | Responsibility |
| --- | --- |
| `RepositoryScanner` | `scanJavaFiles` walks the approved project and applies file, directory and size limits. |
| `JavaSourceParser` | `parse` uses JavaParser to extract package, imports, declarations, methods, receivers and ranges. |
| `JavaFileMetadata` | Holds information extracted for a source file. |
| `MethodMetadata` | Holds method boundaries, signatures and indexed method evidence. |
| `RepositoryIndex` | Groups indexed classes and counts with failed-file information. |
| `RepositoryIndexService` | `buildIndex` gathers the files and verifies source paths. Its lookup methods find classes, overloads and methods containing a line. |
| `ProjectIntegrationService` | `connectProject` handles the operator-configured legacy root, which is pinned to its canonical location. |
| `ConnectedProject` | The persisted project registration and indexing counts. |
| `ConnectedProjectRepository` | Queries registrations by owner and path or by owner and project ID. |
| `ConnectedProjects` | `connect`, `reindex`, `disconnect` and `index` enforce local approval and project selection. |
| `InvestigationInput` | Validates the submission and prepares sanitized evidence. |
| `InvestigationController` | Handles project operations, submission, history and report retrieval. |
| `InvestigationRedaction` | Redacts recognized secrets and email patterns. |
| `LogParser` | `parse` extracts exception text and Java frames, including modular frames. |
| `ParsedLog`, `LogStackFrame` | Carry parsed error details and individual JVM locations. |
| `SourceMapper`, `SourceMatch` | `map` compares JVM frames to indexed files and methods and preserves ambiguity and source-version status. |
| `RepositoryEvidence` | `endpoints`, `calls`, `rank`, `validationConditions` and `positiveBoundaryCorrection` build and assess source evidence. Its nested records carry method references, edges, ranked lines and validation observations. |
| `InvestigationProcessor` | `process` assembles evidence, records progress, optionally calls Ollama, screens the result, and produces a structured report. |

The existing `Analysis`, `AnalysisService`, `AnalysisRepository`, `AnalysisProducer` and `AnalysisConsumer` handle persistence and queue delivery. `SecurityConfig` serves the dashboard shell while the APIs require authentication. Synthetic fixture classes live in `banking-demo` and `inventory-demo`, independent of the TraceIQ runtime.

## Interview questions and answers

1. **What changed between V1 and V3?** V1 queues API descriptions, V2 captures runtime exceptions from integrated apps, and V3 investigates evidence against a developer-approved repository.
2. **What does repository-aware mean here?** V3 extracts candidate source locations and call edges before asking the model for an interpretation.
3. **Why keep source access on the backend?** A browser does not provide arbitrary trusted local filesystem paths.
4. **Who may approve a directory?** The configured local owner, using an authenticated request and explicit read-only approval.
5. **How does V3 check path boundaries?** It normalizes and resolves canonical paths and checks that they remain under the approved parent.
6. **What happens when a second account requests a project ID?** The lookup includes the owner, so an out-of-scope ID is unavailable.
7. **What is an AST?** It is the parsed tree of Java declarations, statements and expressions. V3 uses it to reason about code structure and ranges.
8. **How are multiple modules discovered?** The scanner recursively finds Java sources inside the approved root while filtering excluded paths.
9. **What is an index entry?** It associates Java type and method metadata with the file and method line ranges.
10. **How is a Spring route identified?** `endpoints` combines literal class and method annotations and compares the HTTP verb and path template.
11. **What happens with an input URL?** V3 derives its path and discards the query and fragment for route matching.
12. **Where does traversal start?** Matching controller methods, mapped frames and certain literal business errors supply seeds.
13. **How are receiver types found?** The evidence code uses indexed declared fields, parameters and local types where available.
14. **How are overloaded calls handled?** Arity and indexed type information narrow the choices. Ambiguous calls keep multiple candidates.
15. **Can V3 model every Java dispatch?** Its bounded static traversal can leave interface, framework and dynamic calls unresolved.
16. **How does ranking work?** An observed line outranks heuristics such as chained dereferences and guards. Corroborated source-level validation can raise a validation candidate.
17. **Why does an HTTP 500 report sometimes omit a root cause?** A generic server response can identify a route without establishing the failing statement.
18. **How is a frame mapped?** The mapper uses class, method, filename and reported line to find a valid indexed range.
19. **What is source-version uncertainty?** The local line may match the frame even when the deployed build identity is unknown.
20. **How is an expected rejection recognized?** The worker checks for agreement between HTTP 4xx, literal business error and a source guard that the supplied value satisfies.
21. **What explains the zero-amount defect?** A positive-amount contract conflicts with an implementation that rejects only `cents < 0`.
22. **What is sent to Ollama?** Limited excerpts, numbered candidates, relevant call edges and sanitized evidence.
23. **How are source instructions handled?** The prompt frames source and logs as data. The worker screens structured output against the supplied candidate set.
24. **What happens if the model picks a nonexistent candidate?** The structured response check rejects the unsupported selection.
25. **What does `NOT_VALIDATED` mean?** The suggested Java has no recorded compilation and regression evidence in the investigation.
26. **Why use Kafka?** It lets the HTTP request return before indexing and inference finish.
27. **What is sent through Kafka?** The analysis ID. The worker reads the corresponding data from PostgreSQL.
28. **How are failures handled?** The worker saves a safe failure message, and the listener uses the existing retry and dead-letter configuration.
29. **What does duplicate delivery mean here?** A completed record is skipped on redelivery. A crash between persisting and publishing still needs recovery outside the ordinary path.
30. **Where does JWT authorization apply?** Protected project and investigation routes derive the user from the authenticated request.
31. **Why use a synthetic fixture?** It gives known fault and normal behavior without exposing private application data.
32. **Which tests exercise different layers?** Scanner and parser unit tests, owner and path tests, worker and persistence tests, and live synthetic application cases exercise different parts of the workflow.
33. **What should a regression test for the zero fix cover?** Negative and zero values should reject, and a positive value should remain accepted.
34. **Why preserve old reports?** They capture evidence as originally submitted and make input and processing differences diagnosable.

See [the implementation notes](V3_IMPLEMENTATION.md) for API and class details and [the test report](V3_TEST_REPORT.md) for live evidence.
