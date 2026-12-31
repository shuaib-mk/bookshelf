# Building Readvyn

The Android app lives in [native](../native). Use JDK 17, Android SDK 36 and Build Tools 36.0.0. Run these commands from the repository root in PowerShell.

```powershell
./android/gradlew.bat -p native -PshelfQa -PspreadSnapshots assembleDebug testDebugUnitTest
```

This builds a separate test app with its own library and runs the reader render tests. The regular debug build (`./native/build.ps1`) shares the release package ID. Back up your library and local files before switching signing keys, since Android may require an uninstall.

## Releases

Run **Signed Android APK** in GitHub Actions on main, or run `./native/release.ps1` on the original Windows signing account. Keep the original signing key and password backed up outside Git. The encrypted password file is tied to that account.

Use a tag like `readvyn-v0.4.38` and attach `Readvyn-0.4.38.apk` and `SHA256SUMS.txt`. The [Play Store build](../Play-Store/README.md) uses a separate bundle.

## Older builds

The Expo project at the repository root predates the Kotlin app. Run `npm ci` and `npm test` with Edge installed to check it. Use `npm start` with a custom native build. The old `build-android.ps1` uses a development key.

For experimental sync in that version, run [supabase.sql](../supabase.sql), enable email sign-in and enter the project URL and publishable key in Cloud sync. Never use a service-role key. Signing in merges local data. The latest timestamp wins, so back up first.

### Lite

Run `python native/lite.py` with Pillow installed before building with `-PliteEdition`. This creates a separate resource tree under native/build, retains all books, and recompresses the illustrations. Copy the Standard APK out of the build directory first. Sign both editions with the existing release key. The new Lite uses the same version as Standard and keeps the old Lite package ID. Android compares version codes (75 replaces 1).
