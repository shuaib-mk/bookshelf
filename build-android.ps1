param([switch]$QA)
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/Sdk"
$env:SHELF_QA=if($QA){'1'}else{'0'}
$env:NODE_ENV="production"
node build.cjs
if (!(Test-Path android/gradlew.bat)) { .\node_modules\.bin\expo.cmd prebuild -p android --no-install }
if ($LASTEXITCODE) {exit $LASTEXITCODE}
$gradle = Get-Content android/app/build.gradle -Raw
if (!$gradle.Contains("CMAKE_OBJECT_PATH_MAX")) {
  $gradle = $gradle.Replace('defaultConfig {','defaultConfig {
        externalNativeBuild {
            cmake {
                arguments "-DCMAKE_OBJECT_PATH_MAX=220", "-DCMAKE_JOB_POOLS=compilepool=2", "-DCMAKE_JOB_POOL_COMPILE=compilepool"
            }
        }').Replace('react {','react {
    extraPackagerArgs = ["--max-workers", "2"]')
}
if (!$gradle.Contains("q04tiCxx")) {
  $gradle.Replace('CMAKE_OBJECT_PATH_MAX=220','CMAKE_OBJECT_PATH_MAX=250').Replace('defaultConfig {','externalNativeBuild { cmake { buildStagingDirectory file(System.getProperty("user.home") + "/q04tiCxx") } }
    defaultConfig {') | Set-Content android/app/build.gradle
}
node native-config.cjs
if ($LASTEXITCODE) {exit $LASTEXITCODE}
Push-Location android
try { .\gradlew.bat :app:assembleRelease "-PreactNativeArchitectures=arm64-v8a" "-Pandroid.enableMinifyInReleaseBuilds=false" "-Pandroid.enableShrinkResourcesInReleaseBuilds=false" --max-workers=2 -x lintVitalRelease *> ../android-build.log } finally {Pop-Location}
if ($LASTEXITCODE) {exit $LASTEXITCODE}
$file=if($QA){'test-results/isolated.apk'}else{'Readvyn-legacy.apk'}
Copy-Item -LiteralPath android/app/build/outputs/apk/release/app-release.apk -Destination $file
