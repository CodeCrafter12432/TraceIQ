# TraceIQ local demo guide

For a separate e-commerce fixture and reproduction steps, see [V3 final verification](V3_FINAL_VERIFICATION.md#independent-orders-project).

## Start TraceIQ V3

From PowerShell, open the backend project directory and run:

~~~powershell
Set-Location 'C:\Projects\TraceIQ\backend\traceiq-api'
.\start-traceiq.ps1
~~~

The script checks PostgreSQL, Kafka and Ollama first. It builds and starts V3 on port 8083 and the banking fixture on port 8082, checks their endpoints, and opens the dashboard. Add `-NoBrowser` for terminal-only startup.

| Service | Local endpoint |
| --- | --- |
| Release PostgreSQL | `127.0.0.1:55444`, database `traceiq_v3_2f2c582f` |
| Kafka KRaft broker | `127.0.0.1:9092`, topic `traceiq.v3.2f2c582f` |
| Ollama | `http://127.0.0.1:11434`, model `llama3.2` |
| TraceIQ V3 | [Repository investigations](http://127.0.0.1:8083/investigations.html) |
| Banking fixture | [Synthetic account lookup](http://127.0.0.1:8082/api/payments/accounts/SYNTH-02) |

The release uses PostgreSQL data under `target/v2-schema-pg` and Kafka data under `target/local-demo/kafka-data`. The Kafka configuration is `target/local-demo/kraft.properties`. **Keep these directories when building.** Avoid `mvn clean` in this checkout until the stores have been backed up or moved to durable paths. For a clean build, use a separate checkout or a copy of the source. Startup uses the existing stores and fails if it cannot find them.

The first run creates ignored local settings in `.traceiq-local/settings.json`. The password or loopback trust placeholder and the signing key are protected by Windows DPAPI in `.traceiq-local/credentials.xml` for the current Windows account. The previous process-only JWT key could not be recovered, so sign in again. The demo account password and database records stay in the existing database. If PostgreSQL requires a password, the script prompts securely on first setup. To replace saved credentials, rename the ignored credentials file and rerun; a new signing key requires another sign-in.

## Check or stop the demo

~~~powershell
.\status-traceiq.ps1
.\stop-traceiq.ps1
~~~

The status script reports whether each port is listening and whether its service responds. Stop closes only the V3 and banking JVMs that startup recorded, identifying each by PID and process start time. Shared PostgreSQL, Kafka and Ollama stay up. Running startup again reuses ready services. Logs and Maven build output are in `.traceiq-local`.

## V3 ShopEase demonstration

On the verification workstation, the separate V3 build and runtime configuration are in the ignored `.traceiq-local/v3-shopease-demo` directory. It uses the original TraceIQ database and Kafka stores. Its approved repository parent is `C:\Projects`, the common parent of the two checkouts. Repository registration still requires the configured owner, an explicit read-only approval and a canonical child path. Keep that broader parent limited to this local demonstration.

~~~powershell
Set-Location 'C:\Projects\TraceIQ\backend\traceiq-api'
.\.traceiq-local\v3-shopease-demo\start-traceiq.ps1 -NoBrowser
.\.traceiq-local\v3-shopease-demo\status-traceiq.ps1
Set-Location 'C:\Projects\ShopEase'
.\start-shopease.ps1 -Port 8092
~~~

Open the [V3 dashboard](http://127.0.0.1:8083/investigations.html), sign in as the existing V3 demo owner, and select **ShopEase**. To register it on a different workstation, set the approved parent in the local V3 launcher settings to a directory that contains the ShopEase checkout. Use **Connect project** and confirm read-only access. Open [the ShopEase catalog](http://127.0.0.1:8092/api/products) to check the app. Use a disposable ShopEase database for checkout experiments. Submit the observed request and HTTP response in **API failure** mode. For a combined comparison, keep that mode and add the matching runtime log to the logs field. Use **Logs or stack trace** for startup failures without an HTTP response. Keep the private ground truth outside the indexed repository and use it only when evaluating reports.

### Recover the V3 demo broker on Windows

If the existing broker stops with a Kafka log-retention error renaming an active index, start the same saved KRaft configuration with pruning and log cleaning paused for the local verification. Confirm that port 9092 is free and run the following from the TraceIQ backend directory before starting V3. The command uses the saved cluster metadata and does not format storage. This process-level setting is temporary. Review disk growth before using it for an extended period.

~~~powershell
$local = (Resolve-Path '.traceiq-local').Path
$cfg = Get-Content "$local/settings.json" -Raw | ConvertFrom-Json
$logging = ([uri](Join-Path $cfg.kafkaHome 'config/log4j.properties')).AbsoluteUri
$libs = Join-Path $cfg.kafkaHome 'libs/*'
$arguments = '-Xmx512m -Dlog4j.configuration=' + $logging +
    ' -Dkafka.logs.dir="' + $local + '" -cp "' + $libs + '" kafka.Kafka "' +
    $cfg.kafkaConfig + '" --override log.retention.ms=-1 --override log.retention.bytes=-1' +
    ' --override log.cleaner.enable=false --override log.retention.check.interval.ms=86400000'
Start-Process (Get-Command java).Source -ArgumentList $arguments -WorkingDirectory $cfg.kafkaHome `
    -WindowStyle Hidden -RedirectStandardOutput "$local/kafka-recovery.out.log" `
    -RedirectStandardError "$local/kafka-recovery.err.log"
~~~

See the [ShopEase verification report](V3_SHOPEASE_VERIFICATION.md) for the scenario outcomes and dead-letter recovery procedure.

## Investigate the synthetic banking case

1. Sign in to V3 as `v3-demo@example.test` with the existing password.
2. Select **Synthetic banking**. If it is missing, connect `C:\Projects\TraceIQ\backend\traceiq-api\banking-demo` and confirm read-only access.
3. Choose **API failure**. Set method to `POST`, endpoint to `/api/payments`, status to `500`, request payload to `{"account":"SYNTH-01","cents":1000}` and response to `Internal Server Error`.
4. Start the investigation and open **Candidate call paths** and **Ranked source candidates**. The form analyzes the supplied evidence. To reproduce the HTTP failure against the fixture itself, use the command below.
5. Compare with saved report **#58**, which uses a real stack trace. It identifies `AccountService.paymentTier` at line 17 and displays the guarded fallback as a suggestion.

~~~powershell
Invoke-RestMethod -Uri 'http://127.0.0.1:8082/api/payments' -Method Post -ContentType 'application/json' -Body '{"account":"SYNTH-01","cents":1000}'
~~~

An HTTP 500 is expected for that synthetic request.

## V2 runtime diagnostics reference

Run these PowerShell commands from the backend directory. Use a disposable PostgreSQL database, local Kafka and the local Llama 3.2 model.

### Services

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

### TraceIQ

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

### Faulty application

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
