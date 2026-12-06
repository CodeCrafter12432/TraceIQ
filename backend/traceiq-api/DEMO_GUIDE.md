# TraceIQ V2 demo

Run these PowerShell commands from the backend directory. Use a disposable PostgreSQL database, local Kafka and the local Llama 3.2 model.

## Services

Use your PostgreSQL 17 service. The Windows installer typically registers it as postgresql-x64-17. Run Start-Service from an elevated PowerShell terminal if it is stopped.

~~~powershell
Get-Service -Name 'postgresql-x64-17'
Start-Service -Name 'postgresql-x64-17'
& 'C:/Program Files/PostgreSQL/17/bin/psql.exe' -h 127.0.0.1 -p 5432 -U postgres -d postgres
~~~

If you need a dedicated database login, enter these commands in psql and choose a password at the prompt.

~~~sql
CREATE ROLE traceiq LOGIN;
\password traceiq
\q
~~~

Create the disposable database once.

~~~powershell
& 'C:/Program Files/PostgreSQL/17/bin/createdb.exe' -h 127.0.0.1 -p 5432 -U postgres -O traceiq traceiq_v2
~~~

Run the following Kafka setup in its own terminal. Format the specified Kafka data directory once.

~~~powershell
$kafka = 'C:/kafka_2.13-3.9.2'
New-Item -ItemType Directory -Force target | Out-Null
$config = "$PWD/target/demo-kraft.properties"
$data = ("$PWD/target/demo-kafka-data" -replace '\\','/')
$settings = Get-Content "$kafka/config/kraft/server.properties"
$settings = $settings -replace '^log.dirs=.*', "log.dirs=$data"
$settings = $settings -replace '^listeners=.*', 'listeners=PLAINTEXT://127.0.0.1:9092,CONTROLLER://127.0.0.1:9093'
$settings = $settings -replace 'localhost:9092', '127.0.0.1:9092' -replace 'localhost:9093', '127.0.0.1:9093'
$settings | Set-Content $config
$clusterId = java -cp "$kafka/libs/*" kafka.tools.StorageTool random-uuid
java -cp "$kafka/libs/*" kafka.tools.StorageTool format -t $clusterId -c $config
java -Xms256m -Xmx512m -cp "$kafka/libs/*" kafka.Kafka $config
~~~

The JVM command avoids the Windows batch launcher's dependency on WMIC. In an Ollama terminal, run the following if the local server is stopped:

~~~powershell
$env:OLLAMA_NO_CLOUD = '1'
ollama serve
~~~

Check the model with ollama list. If it is missing, download it with ollama pull llama3.2 before sending any diagnostic events.

## TraceIQ

~~~powershell
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/traceiq_v2'
$env:DB_USERNAME = 'traceiq'
$env:DB_PASSWORD = Read-Host 'Database password' -MaskInput
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SPRING_JPA_SHOW_SQL = 'false'
$env:TRACEIQ_DIAGNOSTICS_SOURCE_OWNER = 'demo@example.test'
$env:TRACEIQ_DIAGNOSTICS_SOURCE_ROOT = "$PWD/demo/src/main/java"
$hash = (Get-FileHash demo/src/main/java/com/traceiq/demo/FaultController.java).Hash.ToLowerInvariant()
$env:TRACEIQ_DIAGNOSTICS_SOURCE_VERSION = "sha256-$hash"
mvn '-Dspring-boot.run.jvmArguments=-Dspring.devtools.restart.enabled=false' spring-boot:run
~~~

## Faulty application

In another terminal, register the synthetic account once per database, log in and start the demo.

~~~powershell
$base = 'http://127.0.0.1:8080'
$password = Read-Host 'Choose a demo account password' -MaskInput
$login = @{email='demo@example.test';password=$password}
$registration = $login.Clone()
$registration.name = 'TraceIQ Demo'
Invoke-RestMethod "$base/api/v1/users/register" -Method Post -ContentType application/json -Body ($registration | ConvertTo-Json)
$token = (Invoke-RestMethod "$base/api/v1/users/login" -Method Post -ContentType application/json -Body ($login | ConvertTo-Json)).token
$env:TRACEIQ_CAPTURE_TOKEN = $token
$hash = (Get-FileHash demo/src/main/java/com/traceiq/demo/FaultController.java).Hash.ToLowerInvariant()
$env:TRACEIQ_CAPTURE_VERSION = "sha256-$hash"
$token | Set-Clipboard
mvn -f demo/pom.xml spring-boot:run
~~~

1. Open [Runtime diagnostics](http://127.0.0.1:8080/diagnostics.html), paste the token and select **Load reports**.
2. Open [Division fault](http://127.0.0.1:8081/faults/divide). The response remains HTTP 500 and its X-Correlation-ID matches the report.
3. The highlighted division line appears as soon as the worker verifies the source. The inferred cause and Java replacement appear after Ollama completes. A first run on CPU can take several minutes, so trigger only one fault at a time during the presentation.
4. Try /faults/null, /faults/index and /faults/optional after the division case.
5. To demonstrate source drift, restart the demo with a different capture version and trigger the error again. The expected statuses are LOCATION_UNVERIFIED and INSUFFICIENT_EVIDENCE.

[Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) lists all diagnostic endpoints. Use the token from the demo terminal to access them from PowerShell:

~~~powershell
$headers = @{Authorization="Bearer $token"}
Invoke-RestMethod "$base/api/v2/diagnostics?page=0&size=10" -Headers $headers
Invoke-RestMethod "$base/api/v2/diagnostics/1" -Headers $headers
~~~

Use an actual id from the list. Clear the token from the clipboard after the presentation.
