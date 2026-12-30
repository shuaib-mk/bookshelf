# Readvyn for the web

The browser version shares books and artwork with Android. It keeps a separate library, so export a backup before clearing browser data.

## Run locally

From the repository root, with Node and Python installed:

```sh
npm ci
npm ci --prefix web --ignore-scripts
npm run preview
python -m http.server 8080 --bind 127.0.0.1 --directory web-preview
```

Open [localhost:8080](http://localhost:8080). For hosting, follow the [deployment guide](DEPLOY.md).

## Tests

Use Edge and Playwright WebKit. Run `node web/test.cjs` for the browser suite or `node web/test.cjs "iPad Mini"` for a tablet layout. The individual `*-test.cjs` scripts cover installation, reading, search and motion.

Search and scanning tests use sample data. Check the camera, sensors and offline storage on a real device. Browser fonts can change pagination, and PDF and EPUB have their own navigation.

Keep the preview private until the bundled material has been cleared for distribution.
