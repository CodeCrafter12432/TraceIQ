# V3 file-by-file guide

The authenticated dashboard submits evidence through the API and PostgreSQL. Kafka hands work to the consumer. The V3 worker indexes approved source, interprets evidence, and persists the report. This index covers the backend, legacy workflows, independent fixtures and extension.

## Backend

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [TraceiqApiApplication.java](src/main/java/com/traceiq/api/TraceiqApiApplication.java) | Boot entry point | main | Spring Boot | Starts API and worker beans |
| [OllamaConfig.java](src/main/java/com/traceiq/api/ai/config/OllamaConfig.java) | Builds the configured HTTP client | RestClient bean | Spring RestClient | Connects inference to the configured Ollama endpoint |
| [AiAnalysisResponse.java](src/main/java/com/traceiq/api/ai/dto/AiAnalysisResponse.java) | Legacy model result fields | getSummary, getPossibleCause, getSuggestedFix | Jackson | V1 worker parses the model response |
| [OllamaChatRequest.java](src/main/java/com/traceiq/api/ai/dto/OllamaChatRequest.java) | Legacy chat request envelope | getModel, getMessages, getFormat | OllamaMessage, Jackson | Carries V1 prompt and format |
| [OllamaChatResponse.java](src/main/java/com/traceiq/api/ai/dto/OllamaChatResponse.java) | Chat response envelope | getMessage, isDone, getDoneReason | OllamaMessage, Jackson | Exposes content and V3 completion status |
| [OllamaMessage.java](src/main/java/com/traceiq/api/ai/dto/OllamaMessage.java) | Role and content pair | getRole, getContent | Jackson | Represents system and evidence messages |
| [OllamaService.java](src/main/java/com/traceiq/api/ai/service/OllamaService.java) | Runs local model HTTP calls | analyze, analyzeStructured, selectInvestigationEvidence | RestClient, Ollama DTOs | V3 checks completion before reading structured claims |
| [AnalysisController.java](src/main/java/com/traceiq/api/analysis/controller/AnalysisController.java) | V1 analysis API | analyze, getMyAnalyses, getAnalysis | AnalysisService | Accepts and reads V1 records |
| [AnalysisRequest.java](src/main/java/com/traceiq/api/analysis/dto/AnalysisRequest.java) | V1 request fields | getMethod, getUrl, getStatusCode | Bean Validation | Captures request and response data |
| [AnalysisResponse.java](src/main/java/com/traceiq/api/analysis/dto/AnalysisResponse.java) | V1 response fields | getId, getStatus, getSuggestedFix | AnalysisStatus | Presents V1 output |
| [Analysis.java](src/main/java/com/traceiq/api/analysis/entity/Analysis.java) | Persistence model for all three workflows | getInvestigationInput, setInvestigationReport, getDiagnosticReport | User, JPA, Hibernate JSON mapping | Stores persisted evidence, status and reports |
| [AnalysisStatus.java](src/main/java/com/traceiq/api/analysis/entity/AnalysisStatus.java) | Processing lifecycle | PENDING, PROCESSING, COMPLETED, FAILED | Analysis | Separates queue state from diagnostic confidence |
| [AnalysisRepository.java](src/main/java/com/traceiq/api/analysis/repository/AnalysisRepository.java) | Persistence and owner-scoped queries | findWithUserById, findByUserAndInvestigationInputIsNotNull | Spring Data, Analysis, User | Loads queue work and report history |
| [AnalysisService.java](src/main/java/com/traceiq/api/analysis/service/AnalysisService.java) | Submission and result mapping | submitInvestigation, submitDiagnostic, analyze | AnalysisRepository, UserRepository, AnalysisProducer | Persists work and publishes IDs |
| [ConnectedProject.java](src/main/java/com/traceiq/api/codebase/integration/ConnectedProject.java) | Persisted owner and local directory fields | Entity fields and constructors | JPA, UUID | Links a selected project to queued work |
| [ConnectedProjectRepository.java](src/main/java/com/traceiq/api/codebase/integration/ConnectedProjectRepository.java) | Project storage | owner- and path-scoped queries | Spring Data, ConnectedProject | Retrieves approved registrations |
| [ConnectedProjects.java](src/main/java/com/traceiq/api/codebase/integration/ConnectedProjects.java) | Dynamic repository management | connect, reindex, disconnect, index | ConnectedProjectRepository, RepositoryIndexService | Enforces owner and path policy for selections |
| [ProjectIntegrationService.java](src/main/java/com/traceiq/api/codebase/integration/ProjectIntegrationService.java) | Configured default project | connectProject | RepositoryIndexService, local path configuration | Supplies a repository when using the configured path |
| [JavaFileMetadata.java](src/main/java/com/traceiq/api/codebase/model/JavaFileMetadata.java) | File and class metadata | record accessors | MethodMetadata | Connects indexed types to methods |
| [MethodMetadata.java](src/main/java/com/traceiq/api/codebase/model/MethodMetadata.java) | Method signatures and locations | record accessors | JavaParser-derived values | Describes individual method candidates |
| [RepositoryIndex.java](src/main/java/com/traceiq/api/codebase/model/RepositoryIndex.java) | Indexed project snapshot | record accessors | JavaFileMetadata | Supplies package and class candidates |
| [JavaSourceParser.java](src/main/java/com/traceiq/api/codebase/parser/JavaSourceParser.java) | Parses Java source | parse | JavaParser | Extracts metadata and source ranges |
| [RepositoryScanner.java](src/main/java/com/traceiq/api/codebase/scanner/RepositoryScanner.java) | Walks approved source tree | scanJavaFiles | Java NIO | Bounds file discovery and avoids excluded files |
| [RepositoryIndexService.java](src/main/java/com/traceiq/api/codebase/service/RepositoryIndexService.java) | Builds and queries source index | buildIndex, findClass, findMethods, findMethodsByLine | RepositoryScanner, JavaSourceParser | Exposes the indexed snapshot for evidence matching |
| [EmailAlreadyExistsException.java](src/main/java/com/traceiq/api/common/exception/EmailAlreadyExistsException.java) | Signals duplicate registration | exception constructor | UserService | Reports a registration conflict |
| [ErrorResponse.java](src/main/java/com/traceiq/api/common/exception/ErrorResponse.java) | Shared JSON error fields | getStatus, getMessage, getErrors | Jackson | Carries controlled API errors |
| [GlobalExceptionHandler.java](src/main/java/com/traceiq/api/common/exception/GlobalExceptionHandler.java) | Maps application exceptions to HTTP | exception handler methods | Spring MVC, ErrorResponse | Returns consistent request errors |
| [InvalidCredentialsException.java](src/main/java/com/traceiq/api/common/exception/InvalidCredentialsException.java) | Signals failed authentication | exception constructor | UserService | Supports a controlled login failure |
| [UserNotFoundException.java](src/main/java/com/traceiq/api/common/exception/UserNotFoundException.java) | Signals missing users | exception constructor | UserService | Supports account lookup errors |
| [SecurityConfig.java](src/main/java/com/traceiq/api/config/SecurityConfig.java) | HTTP access and authentication configuration | filter-chain and security beans | Spring Security, JwtAuthenticationFilter | Secures API requests and serves the dashboard shell |
| [DiagnosticController.java](src/main/java/com/traceiq/api/diagnostics/DiagnosticController.java) | V2 runtime diagnostics API | submit, list, get | AnalysisService | Accepts V2 events and reads reports |
| [DiagnosticEvent.java](src/main/java/com/traceiq/api/diagnostics/DiagnosticEvent.java) | V2 capture payload | record accessors and evidence fields | Bean Validation | Carries exception, request and source metadata |
| [DiagnosticProcessor.java](src/main/java/com/traceiq/api/diagnostics/DiagnosticProcessor.java) | V2 diagnostic workflow | process | StackTraceParser, SourceCodeAnalyzer, DiagnosticValidator, OllamaService | Maps runtime evidence and produces V2 reports |
| [DiagnosticReport.java](src/main/java/com/traceiq/api/diagnostics/DiagnosticReport.java) | V2 result payload | record accessors | DiagnosticEvent-derived values | Stores diagnostic evidence and fix status |
| [DiagnosticValidator.java](src/main/java/com/traceiq/api/diagnostics/DiagnosticValidator.java) | V2 structured result checks | validation and schema methods | Jackson, diagnostic evidence | Checks model output against V2 evidence |
| [SourceCodeAnalyzer.java](src/main/java/com/traceiq/api/diagnostics/SourceCodeAnalyzer.java) | V2 approved snapshot inspection | source mapping and excerpt methods | Java NIO, StackTraceParser | Checks source versions and reported frames |
| [StackTraceParser.java](src/main/java/com/traceiq/api/diagnostics/StackTraceParser.java) | V2 stack parsing | parsing methods | DiagnosticEvent | Extracts runtime frames for V2 |
| [EvidenceSelection.java](src/main/java/com/traceiq/api/investigation/EvidenceSelection.java) | Allowed model claims and validation | schema, validate | Jackson, allowed claim records | Rejects unsupported or malformed model selections |
| [ExceptionAnalysis.java](src/main/java/com/traceiq/api/investigation/ExceptionAnalysis.java) | Evidence-based exception rules | arithmetic, diagnose, arithmeticGuidance | JavaParser, ParsedLog, MethodRef | Interprets mapped JVM evidence and conditional guidance |
| [InvestigationController.java](src/main/java/com/traceiq/api/investigation/InvestigationController.java) | V3 investigation and project API | connect, reindex, disconnect, submit, list, get | ConnectedProjects, InvestigationProcessor, AnalysisService | Authorizes project use and exposes V3 history |
| [InvestigationInput.java](src/main/java/com/traceiq/api/investigation/InvestigationInput.java) | V3 request payload and validation | sanitized and record accessors | Bean Validation, InvestigationRedaction | Normalizes submitted evidence before persistence |
| [InvestigationProcessor.java](src/main/java/com/traceiq/api/investigation/InvestigationProcessor.java) | V3 evidence and reporting pipeline | process, documentedNullFinding, runtimeFinding, selectEvidence | repository services, LogParser, SourceMapper, ExceptionAnalysis, OllamaService | Builds and persists V3 findings |
| [InvestigationRedaction.java](src/main/java/com/traceiq/api/investigation/InvestigationRedaction.java) | Pattern-based evidence sanitization | text | Java regex | Redacts known sensitive patterns |
| [RepositoryEvidence.java](src/main/java/com/traceiq/api/investigation/RepositoryEvidence.java) | Route matching and bounded source analysis | endpoints, calls, requestBindings, validationConditions, rank, literalNullReceiver | JavaParser, RepositoryIndex | Builds call paths and derives source facts |
| [SourceMapper.java](src/main/java/com/traceiq/api/investigation/SourceMapper.java) | V3 frame-to-source alignment | map | RepositoryIndex, ParsedLog | Produces source matches and version uncertainty |
| [LogStackFrame.java](src/main/java/com/traceiq/api/investigation/model/LogStackFrame.java) | Stack-frame fields | record accessors | LogParser | Carries declared class, method, file and line |
| [ParsedLog.java](src/main/java/com/traceiq/api/investigation/model/ParsedLog.java) | Parsed exception and frames | record accessors | LogStackFrame | Groups runtime evidence for the worker |
| [SourceMatch.java](src/main/java/com/traceiq/api/investigation/model/SourceMatch.java) | Indexed source match result | record accessors | SourceMapper | Captures code, location and match status |
| [LogParser.java](src/main/java/com/traceiq/api/investigation/parser/LogParser.java) | V3 JVM text parsing | parse | Java regex, ParsedLog | Extracts the error type, message and frames |
| [KafkaConsumerConfig.java](src/main/java/com/traceiq/api/kafka/config/KafkaConsumerConfig.java) | Listener error policy | Kafka error-handler and topic configuration beans | Spring Kafka | Wires retries and dead-letter routing |
| [AnalysisConsumer.java](src/main/java/com/traceiq/api/kafka/consumer/AnalysisConsumer.java) | Asynchronous work dispatcher | processAnalysis, parseAndValidateAiResponse | AnalysisRepository, DiagnosticProcessor, InvestigationProcessor, OllamaService | Loads saved records, routes workflow and records outcomes |
| [AnalysisRequestedEvent.java](src/main/java/com/traceiq/api/kafka/event/AnalysisRequestedEvent.java) | Queue message | getAnalysisId | Jackson | Transports the PostgreSQL record ID |
| [AnalysisProducer.java](src/main/java/com/traceiq/api/kafka/producer/AnalysisProducer.java) | Publishes queued requests | sendAnalysisRequest | KafkaTemplate, AnalysisRequestedEvent | Sends the ID keyed for the analysis |
| [CustomUserDetailsService.java](src/main/java/com/traceiq/api/security/CustomUserDetailsService.java) | Loads authenticated users | loadUserByUsername | UserRepository, Spring Security | Maps stored users into security principals |
| [JwtAuthenticationFilter.java](src/main/java/com/traceiq/api/security/JwtAuthenticationFilter.java) | Processes bearer authentication | doFilterInternal | JwtService, CustomUserDetailsService | Establishes request identity for owner-scoped access |
| [JwtService.java](src/main/java/com/traceiq/api/security/JwtService.java) | Issues and verifies JWTs | generateToken, extractEmail, extractRole | JJWT, configured signing key | Authenticates dashboard and capture calls |
| [UserController.java](src/main/java/com/traceiq/api/user/controller/UserController.java) | Account API | registerUser, login, getUserById | UserService | Exposes demo sign-in and account operations |
| [LoginResponse.java](src/main/java/com/traceiq/api/user/dto/LoginResponse.java) | Login payload | getToken | Jackson | Returns the bearer token |
| [UserLoginRequest.java](src/main/java/com/traceiq/api/user/dto/UserLoginRequest.java) | Login input | getEmail, getPassword | Bean Validation | Captures credentials for authentication |
| [UserRegistrationRequest.java](src/main/java/com/traceiq/api/user/dto/UserRegistrationRequest.java) | Registration input | getName, getEmail, getPassword | Bean Validation | Captures account setup data |
| [UserResponse.java](src/main/java/com/traceiq/api/user/dto/UserResponse.java) | Public account data | getId, getName, getEmail | Jackson | Returns account metadata without password |
| [UserUpdateRequest.java](src/main/java/com/traceiq/api/user/dto/UserUpdateRequest.java) | Account update input | getName, getEmail, getPassword | Bean Validation | Captures editable account fields |
| [Role.java](src/main/java/com/traceiq/api/user/entity/Role.java) | Application authorities | enum values | User, Spring Security | Distinguishes application roles |
| [User.java](src/main/java/com/traceiq/api/user/entity/User.java) | Persisted account | getEmail, getPassword, getRole | JPA, Role | Owns analysis records and authentication state |
| [UserRepository.java](src/main/java/com/traceiq/api/user/repository/UserRepository.java) | Account queries | findByEmail, findByNameContainingIgnoreCase | Spring Data, User | Loads principals and account data |
| [UserService.java](src/main/java/com/traceiq/api/user/service/UserService.java) | Account and login rules | registerUser, login, getUserById | UserRepository, password encoder, JwtService | Authenticates users and returns the dashboard token |
| [application.properties](src/main/resources/application.properties) | API settings | Data source, broker, model and project properties | Spring Boot environment | Configures local services |
| [diagnostics.html](src/main/resources/static/diagnostics.html) | V2 dashboard | history and report rendering | Browser DOM and diagnostics API | Presents captured runtime reports |
| [investigations.html](src/main/resources/static/investigations.html) | V3 dashboard | sign-in, project controls, submission and results | Browser DOM and V3 APIs | Presents repository investigations |

