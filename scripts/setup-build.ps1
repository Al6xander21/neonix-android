# Prepara la compilazione di Neonix Android (una volta sola):
#  - scarica Gradle
#  - scrive local.properties con il percorso dell'Android SDK
#  - crea la chiave di firma dell'app (keystore\neonix-release.jks + keystore.properties)
#    La chiave serve per TUTTI gli aggiornamenti futuri: fanne una copia di sicurezza!
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$root = Split-Path $PSScriptRoot -Parent
$jdk = 'C:\Program Files\Java\jdk-21.0.12'
$gradleVersion = '9.9.3'
$tools = Join-Path $env:LOCALAPPDATA 'Android'
$gradleHome = Join-Path $tools "gradle-$gradleVersion"

if (-not (Test-Path (Join-Path $gradleHome 'bin\gradle.bat'))) {
  Write-Host "-> Scarico Gradle $gradleVersion..."
  $zip = Join-Path $env:TEMP "gradle-$gradleVersion-bin.zip"
  Invoke-WebRequest -UseBasicParsing "https://services.gradle.org/distributions/gradle-$gradleVersion-bin.zip" -OutFile $zip
  Expand-Archive -Path $zip -DestinationPath $tools -Force
  Remove-Item $zip -Force
}
Write-Host "-> Gradle pronto: $gradleHome"

$sdk = (Join-Path $env:LOCALAPPDATA 'Android\Sdk') -replace '\\', '\\'
Set-Content -Encoding ascii (Join-Path $root 'local.properties') "sdk.dir=$sdk"
Write-Host '-> local.properties scritto'

$ksDir = Join-Path $root 'keystore'
$ks = Join-Path $ksDir 'neonix-release.jks'
if (-not (Test-Path $ks)) {
  New-Item -ItemType Directory -Force $ksDir | Out-Null
  $pass = ([guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')).Substring(0, 32)
  & (Join-Path $jdk 'bin\keytool.exe') -genkeypair -v -keystore $ks -alias neonix -keyalg RSA -keysize 4096 -validity 36500 `
    -storepass $pass -keypass $pass -dname 'CN=Neonix, O=Neonix, C=IT' | Out-Null
  @"
storeFile=keystore/neonix-release.jks
storePassword=$pass
keyAlias=neonix
keyPassword=$pass
"@ | Set-Content -Encoding ascii (Join-Path $root 'keystore.properties')
  Write-Host '-> Chiave di firma creata in keystore\ (fanne una copia di sicurezza: serve per gli aggiornamenti)'
} else {
  Write-Host '-> Chiave di firma già presente'
}
Write-Host '-> Preparazione completata.'
