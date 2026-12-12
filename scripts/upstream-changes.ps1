# Lists thiscallnet commits and diff stats for the upstream files Xtra TV copied (paths and pin from UPSTREAM.md).
param([string]$From)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$upstream = Get-Content -Raw (Join-Path $root 'UPSTREAM.md')
$pin = [regex]::Match($upstream, 'Pinned commit: `([0-9a-f]+)`').Groups[1].Value
if ($From) { $pin = $From }
if (-not $pin) { throw 'No pinned commit found in UPSTREAM.md' }
$paths = [regex]::Matches($upstream, '\|\s*`[^`]+`[^|]*\|\s*`(app/[^`]+)`') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique
git fetch --quiet thiscallnet
Write-Output "Pin: $pin   Upstream head: $(git rev-parse --short thiscallnet/master)"
Write-Output ''
Write-Output 'Commits touching copied files since the pin:'
git log --oneline "$pin..thiscallnet/master" -- $paths
Write-Output ''
Write-Output 'Diff stat since the pin:'
git diff --stat "$pin..thiscallnet/master" -- $paths
