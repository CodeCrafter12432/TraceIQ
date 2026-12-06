# TraceIQ architecture

## V3 repository investigation

```mermaid
flowchart LR
  App[Independent Java application] --> Evidence[Developer copies logs or API response]
  Evidence --> Web[Dashboard or VS Code]
  Web -->|Authenticated request| API[Investigation API]
  API -->|Pending record| DB[(PostgreSQL)]
  API -->|Investigation ID| Kafka[Kafka]
  Kafka --> Worker[Analysis worker]
  Worker -->|Read approved project| Index[JavaParser index and candidate calls]
  Worker -->|Bounded sanitized evidence| Ollama[Local Ollama]
  Worker -->|Structured result| DB
  Web -->|Read report| API
```

V3 accepts an uploaded log, pasted evidence or an API description. Spring route metadata can produce candidates for an API error without a stack trace. Stack frames and version labels remain separate from the model's suspected cause. Where a JVM message identifies a null receiver in a mapped statement and the method documents one fallback, the worker builds a guarded candidate directly from the source. The dashboard and extension expose proposed code for review. The source repository remains read-only during investigation.

V1 accepts failed HTTP request descriptions, associates them with a JWT-authenticated user, stores them in PostgreSQL and queues the analysis ID in Kafka. A worker calls the local Ollama model and stores the structured response. Swagger documents the REST API.

V2 starts with a runtime exception. The standalone Spring MVC demo sends sanitized telemetry. TraceIQ stores it with the authenticated owner on the existing analysis row. Kafka carries an ID keyed by analysis ID, keeping model latency off the HTTP request path. The worker locates an application frame, checks the source snapshot and gives the redacted event and bounded source excerpt to Ollama. A final API read combines the recorded event with a diagnostic report.

```mermaid
flowchart LR
  Demo[Spring Boot demo] -->|Exception event| API[TraceIQ REST]
  API -->|Owned record| DB[(PostgreSQL)]
  API -->|Analysis ID| Kafka[Kafka]
  Kafka --> Worker[Analysis worker]
  Worker --> Source[Authorized local Java source]
  Worker --> Ollama[Local Ollama]
  Worker -->|Report| DB
  UI[Diagnostic report page] -->|JWT authenticated GET| API
```

The worker retries processing errors twice after the initial attempt. Exhausted messages route to traceiq.analysis.requested-dlt. Workers skip deleted rows and completed deliveries. Pending, processing, completed and failed describe processing. Location and fix verification describe the evidence available. A failed AI attempt can still preserve a verified location.

The schema adds two nullable JSON columns to the existing analysis table through Hibernate schema updates. V1 records have null diagnostic fields and preserve their REST representation. Diagnostic reads are scoped to their owner.
