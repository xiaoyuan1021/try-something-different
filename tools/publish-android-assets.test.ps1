# Run locally with pwsh -NoProfile -File tools/publish-android-assets.test.ps1.
# Every gh and curl command is replaced by an in-process fixture.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'publish-android-assets.ps1')

$tag = 'v1.2.3'
$commit = '0123456789abcdef0123456789abcdef01234567'
$releaseId = 101
$file = [pscustomobject]@{
    Name = "TrySomethingDifferent-$tag-debug.apk"
    Path = 'C:\Offline test\TrySomethingDifferent-v1.2.3-debug.apk'
    Size = 12345
    Digest = 'sha256:' + ('a' * 64)
}
$uploadUrl = "https://uploads.github.com/repos/$publishRepo/releases/$releaseId/assets"
$releaseNotes = '## 新版发布' + "`r`n`r`n" + '- 引号 "双引号"、`命令`、emoji 🚀' + "`r`n"

function Assert-That($Condition, [string]$Message) {
    if (!$Condition) { throw $Message }
}

function New-Starter([int]$AgeMinutes = 8) {
    [ordered]@{ id = 14; name = $file.Name; state = 'starter'; digest = $null; size = 0
        updated_at = [DateTimeOffset]::UtcNow.AddMinutes(-$AgeMinutes).ToString('o') }
}

function Completed-Asset {
    [ordered]@{ id = 16; name = $file.Name; state = 'uploaded'; digest = $file.Digest; size = $file.Size }
}

function Set-Remote($Asset, [bool]$Draft = $true) {
    $script:remote = [ordered]@{
        id = $releaseId; tag_name = $tag; target_commitish = $commit; draft = $Draft; prerelease = $false
        upload_url = $uploadUrl + '{?name,label}'; assets = @(if ($Asset) { $Asset })
    }
    $script:gets = $script:posts = $script:deletes = $script:auths = 0
    $script:beforeGet = $script:onPost = $null
    $script:draftPosts = $script:draftLists = 0
    $script:onDraftPost = $script:onDraftList = $null
    $script:sleeps = @()
}

function Run([string]$Cli, [string[]]$CliArguments, [string]$InputText) {
    Assert-That ($Cli -ceq 'fake-gh') 'Expected the fake CLI.'
    if ($CliArguments[0] -ceq 'auth') {
        Assert-That (($CliArguments -join ' ') -ceq 'auth token --hostname github.com') 'Unexpected auth request.'
        $script:auths++
        return 'fake_test_credential'
    }
    Assert-That (($CliArguments -join ' ') -clike 'api --hostname github.com *') 'Unexpected API host.'
    if ($CliArguments -ccontains "repos/$publishRepo/releases?per_page=100") {
        $expectedFilter = '.[] | select(.tag_name == "' + $tag + '") | .id'
        Assert-That ($CliArguments -ccontains '--paginate' -and $CliArguments[-1] -ceq $expectedFilter) 'Invalid draft lookup.'
        $script:draftLists++
        if ($onDraftList) { return (& $onDraftList) }
        return
    }
    if ($CliArguments -ccontains 'POST') {
        Assert-That (($CliArguments -join ' ') -ceq "api --hostname github.com --method POST repos/$publishRepo/releases --input - --jq .id") 'Unexpected draft creation command.'
        $body = $InputText | ConvertFrom-Json
        Assert-That ($body.tag_name -ceq $tag -and $body.target_commitish -ceq $commit -and $body.name -ceq "换一点 $tag" -and
            $body.draft -is [bool] -and $body.draft -and $body.prerelease -is [bool] -and !$body.prerelease -and
            $body.body -ceq $releaseNotes) 'Draft creation changed the tag, commit, status, or notes.'
        $script:draftPosts++
        if ($onDraftPost) { return (& $onDraftPost) }
        return [string]$releaseId
    }
    if ($CliArguments -ccontains 'DELETE') {
        Assert-That ($remote.draft -and $remote.assets.Count -eq 1 -and $remote.assets[0].state -ceq 'starter') 'Unsafe deletion.'
        Assert-That ($CliArguments -ccontains "repos/$publishRepo/releases/assets/$($remote.assets[0].id)") 'Unexpected deletion target.'
        $script:deletes++
        $remote.assets = @()
        return
    }
    Assert-That ($CliArguments -ccontains "repos/$publishRepo/releases/$releaseId") 'Unexpected release lookup.'
    $script:gets++
    if ($beforeGet) { & $beforeGet }
    $remote | ConvertTo-Json -Depth 5 -Compress
}

