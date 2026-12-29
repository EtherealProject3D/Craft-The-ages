# Build a private pack in a fresh folder. Keep original recordings and the active pack intact.
[CmdletBinding()]
param([Parameter(Mandatory,ParameterSetName='New')][string]$Recording,
      [Parameter(Mandatory,ParameterSetName='Extend')][string]$ExistingPack,
      [string]$Alehouse, [string]$GamesHall, [string]$Ambience,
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
# Use the same stereo mix for measurement and encoding. Keep one gain for the
# whole recording so dynamics survive the cuts between streams.
$mixFormat = 'aformat=sample_fmts=fltp:sample_rates=44100:channel_layouts=stereo'
$culture = [Globalization.CultureInfo]::InvariantCulture
function Measure-TavernAudio([string]$Path, [switch]$Segments) {
    $options = @()
    if ($Segments) { $options = @('-f', 'concat', '-safe', '1') }
    # FFmpeg writes its summary to stderr, even on success.
    $ErrorActionPreference = 'Continue'
    $report = (& ffmpeg -nostdin -hide_banner -nostats -loglevel info -xerror @options -i $Path -map 0:a:0 -vn `
        -af "$mixFormat,asetpts=N/SR/TB,ebur128=peak=true:framelog=verbose" -f null - 2>&1) -join "`n"
    if ($LASTEXITCODE) { throw "Could not measure $Path`n$report" }
    # Ignore tags in the input file and any early, empty meter report.
    $report = ($report -split 'Summary:')[-1]
    if ($report -notmatch 'I:\s+(-?\d+\.\d+) LUFS') { throw "No loudness reading for $Path" }
    $loudness = [double]::Parse($Matches[1], $culture)
    if ($loudness -le -70) { throw "No measurable audio in $Path" }
    if ($report -notmatch 'Peak:\s+(-?\d+\.\d+) dBFS') { throw "No true peak in $Path" }
    [pscustomobject]@{ Loudness = $loudness; Peak = [double]::Parse($Matches[1], $culture) }
}
function Convert-TavernAudio([string]$Source, [string]$Folder, [double]$Target, [int]$Seconds) {
    $original = Measure-TavernAudio $Source
    $ceiling = -2.0
    $gain = [Math]::Min($Target - $original.Loudness, $ceiling - 0.2 - $original.Peak)
    $list = Join-Path $Folder 'check.ffconcat'
    try {
        for ($attempt = 1; $attempt -le 3; $attempt++) {
            $db = $gain.ToString('0.00', $culture)
            Write-Output "$([IO.Path]::GetFileName($Source))  $($original.Loudness) LUFS, gain $db dB"
            & ffmpeg -nostdin -hide_banner -loglevel error -xerror -y -i $Source -map 0:a:0 -vn -map_metadata -1 `
                -af "$mixFormat,volume=${db}dB" -c:a libvorbis -q:a 4 -f segment -segment_time $Seconds `
                -segment_list $list -segment_list_type ffconcat -reset_timestamps 1 (Join-Path $Folder '%03d.ogg')
            if ($LASTEXITCODE) { throw "Could not encode $Source" }
            # Vorbis can raise peaks. Check the decoded output and, if needed,
            # encode again from the master. The meter rounds to 0.1 dB.
            $encoded = Measure-TavernAudio $list -Segments
            if ($encoded.Peak -lt $ceiling) {
                Write-Output "Encoded $($encoded.Loudness) LUFS, $($encoded.Peak) dBTP"
                if ([Math]::Abs($encoded.Loudness - $Target) -gt 0.5) {
                    Write-Warning "Outside the $Target LUFS target. True peak takes priority."
                }
                return
            }
            $gain -= $encoded.Peak - $ceiling + 0.3
        }
        throw "Unable to keep $Source below $ceiling dBTP"
    } finally {
        [IO.File]::Delete($list)
    }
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
    $target = if ($Group -eq 'ambient') { -22 } else { -20 }
    # Preserve the release pack's file names for incremental LAN downloads.
    $seconds = if ($Group) { 600 } else { 150 }
    Convert-TavernAudio $inputFile $folder $target $seconds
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
Write-TavernJson (Join-Path $assets 'sounds.json') $events
