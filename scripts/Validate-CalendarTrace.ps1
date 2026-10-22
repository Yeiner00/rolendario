[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Trace,
    [Parameter(Mandatory = $true)][string]$TraceProcessor
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Trace -PathType Leaf)) { throw 'No existe la traza local.' }
if (-not (Test-Path -LiteralPath $TraceProcessor -PathType Leaf)) { throw 'Indicar el ejecutable local de Trace Processor.' }
$tracePath = (Resolve-Path -LiteralPath $Trace).Path
$repoPath = Split-Path $PSScriptRoot -Parent
$evidenceRoot = [IO.Path]::GetFullPath((Join-Path $repoPath '.build-outputs')) + [IO.Path]::DirectorySeparatorChar
if (-not $tracePath.StartsWith($evidenceRoot, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'La traza debe estar bajo .build-outputs/ para conservar privados los resultados locales.'
}
$output = Split-Path $tracePath -Parent
$csv = Join-Path $output 'trace-validation.csv'
$query = Join-Path $PSScriptRoot 'calendar-frametimeline-validation.sql'
& $TraceProcessor query -f $query $tracePath 1> $csv 2> (Join-Path $output 'trace-validation.log')
if ($LASTEXITCODE -ne 0) { throw 'Trace Processor no pudo analizar la traza; revisar trace-validation.log.' }
$checks = @(Import-Csv -LiteralPath $csv)
if ($checks.Count -ne 6 -or @($checks | Where-Object { [string]::IsNullOrWhiteSpace($_.check_name) }).Count -gt 0) {
    throw 'El análisis no devolvió los seis controles esperados.'
}
$failed = @($checks | Where-Object { [long]$_.observed -ne [long]$_.expected })
if ($failed.Count -gt 0) {
    $failed | Format-Table check_name, observed, expected | Out-String | Write-Output
    throw 'Traza incompleta o incompatible; no usarla como evidencia íntegra de fluidez.'
}
Write-Output "Integridad de traza validada: $csv"