function curl.exe {
    $header = @($input)
    Assert-That ($header.Count -eq 1 -and $header[0] -ceq 'header = "Authorization: Bearer fake_test_credential"') 'Invalid stdin auth.'
    Assert-That (($args -join ' ') -notmatch 'fake_test_credential' -and $args -cnotcontains '--location' -and
        $args -cnotcontains '--noproxy' -and $args[0] -ceq '-q') 'Unsafe curl arguments.'
    Assert-That ($args[-1] -ceq "$($script:uploadUrl)?name=$($file.Name)") 'Unexpected upload URL.'
    Assert-That ($args -ccontains ('@' + $file.Path)) 'Unexpected upload file.'
    Assert-That ($remote.draft -and !$remote.assets.Count) 'Upload would replace a remote asset.'
    $script:posts++
    $global:LASTEXITCODE = 0
    if ($onPost) { return (& $onPost) }
    $remote.assets = @(Completed-Asset)
    '201'
}

function Start-Sleep([int]$Seconds) {
    Assert-That ($Seconds -in @(1, 2, 3, 4, 8, 16)) 'Unexpected wait in the offline test.'
    $script:sleeps += $Seconds
}

function Sync-TestAsset { Sync-AndroidReleaseAsset 'fake-gh' $releaseId $tag $commit $file }

function Assert-UploadFails([string]$Message) {
    try { Sync-TestAsset } catch {
        Assert-That ($_.Exception.Message -like "*$Message*") "Unexpected failure: $($_.Exception.Message)"
        return
    }
    throw "Expected a failure containing: $Message"
}

Set-Remote (Completed-Asset) $false
Sync-TestAsset
Assert-That ($posts -eq 0 -and $deletes -eq 0 -and $auths -eq 0) 'Verified assets must be reused without a write.'

Set-Remote (New-Starter)
Sync-TestAsset
Assert-That ($deletes -eq 1 -and $posts -eq 1) 'The old empty starter was not recovered.'

Set-Remote $null
$script:onPost = {
    if ($posts -eq 1) {
        $global:LASTEXITCODE = 28
        return '000'
    }
    $remote.assets = @(Completed-Asset)
    '201'
}
Sync-TestAsset
Assert-That ($posts -eq 2 -and $deletes -eq 0) 'A transport failure without a remote asset should retry.'

Set-Remote $null
$script:onPost = {
    $remote.assets = @(Completed-Asset)
    $global:LASTEXITCODE = 28
    '000'
}
Sync-TestAsset
Assert-That ($posts -eq 1 -and $deletes -eq 0) 'A lost response must reuse the upload if its digest matches.'

Set-Remote $null
$script:onPost = { '503' }
Assert-UploadFails 'after retrying'
Assert-That ($posts -eq 3 -and $deletes -eq 0) 'Repeated failures must stop after three attempts.'

Set-Remote (New-Starter 0)
Assert-UploadFails 'may still be active'
Assert-That ($posts -eq 0 -and $deletes -eq 0) 'A young starter must remain intact.'

Set-Remote (New-Starter) $false
Assert-UploadFails 'Public release'
Assert-That ($posts -eq 0 -and $deletes -eq 0) 'A public starter must remain intact.'

Set-Remote (New-Starter)
$script:beforeGet = { if ($gets -eq 2) { $remote.draft = $false } }
Assert-UploadFails 'became public'
Assert-That ($posts -eq 0 -and $deletes -eq 0) 'A concurrent publication must stop repairs.'

Set-Remote (New-Starter)
$script:beforeGet = { if ($gets -eq 2) { $remote.assets = @(Completed-Asset) } }
Sync-TestAsset
Assert-That ($posts -eq 0 -and $deletes -eq 0) 'An asset completed by another uploader must be reused.'

$other = Completed-Asset
$other.digest = 'sha256:' + ('b' * 64)
Set-Remote $other
Assert-UploadFails 'differs'
Assert-That ($posts -eq 0 -and $deletes -eq 0) 'A mismatched complete upload must remain intact.'

Set-Remote $null
$remote.upload_url = 'https://different.invalid/assets{?name,label}'
Assert-UploadFails 'Unexpected GitHub uploads endpoint'
Assert-That ($posts -eq 0 -and $auths -eq 0) 'An invalid upload URL must be rejected before loading credentials.'

