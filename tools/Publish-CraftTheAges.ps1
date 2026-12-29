# Project maintainer tool. Only the verified JAR and release manifest are public.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+[A-Za-z0-9.-]*$')][string]$Version,
    [Parameter(Mandatory)][ValidatePattern('^[0-9A-Fa-f]{64}$')][string]$TestedHash,
    [Parameter(Mandatory)][ValidatePattern('^[ -~]{1,400}$')][string]$Changes,
    [switch]$CheckOnly
)
$ErrorActionPreference = 'Stop'
$repo = 'EtherealProject3D/Craft-The-ages'
$api = "https://api.github.com/repos/$repo"
$tag = "v$Version"
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$jarName = "craft-the-ages-$Version.jar"
$jar = Join-Path $root "build/libs/$jarName"
if ((Get-FileHash -LiteralPath $jar).Hash -ne $TestedHash) { throw 'JAR does not match the tested build.' }
$zip = [IO.Compression.ZipFile]::OpenRead($jar)
try {
    $reader = [IO.StreamReader]::new($zip.GetEntry('fabric.mod.json').Open())
    $metadata = $reader.ReadToEnd() | ConvertFrom-Json
    $reader.Dispose()
    if ($metadata.id -ne 'crafttheages' -or $metadata.version -cne $Version -or
        $metadata.depends.minecraft -ne '26.3' -or ($metadata.entrypoints.PSObject.Properties.Name -match 'gametest')) {
        throw 'Not a Craft the Ages 26.3 release.'
    }
} finally { $zip.Dispose() }
if ((git -C $root remote get-url origin) -ne "https://github.com/$repo.git") { throw 'Unexpected publishing remote.' }
$head = git -C $root rev-parse HEAD
if ($head -notmatch '^[a-f0-9]{40}$' -or (git -C $root branch --show-current) -ne 'main') { throw 'Expected main.' }
$manifest = 'crafttheages-26.3.properties'
$lines = @('minecraft=26.3', "version=$Version", "sha256=$($TestedHash.ToLowerInvariant())",
    'api=0.166.2+26.3', 'apiHash=e8acacc7836f39237c83c2a664b039647ee36f93822797acc40cda44666002ea',
    'loader=0.20.1', "changes=$($Changes.Replace('\','\\'))")
$file = Join-Path $root "build/$manifest"
[IO.File]::WriteAllLines($file, $lines, [Text.Encoding]::ASCII)
$oldPrompt = $env:GIT_TERMINAL_PROMPT
$oldInteractive = $env:GCM_INTERACTIVE
try {
    # Use Git's configured GitHub login in memory, only for the two fixed GitHub API hosts.
    $env:GIT_TERMINAL_PROMPT = '0'
    $env:GCM_INTERACTIVE = 'Never'
    $secret = @("protocol=https","host=github.com","path=$repo.git","") | git -C $root credential fill |
        Where-Object { $_.StartsWith('password=') } | Select-Object -First 1
    if (!$secret) { throw 'No GitHub publishing login available.' }
    $headers = @{Authorization=("Bearer " + $secret.Substring(9)); Accept='application/vnd.github+json'; 'User-Agent'='CraftTheAges-Release'}
    $request = @{Headers=$headers; MaximumRedirection=0; Verbose=$false; Debug=$false}
    $project = Invoke-RestMethod @request -Uri $api
    if ($project.full_name -ne $repo -or !$project.permissions.push) { throw 'This login cannot publish the project.' }
    if ($CheckOnly) { Write-Output "Verified JAR and publishing access to $repo. No release created."; return }
    if ((git -C $root status --porcelain) -or (Invoke-RestMethod @request -Uri "$api/commits/main").sha -ne $head) {
        throw 'Commit changes and verify main on GitHub before publishing.'
    }
    if ((git -C $root ls-remote origin "refs/tags/$tag") -or $LASTEXITCODE) { throw 'Tag exists or lookup failed.' }
    $body = @{tag_name=$tag; target_commitish=$head; name="Craft the Ages $Version"; draft=$true; prerelease=$false
        body="$Changes`n`nMinecraft Java 26.3 / Fabric. See [setup and updates](https://github.com/$repo/blob/$head/docs/multiplayer-update.md).`n`nSHA-256 $TestedHash"}
    $draft = Invoke-RestMethod @request -Uri "$api/releases" -Method Post -ContentType 'application/json' -Body ($body | ConvertTo-Json)
    $id = [long]$draft.id
    if ($id -le 0 -or !$draft.draft) { throw 'Expected a draft release.' }
    foreach ($path in $jar,$file) {
        $asset = Get-Item -LiteralPath $path
        $uri = "https://uploads.github.com/repos/$repo/releases/$id/assets?name=$([uri]::EscapeDataString($asset.Name))"
        $uploaded = Invoke-RestMethod @request -Uri $uri -Method Post -ContentType 'application/octet-stream' -InFile $path
        $expected = if ($path -eq $jar) { $TestedHash } else { (Get-FileHash -LiteralPath $file).Hash }
        if ($uploaded.name -cne $asset.Name -or $uploaded.size -ne $asset.Length -or $uploaded.digest -ne "sha256:$expected") {
            throw "Verify draft $id manually. GitHub asset verification failed."
        }
    }
    $publish = @{draft=$false; prerelease=$false; make_latest='true'} | ConvertTo-Json
    $release = Invoke-RestMethod @request -Uri "$api/releases/$id" -Method Patch -ContentType 'application/json' -Body $publish
    Write-Output $release.html_url
} finally {
    $request = $headers = $secret = $null
    $env:GIT_TERMINAL_PROMPT = $oldPrompt
    $env:GCM_INTERACTIVE = $oldInteractive
}