## V2 demo

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [DemoApplication.java](demo/src/main/java/com/traceiq/demo/DemoApplication.java) | V2 fixture entry point | main | Spring Boot | Starts runtime-capture fixture |
| [FaultController.java](demo/src/main/java/com/traceiq/demo/FaultController.java) | V2 synthetic failure endpoints | index and fault handlers | Spring MVC | Produces runtime test exceptions |
| [RuntimeExceptionCapture.java](demo/src/main/java/com/traceiq/demo/RuntimeExceptionCapture.java) | V2 exception capture and transport | exception handler and send | Spring MVC, HTTP client | Sends authorized events to V2 diagnostics |
| [application.properties](demo/src/main/resources/application.properties) | Fixture runtime settings | Application name and port | Spring Boot | Configures the independent demo |

## Banking fixture

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [Account.java](banking-demo/src/main/java/com/example/banking/Account.java) | Synthetic account record | reference, tier | AccountRepository | Contains the nullable tier used in the failure |
| [AccountRepository.java](banking-demo/src/main/java/com/example/banking/AccountRepository.java) | Literal account lookup | find | Account, Map, Optional | Provides indexed null-value evidence |
| [AccountService.java](banking-demo/src/main/java/com/example/banking/AccountService.java) | Account lookup and tier derivation | paymentTier, lookup | AccountRepository, PaymentException | Contains the mapped null dereference |
| [BankingApplication.java](banking-demo/src/main/java/com/example/banking/BankingApplication.java) | Banking fixture entry point | main | Spring Boot | Starts synthetic payment API |
| [PaymentController.java](banking-demo/src/main/java/com/example/banking/PaymentController.java) | Payment routes | pay, account | PaymentService | Produces independent HTTP evidence |
| [PaymentException.java](banking-demo/src/main/java/com/example/banking/PaymentException.java) | Documented payment errors | code | RuntimeException | Distinguishes normal business failures |
| [PaymentExceptionHandler.java](banking-demo/src/main/java/com/example/banking/PaymentExceptionHandler.java) | Maps payment errors to HTTP | handler methods | Spring MVC, PaymentException | Returns synthetic error responses |
| [PaymentReceipt.java](banking-demo/src/main/java/com/example/banking/PaymentReceipt.java) | Successful payment response | record accessors | Jackson | Carries accepted amount and tier |
| [PaymentRequest.java](banking-demo/src/main/java/com/example/banking/PaymentRequest.java) | Payment request record | account, cents | Jackson | Binds submitted account and amount |
| [PaymentService.java](banking-demo/src/main/java/com/example/banking/PaymentService.java) | Payment orchestration | pay, account | AccountService, TransactionService | Cross-file path for the banking replay |
| [TransactionService.java](banking-demo/src/main/java/com/example/banking/TransactionService.java) | Amount validation | validate | PaymentException | Contains the negative-amount guard |
| [application.properties](banking-demo/src/main/resources/application.properties) | Fixture runtime settings | Application name and port | Spring Boot | Configures the independent demo |

