# Run from a clean checkout of the commit already pushed to main.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^v\d+\.\d+\.\d+$')][string]$Tag,
    [Parameter(Mandatory)][string]$NotesFile,
    [string]$GitHubCli = 'gh',
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'publish-android-assets.ps1')
$repo = $publishRepo
$root = Split-Path $PSScriptRoot -Parent
$notes = (Resolve-Path -LiteralPath $NotesFile).Path
function Run([string]$Command, [string[]]$Arguments) {
    $output = & $Command @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Command $($Arguments[0]) failed ($LASTEXITCODE)" }
    $output
}

function Find-ReleaseId {
    $tagFilter = '.[] | select(.tag_name == "' + $Tag + '") | .id'
    $ids = @(Run $GitHubCli @('api', '--hostname', 'github.com', '--paginate', "repos/$repo/releases?per_page=100", '--jq', $tagFilter))
    if ($ids.Count -gt 1 -or ($ids.Count -eq 1 -and [string]$ids[0] -notmatch '^[1-9][0-9]*$')) {
        throw "Unexpected release IDs for $Tag."
    }
    if ($ids.Count -eq 1) { [long]$ids[0] }
}

$mutex = [Threading.Mutex]::new($false, 'Local\TrySomethingDifferentPublishAndroid')
$hasLock = $false
$pushed = $false
try {
    try { $hasLock = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $hasLock = $true }
    if (!$hasLock) { throw 'Another Android publish is active on this Windows session.' }
    Push-Location $root
    $pushed = $true
    if (Run git @('status', '--porcelain')) { throw 'Publish from a clean checkout.' }
    $commit = Run git @('rev-parse', 'HEAD')
    $remote = Run $GitHubCli @('api', '--hostname', 'github.com', "repos/$repo/git/ref/heads/main", '--jq', '.object.sha')
    if ($remote -ne $commit) { throw 'Local HEAD must match main on GitHub.' }
    if ((Get-Content -Raw app/build.gradle.kts) -notmatch ('versionName\s*=\s*"' + [Regex]::Escape($Tag.Substring(1)) + '"')) {
        throw 'Release tag and Android versionName differ.'
    }
    Run node @('tools/refresh-chain-menu.mjs', '--check')
    Run node @('tools/check-outing-assets.mjs')
    Run node @('tools/check-food-photos.mjs')
    Run node @('tools/refresh-dining-deals.mjs', '--validate')
    Run node @('--test', 'tools/refresh-chain-menu.test.mjs', 'tools/refresh-dining-deals.test.mjs', 'tools/refresh-benefits.test.mjs')
    Run node @('tools/refresh-benefits.mjs', '--check')
    $tasks = @(':app:testDebugUnitTest', ':app:assembleDebug')
    if ($Offline) { $tasks += '--offline' }
    Run '.\gradlew.bat' $tasks
    $apk = Join-Path $root 'app/build/outputs/apk/debug/app-debug.apk'
    $signer = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0/apksigner.bat'
    $buildTools = Split-Path $signer -Parent
    $aapt = Join-Path $buildTools 'aapt.exe'
    $package = @(Run $aapt @('dump', 'badging', $apk) | Select-String "^package:").Line
    $versionCode = [regex]::Match((Get-Content -Raw app/build.gradle.kts), 'versionCode\s*=\s*(\d+)').Groups[1].Value
    if (!$versionCode -or $package -notlike "package: name='com.trysomethingdifferent.app' versionCode='$versionCode' versionName='$($Tag.Substring(1))'*") {
        throw "Unexpected compiled APK identity: $package"
    }
    $signatures = Run $signer @('verify', '--print-certs', $apk)
    $signerFingerprint = 'd6c83d35d03e5cbbb3b1b5d422c92f4f11470566a71cf4fc38f8cfa5fde711c3'
    if ($signatures -notcontains "Signer #1 certificate SHA-256 digest: $signerFingerprint") {
        throw 'The APK must use the certificate of the previously published builds.'
    }
    $releaseDir = New-Item -Force -ItemType Directory -Path (Join-Path $root 'dist')
    $name = "TrySomethingDifferent-$Tag-debug.apk"
    $artifact = Join-Path $releaseDir.FullName $name
    Copy-Item -LiteralPath $apk -Destination $artifact
    $digest = 'sha256:' + (Get-FileHash -LiteralPath $artifact -Algorithm SHA256).Hash.ToLowerInvariant()
    $manifest = Join-Path $releaseDir.FullName 'update.json'
    $meta = [ordered]@{
        tag_name = $Tag
        body = [IO.File]::ReadAllText($notes)
        draft = $false
        prerelease = $false
        assets = @([ordered]@{
            name = $name
            browser_download_url = "https://github.com/$repo/releases/download/$Tag/$name"
            digest = $digest
            size = (Get-Item -LiteralPath $artifact).Length
            state = 'uploaded'
        })
    }
    [IO.File]::WriteAllText($manifest, ($meta | ConvertTo-Json -Depth 4), [Text.UTF8Encoding]::new($false))
    $signedManifest = Join-Path $releaseDir.FullName 'update.signed.json'
    $androidUserDir = if ($env:ANDROID_USER_HOME) { $env:ANDROID_USER_HOME } else { Join-Path $env:USERPROFILE '.android' }
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }
    Run $java @('tools/SignUpdateManifest.java', $manifest, $signedManifest, (Join-Path $androidUserDir 'debug.keystore'), $signerFingerprint)

    $refs = @(Run $GitHubCli @('api', '--hostname', 'github.com', "repos/$repo/git/matching-refs/tags/$Tag", '--jq', '.[] | [.ref,.object.sha] | @tsv'))
    foreach ($line in $refs) {
        $ref, $sha = $line.Split([char]9)
        if ($ref -ceq "refs/tags/$Tag" -and $sha -ne $commit) { throw "$Tag already targets another object." }
    }
    $releaseId = Find-ReleaseId
    if (!$releaseId) {
        try {
            Run $GitHubCli @('release', 'create', $Tag, '--repo', "github.com/$repo", '--target', $commit,
                '--title', "换一点 $Tag", '--notes-file', $notes, '--draft')
        } catch {
            $releaseId = Find-ReleaseId
            if (!$releaseId) { throw }
        }
        if (!$releaseId) { $releaseId = Find-ReleaseId }
        if (!$releaseId) { throw "Draft ID unavailable for $Tag." }
    }
    $releasePath = "repos/$repo/releases/$releaseId"
    $release = Get-AndroidRelease $GitHubCli $releaseId $Tag $commit

    $files = foreach ($filePath in @($manifest, $signedManifest, $artifact)) {
        $file = Get-Item -LiteralPath $filePath
        [pscustomobject]@{
            Name = $file.Name
            Path = $file.FullName
            Size = $file.Length
            Digest = 'sha256:' + (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
        }
    }
    foreach ($file in $files) { Find-AndroidReleaseAsset $release $file | Out-Null }
    foreach ($file in $files) { Sync-AndroidReleaseAsset $GitHubCli $releaseId $Tag $commit $file }
    $release = Get-AndroidRelease $GitHubCli $releaseId $Tag $commit
    foreach ($file in $files) {
        if ((Find-AndroidReleaseAsset $release $file).state -cne 'uploaded') { throw "Asset not verified: $($file.Name)" }
    }
    if ($release.draft) {
        Run $GitHubCli @('api', '--hostname', 'github.com', '--method', 'PATCH', $releasePath,
            '-F', 'draft=false', '-f', 'make_latest=true', '--silent')
        $release = Get-AndroidRelease $GitHubCli $releaseId $Tag $commit
    }
    $target = Run $GitHubCli @('api', '--hostname', 'github.com', "repos/$repo/git/ref/tags/$Tag", '--jq', '.object.sha')
    if ($target -ne $commit -or $release.draft -or $release.prerelease) { throw 'Release tag or status mismatch.' }
    Write-Host "$($release.html_url) $digest"
} finally {
    if ($pushed) { Pop-Location }
    if ($hasLock) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
