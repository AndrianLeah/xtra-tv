# Gives a crash report its places back: a release's own say where in the shrunk code it was, and the mapping of that
# release says which class, function and line of the source that is. Prints the report with them; the rest stays as it is.
#
#   .\scripts\read-report.ps1 report.txt         a file with the report, as an issue or a message has it
#   Get-Clipboard | .\scripts\read-report.ps1    or what was copied
#
# -Mapping is the mapping of the build that crashed, packed or not. Without it, it is the one kept for the report's
# version in build/mappings, as <version>.txt.gz.
param([string]$Report, [string]$Mapping)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$utf8 = New-Object System.Text.UTF8Encoding $false

function Resolve-File([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { throw "No file $Path" }
    (Resolve-Path -LiteralPath $Path).ProviderPath
}

$text = if ($Report) { [IO.File]::ReadAllText((Resolve-File $Report), $utf8) } else { @($input) -join "`n" }
$lines = $text -split "`r?`n"
# The version names a file below: nothing but a version will do.
$version = $lines | ForEach-Object { if ($_ -match '^Xtra TV (\d+\.\d+\.\d+)$') { $Matches[1] } } | Select-Object -First 1
if (-not $version) { throw 'This is not a report: no line says which Xtra TV it is of' }

if (-not $Mapping) {
    $kept = Join-Path (Join-Path $root 'build') 'mappings'
    $Mapping = Join-Path $kept "$version.txt.gz"
    if (-not (Test-Path -LiteralPath $Mapping)) {
        New-Item -ItemType Directory -Force $kept | Out-Null
        throw "No mapping of Xtra TV $version yet. A release has its own:`ngh release download v$version --repo AndrianLeah/xtra-tv --pattern xtra-tv-mapping.txt.gz --output `"$Mapping`""
    }
}
$Mapping = Resolve-File $Mapping

# The R8 that builds Xtra TV, where Gradle keeps it, knows every form of mapping it writes.
$agp = [regex]::Match([IO.File]::ReadAllText((Join-Path $root 'gradle/libs.versions.toml')), '(?m)^agp = "(.+)"').Groups[1].Value
$gradle = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $HOME '.gradle' }
$jar = Get-ChildItem (Join-Path $gradle "caches/modules-2/files-2.1/com.android.tools.build/builder/$agp/*/builder-$agp.jar") -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $jar) { throw 'Nothing to read a mapping with: build Xtra TV once' }
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java' } else { 'java' }

$work = Join-Path ([IO.Path]::GetTempPath()) "xtra-tv-report-$([guid]::NewGuid())"
New-Item -ItemType Directory $work | Out-Null
$encoding = [Console]::OutputEncoding
try {
    $plain = $Mapping
    if ($Mapping -like '*.gz') {
        $plain = Join-Path $work 'mapping.txt'
        $from = New-Object IO.Compression.GZipStream ([IO.File]::OpenRead($Mapping)), ([IO.Compression.CompressionMode]::Decompress)
        $to = [IO.File]::Create($plain)
        try { $from.CopyTo($to) } finally { $to.Dispose(); $from.Dispose() }
    }
    # The report writes a line shorter than Java does, and the tool reads only Java's.
    $places = $lines | ForEach-Object {
        $_ -creplace '^at ([^ ():]+\.[^ ():]+):(\d+)$', 'at $1(SourceFile:$2)' `
            -creplace '^at ([^ ():]+\.[^ ():]+):native$', 'at $1(Native Method)' `
            -creplace '^at ([^ ():]+\.[^ ():]+)$', 'at $1(Unknown Source)' `
            -creplace '^wrapped in ', 'wrapped in: '
    }
    $shrunk = Join-Path $work 'report.txt'
    [IO.File]::WriteAllText($shrunk, ($places -join "`n"), $utf8)
    [Console]::OutputEncoding = $utf8
    $read = & $java '-Dstdout.encoding=UTF-8' -cp $jar.FullName com.android.tools.r8.retrace.Retrace --quiet $plain $shrunk
    if ($LASTEXITCODE -ne 0) { throw "The mapping could not be read: java ended with $LASTEXITCODE" }
    $read -creplace '^wrapped in: ', 'wrapped in '
} finally {
    [Console]::OutputEncoding = $encoding
    Remove-Item -LiteralPath $work -Recurse -Force
}
