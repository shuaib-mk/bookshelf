# Build the Play channel without the external installer, update job or support links.
$ErrorActionPreference = 'Stop'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA/Android/Sdk" }
$dir = "$HOME/.android/q04ti-shelf-release"
$key = "$dir/signing.p12"
$version = [regex]::Match((Get-Content "$PSScriptRoot/build.gradle" -Raw),"versionName '([0-9.]+)'").Groups[1].Value
if (!$version) {throw 'Missing release version'}
& "$PSScriptRoot/../android/gradlew.bat" -p $PSScriptRoot -PplayStore bundleRelease --max-workers=1
if ($LASTEXITCODE) {throw 'Bundle build failed'}
$bundle = "$PSScriptRoot/build/outputs/bundle/release/ShelfNative-release.aab"
$output = "$PSScriptRoot/build/Readvyn-$version.aab"
$password = Get-Content "$dir/signing.secret" | ConvertTo-SecureString
try {
 $env:SHELF_RELEASE_PASSWORD = [Net.NetworkCredential]::new('', $password).Password
 & jarsigner -keystore $key -storepass:env SHELF_RELEASE_PASSWORD -signedjar $output $bundle q04ti-shelf
 if ($LASTEXITCODE) {throw 'Signing failed'}
} finally { Remove-Item Env:SHELF_RELEASE_PASSWORD -ErrorAction SilentlyContinue }
& jarsigner -verify $output
if ($LASTEXITCODE) {throw 'Signature verification failed'}
Get-FileHash $output
