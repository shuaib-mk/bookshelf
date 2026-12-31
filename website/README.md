# Readvyn downloads

Use `website` as the Vercel root, with the Other preset. Node 22+ builds `public`. No API key is needed. A build can pull the two pinned releases from public GitHub. Existing deployments serve their own copies even if GitHub goes private.

To publish independently of GitHub, run `./website/package.ps1 -Standard path/to/Readvyn.apk -Lite path/to/Lite.apk -Notes "Release notes"` from the repo on Windows with Android SDK 36.0.0 and Node. This verifies both package IDs and signing certificates, updates the pinned versions, and creates the complete site in `website/public`. Deploy the contents of that folder as a static site, including both APKs. Keep the previous deployment until the replacement is ready.

Standard 0.4.37+ checks `https://readvyn.vercel.app/releases/standard.json`. Keep the domain and file names stable. Older clients need the GitHub bridge release or a manual update. The separate legacy Lite APK does not check this feed.
