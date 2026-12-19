# Shelf web preview

The website uses the existing web reader and a separate build on branch codex/ios-web. The Android reference is native commit 8eacf44. The web build reads its 50 editions, cover images, sound cues and Studio artwork. The private Android build has its own storage and remains installed separately.

## Run locally

Use the locked Node dependencies, Edge and Playwright WebKit. Run these commands from the project root.

    node web/build.cjs
    node web/editions.cjs
    node web/inspection-test.cjs
    node web/install-test.cjs
    node web/cover-test.cjs
    node web/mesh-test.cjs
    node web/test.cjs
    node web/test.cjs "iPad Mini"
    node web/test.cjs "Pixel 5"
    node web/screens.cjs
    python -m http.server 8080 --bind 127.0.0.1 --directory web-preview

The deployment root contains index.html and reader.html. Serve the extracted site over HTTPS, with application/wasm for barcode.wasm. Run `npm run package:web` to generate the [deployment ZIP](DEPLOY.md). Install from the app menu or install.html and launch once online. The worker caches about 65 MB before offline use. Browser storage is per origin and may be evicted. The public name is undecided. Keep the preview private until font, cover, audio and edition rights are reviewed.

## Comparison with the native app

The first row of the comparison sheets uses older Android screenshots where available. The next two rows show Chromium and WebKit. Dates, data, device proportions, bars and versions differ. These images support manual inspection and cannot establish a pixel match.

| Area and native files | Web implementation | Remaining limitations |
| --- | --- | --- |
| MainActivity, Interface, FirstShelf | Five tabs, floating selector, personalized dashboard, compact goal, launch preferences | Startup timing, Android splash behavior and navigation gestures differ |
| Arrangement, Room, ShelfPhoto | Size and contact equations, alternating and split leans, straighten, arrange, stack, collections, shelf photo crop, wood tint, brightness | CSS shelf layout rounds differently. Photo crops are saved rasterized |
| BookArt, Jackets, BindingBench, Inspect | Weighted rotation, pinch to binding, landscape controls, face photos, live thickness, finish controls, material, edge wear and restoration | Different compositing, type and material rendering |
| Handling, BookEntrance, Overlays | Timed flights, return, weighted pull, sounds, neighboring page opening, motion preferences | Browser frame pacing, vibration and interruption timing need physical testing |
| Objects, FloatingDecor, Instruments, Light | 17 Studio cutouts, drag return, tilt highlight, analog clock, hourglass timer | WebGL relief on supported devices and a spinning map from the native geography file. Flat fallback where WebGL is unavailable. No measured ambient lux |
| Reader, PrintLayout, Typesetting, PaperStock | Stable text offsets, headings, contents columns, four stocks, adjustable layout and night paper | Canvas uses browser font metrics. Line breaks and page counts differ |
| PageShader, Spread, SpreadMesh, EdgeLeaves | Cylindrical fold, pinch, two-page spread, gutter and edge browsing | Canvas strips approximate the shader. Synthetic tests use the spread button, not physical multitouch |
| PaperTools, ReadingDesk, Memory | Highlight, pen, sticky notes, thread, erase, undo, page-linked journal and corner folds | Reflow anchoring needs more testing on complex scripts. Older freehand marks without stored excerpts require their source text in memory |
| Explore, Gravity | Year rooms, pinchable floor plan, 3D Museum, snapshot playback, gravity with Scatter and anthology | History is bounded by local storage. Anthology includes journal notes, marked excerpts, sticky notes and closing letters |
| ArchiveSearch, Camera, Scan | Search, catalog entries, text download, photo capture, offline ISBN decoding | Live downloads depend on cross-origin access. Camera and permissions need device tests |
| Panels, Details, Library, Insights, Clock | Catalog, logs, ratings, monthly stats, goals, notes, session timer and ambience | Native dialogs, date pickers, sharing and background timers differ |
| Transfer, Storage, Cloud | Existing web exports, imports, optional cloud sync, local storage and IndexedDB | Browser and native databases are separate. Web JSON backups include downloaded text and snapshots. Older backups cannot recreate missing offline downloads. Cloud round trips unverified |
| AndroidTools | Browser installation, app icon, foreground timer | Native launcher widgets and Android background services are unavailable in this web build |

## Verification boundaries

The offline browser suite stops its HTTP server before reader tests. Search and download tests use a fixture. The ISBN test generates a barcode image. The edition test checks text length, heading detection, contents, cover presence and ordered offsets across all 50 books. The cover test checks for flat rendered faces. It cannot verify artistic fidelity.

Production sign-off still needs installed-app checks on a real Android phone, iPhone and iPad, network and storage pressure, interrupted downloads, live camera, sensors, audio, accessibility, large-library memory and frame timing.
