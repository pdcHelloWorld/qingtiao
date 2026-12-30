param(
    [ValidateSet('arm64-v8a', 'x86_64')][string]$Abi = 'arm64-v8a',
    [switch]$TestApks
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$local = Join-Path $repo '.local'
$logs = Join-Path $local 'build-logs'
New-Item -ItemType Directory -Force $logs | Out-Null
if (!$env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 21 first.' }

# The pinned submodule publishes only to its local file repository; no tokens are used.
$modules = @('coui-core', 'coui-blur', 'coui-shader', 'coui-squircle', 'coui-ui')
$tasks = foreach ($module in $modules) {
    foreach ($publication in @('Android', 'Desktop', 'KotlinMultiplatform')) {
        ':' + $module + ':publish' + $publication + 'PublicationToLocalRepository'
    }
}
Push-Location (Join-Path $repo 'third_party/coui17')
try {
    & ./gradlew.bat @tasks --init-script (Join-Path $repo 'scripts/coui-host.init.gradle.kts') -Prelease -x dokkaGenerate --no-daemon --console=plain --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx2g -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8' '-Pkotlin.compiler.execution.strategy=in-process' *> (Join-Path $logs 'coui-publish.log')
    if ($LASTEXITCODE) { throw 'coui17 local publication failed; see .local/build-logs/coui-publish.log' }
} finally { Pop-Location }

$keys = Join-Path $local 'keystore'
$credentials = Join-Path $keys 'signing.json'
$store = Join-Path $keys 'qingtiao-release.p12'
New-Item -ItemType Directory -Force $keys | Out-Null
if (!(Test-Path $credentials)) {
    if (Test-Path $store) { throw 'Existing signing key has no credentials file. Restore signing.json; do not replace the key.' }
    $password = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    $env:QT_KEYSTORE_PASSWORD = $password
    try {
        & (Join-Path $env:JAVA_HOME 'bin/keytool.exe') -genkeypair -storetype PKCS12 -keystore $store -storepass:env QT_KEYSTORE_PASSWORD -keypass:env QT_KEYSTORE_PASSWORD -alias qingtiao -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Qingtiao Personal, O=Qingtiao, C=CN' *> (Join-Path $logs 'keytool.log')
        if ($LASTEXITCODE) { throw 'Signing key generation failed.' }
        @{storeFile=$store; storePassword=$password; keyAlias='qingtiao'; keyPassword=$password} |
            ConvertTo-Json | Set-Content $credentials -Encoding utf8
    } finally { Remove-Item Env:QT_KEYSTORE_PASSWORD -ErrorAction SilentlyContinue }
}
$sign = Get-Content $credentials -Raw | ConvertFrom-Json
$names = @('GKD_STORE_FILE','GKD_STORE_PASSWORD','GKD_KEY_ALIAS','GKD_KEY_PASSWORD')
$previous = @{}
foreach ($name in $names) { $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process') }
Push-Location $repo
try {
    $env:GKD_STORE_FILE = $sign.storeFile
    $env:GKD_STORE_PASSWORD = $sign.storePassword
    $env:GKD_KEY_ALIAS = $sign.keyAlias
    $env:GKD_KEY_PASSWORD = $sign.keyPassword
    $buildTasks = @(':gkd-android:assembleGkdRelease')
    if ($TestApks) { $buildTasks += @(':gkd-android:assembleGkdDebug', ':gkd-android:assembleGkdDebugAndroidTest', ':gkd-splash-fixture:assembleDebug') }
    & ./gradlew.bat @buildTasks "-PqingtiaoAbi=$Abi" --no-daemon --console=plain --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx3g -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8' '-Pkotlin.compiler.execution.strategy=in-process' *> (Join-Path $logs "android-$Abi.log")
    if ($LASTEXITCODE) { throw "Build failed; see .local/build-logs/android-$Abi.log" }
    $output = Join-Path $local 'releases'
    New-Item -ItemType Directory -Force $output | Out-Null
    $apk = Get-ChildItem 'gkd-android/build/outputs/apk/gkd/release' -Filter '*.apk' | Select-Object -First 1
    $destination = Join-Path $output "qingtiao-0.2.1-$Abi.apk"
    Copy-Item -LiteralPath $apk.FullName -Destination $destination
    Get-FileHash -LiteralPath $destination -Algorithm SHA256 | Format-List
} finally {
    Pop-Location
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
}
