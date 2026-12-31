param(
 [string]$Standard="$PSScriptRoot/../Readvyn-release.apk",
 [string]$Lite="$PSScriptRoot/../q04ti-Shelf-Lite-release.apk",
 [string]$Notes
)
$ErrorActionPreference='Stop'
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{"$env:LOCALAPPDATA/Android/Sdk"}
$tools="$sdk/build-tools/36.0.0"
$config=Get-Content "$PSScriptRoot/versions.json" -Raw | ConvertFrom-Json
$packages="$PSScriptRoot/packages"
New-Item -ItemType Directory -Force $packages | Out-Null
function Add-Edition([string]$file,[string]$suffix,[string]$label){
 $info=& "$tools/aapt.exe" dump badging $file | Select-Object -First 1
 $package=[Regex]::Escape("app.q04ti.shelf.compose$suffix")
 if($info -notmatch "^package: name='$package' .*versionName='([0-9]+\.[0-9]+\.[0-9]+)(?:-lite)?'"){throw "Wrong edition or version in $file"}
 $version=$Matches[1]
 $cert=& "$tools/apksigner.bat" verify --print-certs $file
 if($LASTEXITCODE -or !($cert -match 'certificate SHA-256 digest: a609873cb76d0e7a10b33ed3e8de5e8b37185cb8d9705f8b1ad168077ceb7a56')){throw "Unexpected signing key in $file"}
 Copy-Item $file "$packages/Readvyn-$label$version.apk" -Force
 return $version
}
$next=Add-Edition $Standard '' ''
if([version]$next -lt [version]$config.standard){throw 'Standard version went backwards'}
if($next -ne $config.standard -and !$Notes){throw 'Include -Notes for a new release'}
$config.standard=$next
$config.lite=Add-Edition $Lite '.lite' 'Lite-'
$config.standardHash=(Get-FileHash $Standard).Hash.ToLower()
$config.liteHash=(Get-FileHash $Lite).Hash.ToLower()
if($Notes){$config.notes=$Notes}
[IO.File]::WriteAllText("$PSScriptRoot/versions.json",($config|ConvertTo-Json))
Copy-Item "$PSScriptRoot/../native/PRIVACY.md" "$PSScriptRoot/privacy.txt"
node "$PSScriptRoot/build.mjs"
if($LASTEXITCODE){throw 'Website build failed'}
