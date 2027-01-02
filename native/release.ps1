param([switch]$CreateKey, [switch]$Candidate, [switch]$Lite)
$ErrorActionPreference = 'Stop'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA/Android/Sdk" }
$tools = "$env:ANDROID_HOME/build-tools/36.0.0"
$dir = "$HOME/.android/q04ti-shelf-release"
$key = "$dir/signing.p12"
$secret = "$dir/signing.secret"
$aliasName = 'q04ti-shelf'
$name = 'Readvyn'
$editionArgs = @('-PcompactDecor')
if ($Lite) {
    $name = 'Readvyn-Lite'
    & python "$PSScriptRoot/lite.py"
    if ($LASTEXITCODE) { throw 'Lite asset preparation failed' }
    $editionArgs += '-PliteEdition'
}
$apk = "$PSScriptRoot/../$name-release.apk"
if ($Candidate) { $apk = "$PSScriptRoot/build/$name-candidate.apk" }
$unsigned = "$PSScriptRoot/build/outputs/apk/release/ShelfNative-release-unsigned.apk"
& "$PSScriptRoot/../android/gradlew.bat" -p $PSScriptRoot assembleRelease testDebugUnitTest @editionArgs
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }
if ($CreateKey) {
    if (Test-Path $dir) { throw 'Signing directory already exists. Never overwrite the release key.' }
    New-Item -ItemType Directory -Path $dir | Out-Null
    $bytes = New-Object byte[] 36
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -Encoding ascii $secret
    [Array]::Clear($bytes,0,$bytes.Length)
}
$password = Get-Content $secret | ConvertTo-SecureString
try {
    $env:SHELF_RELEASE_PASSWORD = [Net.NetworkCredential]::new('', $password).Password
    if ($CreateKey) {
        & "$env:JAVA_HOME/bin/keytool.exe" -genkeypair -storetype PKCS12 -keystore $key -storepass:env SHELF_RELEASE_PASSWORD -alias $aliasName -keyalg RSA -keysize 4096 -validity 15000 -dname 'CN=Readvyn'
        if ($LASTEXITCODE -ne 0) { throw 'Key creation failed' }
    }
    & "$tools/apksigner.bat" sign --ks $key --ks-key-alias $aliasName --ks-pass env:SHELF_RELEASE_PASSWORD --out $apk $unsigned
    if ($LASTEXITCODE -ne 0) { throw 'Signing failed' }
} finally {
    Remove-Item Env:SHELF_RELEASE_PASSWORD -ErrorAction SilentlyContinue
    $password.Dispose()
}
& "$tools/apksigner.bat" verify --verbose --print-certs $apk
if ($LASTEXITCODE -ne 0) { throw 'Verification failed' }
Get-FileHash $apk
