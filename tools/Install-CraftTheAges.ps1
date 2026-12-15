# Install one tested release into the local Modrinth Fabric 26.3 profile.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+[A-Za-z0-9.-]*$')][string]$Version,
    [Parameter(Mandatory)][ValidatePattern('^[0-9A-Fa-f]{64}$')][string]$TestedHash
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath (Join-Path $env:APPDATA 'ModrinthApp\profiles\Fabric 26.3')).Path
$mods = Join-Path $root 'mods'
$backups = Join-Path $root 'Craft the Ages Backups'
$name = "craft-the-ages-$Version.jar"
$source = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..\build\libs\$name")).Path
$target = Join-Path $mods $name
if ((Get-FileHash -LiteralPath $source).Hash -ne $TestedHash) { throw 'Release differs from the tested build.' }
$installed = @(Get-ChildItem -LiteralPath $mods -File -Filter 'craft-the-ages-*.jar')
if ($installed.Count -ne 1) { throw 'Expected one active Craft the Ages JAR.' }
$old = $installed[0]
$oldHash = (Get-FileHash -LiteralPath $old.FullName).Hash
if ($oldHash -eq $TestedHash) {
    Write-Output "Already installed $($old.FullName)"
    return
}
if (-not (Test-Path -LiteralPath $backups)) { New-Item -Path $backups -ItemType Directory | Out-Null }
$backup = Join-Path $backups $old.Name
if (Test-Path -LiteralPath $backup) {
    $backup = Join-Path $backups "$($old.BaseName)-$(Get-Date -Format 'yyyyMMdd-HHmmssfff').jar"
}
$stage = Join-Path $backups "$name.$([guid]::NewGuid()).staged"
Copy-Item -LiteralPath $source -Destination $stage
if ((Get-FileHash -LiteralPath $stage).Hash -ne $TestedHash) { throw 'Staging failed.' }

Move-Item -LiteralPath $old.FullName -Destination $backup
$placed = $false
try {
    if ((Get-FileHash -LiteralPath $backup).Hash -ne $oldHash) { throw 'Backup verification failed.' }
    Move-Item -LiteralPath $stage -Destination $target
    $placed = $true
    if ((Get-FileHash -LiteralPath $target).Hash -ne $TestedHash) { throw 'Install verification failed.' }
} catch {
    if ($placed) { Move-Item -LiteralPath $target -Destination $stage }
    if (-not (Test-Path -LiteralPath $old.FullName)) { Copy-Item -LiteralPath $backup -Destination $old.FullName }
    throw
}
Get-FileHash -LiteralPath $target,$backup
