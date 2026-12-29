# Readvyn rights and credits

[Readvyn license](../LICENSE) · [App credits](../native/src/main/assets/credits.txt) · [Books and covers](../Archive-sources.md) · [Sound sources](../native/SOUNDS.md) · [npm inventory](npm.tsv) · [File coverage](files.tsv)

© 2026 q04ti. Original Readvyn work is reserved under the personal-use license. The file inventory identifies the applicable notice or review route for each tracked path. It is not proof of ownership. Embedded third-party material keeps its own terms, including in screenshots, promotional images and generated builds.

## Items to verify before distribution

- q04ti Text Regular 11.4 lists q04ti and declares Apache 2.0. The custom OpenType metadata entry Q04T covers the application only. Keep source and permission records with the project.
- Confirm origin and redistribution rights for individual drawings, photographs, decor, patterns, textures, support artwork, icon art and promotional composites. The repository does not establish a grant for each source.
- Check individual edition notices, cover rights and Project Gutenberg terms in the intended territories. The texts and source links are preserved. See https://www.gutenberg.org/policy/permission.html.
- The Gradle wrapper is governed by its upstream terms at https://github.com/gradle/gradle/blob/master/LICENSE. npm.tsv reports lockfile metadata, including tooling. Check upstream for missing terms and before shipping any additional dependency. Android runtime entries include transitive libraries and may include code removed by shrinking.
- CameraX includes libyuv (https://chromium.googlesource.com/libyuv/libyuv/+/refs/heads/main/LICENSE). The web barcode wrapper credits Zint (https://github.com/zint/zint/blob/master/backend/zint.h). The local notice files preserve those upstream texts.

## Refresh notices

From the repository root, install the locked Node dependencies in the root and web folders. Run android/gradlew -p native -I ../licensing/runtime.gradle licenseList and then python licensing/generate.py. Review dependency changes and upstream notices before committing. The generator reads local dependency metadata and does not write local cache paths into the shipped notices. After changing LICENSE run python licensing/font_notice.py with fontTools installed to refresh the application notice on both copies. Rebuild the Android and web versions.
