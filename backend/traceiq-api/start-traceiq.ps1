[CmdletBinding()]
param([switch]$NoBrowser)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/traceiq-local.ps1"
$lock = Enter-TraceLock
try {
    if (!(Test-Path -LiteralPath $TraceConfig)) {
        [ordered]@{
            database = 'traceiq_v3_2f2c582f'
            dbUser = 'traceiq'
            dbPort = 55444
            dbData = "$TraceRoot/target/v2-schema-pg"
            postgresBin = 'C:/Program Files/PostgreSQL/17/bin'
            kafkaHome = 'C:/kafka_2.13-3.9.2'
            kafkaConfig = "$TraceRoot/target/local-demo/kraft.properties"
            kafkaData = "$TraceRoot/target/local-demo/kafka-data"
            kafkaTopic = 'traceiq.v3.2f2c582f'
            kafkaGroup = 'traceiq-v3-2f2c582f'
            projectRoot = "$TraceRoot/banking-demo"
            projectsBase = $TraceRoot
            projectOwner = 'v3-demo@example.test'
            projectVersion = 'synthetic-banking-1.0.0'
        } | ConvertTo-Json | Set-Content -LiteralPath $TraceConfig -Encoding UTF8
    }
    $config = Get-TraceConfig
    $psql = Join-Path $config.postgresBin 'psql.exe'
    $pgctl = Join-Path $config.postgresBin 'pg_ctl.exe'
    $metadata = Join-Path $config.kafkaData 'meta.properties'
    if (!(Test-Path -LiteralPath $metadata) -or !(Test-Path -LiteralPath $config.kafkaConfig)) {
        throw 'Existing KRaft configuration or metadata is missing. Restore the original files before retrying.'
    }
    $brokerConfig = Get-Content -LiteralPath $config.kafkaConfig -Raw
    $dataPath = $config.kafkaData.Replace('\', '/')
    if ($brokerConfig -notmatch '(?m)^process.roles\s*=\s*broker,controller\s*$' -or
        $brokerConfig -notmatch ('(?m)^log\.dirs\s*=\s*' + [regex]::Escape($dataPath) + '\s*$')) {
        throw 'Kafka configuration must use the saved combined KRaft broker and its existing storage.'
    }
    if (!(Test-TracePort $config.dbPort)) {
        if (!(Test-Path -LiteralPath (Join-Path $config.dbData 'PG_VERSION'))) { throw 'Existing PostgreSQL cluster is missing.' }
        Write-Host "Starting existing PostgreSQL cluster on $($config.dbPort)"
        & $pgctl -D $config.dbData -l (Join-Path $TraceLocal 'postgres.log') -w -t 60 -o "-h 127.0.0.1 -p $($config.dbPort) -c shared_buffers=32MB" start
        if ($LASTEXITCODE) { throw 'PostgreSQL failed to start. See postgres.log.' }
    }
    if (!(Test-Path -LiteralPath $TraceSecrets)) {
        $null = & $psql -w -h 127.0.0.1 -p $config.dbPort -U $config.dbUser -d $config.database -Atc 'SELECT 1' 2>$null
        if ($LASTEXITCODE -eq 0) {
            # The recovered cluster trusts loopback clients. JDBC still needs a property value.
            $password = ConvertTo-SecureString ([guid]::NewGuid().ToString('N')) -AsPlainText -Force
        } else {
            $password = Read-Host "PostgreSQL password for $($config.dbUser)" -AsSecureString
        }
        $random = New-Object byte[] 48
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($random) } finally { $rng.Dispose() }
        $jwt = ConvertTo-SecureString ([Convert]::ToBase64String($random)) -AsPlainText -Force
        @{ password = $password; jwt = $jwt } | Export-Clixml -LiteralPath $TraceSecrets
    }
    $secrets = Import-Clixml -LiteralPath $TraceSecrets
    $dbPassword = [Net.NetworkCredential]::new('', $secrets.password).Password
    $oldPgPassword = $env:PGPASSWORD
    try {
        $env:PGPASSWORD = $dbPassword
        $database = & $psql -w -h 127.0.0.1 -p $config.dbPort -U $config.dbUser -d $config.database -Atc 'SELECT current_database()'
        if ($LASTEXITCODE -or $database -ne $config.database) { throw 'Cannot access the existing release database. Check settings and credentials.' }
    } finally { $env:PGPASSWORD = $oldPgPassword }
    Write-Host "PostgreSQL database ready ($database)"

    $java = (Get-Command java -ErrorAction Stop).Source
    $kafkaLibraries = Join-Path $config.kafkaHome 'libs/*'
    $broker = $null
    if (!(Test-TracePort 9092)) {
        Write-Host 'Starting Kafka from the existing KRaft storage'
        $logConfig = [uri](Join-Path $config.kafkaHome 'config/log4j.properties')
        $arguments = '-Xmx512m -XX:ActiveProcessorCount=3 -Dlog4j.configuration=' + $logConfig.AbsoluteUri + ' -Dkafka.logs.dir="' + $TraceLocal + '" -cp "' + $kafkaLibraries + '" kafka.Kafka "' + $config.kafkaConfig + '"'
        $broker = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $config.kafkaHome -WindowStyle Hidden -RedirectStandardOutput "$TraceLocal/kafka.out.log" -RedirectStandardError "$TraceLocal/kafka.err.log" -PassThru
    }
    Wait-TraceReady 'Kafka listener' {
        if ($broker -and $broker.HasExited) { throw "Kafka exited with code $($broker.ExitCode). See $TraceLocal/kafka.err.log." }
        Test-TracePort 9092
    }
    Wait-TraceReady 'Existing Kafka V3 topic' { Test-TraceKafka $config }

    if (!(Test-TracePort 11434)) {
        Write-Host 'Starting Ollama'
        Start-Process -FilePath (Get-Command ollama -ErrorAction Stop).Source -ArgumentList 'serve' -WindowStyle Hidden -RedirectStandardOutput "$TraceLocal/ollama.out.log" -RedirectStandardError "$TraceLocal/ollama.err.log"
    }
    Wait-TraceReady 'Ollama' { Test-TraceHttp 'http://127.0.0.1:11434/api/tags' }
    $models = (Invoke-RestMethod 'http://127.0.0.1:11434/api/tags' -TimeoutSec 5).models
    if (!($models.name -match '^llama3\.2(?::latest)?$')) { throw 'The local llama3.2 model is missing from Ollama.' }

    $settings = @{
        DB_URL = "jdbc:postgresql://127.0.0.1:$($config.dbPort)/$database"
        DB_USERNAME = $config.dbUser
        DB_PASSWORD = $dbPassword
        JWT_SECRET = [Net.NetworkCredential]::new('', $secrets.jwt).Password
        TRACEIQ_PROJECT_ROOT = $config.projectRoot
        TRACEIQ_PROJECT_OWNER = $config.projectOwner
        TRACEIQ_PROJECTS_BASE = $config.projectsBase
        TRACEIQ_PROJECT_VERSION = $config.projectVersion
        TRACEIQ_KAFKA_ANALYSIS_TOPIC = $config.kafkaTopic
        SPRING_KAFKA_BOOTSTRAP_SERVERS = '127.0.0.1:9092'
        SPRING_KAFKA_CONSUMER_GROUP_ID = $config.kafkaGroup
        SPRING_KAFKA_CONSUMER_MAX_POLL_RECORDS = '1'
        SPRING_KAFKA_CONSUMER_PROPERTIES_MAX_POLL_INTERVAL_MS = '600000'
        OLLAMA_BASE_URL = 'http://127.0.0.1:11434'
    }

    function Start-TraceApplication($Name, $Port, $Url, $Project, $ApplicationSettings) {
        $process = $null
        if (!(Test-TracePort $Port)) {
            $existing = @(Get-TraceApps | Where-Object name -eq $Name)
            if ($existing -and (Get-TraceManaged $existing[0])) { throw "$Name already has a managed process. Check its logs." }
            Write-Host "Building $Name"
            $buildLog = Join-Path $TraceLocal "$Name.build.log"
            & mvn -f (Join-Path $Project 'pom.xml') -DskipTests package *> $buildLog
            if ($LASTEXITCODE) { throw "$Name build failed. See $buildLog." }
            $jars = @(Get-ChildItem -LiteralPath (Join-Path $Project 'target') -Filter '*.jar' -File | Where-Object Name -notmatch '-(sources|javadoc|tests)\.jar$')
            if ($jars.Count -ne 1) { throw "Expected one application JAR for $Name." }
            Write-Host "Starting $Name on $Port"
            $arguments = '-Xmx384m -XX:ActiveProcessorCount=3 -jar "' + $jars[0].FullName + '" --server.address=127.0.0.1 --server.port=' + $Port
            $original = @{}
            try {
                foreach ($key in $ApplicationSettings.Keys) {
                    $original[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
                    [Environment]::SetEnvironmentVariable($key, $ApplicationSettings[$key], 'Process')
                }
                $process = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $Project -WindowStyle Hidden -PassThru -RedirectStandardOutput "$TraceLocal/$Name.log" -RedirectStandardError "$TraceLocal/$Name.err.log"
            } finally {
                foreach ($key in $original.Keys) { [Environment]::SetEnvironmentVariable($key, $original[$key], 'Process') }
            }
            $record = @{ name = $Name; pid = $process.Id; started = $process.StartTime.ToUniversalTime().Ticks.ToString() }
            $entries = @(Get-TraceApps | Where-Object name -ne $Name) + @($record)
            ConvertTo-Json -InputObject $entries | Set-Content -LiteralPath $TraceApps -Encoding UTF8
        }
        Wait-TraceReady $Name {
            if ($process -and $process.HasExited) { throw "$Name exited with code $($process.ExitCode). See $TraceLocal/$Name.log." }
            Test-TraceHttp $Url
        }
    }

    $dashboard = 'http://127.0.0.1:8083/investigations.html'
    Start-TraceApplication 'traceiq-v3' 8083 $dashboard $TraceRoot $settings
    Start-TraceApplication 'banking-demo' 8082 'http://127.0.0.1:8082/api/payments/accounts/SYNTH-02' (Join-Path $TraceRoot 'banking-demo') @{}
    Write-Host "Dashboard: $dashboard"
    if (!$NoBrowser) { Start-Process $dashboard }
} finally { $lock.Dispose() }
