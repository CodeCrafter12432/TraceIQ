# TraceIQ expanded debugging audit

Baseline is the released V3 engine at `fae401b6516224f96d719971d96257f6a4d6fcb8`. V3 accepts manually supplied HTTP evidence or logs and reads approved local Java repositories. The separate dashboard update uses the same APIs. This audit proposes future work and makes no engine, Git branch, or database schema changes.

## Evidence and current support

| Category | Released V3 support | Evidence needed for the next level |
| --- | --- | --- |
| Java runtime exceptions | Strongest tested path. A usable JVM frame can map to an indexed Java statement. Specific rules interpret some JVM messages and source operations. Other exceptions can receive a generic mapped finding. | Complete causal chain and deployed build ID for wrappers, ambiguous frames, or package collisions. |
| Input validation | Partial. Simple integer guards and some literal response messages can be matched to source. Handled 4xx responses leave business correctness open. | Exact request and field errors, DTO constraints and validation groups, expected contract. |
| Collections and Optional | Partial. Runtime messages and source can establish an out-of-range access or an empty value. V3 generally cannot prove validity or presence from request data alone. | Collection size or repository outcome, runtime arguments, declared missing-value policy. |
| Business logic | Partial. Literal route and error matching, simple guards and selected call paths can locate candidates. ShopEase stock and pricing cases needed the contract and runtime values. | Business rules, fixtures, actual branch values and controlled reproductions. |
| SQL and database | Partial. Corroborated duplicate-key and connection-refused observations are implemented. An HTTP conflict alone is insufficient. | SQLSTATE and exception chain, schema and migrations, redacted query and bind metadata, database readiness. |
| JPA and Hibernate | Partial. JDBC observations can recognize certain nested database symptoms. No general ORM mapping, query-plan, flush or entity lifecycle analysis. | SQL and transaction trace, entity metadata, Hibernate configuration and database schema. |
| Spring Boot configuration and dependency injection | Missing structured analysis. Startup logs can still be submitted and Java source can be indexed. Active profiles, bean resolution and dependency conflicts are not reconstructed. | Sanitized effective properties, active profiles, condition report, build dependency graph and deployment context. |
| Authentication and authorization | Missing dedicated target-app diagnosis. TraceIQ's own JWT and authorization protect the dashboard APIs. | Redacted authentication decision logs, filter-chain config, role or scope decisions and issuer or clock metadata. |
| REST communication | Partial. V3 accepts an API request and response and maps literal routes. It has no automatic downstream call capture. | Correlated client/server logs, upstream and downstream spans, exception chain, timeouts and response metadata. |
| Kafka producer and consumer | Missing target-app Kafka-specific diagnosis. TraceIQ itself uses Kafka for investigation dispatch and has separately verified retry and DLT behavior. | Topic, partition, offset, group, broker/client errors, redacted headers and runtime config. |
| Transactions and rollback | Missing dedicated transaction reconstruction. Existing source and JVM traces can show Java call sites. | Transaction boundaries and IDs, propagation and isolation settings, commit/rollback logs, before-and-after snapshots. |
| Concurrency and thread safety | Missing dedicated analysis. Sequential source call paths cannot establish the relevant interleaving. | Repeated thread dumps or JFR, lock ownership, timings and a deterministic or repeatable harness. |
| Performance | Missing measurement and hotspot attribution. | A baseline, request spans, query timings or plans and profiler samples. |
| Memory and resource management | Missing heap or resource-lifecycle analysis. | GC or allocation summaries, heap or thread diagnostics and connection, file or pool metrics over time. |
| Distributed systems | Missing correlation and timeline reconstruction across services. | Correlation IDs, timestamp alignment, tracing spans, topology, retries and deployment identities. |
| Cross-class and cross-service | Partial for Java cross-class inspection. V3 follows bounded typed calls and certain request values. Cross-service paths, arbitrary aliases, database reads and dynamic dispatch are unresolved. | Linked repository snapshots, symbol resolution, actual runtime values and cross-service spans. |

