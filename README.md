# TraceIQ — AI-Powered Runtime Diagnostics

> From runtime exceptions to actionable, source-level code insights.

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-Event%20Driven-black)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Database-blue)
![Ollama](https://img.shields.io/badge/Ollama-Llama%203.2-purple)
![Tests](https://img.shields.io/badge/Tests-30%20Passed-brightgreen)
![Version](https://img.shields.io/badge/Version-2.0-blue)

## Overview

TraceIQ is an AI-powered runtime diagnostics platform designed to simplify Java application debugging.

It automatically captures runtime exceptions from an integrated Spring Boot application, identifies the failing source-code location, analyzes the probable root cause, and generates actionable code-fix suggestions using a locally hosted large language model.

TraceIQ combines traditional software diagnostics with generative AI, asynchronous event processing, and evidence-based source verification.

## Problem Statement

Debugging application failures often requires developers to:

- Manually investigate application logs.
- Analyze lengthy stack traces.
- Navigate multiple source files.
- Identify the root cause of an exception.
- Research and implement potential fixes.

TraceIQ aims to reduce this manual effort by bringing diagnostic evidence and AI-assisted recommendations into a single platform.

## Key Features

- Automatic runtime exception capture
- Stack trace parsing and analysis
- Exact source file, class, method and line identification
- Source snapshot and version verification
- AI-powered root cause inference
- Context-aware Java code-fix suggestions
- Asynchronous processing using Apache Kafka
- Retry and dead-letter handling
- Persistent diagnostic reports using PostgreSQL
- JWT authentication and owner-based authorization
- Runtime diagnostics dashboard
- Local AI inference using Ollama

## System Architecture

```mermaid
flowchart TD
    A[Spring Boot Target Application] --> B[Runtime Exception Capture]
    B --> C[TraceIQ REST API]
    C --> D[(PostgreSQL)]
    C --> E[Kafka Producer]
    E --> F[Kafka Topic]
    F --> G[Kafka Consumer]
    G --> H[Stack Trace Parser]
    H --> I[Source Code Analyzer]
    J[Authorized Source Snapshot] --> I
    I --> K[Diagnostic Processor]
    K --> L[Ollama - Llama 3.2]
    L --> M[Diagnostic Validator]
    M --> D
    N[Runtime Diagnostics Dashboard] --> C
```

## Technology Stack

| Technology | Purpose |
|---|---|
| Java | Core application development |
| Spring Boot | Backend framework |
| Spring MVC | REST APIs and exception capture |
| Spring Security | Authentication and authorization |
| JWT | Token-based authentication |
| Apache Kafka | Asynchronous event processing |
| PostgreSQL | Persistent diagnostic storage |
| Spring Data JPA | Database operations |
| Hibernate | Object-relational mapping |
| Ollama | Local AI inference |
| Llama 3.2 | Root cause analysis and fix generation |
| Maven | Build and dependency management |
| JUnit | Automated testing |
| Swagger | API documentation |
| HTML, CSS, JavaScript | Diagnostics dashboard |

## Evolution of TraceIQ

### Version 1 — AI-Assisted API Failure Analysis

- User registration and authentication
- Failed HTTP request submission
- AI-generated failure analysis
- Kafka-based asynchronous processing
- Persistent analysis history
- Secure REST APIs

### Version 2 — Automated Runtime Diagnostics

- Automatic exception capture
- Structured diagnostic events
- Stack trace-based error localization
- Source-code inspection and verification
- AI-generated Java replacement suggestions
- Diagnostic response validation
- Runtime diagnostics dashboard
- Retry and dead-letter handling

## How It Works

1. An exception occurs in an integrated Spring Boot application.
2. RuntimeExceptionCapture collects sanitized diagnostic information.
3. TraceIQ receives and stores the diagnostic event.
4. A Kafka producer publishes the analysis ID.
5. A Kafka consumer processes the event asynchronously.
6. StackTraceParser identifies the relevant application frame.
7. SourceCodeAnalyzer verifies the source snapshot and extracts the relevant code.
8. Ollama analyzes the diagnostic evidence.
9. DiagnosticValidator validates the structured AI response.
10. The diagnostic report is stored and displayed on the dashboard.

## Example Diagnostic Report

**Exception:** ArithmeticException

**Source file:** FaultController.java

**Method:** divide()

**Line:** 14

### Original Code

```java
int orderCount = 0;
return 120 / orderCount;
```

### Inferred Root Cause

Integer division by zero causes an ArithmeticException.

### AI-Suggested Fix

```java
if (orderCount == 0) {
    return 0;
} else {
    return 120 / orderCount;
}
```

The suggested fix follows the documented demo requirement that an empty order set should return zero.

### Diagnostic Status

- Processing: COMPLETED
- Source location: LOCATION_VERIFIED
- Fix status: FIX_SUGGESTED

## Verification Results

| Exception | Expected Line | Detected Line | Generated Fix Result |
|---|---:|---:|---|
| ArithmeticException | 14 | 14 | Passed isolated checks |
| NullPointerException | 21 | 21 | Passed isolated checks |
| IndexOutOfBoundsException | 27 | 27 | Inconsistent across runs |
| NoSuchElementException | 34 | 34 | Required manual correction |

All four synthetic exception scenarios resolved to their expected source-code locations.

### Automated Testing

- Total Maven tests: 30
- Passed: 30
- Failures: 0
- Errors: 0
- Skipped: 0

The project has also been exercised using live PostgreSQL, Kafka and Ollama services.

## Security and Reliability

- JWT-based authentication
- Owner-scoped diagnostic access
- Sanitized exception telemetry
- Authorized source-code lookup
- Source version verification
- Structured AI response validation
- Bounded source excerpts
- Kafka retry and dead-letter handling
- Completed-delivery replay protection
- Local AI inference

## Getting Started

### Prerequisites

- Java 17 or compatible project JDK
- Maven
- PostgreSQL
- Apache Kafka
- Ollama
- Llama 3.2

### Clone the Repository

```bash
git clone -b v2 https://github.com/CodeCrafter12432/TraceIQ.git
cd TraceIQ/backend/traceiq-api
```

Follow the detailed demo guide to configure PostgreSQL, Kafka, Ollama, environment variables and the target application.

[Complete Setup and Demo Guide](backend/traceiq-api/DEMO_GUIDE.md)

### Run Automated Tests

After configuring the required test environment:

```bash
mvn test
```

### Local Application URLs

| Service | URL |
|---|---|
| TraceIQ Backend | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| Runtime Diagnostics | http://localhost:8080/diagnostics.html |
| Demo Application | http://localhost:8081 |
| Division Fault | http://localhost:8081/faults/divide |

## Project Structure

```text
TraceIQ/
├── backend/
│   └── traceiq-api/
│       ├── demo/
│       ├── src/
│       │   ├── main/
│       │   │   ├── java/
│       │   │   └── resources/
│       │   └── test/
│       ├── ARCHITECTURE.md
│       ├── DEMO_GUIDE.md
│       ├── V2_IMPLEMENTATION.md
│       └── pom.xml
├── .gitignore
└── README.md
```

## Documentation

- [System Architecture](backend/traceiq-api/ARCHITECTURE.md)
- [V2 Implementation Details](backend/traceiq-api/V2_IMPLEMENTATION.md)
- [Local Demo Guide](backend/traceiq-api/DEMO_GUIDE.md)

## Current Limitations

TraceIQ is currently a working proof of concept.

- Runtime capture requires integration with the target application.
- Source inspection requires an authorized, configured source snapshot.
- AI-generated fixes require developer review.
- Fix compilation and regression testing are not automated within the diagnostic workflow.
- The local demonstration uses a single Kafka broker.
- Database persistence and Kafka publishing are not yet coordinated through a transactional outbox.

Source-location verification does not guarantee that an AI-generated fix is functionally correct.

## Future Roadmap

- [ ] Reusable Spring Boot diagnostic integration
- [ ] Automated compilation and regression testing of suggested fixes
- [ ] Multi-application monitoring
- [ ] Transactional outbox pattern
- [ ] Submission idempotency
- [ ] Distributed tracing integration
- [ ] Advanced diagnostics dashboard
- [ ] Git repository integration
- [ ] AI-assisted pull request generation
- [ ] Containerized deployment

## Author

**Lahari Satham**

Backend Developer | Java | Spring Boot | Event-Driven Architecture | AI Integration

[GitHub Profile](https://github.com/CodeCrafter12432)

---

TraceIQ — Making runtime failures easier to understand and resolve.
