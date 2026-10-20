[CmdletBinding()]
param(
    [switch]$Offline,
    [switch]$IncludePerformance,
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
if (-not $OutputDirectory) {
    $OutputDirectory = '.build-outputs/validation-' + (Get-Date -Format 'yyyyMMdd-HHmmss')
}
$outputPath = if ([IO.Path]::IsPathRooted($OutputDirectory)) {
    [IO.Path]::GetFullPath($OutputDirectory)
} else {
    [IO.Path]::GetFullPath((Join-Path $repoRoot $OutputDirectory))
}
$allowedRoot = [IO.Path]::GetFullPath((Join-Path $repoRoot '.build-outputs')) + [IO.Path]::DirectorySeparatorChar
if (-not $outputPath.StartsWith($allowedRoot, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'OutputDirectory debe quedar dentro de .build-outputs/ del repositorio.'
}
New-Item -ItemType Directory -Force -Path $outputPath | Out-Null

if (-not $env:JAVA_HOME) {
    $studioJbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path -LiteralPath $studioJbr) { $env:JAVA_HOME = $studioJbr }
}
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }

function Invoke-ValidationGradle {
    param([string[]]$GradleArguments, [string]$LogName)
    # stderr contiene también avisos de Java; el éxito lo determina el exit code.
    $ErrorActionPreference = 'Continue'
    & (Join-Path $repoRoot 'gradlew.bat') @GradleArguments 2>&1 |
        Tee-Object -FilePath (Join-Path $outputPath $LogName) -ErrorAction Stop
    if ($LASTEXITCODE -ne 0) { throw "Gradle terminó con código $LASTEXITCODE; revisar $LogName" }
}

$commonArguments = @('--no-configuration-cache', '--console=plain')
if ($Offline) { $commonArguments += '--offline' }
Push-Location $repoRoot
try {
    Invoke-ValidationGradle -LogName 'full-validation.log' -GradleArguments (@(
        ':app:testDebugUnitTest', ':app:compileDebugKotlin', ':app:assembleDebug', ':app:lintDebug',
        '--init-script', (Join-Path $PSScriptRoot 'validation.init.gradle'),
        "-PvalidationOutputDir=$outputPath"
    ) + $commonArguments)
    if ($IncludePerformance) {
        Invoke-ValidationGradle -LogName 'performance-build.log' -GradleArguments (@(
            ':app:assemblePerformance', ':app:assemblePerformanceAndroidTest', '-PdeviceTestBuildType=performance'
        ) + $commonArguments)
    }
    Write-Output "Evidencia: $outputPath"
} finally {
    Pop-Location
}