## Inventory fixture

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [InventoryApplication.java](inventory-demo/src/main/java/com/example/inventory/InventoryApplication.java) | Inventory fixture entry point | main | Spring Boot | Starts an independent application |
| [StockController.java](inventory-demo/src/main/java/com/example/inventory/StockController.java) | Inventory route | get | StockService | Provides HTTP input for an independent project |
| [StockService.java](inventory-demo/src/main/java/com/example/inventory/StockService.java) | Synthetic stock lookup | quantity | Map | Contains a nullable lookup statement |
| [application.properties](inventory-demo/src/main/resources/application.properties) | Fixture runtime settings | Application name and port | Spring Boot | Configures the independent demo |

## Orders fixture

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [OrderApplication.java](orders-demo/src/main/java/com/example/orders/OrderApplication.java) | Orders fixture entry point | main | Spring Boot | Starts the independent ecommerce API |
| [OrderController.java](orders-demo/src/main/java/com/example/orders/OrderController.java) | Reservation and quote routes | reserve, quote | OrderService | Accepts independent V3 cases |
| [OrderException.java](orders-demo/src/main/java/com/example/orders/OrderException.java) | Order business error | code | RuntimeException | Represents rejected orders |
| [OrderExceptionHandler.java](orders-demo/src/main/java/com/example/orders/OrderExceptionHandler.java) | Maps order errors to HTTP | handle | Spring MVC, OrderException | Returns controlled 400 responses |
| [OrderReceipt.java](orders-demo/src/main/java/com/example/orders/OrderReceipt.java) | Order result DTO | record accessors | Jackson | Returns the label and quoted unit price |
| [OrderRequest.java](orders-demo/src/main/java/com/example/orders/OrderRequest.java) | Order DTO | sku, units | Jackson | Provides the request values followed by V3 |
| [OrderService.java](orders-demo/src/main/java/com/example/orders/OrderService.java) | Order orchestration | reserve, quote | QuantityPolicy, ShippingService, PricingService | Provides cross-file request flow |
| [PricingService.java](orders-demo/src/main/java/com/example/orders/PricingService.java) | Order pricing | unitPrice, split | ProductRepository, OrderException | Contains the integer zero-divisor site |
| [Product.java](orders-demo/src/main/java/com/example/orders/Product.java) | Catalog record | sku, shippingLabel, centsPerCarton | ProductRepository | Contains the optional shipping label |
| [ProductRepository.java](orders-demo/src/main/java/com/example/orders/ProductRepository.java) | Literal catalog lookup | find | Product, Map, Optional | Provides indexed catalog evidence |
| [QuantityPolicy.java](orders-demo/src/main/java/com/example/orders/QuantityPolicy.java) | Order quantity check | check | OrderException | Contains the zero boundary defect |
| [ShippingService.java](orders-demo/src/main/java/com/example/orders/ShippingService.java) | Shipping label lookup | label | ProductRepository, OrderException | Contains the dereference and documented fallback |
| [application.properties](orders-demo/src/main/resources/application.properties) | Fixture runtime settings | Application name and port | Spring Boot | Configures the independent demo |

