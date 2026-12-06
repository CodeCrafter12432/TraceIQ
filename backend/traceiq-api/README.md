# TraceIQ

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
