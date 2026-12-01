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
}

function Run([string]$Cli, [string[]]$CliArguments) {
    Assert-That ($Cli -ceq 'fake-gh') 'Expected the fake CLI.'
    if ($CliArguments[0] -ceq 'auth') {
        Assert-That (($CliArguments -join ' ') -ceq 'auth token --hostname github.com') 'Unexpected auth request.'
        $script:auths++
        return 'fake_test_credential'
    }
    Assert-That (($CliArguments -join ' ') -clike 'api --hostname github.com *') 'Unexpected API host.'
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

function Start-Sleep([int]$Seconds) { Assert-That ($Seconds -le 3) 'Unexpected wait in the offline test.' }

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

Write-Host 'Verified 11 offline Android release asset scenarios.'
