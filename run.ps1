# Compiles and runs Bursa with the JDK that owns `javac`, so an older `java` on PATH is not used.
# Usage: .\run.ps1            (uses bursa.dat)
#        .\run.ps1 other.dat
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$javac = Get-Command javac -ErrorAction SilentlyContinue
if (-not $javac) { Write-Error 'javac not found. Install JDK 17 or newer and add its bin folder to PATH.' }
$version = (& $javac.Source -version 2>&1 | Out-String).Trim()
if ($version -notmatch 'javac (\d+)' -or [int]$Matches[1] -lt 17) {
    Write-Error "Bursa needs JDK 17 or newer; found '$version'."
}
$java = Join-Path (Split-Path $javac.Source) 'java.exe'

$sources = (Get-ChildItem -LiteralPath src -Filter '*.java').FullName
& $javac.Source --release 17 -d out $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $java -cp out Main @args
exit $LASTEXITCODE