function Resolve-TestDraft { Get-OrCreateAndroidReleaseId 'fake-gh' $tag $commit $releaseNotes }

function Assert-ResolveFails([string]$Message) {
    try { Resolve-TestDraft | Out-Null } catch {
        Assert-That ($_.Exception.Message -like "*$Message*") "Unexpected failure: $($_.Exception.Message)"
        return
    }
    throw "Expected a failure containing: $Message"
}

Set-Remote $null
Assert-That ((Resolve-TestDraft) -eq $releaseId) 'Fresh releases must take the ID directly from the creation response.'
Assert-That ($draftPosts -eq 1 -and $draftLists -eq 1 -and !$sleeps) 'Successful creation must never poll the release list.'
$validated = Get-AndroidRelease 'fake-gh' $releaseId $tag $commit
Assert-That ($validated.draft -and $validated.target_commitish -ceq $commit) 'Draft was not read and verified by ID.'

Set-Remote (Completed-Asset) $false
$script:onDraftList = { [string]$releaseId }
Assert-That ((Resolve-TestDraft) -eq $releaseId -and $draftPosts -eq 0) 'An existing release must be reused without creating a draft.'

Set-Remote $null
$script:onDraftPost = { throw 'Creation response was lost.' }
$script:onDraftList = { if ($draftLists -eq 3) { throw 'Temporary listing error.' }; if ($draftLists -ge 6) { [string]$releaseId } }
Assert-That ((Resolve-TestDraft) -eq $releaseId) 'A lost response must recover the same draft after delayed visibility.'
Assert-That ($draftPosts -eq 1 -and $draftLists -eq 6 -and ($sleeps -join ',') -eq '2,4,8,16') 'Unexpected recovery attempts.'
Assert-That ((Resolve-TestDraft) -eq $releaseId -and $draftPosts -eq 1) 'A rerun must reuse the recovered draft.'

Set-Remote $null
$script:onDraftPost = { 'null' }
$script:onDraftList = { if ($draftLists -ge 2) { [string]$releaseId } }
Assert-That ((Resolve-TestDraft) -eq $releaseId -and $draftPosts -eq 1 -and $draftLists -eq 2) 'A missing ID must use read-only recovery.'

Set-Remote $null
$script:onDraftPost = { throw 'Creation response was lost.' }
Assert-ResolveFails 'Creation response was lost'
Assert-That ($draftPosts -eq 1 -and $draftLists -eq 7 -and ($sleeps -join ',') -eq '2,4,8,16,16') 'Recovery must stop without a second POST.'

Set-Remote $null
$script:onDraftList = { throw 'Initial listing unavailable.' }
Assert-ResolveFails 'Initial listing unavailable'
Assert-That ($draftPosts -eq 0 -and $draftLists -eq 1) 'A failed initial lookup must stop before creation.'

Set-Remote $null
$script:onDraftList = { '101'; '102' }
Assert-ResolveFails 'Unexpected release IDs'
Assert-That ($draftPosts -eq 0) 'Ambiguous IDs before creation must not trigger a write.'

Set-Remote $null
$script:onDraftPost = { throw 'Creation response was lost.' }
$script:onDraftList = { if ($draftLists -gt 1) { '101'; '102' } }
Assert-ResolveFails 'Unexpected release IDs'
Assert-That ($draftPosts -eq 1 -and $draftLists -eq 2) 'Ambiguous IDs during recovery must stop.'

Set-Remote $null
$remote.target_commitish = 'fedcba9876543210fedcba9876543210fedcba98'
$script:onDraftPost = { throw 'Creation response was lost.' }
$script:onDraftList = { if ($draftLists -gt 1) { [string]$releaseId } }
$recovered = Resolve-TestDraft
$refused = $false
try { Get-AndroidRelease 'fake-gh' $recovered $tag $commit | Out-Null } catch {
    Assert-That ($_.Exception.Message -like '*Unexpected release identity*') 'Unexpected identity check failure.'
    $refused = $true
}
Assert-That ($refused -and $draftPosts -eq 1 -and $gets -eq 1 -and $posts -eq 0) 'A draft for another commit must remain untouched.'

Write-Host 'Verified 11 offline Android release asset scenarios and 9 draft creation scenarios.'
