Readify web preview for Android and iOS browsers

Use web-preview/Shelf-web-preview.zip from npm run package:web. The GitHub source archive contains a legacy demo and is unsuitable for hosting.

Extract the entire ZIP directly into the HTTPS /shelf/ directory. Keep the trailing slash, file names and subdirectories. Serve index.html by default. Serve app.webmanifest as application/manifest+json, scripts including .mjs as text/javascript, gutenberg.tsv.gz as raw gzip bytes without Content-Encoding and barcode.wasm as application/wasm. Revalidate HTML and worker.js on every visit. Avoid redirects to HTML for asset requests.

Open /shelf/ online and use Install in the app menu or visit /shelf/install.html. On iPhone use Safari, Share, Add to Home Screen. Wait for offline readiness before disconnecting. Browser storage is separate from the Android app.

This is a private preview. No live deployment is included.
