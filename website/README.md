# Readvyn downloads

The full repository build also verifies and publishes the starter texts under `/classics/`. For a standalone deployment with both APKs and the texts, use the matching site ZIP from the release. Deploy its contents at the site root.

Use `website` as the Vercel root, with the Other preset. Node 22+ builds `public`. No API key is needed. A build can pull the two pinned releases from public GitHub. Existing deployments serve their own copies even if GitHub goes private.

To publish independently of GitHub, run `./website/package.ps1 -Standard path/to/Readvyn.apk -Lite path/to/Lite.apk -Notes "Release notes"` from the repo on Windows with Android SDK 36.0.0 and Node. This verifies both package IDs and signing certificates, updates the pinned versions, and creates the complete site in `website/public`. Deploy the contents of that folder as a static site, including both APKs. Keep the previous deployment until the replacement is ready.

Standard 0.4.37+ checks `https://readvyn.vercel.app/releases/standard.json`. Keep the domain and file names stable. Older clients need the GitHub bridge release or a manual update. Lite 0.4.38+ uses the separate lite.json feed. Publish SHA256SUMS.txt and SHA256SUMS-Lite.txt as single-line files on GitHub, one per APK.

## Shelf extras

From the repo root, install Pillow and run either command with your own image path.

```sh
python website/add-extra.py decor bronze-fox "Bronze fox" fox.png
python website/add-extra.py finish maple "Maple" maple.jpg
node website/build.mjs
```

Use a transparent cutout for decor or a single empty row for a finish. The script prepares both WebP sizes and updates the catalog hash. Pass `--replace` to update an existing ID. Commit website/extras and deploy website/public. Reopen Shelf extras in the app to refresh the list. New behaviors require an app update.
## Automatic releases

In GitHub Settings → Secrets and variables → Actions, add three repository secrets for the existing project serving readvyn.vercel.app.

- `VERCEL_TOKEN` — a Vercel access token scoped to the team owning the project
- `VERCEL_ORG_ID` — the team ID (or account ID for a personal project)
- `VERCEL_PROJECT_ID` — the existing project ID

Run **Actions → Readvyn website → Run workflow** on main once. Leave the verification-only box unchecked to deploy. The workflow publishes the prebuilt site directly, so disable competing automatic Git deployments on this project.

Publish stable GitHub releases tagged `readvyn-vX.Y.Z` with both signed `Readvyn-X.Y.Z.apk` and `Readvyn-Lite-X.Y.Z.apk`. Upload both before publishing the draft. The workflow checks the package names, versions and signing key, builds the site from main, then checks both public feeds. Use the manual run to retry a failed upload or refresh site content. Releases created by another workflow using GITHUB_TOKEN require an explicit workflow dispatch.
