# Pubblica una nuova versione di Neonix Android su GitHub (repository neonix-android).
# Alza la versione (1.0.0 -> 1.0.1), compila l'APK firmato, carica il codice e la release.
# Le app installate la trovano da sole (menu ⋮ -> Aggiorna Neonix).
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$gradleFile = Join-Path $root 'app\build.gradle.kts'
$gh = 'C:\Program Files\GitHub CLI\gh.exe'
# git non è nel PATH di PowerShell su questo PC
if (-not (Get-Command git -ErrorAction SilentlyContinue)) { $env:Path += ';' + (Join-Path $env:LOCALAPPDATA 'Programs\Git\cmd') }

$text = Get-Content $gradleFile -Raw
$old = [regex]::Match($text, 'val appVersionName = "(\d+)\.(\d+)\.(\d+)"')
$code = [int][regex]::Match($text, 'val appVersionCode = (\d+)').Groups[1].Value
$new = "{0}.{1}.{2}" -f $old.Groups[1].Value, $old.Groups[2].Value, ([int]$old.Groups[3].Value + 1)
$text = $text -replace 'val appVersionName = "[^"]+"', "val appVersionName = `"$new`""
$text = $text -replace 'val appVersionCode = \d+', "val appVersionCode = $($code + 1)"
Set-Content -Path $gradleFile -Value $text -NoNewline -Encoding utf8
Write-Host "-> Nuova versione: $new"

& (Join-Path $PSScriptRoot 'build.ps1')
if ($LASTEXITCODE -ne 0) { throw 'Compilazione non riuscita' }
$apk = Join-Path $root "release\Neonix-$new.apk"

Push-Location $root
$user = & $gh api user --jq .login
git add -A
git -c "user.name=$user" -c "user.email=$user@users.noreply.github.com" commit -q -m "Neonix Android $new"
git push -q
& $gh release create "v$new" $apk --title "Neonix Android $new" --notes "Aggiornamento di Neonix per Android. Se hai già Neonix: menu ⋮ -> Aggiorna Neonix."
Pop-Location
Write-Host "-> Neonix Android $new pubblicato" -ForegroundColor Green
