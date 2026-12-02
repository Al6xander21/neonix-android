# Scarica uBlock Origin (versione per Firefox) e lo mette tra le risorse dell'app.
param([string]$Version = '1.77.4')
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$root = Split-Path $PSScriptRoot -Parent
$dest = Join-Path $root 'app\src\main\assets\extensions\ublock'
$xpi = Join-Path $env:TEMP "ublock-$Version.zip"
Invoke-WebRequest -UseBasicParsing "https://github.com/gorhill/uBlock/releases/download/$Version/uBlock0_$Version.firefox.signed.xpi" -OutFile $xpi
if (Test-Path $dest) { Remove-Item -Recurse -Force $dest }
New-Item -ItemType Directory -Force $dest | Out-Null
Expand-Archive -Path $xpi -DestinationPath $dest -Force
Remove-Item $xpi -Force
Write-Host "-> uBlock Origin $Version pronto in $dest"
