# Esegue il nuovo "Android CLI" di Google con Java 21 configurato.
# Uso: .\scripts\android-cli.ps1 sdk --help
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
& (Join-Path $sdk 'cmdline-tools\latest\bin\android.exe') "--sdk=$sdk" @args
