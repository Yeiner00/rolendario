# Genera el AAB firmado para subir a Google Play.
# Pide la contraseña de la clave de subida sin mostrarla ni guardarla,
# y la borra de las variables de entorno al terminar.
# Antes de cada subida a Play, sube versionCode en app/build.gradle.kts.
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot

if (-not $env:JAVA_HOME) {
    $studioJbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path -LiteralPath $studioJbr) { $env:JAVA_HOME = $studioJbr }
}
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }

$keystore = if ($env:KEYSTORE_PATH) { $env:KEYSTORE_PATH } else { Join-Path $repoRoot 'my-upload-key.jks' }
if (-not (Test-Path -LiteralPath $keystore)) {
    throw "No se encontró la clave de subida en $keystore. Restáurala desde tu respaldo o define KEYSTORE_PATH."
}

$secure = Read-Host 'Contraseña de la clave de subida' -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
}

$env:STORE_PASSWORD = $plain
$env:KEY_PASSWORD = $plain
$plain = $null

Push-Location $repoRoot
try {
    # La configuración de firma solo debe existir durante esta ejecución.
    & .\gradlew.bat --no-daemon --no-configuration-cache :app:bundleRelease
    if ($LASTEXITCODE -ne 0) { throw "Gradle falló con código $LASTEXITCODE." }

    $aab = Get-Item -LiteralPath (Join-Path $repoRoot 'app\build\outputs\bundle\release\app-release.aab')
    Write-Host ''
    Write-Host 'AAB listo:' -ForegroundColor Green
    Write-Host "  $($aab.FullName)"
    Write-Host ("  {0:N1} MB, {1}" -f ($aab.Length / 1MB), $aab.LastWriteTime)
} finally {
    Pop-Location
    Remove-Item Env:STORE_PASSWORD, Env:KEY_PASSWORD -ErrorAction SilentlyContinue
}
