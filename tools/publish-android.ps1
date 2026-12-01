# Run from a clean checkout of the commit already pushed to main.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^v\d+\.\d+\.\d+$')][string]$Tag,
    [Parameter(Mandatory)][string]$NotesFile,
    [string]$GitHubCli = 'gh',
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
$repo = 'xiaoyuan1021/try-something-different'
$root = Split-Path $PSScriptRoot -Parent
$notes = (Resolve-Path -LiteralPath $NotesFile).Path
function Run([string]$Command, [string[]]$Arguments) {
    $output = & $Command @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Command $($Arguments[0]) failed ($LASTEXITCODE)" }
    $output
}

Push-Location $root
try {
    if (Run git @('status', '--porcelain')) { throw 'Publish from a clean checkout.' }
    $commit = Run git @('rev-parse', 'HEAD')
    $remote = Run $GitHubCli @('api', "repos/$repo/git/ref/heads/main", '--jq', '.object.sha')
    if ($remote -ne $commit) { throw 'Local HEAD must match main on GitHub.' }
    if ((Get-Content -Raw app/build.gradle.kts) -notmatch ('versionName\s*=\s*"' + [Regex]::Escape($Tag.Substring(1)) + '"')) {
        throw 'Release tag and Android versionName differ.'
    }
    Run node @('tools/refresh-chain-menu.mjs', '--check')
    Run node @('tools/check-outing-assets.mjs')
    Run node @('tools/refresh-dining-deals.mjs', '--validate')
    Run node @('--test', 'tools/refresh-chain-menu.test.mjs', 'tools/refresh-dining-deals.test.mjs', 'tools/refresh-benefits.test.mjs')
    Run node @('tools/refresh-benefits.mjs', '--check')
    $tasks = @(':app:testDebugUnitTest', ':app:assembleDebug')
    if ($Offline) { $tasks += '--offline' }
    Run '.\gradlew.bat' $tasks
    $apk = Join-Path $root 'app/build/outputs/apk/debug/app-debug.apk'
    $signer = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0/apksigner.bat'
    $signatures = Run $signer @('verify', '--print-certs', $apk)
    if ($signatures -notcontains 'Signer #1 certificate SHA-256 digest: d6c83d35d03e5cbbb3b1b5d422c92f4f11470566a71cf4fc38f8cfa5fde711c3') {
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
    $manifestDigest = 'sha256:' + (Get-FileHash -LiteralPath $manifest -Algorithm SHA256).Hash.ToLowerInvariant()
    $existingTags = @(Run $GitHubCli @('api', '--paginate', "repos/$repo/releases?per_page=100", '--jq', '.[].tag_name'))
    $refs = @(Run $GitHubCli @('api', "repos/$repo/git/matching-refs/tags/$Tag", '--jq', '.[] | [.ref,.object.sha] | @tsv'))
    foreach ($line in $refs) {
        $ref, $sha = $line.Split([char]9)
        if ($ref -ceq "refs/tags/$Tag" -and $sha -ne $commit) { throw "$Tag already targets another object." }
    }
    if ($existingTags -notcontains $Tag) {
        Run $GitHubCli @('release', 'create', $Tag, $artifact, $manifest, '--repo', $repo, '--target', $commit, '--title', "换一点 $Tag", '--notes-file', $notes, '--latest')
    }
    $release = (Run $GitHubCli @('api', "repos/$repo/releases/tags/$Tag")) | ConvertFrom-Json
    $asset = @($release.assets | Where-Object name -ceq $name)
    $indexAsset = @($release.assets | Where-Object name -ceq 'update.json')
    $target = Run $GitHubCli @('api', "repos/$repo/git/ref/tags/$Tag", '--jq', '.object.sha')
    if ($target -ne $commit -or $release.draft -or $release.prerelease -or $asset.Count -ne 1 -or
        $indexAsset.Count -ne 1 -or $indexAsset[0].digest -ne $manifestDigest -or
        $asset[0].digest -ne $digest -or $asset[0].size -ne (Get-Item -LiteralPath $artifact).Length) {
        throw 'Published tag, release state, APK size or SHA-256 differs.'
    }
    Write-Host "$($release.html_url) $digest"
} finally { Pop-Location }
