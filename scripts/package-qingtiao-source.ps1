$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$local = Join-Path $repo '.local'
$stage = Join-Path $local 'source-stage'
$output = Join-Path $local 'releases/qingtiao-0.2.1-source.zip'

Push-Location $repo
try { git submodule update --init --recursive } finally { Pop-Location }

if (Test-Path -LiteralPath $stage) {
    $resolvedStage = (Resolve-Path -LiteralPath $stage).Path
    if (!$resolvedStage.StartsWith($local, [StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing to remove source staging directory outside .local: $resolvedStage"
    }
    Remove-Item -LiteralPath $resolvedStage -Recurse -Force
}
New-Item -ItemType Directory -Force $stage | Out-Null
New-Item -ItemType Directory -Force (Split-Path $output -Parent) | Out-Null

$files = @(git -C $repo ls-files --cached --others --exclude-standard)
$files += git -C (Join-Path $repo 'third_party/coui17') ls-files | ForEach-Object {
    "third_party/coui17/$_"
}
$files = $files | Where-Object { $_ } | Sort-Object -Unique
$submoduleRoot = (Resolve-Path -LiteralPath (Join-Path $repo 'third_party/coui17')).Path
$files = $files | Where-Object {
    $source = Join-Path $repo $_
    if (!(Test-Path -LiteralPath $source -PathType Leaf)) { return $false }
    $resolved = (Resolve-Path -LiteralPath $source).Path
    $insideSubmodule = $resolved.StartsWith($submoduleRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)
    if ($insideSubmodule) {
        $relative = $resolved.Substring($submoduleRoot.Length + 1).Replace('\', '/')
        return $relative -notmatch '(^|/)(build|\.git)(/|$)' -and $relative -ne 'local.properties'
    }
    return $_ -notmatch '(^|/)local\.properties$' -and
        $_ -notmatch '(^|/)build/' -and $_ -notmatch '(^|/)\.git(/|$)'
}

foreach ($path in $files) {
    $source = Join-Path $repo $path
    if (!(Test-Path -LiteralPath $source -PathType Leaf)) { continue }
    $destination = Join-Path $stage $path
    New-Item -ItemType Directory -Force (Split-Path $destination -Parent) | Out-Null
    Copy-Item -LiteralPath $source -Destination $destination
}

Compress-Archive -Path (Join-Path $stage '*') -DestinationPath $output -Force
$zip = [IO.Compression.ZipFile]::OpenRead($output)
try {
    $names = @($zip.Entries | ForEach-Object FullName)
    if ($names -notcontains 'third_party/coui17/LICENSE') { throw 'Archive is missing the coui17 license.' }
    if ($names -match '(^|/)(signing\.json|[^/]+\.(jks|keystore|p12))$') { throw 'Archive unexpectedly contains signing material.' }
    if ($names -match '(^|/)build/') { throw 'Archive unexpectedly contains build outputs.' }
    "Created $output with $($names.Count) files."
} finally {
    $zip.Dispose()
}
