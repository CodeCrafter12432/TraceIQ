# Interview notes

**What changed in V2?** V1 starts with a failed HTTP request description. V2 starts with an exception captured inside Spring MVC. It checks the stack frame against the configured source before asking the model what happened.

**Why Kafka?** The HTTP submission finishes while model inference happens in a worker. Kafka carries the record ID and provides retry and dead-letter handling.

**How does TraceIQ find the failing line?** A frame includes a class, method, filename and line when the JVM has debug information. The package selects a directory. TraceIQ checks the version and canonical path and confirms the line exists before extracting the excerpt.

**What does verified mean?** The stack frame maps to an actual line in the configured snapshot. The model infers the cause and suggests a change. In the division example, the exception and expression support a zero divisor. The synthetic endpoint's documented contract says to return zero for an empty order set.

**How do we reduce hallucinations?** We pass nearby source, keep the original line outside model control, request structured JSON and reject output that disagrees with the error type or original statement.

**When is a fix tested?** A reviewed patch needs a successful build and a regression test that reproduces the original fault and asserts the intended behavior. Those steps belong in an isolated copy or CI job.
