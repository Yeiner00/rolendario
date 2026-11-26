param(
    [Parameter(Mandatory = $true)][string]$Serial,
    [string]$Adb = '',
    [string]$TraceProcessor = ''
)
$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($Adb)) {
    $taskSdk = $env:ANDROID_HOME
    if ([string]::IsNullOrWhiteSpace($taskSdk)) {
        $taskSdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
    }
    $Adb = Join-Path $taskSdk 'platform-tools/adb.exe'
}
if (-not (Test-Path -LiteralPath $Adb)) { throw 'Indicar la ruta de adb mediante ANDROID_HOME o -Adb.' }
$taskRepo = Split-Path $PSScriptRoot -Parent
$taskStamp = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss')
$taskOutput = Join-Path $taskRepo ".build-outputs/bench-036/$taskStamp"
New-Item -ItemType Directory -Force $taskOutput | Out-Null
Write-Host "Captura local: $taskOutput"
$taskApi = & $Adb -s $Serial shell getprop ro.build.version.sdk
if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($taskApi) -or [int]$taskApi -lt 31) {
    throw 'FrameTimeline requiere un dispositivo conectado con API 31 o posterior.'
}
$taskTrace = "/data/misc/perfetto-traces/rolendario-bench036-$taskStamp.perfetto-trace"
$taskTraceProcess = $null
$taskRun = @()

# Respect device lock/install restrictions; this script never wakes or unlocks it.
$taskPower = & $Adb -s $Serial shell dumpsys power
if ($LASTEXITCODE -ne 0 -or -not ($taskPower -match 'mWakefulness=Awake')) {
    throw 'Desbloquear y mantener despierto el telefono antes de medir.'
}
try {
    # Perfetto's SELinux context may not read /data/local/tmp. Use its supported
    # stdin configuration interface, without changing file/device permissions.
    $taskStarted = Get-Content -Raw (Join-Path $PSScriptRoot 'calendar-frametimeline.pbtxt') |
        & $Adb -s $Serial shell perfetto --background-wait --txt -c - -o $taskTrace
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo iniciar la traza de Perfetto.' }
    $taskIds = @($taskStarted | Where-Object { $_ -match '^\d+$' })
    if ($taskIds.Count -ne 1) { throw 'Perfetto no devolvio un PID unico; no detener otros procesos.' }
    $taskTraceProcess = $taskIds[0]
    $taskRun = @(& $Adb -s $Serial shell am instrument -w -r `
        io.github.yeiner00.rolendario.test/io.github.yeiner00.rolendario.CalendarGestureInstrumentation 2>&1 |
        Tee-Object -FilePath (Join-Path $taskOutput 'instrumentation.txt') |
        ForEach-Object { Write-Host $_; $_ })
    $taskAdbExit = $LASTEXITCODE
} finally {
    # Stop only the recorder PID returned for this invocation, then retain its trace.
    if ($null -ne $taskTraceProcess) {
        & $Adb -s $Serial shell kill -TERM $taskTraceProcess
        $taskStopped = $false
        for ($taskAttempt = 0; $taskAttempt -lt 20; $taskAttempt++) {
            $taskProcesses = & $Adb -s $Serial shell ps -p $taskTraceProcess -o PID
            if (-not ($taskProcesses | Where-Object { $_.Trim() -eq $taskTraceProcess })) {
                $taskStopped = $true
                break
            }
            Start-Sleep -Milliseconds 500
        }
        if (-not $taskStopped) { throw 'El recorder no termino; no recuperar una traza aun abierta.' }
        & $Adb -s $Serial pull $taskTrace (Join-Path $taskOutput 'calendar.perfetto-trace')
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo recuperar la traza; conservar la ruta del dispositivo.' }
    }
}
$taskText = $taskRun -join "`n"
if ($taskAdbExit -ne 0 -or $taskText -notmatch 'Verified gestures completed' -or
    $taskText -notmatch '(?m)^INSTRUMENTATION_CODE: -1\s*$') {
    throw "Instrumentacion fallida; evidencia conservada en $taskOutput"
}
Write-Output "Gestos verificados. Evidencia local: $taskOutput"
if (-not [string]::IsNullOrWhiteSpace($TraceProcessor)) {
    & (Join-Path $PSScriptRoot 'Validate-CalendarTrace.ps1') -Trace (Join-Path $taskOutput 'calendar.perfetto-trace') -TraceProcessor $TraceProcessor
} else {
    Write-Output 'Integridad de traza pendiente: analizar con Validate-CalendarTrace.ps1 y Trace Processor local.'
}
