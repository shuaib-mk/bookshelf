const { chromium } = require("playwright"),
  assert = require("node:assert/strict");
(async () => {
  let browser = await chromium.launch({ channel: "msedge" });
  try {
    let p = await browser.newPage({ viewport: { width: 390, height: 844 } }),
      errors = [];
    p.on("pageerror", (e) => {
      console.error(e);
      errors.push(e);
    });
    p.on("dialog", (d) => d.accept());
    await p.addInitScript(() => new MutationObserver(() => document.querySelector('dialog.notice[open] .accept')?.click()).observe(document,{subtree:true,childList:true}));
    await p.goto(
      require("url").pathToFileURL(require("path").resolve("q04ti-shelf.html"))
        .href,
    );
    let run = (f) => p.evaluate(f),
      click = (s) =>
        p.getByText(s, { exact: true }).first().click({ timeout: 2500 });
    await run(() => {
      for (let i = 0; i < 5; i++) go(i);
      go(1);
    });
    await p.locator("header button").last().click();
    await p.fill("[name=title]", "Test Book");
    await p.fill("[name=total]", "200");
    await click("Save book");
    await p.reload();
    assert.equal(await run(() => db.books.length), 9);
    console.log("Navigation, add, persistence OK");
    await run(() => {
      go(1);
      toggleEdit();
      selected = db.books.slice(0, 4).map((b) => b.id);
      arrange("stack");
    });
    assert.equal(await p.locator(".flat").count(), 4);
    await p.reload();
    await run(() => {
      toggleEdit();
      selected = [layout().items.find((x) => x.ids?.length === 4).key];
      arrange("stack");
      toggleEdit();
    });
    await p.locator(".binding").first().click();
    await click("Spine");
    await click("Remove");
    await click("Undo");
    console.log("Stack, reload, split, 3D controls and undo OK");
    await run(async () => {
      current = db.books[0].id;
      go(2);
      start();
    });
    await p.waitForTimeout(1050);
    await p.reload();
    await run(() => {
      go(2);
      pause();
      pause();
      logEntry(true);
    });
    await p.fill("[name=page]", "200");
    await click("Save session");
    await run(() => {
      go(3);
      addNote();
    });
    await p.fill("textarea", "Testing");
    await click("Save entry");
    await run(() =>
      importFile(
        new File(
          ["Title,Author,Exclusive Shelf\nABC,A,read\nABC,A,read"],
          "test.csv",
        ),
      ),
    );
    await p.reload();
    assert.deepEqual(
      await run(() => [
        db.notes.length,
        db.logs[0].done,
        db.logs[0].pages,
        db.logs[0].seconds >= 1,
        db.books.length,
        db.books.at(-1).status,
      ]),
      [1, true, 200, true, 10, "Finished"],
    );
    console.log("Timer restore, finish, notes and duplicate CSV OK");
    await run(() => {
      go(4);
      wrapped(0);
      go(1);
      manage();
      changeShelf(-1, "Favorites");
      membership(db.books[0].id, db.collections.indexOf("Favorites"), true);
      modal.close();
      filter = "Favorites";
      render();
    });
    assert.equal(await p.locator(".binding").count(), 1);
    await run(() => {
      filter = "";
      go(1);
      startScan("spine", db.books[0]);
      let c = canvas(400, 600),
        x = c.getContext("2d");
      x.fillStyle = "#fff";
      x.fillRect(0, 0, 400, 600);
      x.fillStyle = "#c30000";
      x.fillRect(151, 45, 100, 510);
      take(c, 400, 600);
    });
    await click("Keep");
    assert(
      await run(
        () => $("#result canvas").height > 4 * $("#result canvas").width,
      ),
    );
    await click("Use spine");
    assert(await run(() => $(".side img").src.startsWith("data:image/")));
    await p.reload();
    assert(await run(() => !!$(".binding img")));
    console.log(
      "Collection, stats, synthetic spine recognition and persisted 3D texture OK",
    );
    await run(() => {
      go(1);
      toggleEdit();
      for (let d of ["🌷", "🌻", "🌼"]) arrange("decor", d);
    });
    // Wait for the bundled typeface and post-reload layout before measuring touch points.
    await p.evaluate(async () => {
      await document.fonts.ready;
      await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
    });
    await p.locator(".editing .unit").first().click({trial:true});
    let before = await run(() => layout().items.map((i) => i.key));
    let source = await p.locator(".unit").first().boundingBox(),
      target = await p
        .locator(".shelf")
        .nth(1)
        .locator(".unit")
        .first()
        .boundingBox();
    await p.mouse.move(source.x + source.width/2, source.y + source.height/2);
    await p.mouse.down();
    await p.mouse.move(target.x + target.width/2, target.y + target.height/2, { steps: 4 });
    await p.mouse.up();
    assert.notEqual(await run(() => layout().items[0].key), before[0]);
    await p.reload();
    assert.notDeepEqual(
      await run(() => layout().items.map((i) => i.key)),
      before,
    );
    console.log("Cross-row drag and persistence OK");
    assert(
      await run(() => {
        let b = db.books.at(-1),
          key = "books/" + b.id;
        stamp();
        let modified = db.versions[key].time + 1;
        merge([{ key, modified, payload: { ...b, title: "Remote" } }]);
        if (find(b.id).title !== "Remote") return false;
        merge([{ key, modified: modified + 1, payload: null }]);
        merge([{ key, modified, payload: b }]);
        return !find(b.id);
      }),
    );
    console.log("Merge and stale resurrection prevention OK");
    await run(() => {
      go(1);
      db.books = Array.from({ length: 100 }, (_, i) => ({
        ...db.books[1],
        id: "b" + i,
        title: "Book " + i,
        total: 100 + i * 6,
      }));
      db.layouts = {};
      render();
    });
    assert.equal(await p.locator(".binding").count(), 100);
    assert(
      await run(
        () =>
          new Set(
            [...document.querySelectorAll(".binding")].map(
              (n) => n.style.width,
            ),
          ).size > 10,
      ),
    );
    console.log("100 spines and variable page widths OK");
    assert.deepEqual(errors, []);
  } finally {
    await browser.close();
  }
})();
