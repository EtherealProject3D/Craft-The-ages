# Convert a local recording into small, independently streamable resources.
[CmdletBinding()]
param([Parameter(Mandatory)][string]$Recording,
      [string]$Output = "$PSScriptRoot\..\build\Craft the Ages Tavern")
$ErrorActionPreference = "Stop"
$source = (Resolve-Path -LiteralPath $Recording).Path
if (Test-Path -LiteralPath $Output) { throw "Choose a fresh output folder." }
$assets = Join-Path $Output 'assets\crafttheages'
$sounds = Join-Path $assets 'sounds\tavern'
New-Item -Path $sounds -ItemType Directory -Force | Out-Null
& ffmpeg -nostdin -loglevel error -i $source -map 0:a:0 -vn -map_metadata -1 -ac 2 -ar 44100 -c:a libvorbis -q:a 4 -f segment -segment_time 150 -reset_timestamps 1 (Join-Path $sounds '%03d.ogg')
if ($LASTEXITCODE) { throw 'Encoding failed' }
$events = [ordered]@{}
$playlist = @()
foreach ($file in (Get-ChildItem -LiteralPath $sounds -Filter '*.ogg' | Sort-Object Name)) {
    $id = $file.BaseName
    $events["tavern.$id"] = @{sounds=@(@{name="crafttheages:tavern/$id"; stream=$true})}
    $playlist += "crafttheages:tavern.$id"
}
if (!$playlist.Count) { throw 'No audio' }
function Write-TavernJson([string]$Path, $Value) {
    [IO.File]::WriteAllText([IO.Path]::GetFullPath($Path), (ConvertTo-Json -InputObject $Value -Depth 8), [Text.UTF8Encoding]::new($false))
}
Write-TavernJson (Join-Path $Output 'pack.mcmeta') @{pack=@{description="Craft the Ages | Music at the tavern";min_format=@(97,1);max_format=@(97,1)}}
Write-TavernJson (Join-Path $assets 'sounds.json') $events
Write-TavernJson (Join-Path $assets 'tavern.json') $playlist
Write-Output "Prepared $($playlist.Count) streams at $Output"
