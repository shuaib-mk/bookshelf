# Readvyn on Google Play

Prepared for 0.4.28 (65). No Play Console submission has been made.

## Listing

Use Title.txt, Short-description.txt, Full-description.txt and Release-notes.txt for English (US). Suggested category: Books & Reference. Icon.png is the 512 × 512 store icon. Feature-graphic.png is the 1024 × 500 banner. Upload the eight 1080 × 1920 images in Phone in numeric order. Preview.jpg is the contact sheet. Alt-text.txt describes the images.

## Signed Android App Bundle

The signed AAB is attached to the [GitHub release](https://github.com/shuaib-mk/bookshelf/releases/tag/readify-v0.4.28). To rebuild locally on the signing account run ./native/play-release.ps1 with JDK 17 and SDK 36. This command only creates and verifies a local file. Use the AAB for Play and the APK for direct distribution. The Play build excludes the external installer permission, APK update activity, background update job, and donation prompts.

Keep app.q04ti.shelf.compose and use the existing app signing key for Play App Signing if existing direct installs should accept Play updates. An upload key alone does not determine the certificate users receive. Keep private keys outside the repository. Test a real upgrade through an internal track before rollout.

## Console review

- Provide the developer support email, contact details and a public privacy policy URL. [Privacy policy](../native/PRIVACY.md) describes storage, deletion, camera access, notifications, online providers and optional sync.
- Complete the content rating, target audience, app access and ads forms. The core local reader needs no login. Optional sync needs a user-configured Supabase project.
- Review Data safety against the shipped app and configured services. Consider searches, ISBNs, book identifiers, remote images and network metadata. Optional sync sends authentication data, library records, reading text, notes and artwork to the configured provider. Local camera processing and locally stored files are distinct from uploaded records. Verify account deletion and retention for any hosted service before enabling it.
- Review the [asset inventory](../licensing/README.md), edition terms, artwork permissions and brand clearance for intended countries. Check store screenshots against the final build.
- Test the Play build on small phones, tablets, older Android versions and current devices. Verify backups, imports, offline reading, widgets and notifications. Complete applicable testing and review steps in Play Console.
