$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/traceiq-local.ps1"
$config = Get-TraceConfig
$databaseReady = $false
if (Test-TracePort $config.dbPort) {
    $oldPgPassword = $env:PGPASSWORD
    try {
        if (Test-Path -LiteralPath $TraceSecrets) {
            $secrets = Import-Clixml -LiteralPath $TraceSecrets
            $env:PGPASSWORD = [Net.NetworkCredential]::new('', $secrets.password).Password
        }
        $database = & (Join-Path $config.postgresBin 'psql.exe') -w -h 127.0.0.1 -p $config.dbPort -U $config.dbUser -d $config.database -Atc 'SELECT current_database()' 2>$null
        $databaseReady = $LASTEXITCODE -eq 0 -and $database -eq $config.database
    } finally { $env:PGPASSWORD = $oldPgPassword }
}
$services = @(
    @{ name = 'PostgreSQL'; port = $config.dbPort; ready = $databaseReady }
    @{ name = 'Kafka (V3 topic)'; port = 9092; ready = Test-TraceKafka $config }
    @{ name = 'Ollama'; port = 11434; ready = Test-TraceHttp 'http://127.0.0.1:11434/api/tags' }
    @{ name = 'TraceIQ V3'; port = 8083; ready = Test-TraceHttp 'http://127.0.0.1:8083/investigations.html' }
    @{ name = 'Banking demo'; port = 8082; ready = Test-TraceHttp 'http://127.0.0.1:8082/api/payments/accounts/SYNTH-02' }
)
foreach ($service in $services) {
    [pscustomobject]@{ Service = $service.name; Port = $service.port; Listening = Test-TracePort $service.port; Ready = $service.ready }
}
