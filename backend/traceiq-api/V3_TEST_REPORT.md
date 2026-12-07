# V3 test report

The later exception-analysis run is detailed in [V3 final verification](V3_FINAL_VERIFICATION.md#exception-reasoning-follow-up). It includes original-report replays, live dispatch HTTP failures and JVM traces, diagnostic misses from the first pass, and a separate compilation and HTTP check of the banking suggestion.

The pre-change V3 baseline passed 39 tests across the existing scanner, Java source parser, repository index, project integration and log parser.

The first V3 integration build passed all 73 backend Maven tests. The follow-up suite passed 74, including a literal business-error search test. The suite included the previous V1 and V2 checks and ran against a separate PostgreSQL test database. The independent synthetic banking application compiled with Maven.

Live verification records are captured under target/v3-live. The live demonstration uses separately scoped Kafka and PostgreSQL resources on the existing local services.

| Check | Actual result |
| --- | --- |
| Independent payment HTTP 500 | Spring Boot emitted an ordinary stack trace. V3 mapped AccountService.paymentTier at line 17 and followed the payment controller and service calls. The deployed version was unknown. |
| API response without stack or endpoint | A real negative amount response led to TransactionService.validate through literal business-error matching. |
| Status-only evidence | Completed with INSUFFICIENT_EVIDENCE. |
| Persistence | PostgreSQL contained all six completed investigations from the first two passes. |
| Independent demo variants | Missing account returned 400 with ACCOUNT_NOT_FOUND, empty Optional returned 500, and the zero-amount defect returned 200. |
| Dashboard | A test DOM executed the served script and exercised live sign-in, indexing and report rendering. The interactive browser session timed out. |
| VS Code | The real extension development host authenticated to the live API, opened AccountService.java at line 17, rejected traversal, and opened the virtual diff source. |

## Final acceptance run

The final backend suite passed 74 tests with zero failures, errors or skips. The independent banking application ran on port 8082 and the V3 backend on port 8083.

| Report | Evidence and outcome |
| --- | --- |
| 8 | Actual synthetic payment HTTP 500. The report mapped AccountService.paymentTier at line 17, diagnosed a null tier, and included a replacement using the documented STANDARD fallback. The deployed source version remained unknown. |
| 5 | Actual HTTP 400 response alone. V3 found TransactionService.validate from the business-error text. The response alone is insufficient to verify a source line or establish a code defect. |
| 6 | HTTP status only. V3 completed with INSUFFICIENT_EVIDENCE. |

The exact proposal from report 8 compiled in an isolated copy. Its focused check passed the null-tier fallback, normal uppercase conversion and the existing missing-account exception. The original banking source hashes matched before and after the run. An unapproved account received HTTP 403 for the repository and HTTP 404 for the owned report.

Initial model proposals illustrated why syntax and behavioral checks matter. A malformed method was withheld, and a standalone attempt proposed an unconditional fallback. Report 8 retains NOT_VALIDATED because the isolated check was run separately. Some auxiliary model explanations were truncated. A live dead-letter replay and interactive browser rendering were not verified.

## Dynamic repository verification

The earlier empty call paths were reproduced from PostgreSQL records 9–11. Each stored HTTP 500 with a null method and endpoint. The old form used POST and `/api/payments` as placeholder text, so those values were omitted from the request. Records 7 and 8 stored the actual route and had 13 call edges. The new API form requires both route fields, and the server independently returns HTTP 400 if either is absent in API mode.

The live demo used real HTTP responses and logs from the two synthetic Spring Boot applications. Banking indexed 11 Java files and inventory indexed 3. Both projects were connected and investigated while the same backend process was running. Source hashes for the two applications matched before and after investigation.

| Scenario | Verified evidence and outcome |
| --- | --- |
| Banking API with request payload, report 30 | HTTP 500 and 13 candidate edges. The highest-ranked expression was `AccountService.paymentTier`, line 17. The report left the exact runtime cause open. |
| Banking with stack trace, report 22 | HTTP 500. The actual frame mapped to `AccountService.paymentTier`, line 17, with 13 candidate edges. `account.tier()` was null. The suggestion preserves the documented `STANDARD` fallback. No deployed build identifier was supplied. |
| Expected business rejection, report 31 | HTTP 400 with `INVALID_AMOUNT`. The request made `cents < 0` true at `TransactionService.validate`, line 9. The report identified an expected rejection and offered no correction. |
| Zero-amount contract, report 32 | The fixture returned HTTP 200 for zero. The report identified `TransactionService.validate`, line 9, where `cents < 0` accepts zero, and suggested `cents <= 0` with `NOT_VALIDATED`. |
| Logs only, report 25 | The real Spring log mapped to `AccountService.paymentTier`, line 17, with 13 candidate edges. |
| API response only, report 33 | With method, route and generic HTTP 500, the report produced 13 candidate edges and ranked `AccountService.paymentTier`, line 17. No exception or patch was claimed. |
| Independent project, report 34 | The inventory route returned HTTP 500. It produced three candidate edges and ranked `StockService.quantity`, line 12, where an absent map entry can be dereferenced. |
| Security and uncertainty, report 28 | An outside directory returned HTTP 403, cross-owner indexing returned HTTP 404, and vague evidence completed with `INSUFFICIENT_EVIDENCE`. Unit tests rejected invalid or ambiguous source lines. The suggestions kept `NOT_VALIDATED`. |
| Full Maven suite | 78 tests passed, with zero failures, errors or skips. The suite included V1 and V2 regression tests. |

The served dashboard script authenticated, connected and re-indexed inventory, ingested the real `.log` file, submitted it to banking, and rendered saved source candidates in a test DOM against the live API.

## Release verification

The actual browser authenticated, selected and re-indexed banking, connected and disconnected a disposable registration, and submitted banking API report 45 and log upload report 46. Report 46 displayed the exception, the mapped line, candidate call paths, a cause and a Java suggestion marked `NOT_VALIDATED`. The browser exposed a stale API route after switching to Logs mode. The corrected form explicitly omits API fields in that mode. Browser upload report 47 carried no endpoint despite a populated API field before the mode switch.

An isolated Maven compilation and behavioral smoke test for the suggestion in report 39 rejected negative and zero values and accepted both tested positive amounts. The original fixture was not modified.

| Release case | Result |
| --- | --- |
| Banking API without logs | Browser report 45 and repeat 48 completed. The graph had 13 edges and ranked `AccountService.paymentTier`, line 17. Exact cause remained open. |
| Real banking stack trace | Report 57 mapped line 17 and identified the return value of `account.tier()` as null. |
| Uploaded file | Actual browser reports 46 and 47 completed. Final logs-only report 58 rendered line 17, call paths, the cause and the guarded `STANDARD` fallback. |
| Expected negative-amount rejection | Report 50 matched `TransactionService.validate`, line 9, and offered no patch. |
| Zero-amount contract | Report 51 identified the same guard, reproduced the observed HTTP 200, and suggested `cents <= 0`. |
| Independent inventory app | Report 54 ranked `StockService.quantity`, line 12, with three call edges. |
| Third project, re-index and multiple registrations | A disposable Spring Boot fixture connected without a V3 restart, changed from three to four indexed files after a source addition, and produced report 56. Disconnecting it preserved the completed history record. |
| Invalid directory and unauthorized access | The outside directory returned HTTP 403. Cross-owner indexing returned HTTP 404, and incomplete API evidence returned HTTP 400. Path and source checks also ran in Maven. |
| Insufficient evidence | Report 55 completed with `INSUFFICIENT_EVIDENCE` and no invented source location. |
| Clean Maven regression | `mvn -o clean verify` built the final application in an isolated checkout copy. 78 passed, zero failures, errors or skips. |

The exact null-tier replacement from report 49 compiled and passed the fallback, uppercase normal path and missing-account exception checks. The replacement was unchanged in 57 and 58. These independent checks do not change the persisted report status. The browser captures were produced from the live synthetic dashboard during the release run. The Git tree contains the textual evidence and test report.

The release review checked owner-scoped reads, canonical containment, scanner budgets, escaped dashboard rendering, upload handling, bounded model input and Kafka retries. Live dead-letter replay remains outside this verification. The target source hashes were unchanged after investigation and existing database records were retained.

## Evidence integrity regression

Investigation 59's stored input used `500 Internal Server Error`. The former generic-error detector missed that wording. Its stored finding selected `pay(PaymentRequest)` while claiming the `cents < 0` guard rejected `1000`. The stored guard evaluation was false. The original cause and justification each stopped at the old 130-character field cap. The dashboard rendered both stored strings. The original raw Ollama exchange was not retained.

- Browser report 60 replayed the exact API-only input. It ruled out the negative-amount branch, followed the request value to the repository's literal lookup, ranked `AccountService.paymentTier`, line 17, and stated that the exact runtime cause remained unknown. No fix was suggested.
- Browser report 61 replayed the same input with the real pasted JVM trace. It identified the null return from `account.tier()` at line 17 and displayed the documented `STANDARD` guard as `FIX_SUGGESTED · NOT_VALIDATED`.
- The full Maven suite passed 81 tests with zero failures, errors or skips. An initial packaging attempt hit a Windows lock on the running JAR. Packaging succeeded after releasing it and V3 restarted with the update. The live PostgreSQL and Kafka stores under `target` were preserved.
