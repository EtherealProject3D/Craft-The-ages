# Build a private pack in a fresh folder. Keep original recordings and the active pack intact.
[CmdletBinding()]
param([Parameter(Mandatory,ParameterSetName='New')][string]$Recording,
      [Parameter(Mandatory,ParameterSetName='Extend')][string]$ExistingPack,
      [string]$Alehouse, [string]$GamesHall, [string]$Ambience,
      [ValidateRange(-24,24)][int]$AmbienceGainDb = 0,
      [ValidateRange(0.01,1.0)][double]$StyleMusicVolume = 1.0,
      [string]$Output = "$PSScriptRoot\..\build\Craft The Ages")
$ErrorActionPreference = "Stop"
$Output = [IO.Path]::GetFullPath($Output)
if (Test-Path -LiteralPath $Output) { throw "Choose a fresh output folder." }
$assets = Join-Path $Output 'assets\crafttheages'
$sounds = Join-Path $assets 'sounds\tavern'
$events = [ordered]@{}
function Write-TavernJson([string]$Path, $Value) {
    [IO.File]::WriteAllText([IO.Path]::GetFullPath($Path), (ConvertTo-Json -InputObject $Value -Depth 8), [Text.UTF8Encoding]::new($false))
}
function Add-TavernRecording([string]$Source, [string]$Group) {
    if (!$Source) { return }
    $inputFile = (Resolve-Path -LiteralPath $Source).Path
    $folder = if ($Group) { Join-Path $sounds $Group } else { $sounds }
    $suffix = if ($Group) { "_$Group" } else { '' }
    $prefix = if ($Group) { "$Group." } else { '' }
    $path = if ($Group) { "$Group/" } else { '' }
    $index = Join-Path $assets "tavern$suffix.json"
    if ((Test-Path -LiteralPath $index) -or (Test-Path -LiteralPath $folder)) { throw "Playlist already present at $folder" }
    New-Item -Path $folder -ItemType Directory -Force | Out-Null
    # Minecraft caps playback at unity. Apply measured crowd gain before encoding.
    $filters = @()
    if ($Group -eq 'ambient' -and $AmbienceGainDb -ne 0) { $filters = @('-af', "volume=${AmbienceGainDb}dB") }
    & ffmpeg -nostdin -loglevel error -i $inputFile -map 0:a:0 -vn -map_metadata -1 @filters -ac 2 -ar 44100 -c:a libvorbis -q:a 4 -f segment -segment_time 600 -reset_timestamps 1 (Join-Path $folder '%03d.ogg')
    if ($LASTEXITCODE) { throw "Encoding failed for $inputFile" }
    $playlist = @()
    foreach ($file in (Get-ChildItem -LiteralPath $folder -Filter '*.ogg' | Sort-Object Name)) {
        $id = $file.BaseName
        $event = "tavern.$prefix$id"
        if ($events.Contains($event)) { throw "Sound already defined: $event" }
        $events[$event] = @{sounds=@(@{name="crafttheages:tavern/$path$id"; stream=$true})}
        $playlist += "crafttheages:$event"
    }
    if (!$playlist.Count) { throw "No audio in $inputFile" }
    Write-TavernJson $index $playlist
    Write-Output "Prepared $($playlist.Count) streams for $index"
}
if ($ExistingPack) {
    $source = (Resolve-Path -LiteralPath $ExistingPack).Path
    if ($Output.StartsWith($source + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) { throw 'Output must be outside the source pack.' }
    Copy-Item -LiteralPath $source -Destination $Output -Recurse
    $prior = Get-Content -LiteralPath (Join-Path $assets 'sounds.json') -Raw -Encoding UTF8 | ConvertFrom-Json
    foreach ($entry in $prior.PSObject.Properties) { $events[$entry.Name] = $entry.Value }
} else {
    Add-TavernRecording $Recording ''
    Write-TavernJson (Join-Path $Output 'pack.mcmeta') @{pack=@{description="Craft The Ages | Music, sounds and visuals";min_format=@(97,1);max_format=@(97,1)}}
}
Add-TavernRecording $GamesHall 'games_hall'
Add-TavernRecording $Alehouse 'alehouse'
Add-TavernRecording $Ambience 'ambient'
if ($PSBoundParameters.ContainsKey('StyleMusicVolume')) {
    # Attenuate only the standalone music events. Keep the shared mix intact.
    foreach ($key in $events.Keys) {
        if ($key -match '^tavern\.(alehouse|games_hall)\.[0-9]+$') {
            foreach ($sound in $events[$key].sounds) {
                if ($sound -is [System.Collections.IDictionary]) { $sound['volume'] = $StyleMusicVolume }
                else { Add-Member -InputObject $sound -MemberType NoteProperty -Name volume -Value $StyleMusicVolume -Force }
            }
        }
    }
}
Write-TavernJson (Join-Path $assets 'sounds.json') $events
