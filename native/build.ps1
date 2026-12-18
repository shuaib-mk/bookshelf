$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/Sdk"
& "$PSScriptRoot/../android/gradlew.bat" -p $PSScriptRoot assembleDebug *> "$PSScriptRoot/build.log"
if($LASTEXITCODE){Get-Content "$PSScriptRoot/build.log" -Tail 30; exit 1}
Copy-Item "$PSScriptRoot/build/outputs/apk/debug/ShelfNative-debug.apk" "$PSScriptRoot/../q04ti-Shelf-Native.apk"
