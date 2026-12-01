$publishRepo = 'xiaoyuan1021/try-something-different'

function Get-AndroidRelease([string]$Cli, [long]$ReleaseId, [string]$Tag, [string]$Commit) {
    $release = (Run $Cli @('api', '--hostname', 'github.com', "repos/$publishRepo/releases/$ReleaseId")) | ConvertFrom-Json
    if ($release.id -ne $ReleaseId -or $release.tag_name -cne $Tag -or $release.draft -isnot [bool] -or
        $release.prerelease -ne $false -or ($release.draft -and $release.target_commitish -cne $Commit)) {
        throw 'Unexpected release identity or status.'
    }
    $release
}

function Find-AndroidReleaseAsset($Release, $File) {
    $matches = @($Release.assets | Where-Object name -ceq $File.Name)
    if ($matches.Count -gt 1) { throw "Ambiguous release asset: $($File.Name)" }
    if (!$matches) { return }
    $asset = $matches[0]
    if ($asset.state -ceq 'uploaded') {
        if ($asset.size -ne $File.Size -or $asset.digest -cne $File.Digest) {
            throw "Existing uploaded asset differs from the local file: $($File.Name)"
        }
    } elseif ($asset.state -cne 'starter' -or $asset.size -ne 0 -or $asset.digest -or
        [string]$asset.id -notmatch '^[1-9][0-9]*$' -or !$asset.updated_at) {
        throw "Unrecognized incomplete release asset: $($File.Name)"
    }
    $asset
}

function Send-AndroidReleaseAsset([string]$Cli, [long]$ReleaseId, [string]$UploadUrl, $File) {
    $endpoint = "https://uploads.github.com/repos/$publishRepo/releases/$ReleaseId/assets"
    if ($UploadUrl -cne ($endpoint + '{?name,label}')) { throw 'Unexpected GitHub uploads endpoint.' }
    $credential = "$(Run $Cli @('auth', 'token', '--hostname', 'github.com'))".Trim()
    if ($credential -cnotmatch '^[A-Za-z0-9_]+$') { throw 'GitHub CLI credential unavailable.' }
    $contentType = if ($File.Name.EndsWith('.apk')) { 'application/vnd.android.package-archive' } else { 'application/json' }
    $url = $endpoint + '?name=' + [Uri]::EscapeDataString($File.Name)
    $arguments = @('-q', '--config', '-', '--proto', '=https', '--http1.1', '--tlsv1.2', '--tls-max', '1.2',
        '--connect-timeout', '12', '--max-time', '200', '--silent', '--show-error', '--output', 'NUL',
        '--write-out', '%{http_code}', '--header', "Content-Type: $contentType",
        '--header', 'Accept: application/vnd.github+json', '--header', 'Expect:', '--data-binary', ('@' + $File.Path), '--url', $url)
    $PSNativeCommandUseErrorActionPreference = $false
    try {
        # Keep the credential off the command line, and ignore curl config files that can enable redirects.
        $status = ('header = "Authorization: Bearer ' + $credential + '"') | & curl.exe @arguments
        [pscustomobject]@{ ExitCode = $LASTEXITCODE; Status = [string]$status }
    } finally {
        Remove-Variable credential -ErrorAction SilentlyContinue
    }
}

function Sync-AndroidReleaseAsset([string]$Cli, [long]$ReleaseId, [string]$Tag, [string]$Commit, $File) {
    if ($File.Name -cnotin @("TrySomethingDifferent-$Tag-debug.apk", 'update.json', 'update.signed.json')) {
        throw "Unexpected Android release asset: $($File.Name)"
    }
    $last = $null
    $repaired = $false
    for ($attempt = 0; $attempt -le 3; $attempt++) {
        $release = Get-AndroidRelease $Cli $ReleaseId $Tag $Commit
        $asset = Find-AndroidReleaseAsset $release $File
        if ($asset.state -ceq 'uploaded') { return }
        if (!$release.draft) { throw "Public release is missing a verified asset: $($File.Name)" }
        if ($attempt -eq 3) { break }
        if ($last -and $last.Status -notin @('000', '201', '422', '500', '502', '503', '504')) {
            throw "Upload failed for $($File.Name) (curl $($last.ExitCode), HTTP $($last.Status))."
        }
        if ($asset) {
            # GitHub leaves empty starter rows after upstream failures. All of our POSTs stop after 200 s.
            # Allow an additional margin before touching the row and confirm the same draft/asset again.
            $lastChanged = [DateTimeOffset]$asset.updated_at
            $retryAfter = $lastChanged.AddSeconds(240)
            $remaining = [int][Math]::Ceiling(($retryAfter - [DateTimeOffset]::UtcNow).TotalSeconds)
            if ($remaining -gt 0) {
                if ($last.Status -cne '502' -or $remaining -gt 240) {
                    throw "Upload may still be active for $($File.Name). Retry after $($retryAfter.ToString('u'))."
                }
                Start-Sleep -Seconds $remaining
            }
            if ($repaired) { throw "A second incomplete upload remains for $($File.Name)." }
            $release = Get-AndroidRelease $Cli $ReleaseId $Tag $Commit
            $current = Find-AndroidReleaseAsset $release $File
            if ($current.state -ceq 'uploaded') { return }
            if (!$release.draft) { throw "Release became public before repairing $($File.Name)." }
            if ($current) {
                if ($current.id -ne $asset.id -or $current.updated_at -ne $asset.updated_at -or
                    $retryAfter -gt [DateTimeOffset]::UtcNow) {
                    throw "Incomplete upload changed during verification: $($File.Name)"
                }
                try {
                    Run $Cli @('api', '--hostname', 'github.com', '--method', 'DELETE', "repos/$publishRepo/releases/assets/$($current.id)", '--silent') | Out-Null
                } catch {
                    $release = Get-AndroidRelease $Cli $ReleaseId $Tag $Commit
                    $current = Find-AndroidReleaseAsset $release $File
                    if ($current.state -ceq 'uploaded') { return }
                    if ($current -or !$release.draft) { throw }
                }
                $repaired = $true
            }
            $release = Get-AndroidRelease $Cli $ReleaseId $Tag $Commit
            $asset = Find-AndroidReleaseAsset $release $File
            if ($asset.state -ceq 'uploaded') { return }
            if ($asset -or !$release.draft) { throw "Release changed before uploading $($File.Name)." }
        }
        $last = Send-AndroidReleaseAsset $Cli $ReleaseId $release.upload_url $File
        Start-Sleep -Seconds ($attempt + 1)
    }
    throw "Could not verify $($File.Name) after retrying (curl $($last.ExitCode), HTTP $($last.Status))."
}
