# Interview notes

Use the [V3 learning guide](V3_LEARNING_GUIDE.md) to review the classes, pipeline and 34 practice questions.

**How does V3 work without instrumentation?** A developer connects an approved directory, chooses it in the dashboard, and submits a log or API details. JavaParser indexes Spring routes and method ranges. The worker starts at the matching route or stack frame and traces candidate calls across classes. The banking and inventory fixtures provide ordinary HTTP responses and Spring Boot logs.

**How do you explain a candidate location?** A trace line can align with the local source and still come from a different deployed build. V3 labels source-version uncertainty and separates the reported frame from the model's hypothesis.

**What does V3 protect?** The backend checks project ownership and the canonical directory under the approved parent before indexing. It scans bounded Java sources and sends sanitized evidence to loopback Ollama. VS Code checks the real source path stays inside the approved workspace before navigating.

**How can V3 investigate an HTTP error without a stack trace?** The method and endpoint identify the controller. The graph links it to related methods, and V3 ranks suspicious statements as candidates. A generic 500 leaves the cause open. If a request value and business-error response agree with a source guard, V3 can explain that rejection using the guard itself.

**What changed in V2?** V1 starts with a failed HTTP request description. V2 starts with an exception captured inside Spring MVC. It checks the stack frame against the configured source before asking the model what happened.

**Why Kafka?** The HTTP submission finishes while model inference happens in a worker. Kafka carries the record ID and provides retry and dead-letter handling.

**How does TraceIQ find the failing line?** A frame includes a class, method, filename and line when the JVM has debug information. The package selects a directory. TraceIQ checks the version and canonical path and confirms the line exists before extracting the excerpt.

**What does verified mean?** The stack frame maps to an actual line in the configured snapshot. The model infers the cause and suggests a change. In the division example, the exception and expression support a zero divisor. The synthetic endpoint's documented contract says to return zero for an empty order set.

**How do we reduce hallucinations?** We pass nearby source, keep the original line outside model control, request structured JSON and reject output that disagrees with the error type or original statement.

**When is a fix tested?** A reviewed patch needs a successful build and a regression test that reproduces the original fault and asserts the intended behavior. Those steps belong in an isolated copy or CI job.
