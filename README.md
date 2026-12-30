# Readvyn

Your personal library with interactive shelves, page turns, notes and reading goals.

[Latest Android release](https://github.com/shuaib-mk/bookshelf/releases/latest) · [Play Store materials](Play-Store/README.md) · [Privacy](native/PRIVACY.md) · [Web deployment](web/DEPLOY.md)

Readvyn © 2026 q04ti. All rights reserved for original work. See the [personal-use license](LICENSE), [credits and third-party terms](native/src/main/assets/credits.txt), and [file inventory and review notes](licensing/README.md).

## Web preview

Run `npm run package:web` and use [the deployment instructions](web/DEPLOY.md). The root HTML demo is obsolete.

## Signed Android releases

Download the release APK from [GitHub Releases](https://github.com/shuaib-mk/bookshelf/releases/latest). Requires Android 8.0 or later. Install the signed APK over your existing Standard release to keep your library.

If you have the debug preview, export your library in Settings and verify the backup outside the app before uninstalling. Preserve any separate local files too. Android requires a one-time uninstall because the signing certificate changed. Install the release and use Import library in Settings.

On the original Windows signing account, run `./native/release.ps1` with JDK 17 and Android SDK Build Tools 36.0.0. The script builds the release variant, runs the debug unit test suite, signs and verifies `Readvyn-release.apk`. Keep the original PKCS12 key and its password backed up securely outside Git. The local encrypted password file is tied to the Windows account. Never generate a replacement key for updates.

## Native Android

Readvyn uses Kotlin, Compose, Android Canvas and SQLite. Run ./native/build.ps1 for Readvyn-debug.apk. The debug build uses the same application ID as the signed release. Use a separate QA build for testing on a device that has a personal library.

The GitHub release for 0.4.28 retains the previous tag prefix and a duplicate APK filename so older installations can discover the update. Both APK files are identical. For future releases use readvyn-v followed by the version, Readvyn-VERSION.apk and SHA256SUMS.txt.

## Original Android 0.3.0
The original app uses React Native with an embedded WebView for the interface. Android handles storage, camera capture and system UI.


This ARM64 build draws behind visible system bars and respects the safe areas. The Android Back gesture closes the camera, dialogs and edit mode before leaving Library. The pencil opens edit mode, the list icon switches views and the overflow menu contains collections, room customization and image sharing.

The monochrome design uses the supplied q04ti Text font with system sans for controls. Shelf, reading-room and sample-cover artwork is bundled locally. Book covers and spines retain their colors. Tap a shelf book to rotate it. Photos lets you set the front, spine and back separately. Front covers can also be looked up by ISBN or title.

Tap Read in the 3D view to paste or import UTF-8 plain text (up to one million characters). While reading, the system bars hide. Drag inward from either edge or corner to turn. Tap the center for navigation and text controls. Tap Aa for font size, line spacing, margins and light or dark paper. Back restores the system bars. This position is separate from physical page progress. The text is saved with the book and included in library backups and configured sync.

The isolated QA build uses a separate application ID and a disposable library. Run `./build-android.ps1 -QA` for that build and `./build-android.ps1` for the regular app. The test harness is included only in the isolated build. Never clear the regular app's storage during testing.

The A54 QA build exercised a live ISBN lookup, navigation, 100 synthetic spines, stacking and splitting, face-out, decorations, 3D controls, undo, a synthetic spine scan, notes, goal changes, rereads, collections, duplicate CSV import and timer recovery across a force-stop. See Android-QA.png. Physical camera accuracy, background notifications, real launcher widget placement, sustained rendering speed and live cloud sync remain unverified.

Install **Readvyn-0.4.30.apk** on Android. The standalone HTML is a development preview. Run `npm ci` and `npm run preview` to regenerate it. The generated page and the mobile app use the same reading interface. The source template index.html needs the build step.

## Getting started

- Library opens with eight sample classics. Settings → Remove samples clears unmodified examples. Back up first if you have started reading any of them.
- Use Add book for catalogue search, manual entry or photos. The native app also reads EAN-13 book barcodes. Catalogue results depend on connectivity and provider limits.
- Choose Library → Edit. Select two to six books to stack, or select a stack and press Stack / split. Drag items between rows. Outside edit mode, tap a stack to reorder or separate individual books. Collections → Books controls membership. Remove hides an item on the active shelf. Collections can restore hidden items. Delete in Details removes the book and its notes and history.
- A timer saves duration when stopped. Save session adds the final page. A countdown uses wall time and checks the deadline on resume.
- Settings exports JSON for full backup, CSV for a book list, or Markdown for notes. Restore replaces the library. Only restore your own trusted backups. Browser storage belongs to the browser and file location and has a small quota. Use JSON to move between mobile and browser. Backups can include private notes, loan details and pictures.

## Development

The native shell runs Expo and React Native WebView with a SQLite state snapshot. The standalone version uses localStorage. The shelf uses DOM elements and CSS 3D transforms. The scanner uses canvas edge gradients and a projective transform. The app stores images as data URLs when available. Remote covers can fail to cache if providers restrict access.

Run `npm test` with Microsoft Edge installed. The tests use disposable browser contexts. Run `npm start` for Metro with a custom native build. Native modules require more than the stock Expo Go client. On this Windows machine `./build-android.ps1` generates the Android project and a local release-mode APK with the development signing key. Never publish that key or use it for a store release. Regenerate native projects after changing native plugin configuration.

## Optional sync

Create a private Supabase project, run supabase.sql in its SQL editor, and enable email authentication. In Settings → Cloud sync enter the project URL and **publishable** key. Never enter a service-role key. Signing in merges the local library with that account. Disconnecting leaves local data intact. Use a separate browser profile for another account. Tokens stay in memory. Sign in again after restarting or when the token expires.

The SQL restricts records to their owner. Each book, note, session and shelf layout has a separate timestamp. Deletions retain a tombstone. The newest device timestamp wins, so keep device clocks synchronized. Images travel inline. Timers remain device-local. Sync is experimental and needs a live two-device test before use with irreplaceable data.

## Verification and remaining scope

| Area | Evidence and limitations |
| --- | --- |
| Library | Edge tests cover entry, two catalogue fixtures, 100 synthetic spines, variable widths, cross-row dragging, stacking, decor, collections and reload. Real catalogue availability and sustained 60 fps remain unverified. Content visibility skips offscreen painting, without full virtualization. |
| 3D and scans | Tests cover spin control, remove and undo, synthetic high-contrast edge detection, warp and persisted image. Test real photos and gestures on each device. No automatic background removal. |
| Reading | Tests cover a timed pause and resume across reload, closing the logging prompt, notes, progress and independent rereads. Ambience is synthesized. Literary clock coverage is limited. Native background audio controls and full clock dataset remain open. |
| Statistics | Includes calendar, streaks, goals, format breakdown, achievements and Wrapped cards. Review cards are downloadable images. No hosted public shelf pages. |
| Imports | Tests cover Goodreads duplicates and JSON restore. Other inputs include Kindle text and generic CSV with supported headers. Dedicated Apple Books, WeRead and DiMo export formats need sample files and verification. |
| Devices | Android widget providers and timer notifications need physical-device checks. |
| Services | Local conflict handling tested. No hosted service, Google identity provider setup, separate cloud asset storage or production AI backend. Companion recommendations use local rankings. Discussion requires browser LanguageModel support. |
| Visuals | Eight original vector ornament families with 64 variations each. Furniture, fully modeled 3D rooms and exact motion parity remain open. |

### Build from GitHub

Open Actions → Signed Android APK → Run workflow on main. Download the signed-apk artifact from the completed run. The signing job runs separately from the build and checks the original certificate before uploading the APK. It uses SHELF_KEYSTORE_BASE64 and SHELF_RELEASE_PASSWORD. Anyone able to change repository workflows may be able to use these secrets. Only grant write access to trusted collaborators and tools.
