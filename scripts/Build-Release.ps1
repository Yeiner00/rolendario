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

$keytool = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\keytool.exe' } else { 'keytool.exe' }

Push-Location $repoRoot
try {
    do {
        $secure = Read-Host 'Contraseña de la clave de subida (Enter vacío para cancelar)' -AsSecureString
        try {
            if ($secure.Length -eq 0) { throw 'Firma cancelada.' }
            $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
            try {
                $env:STORE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
            } finally {
                [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
            }
        } finally {
            $secure.Dispose()
        }
        # keytool lee la contraseña desde el entorno, nunca desde la línea de comandos.
        & $keytool -list -keystore $keystore -alias upload -storepass:env STORE_PASSWORD
        $valid = $LASTEXITCODE -eq 0
        if (-not $valid) {
            Remove-Item Env:STORE_PASSWORD -ErrorAction SilentlyContinue
            Write-Warning 'No se pudo abrir la clave upload. Revisa la contraseña o pulsa Enter para cancelar.'
        }
    } until ($valid)
    $env:KEY_PASSWORD = $env:STORE_PASSWORD
    Write-Host 'Clave verificada. Generando el AAB firmado...' -ForegroundColor Green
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
