# TraceIQ V2 implementation

- **RuntimeExceptionCapture** observes the demo fault endpoints. It returns control to Spring's error handling and sends sanitized telemetry on a bounded background queue. Its synthetic faults return HTTP 500.
- **DiagnosticEvent** stores request metadata and stack structure. Arbitrary exception text is dropped because it can include private data. The known JVM arithmetic message is preserved. Use route templates and keep customer data out of metadata identifiers.
- **StackTraceParser** reads class, method, source and line information. Deeper causes are considered before wrapper frames. The configured package determines eligible application frames.
- **SourceCodeAnalyzer** checks the owner, application name and version. It validates filename, package, source bounds and canonical path, then copies a bounded excerpt. The demo uses a SHA-256 fingerprint of FaultController.java. The class and method names come from the JVM frame.
- **DiagnosticProcessor** saves source evidence before calling Ollama. It requests schema-constrained JSON using the source excerpt and selected stack frames. The full captured trace remains on the report. **DiagnosticValidator** checks the returned JSON, exact exception type and original source line. The browser labels the resulting root cause as inferred and the Java replacement as suggested.
- **DiagnosticController** exposes submission and read operations through Swagger. **AnalysisService** stores the event and publishes the existing Kafka ID message. **AnalysisConsumer** handles both V1 and V2 payloads.

## Validation and limits

Source verification establishes the frame-to-source mapping. A proposal still needs review for business behavior. TraceIQ does not apply or execute model-generated code. To compile a reviewed fix, copy demo to a fresh directory under target, apply the reviewed change to the copy, and run mvn -f path/to/copy/pom.xml test. Add a targeted regression test before reporting a tested fix.

The capture example covers synchronous controller exceptions on its dedicated routes. Asynchronous failures and target apps with custom exception mappings need a matching capture point. Free-form messages are withheld and traces are bounded. Source lookup supports an explicitly configured application, owner and source snapshot. It does not resolve related classes or independently authenticate the client's deployed build.

Completed Kafka deliveries are skipped on replay. Repeated HTTP submissions can create multiple rows. A process crash between database commit and Kafka publishing can leave work pending. A transactional outbox and submission idempotency keys are follow-up improvements. The demo uses a single broker.

## Files changed

| Area | Existing files updated | New files |
| --- | --- | --- |
| Analysis and Kafka | Analysis.java, AnalysisRepository.java, AnalysisService.java, AnalysisProducer.java, AnalysisConsumer.java, KafkaConsumerConfig.java | DiagnosticEvent.java, StackTraceParser.java, SourceCodeAnalyzer.java, DiagnosticReport.java, DiagnosticProcessor.java, DiagnosticValidator.java, DiagnosticController.java |
| Runtime configuration and UI | SecurityConfig.java, OllamaConfig.java, OllamaService.java | src/main/resources/static/diagnostics.html |
| Demo | | demo/pom.xml, demo/src/main/resources/application.properties, DemoApplication.java, FaultController.java, RuntimeExceptionCapture.java |
| Tests | | DiagnosticsTest.java, DiagnosticPersistenceTest.java |
| Documentation | README.md | ARCHITECTURE.md, DEMO_GUIDE.md, INTERVIEW_NOTES.md, V2_IMPLEMENTATION.md |

The V1 checkpoint at b00c9f8 passed all 21 tests when replayed from an exported source tree against disposable PostgreSQL. The V2 backend passed all 26 tests with zero failures or skips. The new repository test exercises PostgreSQL JSON and owner filtering. The worker test uses a mock repository and Ollama service to exercise invalid output, retries and replay after completion.

The live division demo ran against PostgreSQL 17, Kafka 3.9.2 and the installed llama3.2 model. The faulty endpoint returned HTTP 500 with a correlation ID. The saved report verified FaultController.divide at line 14 and recorded a guarded Java replacement. A second authenticated account received HTTP 404 for the report. The other synthetic fault routes were implemented and compiled.

An earlier model suggestion compiled and still threw for an empty order set. The final generated patch compiled in an isolated copy, and a Java smoke test verified that the method returns 0 for that input. The live report keeps FIX_SUGGESTED because TraceIQ does not run that isolated check automatically.

## AI Circle verification

The final Maven run passed all 30 tests. Live requests for all four faults passed through the existing PostgreSQL, Kafka and Ollama services. The prompt sends verified source and captured events as structured data in a separate message from the system instructions. The report removes uncertainty statements that contradict known source facts while retaining specific open questions.

All four reports resolved to com/traceiq/demo/FaultController.java. Verification used both the documented fallback case and a normal-input control in separate copies of the demo source.

| Report | Exception and method | Expected line | Detected line | Verified cause and isolated check |
| --- | --- | --- | --- | --- |
| 11 | ArithmeticException, divide | 14 | 14 | Zero divisor. Generated guard compiled and returned 0 for zero orders and 60 for two orders. |
| 12 | NullPointerException, nullValue | 21 | 21 | Calling length on a null product name. Generated guard compiled and returned 0 for null and 4 for demo. |
| 5 | IndexOutOfBoundsException, index | 27 | 27 | Index 1 in a one-element list. Generated bounds check compiled and returned an empty string when absent and second when present. The later suggestion in report 13 failed the normal-input control. |
| 15 | NoSuchElementException, optional | 34 | 34 | Calling get on an empty Optional. The generated code failed compilation because it used an empty character literal. The reviewed productName.orElse("") replacement compiled and returned an empty string when absent and present when populated. |

The dashboard displays FIX_SUGGESTED for model output and states that compilation and execution are outside the report workflow. The results above came from isolated checks.