### Where the current engine stops

- [InvestigationInput](src/main/java/com/traceiq/api/investigation/InvestigationInput.java) accepts HTTP metadata, limited text evidence and an optional deployment label. It is not a telemetry ingestion protocol.
- [RepositoryIndexService](src/main/java/com/traceiq/api/codebase/service/RepositoryIndexService.java), [RepositoryEvidence](src/main/java/com/traceiq/api/investigation/RepositoryEvidence.java) and [SourceMapper](src/main/java/com/traceiq/api/investigation/SourceMapper.java) provide Java syntax indexing, bounded routes and call-path reasoning, and JVM source mapping. Matching a deployment label does not independently prove the running build.
- [ExceptionAnalysis](src/main/java/com/traceiq/api/investigation/ExceptionAnalysis.java) and [InvestigationRuntimeEvidence](src/main/java/com/traceiq/api/investigation/InvestigationRuntimeEvidence.java) cover selected runtime mechanisms. The [processor](src/main/java/com/traceiq/api/investigation/InvestigationProcessor.java) can also abstain or rank source candidates. The five exact ShopEase JVM mappings are fixture evidence, not a claim of general accuracy. See [live verification](V3_SHOPEASE_VERIFICATION.md).
- The report has confidence, locations, candidate paths, evidence, a finding, missing evidence and conditional guidance. It has no general issue taxonomy, effort estimate, severity classification, affected-services model or machine-readable verification plan.
- [EvidenceSelection](src/main/java/com/traceiq/api/investigation/EvidenceSelection.java) limits model selection to supplied claims. Carry this grounding forward. It prevents inventing fixes but also means novel causes require better evidence generation, not a looser prompt.

## Proposed V4 architecture

Create a separate `v4` development branch from a reviewed V3 baseline after approval. Keep deployed V3 stable and make V4 report contracts additive or versioned. Proposed components, not files created in this work:

| Proposed area | Responsibility |
| --- | --- |
| `investigation/v4/evidence/` | Typed envelopes for HTTP, stack, build, selected sanitized config, transaction and telemetry evidence. Track origin, timestamp, deployment, redaction and coverage. |
| `investigation/v4/index/` | Explicitly approved configuration/manifests and Java symbol resolution. Preserve canonical path checks, source budgets and unresolved edges. |
| `investigation/v4/classify/` | Independent category and complexity policies. EASY covers a local cause with direct evidence, MEDIUM crosses classes or requires additional observations, HARD spans dependencies, services, time, concurrency, or substantial missing evidence. |
| `investigation/v4/reasoning/` | Model-independent candidate construction, causal graph, evidence-linked ranking, contradiction checks, and explicit evidence requests. Model proposes or ranks within a validated schema. |
| `investigation/v4/report/` | Separate symptom, likely cause, contributing factors, affected components, evidence, severity and recommendations. Severity depends on known impact, with unknown kept unknown. Confidence reflects evidence quality, independently of severity and complexity. |
| `investigation/v4/verification/` | User-reviewed candidate changes, validation job orchestration, artifacts, and scoped verdicts. Restricted worker executes separately from the API process. |
| `benchmarks/java-spring/` | Independent fixture repositories, driver scripts, controls and scoring. Keep the answer key outside indexed roots and inference payloads. |

Start with sanitized configuration and richer evidence provenance. Add opt-in telemetry adapters only where the benchmark demonstrates they are needed. Correlate across services with explicit trace or request identifiers and build fingerprints rather than treating adjacent log lines as one execution.

### Safe fix validation

