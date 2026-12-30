const { chromium } = require("playwright"),
  assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "msedge" });
  try {
    const page = await browser.newPage({
      viewport: { width: 411, height: 891 },
    });
    const run = (f) => page.evaluate(f),
      errors = [];
    page.on("pageerror", (e) => {
      console.log(e);
      errors.push(e);
    });
    page.on("dialog", (d) => d.accept());
    await page.goto(
      require("url").pathToFileURL(require("path").resolve("q04ti-shelf.html"))
        .href,
    );
    await run(() => {
      document.documentElement.style.cssText = "--top:28px;--bottom:24px";
      go(1);
      viewBook("sample1", "sample1");
    });
    await page.waitForTimeout(300);
    await page.screenshot({ path: "test-results/ui3d.png" });
    await page.click("#backView");
    await page.waitForTimeout(240);
    await page.screenshot({ path: "test-results/uiback.png" });
    await run(() => {
      edit();
      $("[name=title]").value = "Sound and light";
      $("[name=author]").value = "Author";
      $("[name=total]").value = "312";
      $("[name=isbn]").value = "9780141439518";
    });
    for (const key of ["image", "spine", "back"]) {
      await page.click(".photoEditor .sw-" + key);
      await page.setInputFiles(
        "#gallery",
        "assets/" + (key === "back" ? "walnut" : "reading") + ".jpg",
      );
      await page.click("#keep");
      await page.click("#use");
      await page.click("dialog button.wide.primary");
    }
    await page.locator("#metadata button.primary").click();
    assert.deepEqual(
      await run(() => [
        book().title,
        book().author,
        book().total,
        !!book().image,
        !!book().spine,
        !!book().back,
      ]),
      ["Sound and light", "Author", 312, true, true, true],
    );
    await page.reload();
    await run(() => viewBook(db.books[0].id, db.books[0].id));
    assert.equal(await page.locator(".model img").count(), 3);
    await page.click("#backView");
    await page.waitForTimeout(5400);
    assert(await run(() => $(".model").style.transform.includes("180deg")));
    await run(() => {
      editPhotos(book());
      photoAction("back");
      $("#clearPhoto").click();
    });
    await page.click(".notice .accept");
    await page.waitForSelector(".triptych");
    await run(()=>{
      finishPhotos();
    });
    assert(
      await run(
        () =>
          !book().back &&
          book().image &&
          book().spine &&
          $(".back canvas") !== null,
      ),
    );
    assert.deepEqual(errors, []);
    console.log(
      "Front, spine, back photo capture pipeline, draft preservation, persistence, independent removal, barcode and stable 3D pose OK",
    );
  } finally {
    await browser.close();
  }
})();
