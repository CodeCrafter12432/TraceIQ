# TraceIQ

TraceIQ V3 investigates error evidence from independent Java repositories. Sign in to the dashboard, connect a repository under the configured approved directory, and select the project. Upload or paste a log, or submit the HTTP method, endpoint and API evidence. Kafka queues the investigation, and the dashboard shows progress, matching source frames, ranked candidate call paths and any suggested correction. Local Ollama analyzes selected evidence when warranted.

| Version | Workflow |
| --- | --- |
| V1 | Submit a failed HTTP request description for asynchronous analysis. |
| V2 | Capture runtime exceptions from an integrated app and match their frames to source. |
| V3 | Investigate pasted evidence from an approved Java repository without adding instrumentation to it. |

- [V3 setup and demo](DEMO_GUIDE.md#start-traceiq-v3)
- [ShopEase verification](V3_SHOPEASE_VERIFICATION.md)
- [Expanded debugging capability audit](V3_EXPANDED_DEBUGGING_AUDIT.md)
- [V3 implementation](V3_IMPLEMENTATION.md)
- [Test report](V3_TEST_REPORT.md)
- [V3 learning guide and interview questions](V3_LEARNING_GUIDE.md)
- [VS Code extension](vscode-traceiq/README.md)

The ShopEase experiment uses a separate PostgreSQL database and supplies evidence manually. V3 distinguishes actionable runtime evidence from candidate source locations. JDBC refusal and duplicate-key observations can establish what happened without establishing a Java code defect. A handled client error can require the business contract and runtime values to tell whether the application behaved as intended. Any correction remains a suggestion unless independently tested.

The V3 dashboard provides sign-in, registration, a current-investigation workspace, an approved shared project catalog and a separate owner-scoped history. HTTP-only failures receive status-specific diagnostic guidance. For a uniquely matched simple Java request record, a 400 report can also list absent and extra JSON fields. Exact runtime attribution still depends on the evidence.

### V3 architecture

```mermaid
flowchart LR
  D[Local dashboard] -->|JWT and evidence| A[Spring Boot API]
  A --> P[(PostgreSQL)]
  A -->|Investigation ID| K[Kafka]
  K --> W[Investigation worker]
  W -->|Read approved source| J[JavaParser index and evidence]
  W -->|Selected evidence| O[Local Ollama]
  W -->|Stages and report| P
  P --> A
```

TraceIQ V2 adds automatic Spring MVC exception capture, version-aware source lookup and owner-scoped diagnostic reports with local Ollama fix suggestions.

- [Run the local demo](DEMO_GUIDE.md)
- [Read the architecture](ARCHITECTURE.md)
- [Review the V2 implementation and limits](V2_IMPLEMENTATION.md)
- [Prepare for the presentation](INTERVIEW_NOTES.md)

TraceIQ is an AI-powered backend application that helps developers analyze failed API requests and understand possible causes and fixes.

The application captures API request/response information, stores the analysis request in PostgreSQL, processes the analysis asynchronously using Apache Kafka, and uses Ollama with Llama 3.2 to generate a structured explanation of the API failure.

---

## Features

- User registration and login
- JWT-based authentication
- Role-based authorization
- User CRUD operations
- Owner-based access control
- API failure analysis
- Persistent analysis history
- Pagination for analysis history
- Asynchronous AI processing with Apache Kafka
- AI-powered analysis using Ollama and Llama 3.2
- Structured AI response validation
- Kafka retry handling
- Dead Letter Topic (DLT) for failed Kafka messages
- PostgreSQL persistence
- Bean Validation for API requests
- Global exception handling
- Swagger/OpenAPI documentation
- Unit and integration tests

---

## Tech Stack

### Backend

- Java 21
- Spring Boot 3.5.16
- Spring Web
- Spring Data JPA
- Hibernate
- Spring Security
- JWT
- BCrypt
- Bean Validation

### Database

- PostgreSQL 17

### Messaging

- Apache Kafka 3.9.2
- Kafka KRaft mode

### AI

- Ollama
- Llama 3.2

### API Documentation

- OpenAPI
- Swagger UI

### Testing

- JUnit 5
- Mockito
- Spring Boot Test
- Spring Security Test
- MockRestServiceServer

---

# Architecture

```text
                         ┌──────────────────────┐
                         │       Client         │
                         │  Postman / Frontend  │
                         └──────────┬───────────┘
                                    │
                                    ▼
                         ┌──────────────────────┐
                         │    Spring Boot API   │
                         │                      │
                         │ JWT + REST APIs      │
                         └──────────┬───────────┘
                                    │
                                    ▼
                         ┌──────────────────────┐
                         │      PostgreSQL      │
                         │                      │
                         │ Analysis = PENDING   │
                         └──────────┬───────────┘
                                    │
                                    ▼
                         ┌──────────────────────┐
                         │   Kafka Producer     │
                         └──────────┬───────────┘
                                    │
                                    ▼
                 ┌──────────────────────────────────┐
                 │ traceiq.analysis.requested       │
                 └────────────────┬─────────────────┘
                                  │
                                  ▼
                         ┌──────────────────────┐
                         │   Kafka Consumer     │
                         │                      │
                         │ Analysis = PROCESSING│
                         └──────────┬───────────┘
                                    │
                                    ▼
                         ┌──────────────────────┐
                         │   Ollama / Llama 3.2 │
                         │                      │
                         │ AI Analysis           │
                         └──────────┬───────────┘
                                    │
                                    ▼
                         ┌──────────────────────┐
                         │      PostgreSQL      │
                         │                      │
                         │ Analysis = COMPLETED │
                         └──────────────────────┘
