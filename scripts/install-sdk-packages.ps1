# Installa piattaforma Android, build-tools e platform-tools con il nuovo Android CLI.
# Il risultato viene anche salvato in scripts\sdk-install.log (lo legge chi prepara la build).
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$android = Join-Path $sdk 'cmdline-tools\latest\bin\android.exe'
$log = Join-Path $PSScriptRoot 'sdk-install.log'

$list = & $android "--sdk=$sdk" sdk list 2>&1 | Out-String
$platforms = [regex]::Matches($list, 'platforms;android-(\d+)(?=\s)') | ForEach-Object { [int]$_.Groups[1].Value } | Sort-Object -Unique
$plat = $platforms | Select-Object -Last 1
Write-Host "-> Piattaforma più recente: android-$plat"
"== elenco ==`n$list" | Set-Content -Encoding utf8 $log

Write-Host '-> Installo platform-tools, piattaforma e build-tools...'
$out = & $android "--sdk=$sdk" sdk install platform-tools "platforms;android-$plat" 'build-tools;37.0.0' 2>&1 | Out-String
Write-Host $out
"== installazione ==`n$out" | Add-Content -Encoding utf8 $log
"== cartelle ==" | Add-Content -Encoding utf8 $log
Get-ChildItem $sdk -Directory | Select-Object -ExpandProperty Name | Add-Content -Encoding utf8 $log
Write-Host "-> Fatto. Riepilogo in $log"
