const { chromium } = require("playwright"),
  assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "msedge" });
  try {
    const p = await browser.newPage({
      viewport: { width: 405, height: 878 },
      hasTouch: true,
      isMobile: true,
    });
    const errors = [];
    p.on("pageerror", (e) => errors.push(e));
    p.setDefaultTimeout(3000);
    await p.goto(
      require("url").pathToFileURL(require("path").resolve("q04ti-shelf.html"))
        .href,
    );
    await p.evaluate(() => edit());
    await p.tap("select[name=status]");
    await p
      .getByRole("button", { name: "Currently reading", exact: true })
      .tap();
    assert.equal(
      await p.locator("select[name=status]").inputValue(),
      "Currently reading",
    );
    for (const type of ["date", "color"]) {
      const el = p.locator("dialog input[type=" + type + "]").first();
      await el.evaluate((n) => {
        for (let a = n.parentNode; a; a = a.parentNode)
          if (a.tagName === "DETAILS") a.open = true;
      });
      await el.tap();
      await p.screenshot({ path: "test-results/ui" + type + ".png" });
      if (type === "date")
        await p.getByRole("button", { name: "Today", exact: true }).tap();
      else await p.locator(".colors button").last().tap();
      assert(await el.inputValue());
    }
    await p.evaluate(() => {
      modal.close();
      go(1);
    });
    const unit = p.locator(".unit:has(.binding)").nth(5);
    const before = await unit.boundingBox();
    const rect = await unit.evaluate((n) => {
      n.click();
      document.querySelectorAll(".flight *").forEach((el) =>
        el.getAnimations().forEach((a) => {
          a.pause();
          a.currentTime = 0;
        }),
      );
      return document
        .querySelector(".flight .snapshot")
        .getBoundingClientRect()
        .toJSON();
    });
    for (const k of ["x", "y", "width", "height"])
      assert(
        Math.abs(rect[k] - before[k]) < 1,
        k + " " + rect[k] + " " + before[k],
      );
    assert.deepEqual(errors, []);
    console.log("Touch pickers and tilted spine alignment OK");
  } finally {
    await browser.close();
  }
})();
