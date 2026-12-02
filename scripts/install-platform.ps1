# Trova e installa la piattaforma Android stabile più recente (es. platforms/android-36).
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$android = Join-Path $sdk 'cmdline-tools\latest\bin\android.exe'
$log = Join-Path $PSScriptRoot 'sdk-install.log'

$help = & $android "--sdk=$sdk" sdk list --help 2>&1 | Out-String
$all = & $android "--sdk=$sdk" sdk list --all 2>&1 | Out-String
$clean = $all -replace '\x1b\[[0-9;]*m', ''
"== list --help ==`n$help`n== list --all ==`n$clean" | Set-Content -Encoding utf8 $log
$plats = [regex]::Matches($clean, 'platforms/android-(\d+)\b') | ForEach-Object { [int]$_.Groups[1].Value } | Sort-Object -Unique
$plat = $plats | Select-Object -Last 1
Write-Host "-> Piattaforme trovate: $($plats -join ', ')"
if ($plat) {
  Write-Host "-> Installo platforms/android-$plat"
  $out = & $android "--sdk=$sdk" sdk install "platforms/android-$plat" 2>&1 | Out-String
  Write-Host $out
  "== installazione piattaforma ==`n$out" | Add-Content -Encoding utf8 $log
}
"== cartelle ==" | Add-Content -Encoding utf8 $log
Get-ChildItem $sdk -Directory -Recurse -Depth 1 | Select-Object -ExpandProperty FullName | Add-Content -Encoding utf8 $log
Write-Host '-> Fatto.'
