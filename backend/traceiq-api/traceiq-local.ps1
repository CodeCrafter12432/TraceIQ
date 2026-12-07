$TraceRoot = $PSScriptRoot
$TraceLocal = Join-Path $TraceRoot '.traceiq-local'
$TraceConfig = Join-Path $TraceLocal 'settings.json'
$TraceSecrets = Join-Path $TraceLocal 'credentials.xml'
$TraceApps = Join-Path $TraceLocal 'applications.json'

function Test-TracePort([int]$Port) {
    $client = New-Object Net.Sockets.TcpClient
    try { $client.Connect('127.0.0.1', $Port); $true } catch { $false } finally { $client.Dispose() }
}

function Test-TraceHttp([string]$Url) {
    try { (Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3).StatusCode -eq 200 }
    catch { $false }
}

function Test-TraceKafka($Config) {
    if (!(Test-TracePort 9092)) { return $false }
    $java = (Get-Command java -ErrorAction Stop).Source
    $libraries = Join-Path $Config.kafkaHome 'libs/*'
    $probe = Join-Path $TraceLocal 'kafka-probe.properties'
    @('default.api.timeout.ms=5000', 'request.timeout.ms=3000') | Set-Content -LiteralPath $probe -Encoding ASCII
    $output = [IO.Path]::GetTempFileName()
    $errors = $null
    try {
        $errors = [IO.Path]::GetTempFileName()
        $arguments = '-cp "' + $libraries + '" org.apache.kafka.tools.TopicCommand --bootstrap-server 127.0.0.1:9092 --command-config "' + $probe + '" --describe --topic "' + $Config.kafkaTopic + '"'
        $process = Start-Process -FilePath $java -ArgumentList $arguments -WindowStyle Hidden -Wait -PassThru -RedirectStandardOutput $output -RedirectStandardError $errors
        $process.ExitCode -eq 0 -and [bool]((Get-Content -LiteralPath $output) -match ('Topic:\s*' + [regex]::Escape($Config.kafkaTopic) + '\s'))
    } finally {
        Remove-Item -LiteralPath $output
        if ($errors) { Remove-Item -LiteralPath $errors }
    }
}

function Wait-TraceReady([string]$Name, [scriptblock]$Check, [int]$Seconds = 90) {
    $deadline = (Get-Date).AddSeconds($Seconds)
    do {
        if (& $Check) { Write-Host "$Name ready"; return }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)
    throw "$Name did not become ready. Check logs in $TraceLocal."
}

function Get-TraceConfig {
    if (!(Test-Path -LiteralPath $TraceConfig)) { throw 'Run start-traceiq.ps1 to configure the local demo.' }
    Get-Content -LiteralPath $TraceConfig -Raw | ConvertFrom-Json
}

function Get-TraceApps {
    if (Test-Path -LiteralPath $TraceApps) { @(Get-Content -LiteralPath $TraceApps -Raw | ConvertFrom-Json) }
}

function Get-TraceManaged($Entry) {
    $process = Get-Process -Id $Entry.pid -ErrorAction SilentlyContinue
    if ($process -and $process.StartTime.ToUniversalTime().Ticks.ToString() -eq $Entry.started) { $process }
}

function Enter-TraceLock {
    New-Item -ItemType Directory -Path $TraceLocal -Force | Out-Null
    try { [IO.File]::Open((Join-Path $TraceLocal 'startup.lock'), 'OpenOrCreate', 'ReadWrite', 'None') }
    catch { throw 'Another TraceIQ startup or shutdown is in progress.' }
}
