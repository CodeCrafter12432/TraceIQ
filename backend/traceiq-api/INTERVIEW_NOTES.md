# Interview notes

Use the [V3 learning guide](V3_LEARNING_GUIDE.md) to review the pipeline, the [file-by-file guide](V3_FILE_BY_FILE_GUIDE.md) to find code, and the [57 interview questions](V3_INTERVIEW_QUESTIONS.md) to practice.

**How does V3 work without instrumentation?** A developer connects an approved directory, chooses it in the dashboard, and submits a log or API details. JavaParser indexes Spring routes and method ranges. The worker starts at the matching route or stack frame and traces candidate calls across classes. The banking and inventory fixtures provide ordinary HTTP responses and Spring Boot logs.

**How do you explain a candidate location?** A trace line can align with the local source and still come from a different deployed build. V3 labels source-version uncertainty and separates the reported frame from the model's hypothesis.

**What does V3 protect?** The backend checks project ownership and the canonical directory under the approved parent before indexing. It scans bounded Java sources and sends sanitized evidence to loopback Ollama. VS Code checks the real source path stays inside the approved workspace before navigating.

**How can V3 investigate an HTTP error without a stack trace?** The method and endpoint identify the controller. The graph links it to related methods, and V3 ranks suspicious statements as candidates. A generic 500 leaves the cause open. If a request value and business-error response agree with a source guard, V3 can explain that rejection using the guard itself.

**What changed in V2?** V1 starts with a failed HTTP request description. V2 starts with an exception captured inside Spring MVC. It checks the stack frame against the configured source before asking the model what happened.

**Why Kafka?** The HTTP submission finishes while model inference happens in a worker. Kafka carries the record ID and provides retry and dead-letter handling.

**How does TraceIQ find the failing line?** A frame includes a class, method, filename and line when the JVM has debug information. The package selects a directory. TraceIQ checks the version and canonical path and confirms the line exists before extracting the excerpt.

**What does verified mean?** A mapped frame aligns with a line in the indexed source. A JVM message can support a specific cause even when the deployed build identifier is unknown. In the orders division replay, the matched expression and `/ by zero` message support a zero divisor. The report gives conditional guidance because the right behavior for zero depends on the business contract.

**How do we reduce hallucinations?** Deterministic source and JVM evidence take precedence. When V3 asks Ollama to choose a hypothesis, the whole JSON response must match an allowed claim. Unsupported selections and incomplete output are rejected.

**When is a fix tested?** In the release verification, the exact banking guard was compiled in an isolated copy and tested against the original fault and HTTP controls. The dashboard retains `NOT_VALIDATED` because the external verification is outside its built-in workflow.
