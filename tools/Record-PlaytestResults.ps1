# Record only suite outcomes. Logs, player names and world data stay local.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^\d+\.\d+\.\d+-(preview|beta)\.\d+(\.\d+-build\.\d+(\.\d+)?|-preview\.\d+)?$')][string]$Version,
    [Parameter(Mandatory)][string]$Trade,
    [Parameter(Mandatory)][string]$City,
    [Parameter(Mandatory)][string]$Law,
    [Parameter(Mandatory)][string]$Wild,
    [Parameter(Mandatory)][string]$Checklist,
    [switch]$VerifyOnly
)
$ErrorActionPreference='Stop'
$resources=Join-Path $PSScriptRoot '../src/preview/resources'
$catalog=Get-Content -Raw -LiteralPath (Join-Path $resources 'ages-town-playtest.json') | ConvertFrom-Json
$routes=[ordered]@{}
function Read-SuiteResult([string]$Name,[string]$Path,[string[]]$Evidence){
    $log=Get-Content -LiteralPath $Path -Raw
    if($log -notmatch ('(?m)^\s*- crafttheages '+[regex]::Escape($Version)+'\s*$')){
        throw "Expected Craft the Ages $Version in $Path"
    }
    if($log -match '(?m)^BUILD FAILED' -or $log -notmatch '(?m)^BUILD SUCCESSFUL'){
        throw "The $Name suite did not complete successfully."
    }
    foreach($marker in $Evidence){
        if(!$log.Contains($marker)){throw "Missing $Name evidence in $Path ($marker)"}
    }
    if($Version -match '-beta\.'){
        $extra=@{
            city=@('BETA windmill and waterwheel anchors OK')
            trade=@('BETA seven city deeds and expansion OK','BETA charter, shifts, inventory, payroll, public works, trust and revocation OK','BETA paid dawn production OK')
            law=@('BETA rejected and paid court fine OK')
            wild=@('BETA wayside generated','BETA deer breeding and upgrade template OK')
        }
        if($extra.ContainsKey($Name)){
            foreach($marker in $extra[$Name]){
                if(!$log.Contains($marker)){throw "Missing beta evidence in $Path ($marker)"}
            }
        }
    }
    $checks=@($catalog.tests | Where-Object { $_.route -eq $Name })
    if(!$checks.Count){throw "Unknown suite $Name"}
    Write-Output "$Name passed · $($checks.Count) checks"
    $routes[$Name]='Pass'
}
Read-SuiteResult 'trade' $Trade @('COMMERCE batch bids','COMMERCE second player','COMMERCE dawn reset','COMMERCE verified restart')
Read-SuiteResult 'city' $City @('TOWN seated residents reloaded','TOWN asleep 41')
Read-SuiteResult 'law' $Law @('LAW custody survived','LAW public warrant','LAW traveling hunter arrest OK','LAW capital sentence OK')
Read-SuiteResult 'wild' $Wild @('WILD recovery 1','WILD passed camp')
Read-SuiteResult 'checklist' $Checklist @('CHECKLIST old results','CHECKLIST passed link clicks')
$names=@($catalog.tests | Where-Object route | Select-Object -ExpandProperty route -Unique)
if(Compare-Object -ReferenceObject @($routes.Keys) -DifferenceObject $names){throw 'Uncovered test suites.'}
$file=Join-Path $resources 'ages-verification.json'
if($VerifyOnly){
    $record=Get-Content -Raw -LiteralPath $file | ConvertFrom-Json
    if($record.version -ne $Version){throw 'Verification version mismatch.'}
    foreach($route in $routes.Keys){
        if($record.routes.$route -ne $routes[$route]){throw "Result mismatch for $route"}
    }
    if(!(Get-Content -Raw -LiteralPath $Checklist).Contains('CHECKLIST release results verified')){
        throw 'Checklist did not load release results.'
    }
} else {
    [ordered]@{version=$Version;routes=$routes} | ConvertTo-Json | Set-Content -LiteralPath $file -Encoding utf8NoBOM
}
