$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/traceiq-local.ps1"
$lock = Enter-TraceLock
try {
    foreach ($entry in @(Get-TraceApps)) {
        if ($entry.name -notin @('banking-demo', 'traceiq-v3')) { throw 'Unknown application in process registry.' }
        $process = Get-TraceManaged $entry
        if (!$process) { continue }
        Write-Host "Stopping $($entry.name) (PID $($process.Id))"
        Stop-Process -InputObject $process
        Wait-Process -InputObject $process -Timeout 20 -ErrorAction SilentlyContinue
        if (!$process.HasExited) { throw "$($entry.name) is still running. Its registration was kept." }
    }
    if (Test-Path -LiteralPath $TraceApps) { Remove-Item -LiteralPath $TraceApps }
    Write-Host 'Managed applications stopped. PostgreSQL, Kafka and Ollama remain available.'
} finally { $lock.Dispose() }