## VS Code extension

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [extension.js](vscode-traceiq/extension.js) | VS Code client | activate, openSource, approvedWorkspace | VS Code API and TraceIQ | Authenticates and navigates approved source |
| [package.json](vscode-traceiq/package.json) | VS Code manifest | commands and configuration | VS Code | Registers the extension |

## Local operations

| File | Responsibility | Important methods or fields | Dependencies | Workflow role |
| --- | --- | --- | --- | --- |
| [pom.xml](pom.xml) | Backend build and tests | Maven coordinates and plugins | Maven, Spring Boot | Builds the API and runs V1–V3 regression |
| [demo/pom.xml](demo/pom.xml) | Independent fixture build | Spring Boot packaging | Maven, Spring Boot | Builds a fixture that supplies real evidence |
| [banking-demo/pom.xml](banking-demo/pom.xml) | Independent fixture build | Spring Boot packaging | Maven, Spring Boot | Builds a fixture that supplies real evidence |
| [inventory-demo/pom.xml](inventory-demo/pom.xml) | Independent fixture build | Spring Boot packaging | Maven, Spring Boot | Builds a fixture that supplies real evidence |
| [orders-demo/pom.xml](orders-demo/pom.xml) | Independent fixture build | Spring Boot packaging | Maven, Spring Boot | Builds a fixture that supplies real evidence |
| [start-traceiq.ps1](start-traceiq.ps1) | Start managed demo services | Start-TraceApplication | Maven, Java and local tools | Brings up the Windows demo |
| [stop-traceiq.ps1](stop-traceiq.ps1) | Stop managed applications | PID and start-time check | traceiq-local.ps1 | Stops managed V3 and banking JVMs |
| [status-traceiq.ps1](status-traceiq.ps1) | Report readiness | Service probes | traceiq-local.ps1, psql | Summarizes operational status |
| [traceiq-local.ps1](traceiq-local.ps1) | Share startup helpers | Test-TraceKafka, Wait-TraceReady, Get-TraceManaged | PowerShell and local settings | Checks readiness and process identity |
