# Compila l'APK firmato di Neonix Android.
# Risultato: release\Neonix-<versione>.apk   Log completo: scripts\build.log
$root = Split-Path $PSScriptRoot -Parent
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$gradle = Join-Path $env:LOCALAPPDATA 'Android\gradle-9.9.3\bin\gradle.bat'
$log = Join-Path $PSScriptRoot 'build.log'

if (-not (Test-Path (Join-Path $root 'app\src\main\assets\extensions\ublock\manifest.json'))) {
  Write-Host '!! Manca uBlock Origin in app\src\main\assets\extensions\ublock' -ForegroundColor Red
  exit 1
}

Push-Location $root
Write-Host '-> Compilo (la prima volta scarica le librerie: qualche minuto)...'
& $gradle --no-daemon --console=plain :app:assembleRelease 2>&1 | Out-File -Encoding utf8 $log
$code = $LASTEXITCODE
Pop-Location

if ($code -ne 0) {
  Write-Host "!! Compilazione non riuscita (codice $code). Dettagli in $log" -ForegroundColor Red
  Get-Content $log | Select-String -Pattern '^e: |error:|FAILURE|What went wrong' -Context 0,2 | Select-Object -First 25
  exit $code
}
$version = (Select-String -Path (Join-Path $root 'app\build.gradle.kts') -Pattern 'val appVersionName = "(.+)"').Matches[0].Groups[1].Value
$apk = Join-Path $root 'app\build\outputs\apk\release\app-release.apk'
$outDir = Join-Path $root 'release'
New-Item -ItemType Directory -Force $outDir | Out-Null
$out = Join-Path $outDir "Neonix-$version.apk"
Copy-Item $apk $out -Force
Write-Host ("-> APK pronto: {0} ({1:N1} MB)" -f $out, ((Get-Item $out).Length / 1MB)) -ForegroundColor Green
