# Wartet, bis Minecraft zu ist, und tauscht dann die Mod.
# Aufruf: powershell -NoProfile -ExecutionPolicy Bypass -File tools\install.ps1 -Version 0.26.0
param([Parameter(Mandatory=$true)][string]$Version)
$ErrorActionPreference='Stop'
$proj=Split-Path $PSScriptRoot; $mods="$env:APPDATA\.minecraft\mods"; $name="wynnpath-$Version.jar"; $new="$proj\$name"
New-Item -ItemType Directory -Force "$proj\alte-versionen" | Out-Null
$want=(Get-FileHash $new).Hash
$end=(Get-Date).AddHours(12)
while (Get-Process javaw,java -ErrorAction SilentlyContinue) {
  if ((Get-Date) -gt $end) { 'TIMEOUT: Minecraft laeuft noch, nichts geaendert'; exit 1 }
  Start-Sleep -Seconds 3
}
Start-Sleep -Seconds 2
if ((Get-FileHash $new).Hash -ne $want) { 'ABBRUCH: JAR hat sich geaendert'; exit 1 }
$tmp="$mods\$name.tmp"
Copy-Item $new $tmp -Force
Get-ChildItem $mods -File | Where-Object { $_.Name -match '^wynn(path|pfad)-.*\.jar$' } | ForEach-Object {
  $dst="$proj\alte-versionen\$($_.Name)"
  if ((Test-Path $dst) -and (Get-FileHash $dst).Hash -ne (Get-FileHash $_.FullName).Hash) { $dst="$proj\alte-versionen\$($_.BaseName)-installiert.jar" }
  Move-Item $_.FullName $dst -Force; "verschoben: $($_.Name) -> $dst" }
Rename-Item $tmp $name
Get-ChildItem $mods -File | ForEach-Object { "$($_.Name) $($_.Length)" }
"Hash gleich: " + ((Get-FileHash "$mods\$name").Hash -eq $want)
