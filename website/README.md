# Readvyn downloads

Use `website` as the Vercel root, with the Other preset. Node 22+ builds `public`. No API key is needed. A build can pull the two pinned releases from public GitHub. Existing deployments serve their own copies even if GitHub goes private.

To publish independently of GitHub, run `./website/package.ps1 -Standard path/to/Readvyn.apk -Lite path/to/Lite.apk -Notes "Release notes"` from the repo on Windows with Android SDK 36.0.0 and Node. This verifies both package IDs and signing certificates, updates the pinned versions, and creates the complete site in `website/public`. Deploy the contents of that folder as a static site, including both APKs. Keep the previous deployment until the replacement is ready.

Standard 0.4.37+ checks `https://readvyn.vercel.app/releases/standard.json`. Keep the domain and file names stable. Older clients need the GitHub bridge release or a manual update. Lite 0.4.38+ uses the separate lite.json feed. Publish SHA256SUMS.txt and SHA256SUMS-Lite.txt as single-line files on GitHub, one per APK.

## Shelf extras

Add a WebP named after its ID (lowercase letters, digits and hyphens) and a matching ID-preview.webp to extras/. Keep the full image under 2 MB and 2048 pixels per side, the preview under 64 KB and 320 pixels per side. Use a transparent cutout for decor or a single empty row for a finish. Add the ID, name, type (decor or finish) and lowercase SHA-256 of the full file to extras/catalog.json. Run node website/build.mjs and deploy public/. Existing apps can then fetch the new artwork. New behaviors require an app update.
