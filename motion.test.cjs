const { chromium } = require("playwright"),
  assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "msedge" });
  try {
    const page = await browser.newPage({
      viewport: { width: 405, height: 878 },
    });
    const errors = [];
    page.on("pageerror", (e) => errors.push(e));
    await page.goto(
      require("url").pathToFileURL(require("path").resolve("q04ti-shelf.html"))
        .href,
    );
    await page.evaluate(() => go(0));
    await page.click(".hero .book");
    assert(
      await page.evaluate(
        () => $(".overview .book").getAnimations().length > 0,
      ),
    );
    await page.waitForTimeout(400);
    await page.evaluate(() => handleAndroidBack());
    assert(
      await page.evaluate(() => $(".hero .book").getAnimations().length > 0),
    );
    await page.waitForTimeout(460);
    await page.click(".hero .book");
    await page.waitForTimeout(410);
    await page.click(".overview .book");
    await page.waitForTimeout(400);
    await page
      .getByText("Read", { exact: true })
      .last()
      .click({ timeout: 2500 });
    await page.fill(
      "#manuscript",
      "The afternoon light fell through the tall windows. Across the room, a page turned. ".repeat(
        60,
      ),
    );
    await page.click("#startPaper");
    const r = await page.locator("#leaf").boundingBox();
    async function pull(start, end, up, name) {
      await page.mouse.move(
        r.x + start * r.width,
        r.y + r.height * (up ? 0.97 : 0.03),
      );
      await page.mouse.down();
      await page.mouse.move(
        r.x + end * r.width,
        r.y + r.height * (up ? 0.69 : 0.31),
        { steps: 6 },
      );
      await page.screenshot({ path: "test-results/ui" + name + ".png" });
      await page.mouse.up();
      await page.waitForTimeout(430);
    }
    await pull(0.96, 0.35, true, "corner");
    assert.equal(await page.evaluate(() => book().paperIndex), 1);
    await page.reload();
    await page.evaluate(() => openPaper(db.books.find((b) => b.paperText)));
    assert.match(await page.locator("#folioNumber").innerText(), /^2 /);
    await pull(0.04, 0.69, false, "reverse");
    assert.equal(
      await page.evaluate(() => db.books.find((b) => b.paperText).paperIndex),
      0,
    );
    await page.click("#showTools");
    await page.click("#nightLeaf");
    await page.locator("#point").press("ArrowRight");
    await page.screenshot({ path: "test-results/uioptions.png" });
    await page.click("#doneLeaf");
    assert.ok(
      await page.evaluate(
        () => db.readingStyle.point === 21 && db.readingStyle.night,
      ),
    );
    await page.evaluate(() => {
      modal.close();
      go(1);
    });
    await page.locator(".unit:has(.binding)").first().click();
    await page.waitForTimeout(420);
    await page.evaluate(() => handleAndroidBack());
    assert.equal(await page.locator("body > .flight").count(), 1);
    await page.waitForTimeout(450);
    assert.equal(await page.locator(".flight").count(), 0);
    assert.deepEqual(errors, []);
    console.log(
      "Home to details, 3D preview, diagonal turns in both directions and saved position OK",
    );
  } finally {
    await browser.close();
  }
})();
