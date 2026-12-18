const fs = require("fs");
const update = (path, fn) =>
  fs.writeFileSync(path, fn(fs.readFileSync(path, "utf8")));
update("android/app/src/main/java/app/q04ti/shelf/MainActivity.kt", (s) =>
  s
    .replace(
      /  private fun (?:immersiveShelf|edgeShelf)\(\)[\s\S]*?(?=  override fun onCreate)/,
      "",
    )
    .replace(/\n    (?:immersiveShelf|edgeShelf)\(\)/g, "")
    .replace("super.onCreate(null)", "super.onCreate(null)\n    edgeShelf()")
    .replace(
      "  override fun onCreate",
      `
  private fun edgeShelf() {
    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = android.graphics.Color.TRANSPARENT
    window.navigationBarColor = android.graphics.Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= 29) {
      window.isNavigationBarContrastEnforced = false
      window.isStatusBarContrastEnforced = false
    }
    val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
    bars.isAppearanceLightStatusBars = false
    bars.isAppearanceLightNavigationBars = false
    bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
  }
  override fun onCreate`,
    ),
);
update("android/app/build.gradle", (s) =>
  s
    .replace(/versionCode [0-9]+/, "versionCode 3")
    .replace(/versionName ['"][^'"]+['"]/, "versionName '0.3.0'"),
);
update("android/app/build.gradle", (s) =>
  s.includes("SHELF_QA")
    ? s
    : s.replace(
        "defaultConfig {",
        'defaultConfig {\n        if (System.getenv("SHELF_QA") == "1") applicationIdSuffix ".isolated"',
      ),
);
update("android/app/src/main/res/values/strings.xml", (s) =>
  s.replace(
    /<string name="app_name">[^<]*<\/string>/,
    '<string name="app_name">' +
      (process.env.SHELF_QA === "1" ? "Shelf QA" : "q04ti Shelf") +
      "</string>",
  ),
);

// Monochrome launcher artwork and splash background
fs.writeFileSync(
  "android/app/src/main/res/drawable/shelf_mark.xml",
  `<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
<path android:fillColor="#141414" android:pathData="M0,0H108V108H0Z"/>
<path android:fillColor="#EEEEEE" android:pathData="M24,28L40,30L54,36L68,30L84,28V73L69,75L54,81L39,75L24,73Z"/>
<path android:fillColor="#141414" android:pathData="M28,33L40,35L52,40V75L40,70L28,68Z M80,33L68,35L56,40V75L68,70L80,68Z"/>
<path android:fillColor="#EEEEEE" android:pathData="M64,34L72,32V55L68,51L64,56Z"/>
</vector>`,
);
update("android/app/src/main/AndroidManifest.xml", (s) =>
  s
    .replaceAll("@mipmap/ic_launcher_round", "@drawable/shelf_mark")
    .replaceAll("@mipmap/ic_launcher", "@drawable/shelf_mark"),
);
update("android/app/src/main/res/values/colors.xml", (s) =>
  s.replace(/(<color name="splashscreen_background">)[^<]+/, "$1#141414"),
);
const androidSource = "android/app/src/main/java/app/q04ti/shelf/";
fs.copyFileSync("ReaderWindow.kt", androidSource + "ReaderWindow.kt");
update(androidSource + "MainApplication.kt", s =>
  s.includes("add(ReaderWindowPackage())") ? s :
  s.replace("PackageList(this).packages.apply {", "PackageList(this).packages.apply {\n          add(ReaderWindowPackage())"));
