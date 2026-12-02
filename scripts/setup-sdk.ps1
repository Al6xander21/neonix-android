# Installa l'Android SDK necessario per compilare Neonix Android.
# Cartella: %LOCALAPPDATA%\Android\Sdk (quella standard di Android Studio).
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$bin = Join-Path $sdk 'cmdline-tools\latest\bin'

if (-not (Test-Path (Join-Path $bin 'android.exe'))) {
  Write-Host '-> Scarico gli strumenti a riga di comando di Google (142 MB)...'
  $zip = Join-Path $env:TEMP 'neonix-cmdline-tools.zip'
  Invoke-WebRequest -UseBasicParsing 'https://dl.google.com/android/repository/commandlinetools-win-17093898_latest.zip' -OutFile $zip
  $ex = Join-Path $env:TEMP 'neonix-cmdline-tools'
  if (Test-Path $ex) { Remove-Item -Recurse -Force $ex }
  Expand-Archive -Path $zip -DestinationPath $ex -Force
  New-Item -ItemType Directory -Force (Join-Path $sdk 'cmdline-tools') | Out-Null
  Move-Item (Join-Path $ex 'cmdline-tools') (Join-Path $sdk 'cmdline-tools\latest')
  Remove-Item $zip -Force
}
Write-Host "-> Strumenti pronti in $bin"
$android = Join-Path $bin 'android.exe'
Write-Host '-> Comandi disponibili per l''SDK:'
& $android "--sdk=$sdk" sdk --help
