# TraceIQ V3 interview questions

Use these questions to explain the released implementation and its verified limits. For source links, see the [file-by-file guide](V3_FILE_BY_FILE_GUIDE.md).

1. **What problem does TraceIQ address?** It associates Java failure evidence with a source location, call path, uncertainty and, when justified, a suggested correction.
2. **What changed from V1 to V2?** V1 accepts a failed API description. V2 captures a runtime exception from an integrated Spring MVC application.
3. **What changed from V2 to V3?** V3 accepts evidence for a selected repository. The inspected app does not need the V2 interceptor.
4. **Why return HTTP 202?** The API saves work before completion and lets the client read progress and the result later.
5. **What does Kafka carry?** An AnalysisRequestedEvent containing the PostgreSQL analysis ID.
6. **What keys the Kafka record?** The analysis ID, which keeps duplicate messages for that analysis on the same Kafka partition under the same partitioning scheme.
7. **Where is the result stored?** The Analysis row stores V3 input, progress, failure details and its structured investigation report.
8. **How does the consumer pick a workflow?** It uses the evidence present on the stored record to route to the V3 investigation, V2 diagnostics or legacy V1 processing.
9. **What is the difference between COMPLETED and HIGH confidence?** COMPLETED describes processing. Confidence describes the basis for a particular finding.
10. **How are duplicate completed jobs handled?** The consumer skips a record already marked completed. This is not an exactly-once guarantee for work in progress.
11. **What happens if processing fails?** The worker records failure information and the configured Kafka error handler can retry or route an exhausted record to the dead-letter topic.
12. **Is saving and publishing atomic?** V3 uses a database record and a Kafka publish. There is no transactional outbox guaranteeing atomicity across both.
13. **How does the dashboard authenticate?** It signs in through the user API and sends the returned token as a bearer credential.
14. **Which component validates a bearer request?** JwtAuthenticationFilter uses JwtService and the user-details service to establish a Spring Security principal.
15. **How is investigation history isolated?** The service uses the authenticated user for report lookup and filtering.
16. **How does project isolation work?** ConnectedProjects looks up registrations by owner and checks the canonical source path under the approved parent.
17. **Why canonicalize the directory?** It checks the actual resolved destination against the approved boundary, including paths that differ lexically.
18. **What does disconnect do?** It removes the registration from the current owner's project list. Existing reports remain in history.
19. **Does TraceIQ launch the inspected source?** The V3 scanner reads and parses source files. It does not launch the inspected project.
20. **Does TraceIQ call a URL entered in the form?** It uses the URL path as endpoint evidence. It does not send a request to that address.
21. **How does JavaParser contribute?** It provides an AST from which the index derives declarations, ranges, mappings, receiver clues and relevant expressions.
22. **What does RepositoryIndexService expose?** It builds the source index and supports class, method and line lookups.
23. **Why bound scanning?** A local project can contain large trees and generated files. File, depth and size limits constrain the read and parse cost.
24. **How does V3 match endpoints?** It compares HTTP verb and path against supported Spring MVC declarations and route templates.
25. **How does the call graph cross files?** It follows supported calls from method bodies to indexed receiver classes and filters candidate methods by name and arity.
26. **What makes some calls ambiguous?** Overloads, compatible receiver names, indirect calls and dynamic dispatch can prevent a unique target.
27. **What does requestBindings do?** It follows direct stable request arguments through unique calls and recognizes simple record body accessors.
28. **What happens when a value is reassigned?** The bounded analysis avoids treating the unstable value as a deterministic input fact.
29. **How did V3 rule out negative payment validation?** The propagated value 1000 made the indexed cents < 0 guard false. Report #120 kept the runtime cause open.
30. **What was wrong in report #59?** Its status-prefixed generic 500 bypassed the old detector, and shape-only model validation accepted text contradicting the evaluated guard.
31. **How are allowed model claims represented?** EvidenceSelection includes the hypothesis, candidate file, method, line, evidence references, missing evidence, confidence and fix field.
32. **What makes a model selection invalid?** Its complete JSON tree must equal an allowed claim. Unknown fields, wrong evidence references and unsupported statements are rejected.
33. **How are incomplete Ollama responses handled?** The V3 client checks completion and rejects length-truncated responses before selection validation.
34. **What is the retry behavior for invalid model claims?** The worker retries once with guidance about the invalid selection. If no valid selection is returned, it uses an evidence-limited fallback.
35. **How is prompt injection constrained?** Logs, comments and input are treated as data, and the model can only return a server-checked claim.
36. **Does local inference guarantee secrecy?** The worker uses a loopback endpoint and redacts recognized patterns. Arbitrary sensitive free-form text can be missed.
37. **What does SourceMapper compare?** It compares reported class, method and line evidence with the indexed snapshot and tracks source version state.
38. **Why can a mapped frame still have SOURCE_VERSION_UNKNOWN?** The local statement may align with the trace while the deployed build identity has not been established.
39. **What takes precedence over model selection?** A usable mapped JVM frame and deterministic conditions or source evidence.
40. **How does the arithmetic rule distinguish floating-point behavior?** It recognizes supported primitive integral operations and does not classify floating-point division as a JVM integer-zero failure.
41. **What makes orders report #117 a hypothesis?** The request supplies zero through an indexed call path, but no trace identifies which statement actually ran.
42. **Why do orders reports #118 and #119 have HIGH confidence?** The JVM reported / by zero and the mapped line contains one supported integer operation with divisor units.
43. **Why did the arithmetic rule avoid a patch?** The intended behavior for zero was unknown. The report offers conditional validation guidance instead of inventing an output.
44. **How is an empty Optional distinguished from null?** A NoSuchElementException with No value present and a matched frame supports the empty-value interpretation.
45. **What did the bounds tests establish?** Real JVM logs identified array-index and collection-index exceptions and their source locations. API-only evidence could still miss the line.
46. **Which input supported ClassCastException?** A dispatch trace supplied the incompatible runtime types and mapped the cast statement.
47. **How does explicit IllegalArgumentException reasoning work?** The JVM evidence and the indexed explicit throw support a rejection explanation. Business correctness still depends on the input contract.
48. **What happens with unsupported exception families?** The worker preserves available exception text and mapped source and avoids inventing a specific cause or patch.
49. **What did successful HTTP controls verify?** The final processor reported no established failure and gave no fix for successful requests without runtime failure evidence.
50. **When does V3 construct a banking null guard?** The mapped statement and JVM message identify the null receiver, and the method documents a single applicable fallback.
51. **What does FIX_SUGGESTED mean?** The saved report contains a proposed change. It does not assert that the patch was applied, compiled or regression-tested.
52. **Why is report #116 still NOT_VALIDATED?** The exact suggestion passed isolated external HTTP checks. V3 does not record that run as built-in validation.
53. **What independent repository evidence was verified?** The orders application connected through the dashboard without restart and produced verified shipping, quantity and arithmetic investigations.
54. **Why keep temporary fixes outside source fixtures?** It preserves known baseline behavior and lets each proposed change be tested against real requests independently.
55. **Why avoid mvn clean in this checkout?** The preserved local PostgreSQL and Kafka stores are under target.
56. **How does the Windows status script handle Kafka warnings?** It captures stderr separately, checks the native exit code and verifies the expected topic in stdout.
57. **How can you explain the main remaining accuracy gap?** Static selection can rank the wrong nearby statement or miss runtime state. Evidence and source-version labels let the user see that uncertainty.