1. Record the precise baseline commit, candidate diff, reproduction steps and desired behavior. A human approves the diff, sandbox profile and fixed command allowlist. The original checkout stays read-only.
2. Make a disposable checkout without developer credentials, real data, host mounts, or access to cloud metadata. Treat Maven plugins, scripts, tests and generated code as untrusted execution. Use a dedicated restricted worker with network denied by default, cached vetted dependencies, nonprivileged execution, resource quotas and a timeout. Run SQL, Kafka and integration fixtures only against disposable services.
3. Run the baseline reproduction and controls. Apply the approved diff only inside the sandbox, then compile, run targeted tests and rerun the same reproduction and controls. Add broader Maven coverage where practical. Use equivalent validators for SQL and configuration. Infrastructure and architecture proposals may require staging and human review.
4. Track compilation, targeted regression and wider-suite outcomes separately. Report VALIDATED only for the identified patch, snapshot, commands and cases that actually passed. A baseline that does not reproduce the failure, missing dependencies, or a timeout produces an inconclusive verdict. Keep evidence artifacts separate from credentials and user source outside the approved scope.

## Independent benchmark design

Each issue gets an API/log baseline where appropriate and a documented richer evidence variant. Release test fixtures use synthetic inputs and independent repositories. Successful controls are scored separately from these 30 failures.

| # | Easy | Medium | Hard |
| --- | --- | --- | --- |
| 1 | Null receiver with helpful JVM message | Invalid DTO group on a nested request | Cross-service price mismatch across incompatible deployments |
| 2 | Integer division by zero | Discount policy across cart, pricing and payment | Deadlock requiring two thread dumps and a controlled schedule |
| 3 | Empty Optional | Inventory exact-stock boundary across layers | Lost update under concurrent orders and mixed isolation |
| 4 | Out-of-range list access | Wrapped JDBC failure after exception translation | Duplicated charge caused by retries across service boundaries |
| 5 | Invalid numeric parsing | Hibernate flush-time unique violation | Kafka consumer lag caused by downstream DB pool starvation |
| 6 | Input field rejects invalid format | Missing bean under the selected profile | Memory growth over time from an unbounded cache |
| 7 | Explicit bad request with message | HTTP client timeout with retry policy | P99 regression from fanout, queueing and a slow dependency |
| 8 | Duplicate key with SQLSTATE | JWT role or scope mismatch in filter chain | Partial rollback across Kafka and PostgreSQL |
| 9 | JDBC port refused at startup | Transaction rolls back because a participating call fails | Kafka duplicate or ordering bug after a consumer rebalance |
| 10 | Missing required Spring property | Kafka deserialization or schema mismatch | Intermittent resource leak exhausting JDBC connections |

Controls include valid checkout, expected authentication denial, expected validation rejection, success after a benign retry, and a normal Kafka rebalance. Add ambiguous versions, incomplete logs and contradictory evidence to evaluate abstention. Keep the ground truth in a separate workspace, with expected causes, allowed alternatives, locations, acceptable corrections and reproducible verification checks.

Score first-ranked and top-three root cause accuracy, exact file/method/line accuracy on attributable cases, fix correctness against behavior and controls, validation success for eligible patches, false-positive rate on controls, and appropriate abstention on incomplete cases. Record severity and complexity independently. Measure queue, indexing, model and validation times individually and report median and p95 by category and evidence variant. Freeze fixtures and rubric before comparison. Label replayed inputs and model configuration.

## Delivery estimate

For one engineer with reusable local fixtures, plan **8–12 weeks** for an initial V4 with a meaningful benchmark and restricted validation pilot. Broader telemetry and enterprise deployment may take longer.

1. **Weeks 1–2:** Freeze benchmark and evidence/report schemas. Capture V3 baselines and add category, complexity and severity policies.
2. **Weeks 3–5:** Improve source and approved configuration reasoning. Add deterministic diagnostics across the highest-value new categories and contract-aware evidence requests.
3. **Weeks 5–8:** Add opt-in correlation and telemetry needed for distributed, concurrency and performance fixtures. Run scoring on mixed-evidence and incomplete cases.
4. **Weeks 8–12:** Deliver an isolated, authorized fix validation pilot and evaluate it separately from diagnosis accuracy. Review security, cost and release gates.
