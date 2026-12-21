# Lists thiscallnet commits and diff stats for the upstream files Xtra TV copied (paths and pin from UPSTREAM.md).
# -IssueBody writes them as the Upstream workflow's issue text, or removes that file when nothing changed.
param([string]$From, [string]$IssueBody)
$ErrorActionPreference = 'Stop'
if ($IssueBody) { $IssueBody = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($IssueBody) }
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$upstream = Get-Content -Raw (Join-Path $root 'UPSTREAM.md')
$pin = [regex]::Match($upstream, 'Pinned commit: `([0-9a-f]+)`').Groups[1].Value
if ($From) { $pin = $From }
if (-not $pin) { throw 'No pinned commit found in UPSTREAM.md' }
$paths = @([regex]::Matches($upstream, '\|\s*`[^`]+`[^|]*\|\s*`(app/[^`]+)`') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
if ($paths.Count -eq 0) { throw 'No thiscallnet paths found in UPSTREAM.md' }
git fetch --quiet thiscallnet
git merge-base --is-ancestor $pin thiscallnet/master
if ($LASTEXITCODE -ne 0) { throw "The pin $pin is not on thiscallnet/master" }
if (-not $From) {
    $atPin = @(git ls-tree -r --name-only $pin -- $paths)
    $missing = @($paths | Where-Object { $atPin -notcontains $_ })
    if ($missing.Count -gt 0) { throw "Not at the pin ${pin}: $($missing -join ', ')" }
}
$range = "$pin..thiscallnet/master"
$commits = @(git log --oneline $range -- $paths)
$stat = @(git diff --stat $range -- $paths)
Write-Output "Pin: $pin   Upstream head: $(git rev-parse --short thiscallnet/master)"
Write-Output ''
Write-Output 'Commits touching copied files since the pin:'
$commits
Write-Output ''
Write-Output 'Diff stat since the pin:'
$stat
if (-not $IssueBody) { return }
if ($commits.Count -eq 0) {
    if (Test-Path -LiteralPath $IssueBody) { Remove-Item -LiteralPath $IssueBody }
    return
}
$newest = git log -1 --format=%h $range -- $paths
$fence = '```'
$body = @(
    "thiscallnet/Xtra has $($commits.Count) commit(s) since the pin in UPSTREAM.md that touch files Xtra TV copied. Port what matters, then move the pin: the next run closes this issue when nothing is left."
    ''
    "Pin ``$pin``, newest of these ``$newest``: [compare](https://github.com/thiscallnet/Xtra/compare/$pin...$newest)"
    ''
    "${fence}text"
    $commits
    $fence
    ''
    "${fence}text"
    $stat
    $fence
) -join "`n"
[IO.File]::WriteAllText($IssueBody, "$body`n")
