const { chromium } = require("playwright"),
  assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "msedge" });
  try {
    const page = await browser.newPage({
      viewport: { width: 390, height: 844 },
    });
    const run = (f) => page.evaluate(f),
      errors = [];
    page.on("pageerror", (e) => {
      console.log(e);
      errors.push(e);
    });
    page.on("dialog", (d) => d.accept());
    await page.addInitScript(() => new MutationObserver(() => document.querySelector('dialog.notice[open] .accept')?.click()).observe(document,{subtree:true,childList:true}));
    await page.goto(
      require("url").pathToFileURL(require("path").resolve("q04ti-shelf.html"))
        .href,
    );
    await page.context().setOffline(true);
    await run(async () => {
      edit();
      document.querySelector("[name=title]").value = "Offline";
      document.querySelector("[name=title]").form.requestSubmit();
      go(2);
      start();
    });
    await page.waitForTimeout(3500);
    await run(() => pause());
    let ms = await run(() => elapsed());
    await page.waitForTimeout(500);
    assert.equal(await run(() => elapsed()), ms);
    await run(() => pause());
    await page.reload();
    await page.waitForTimeout(6600);
    await run(async () => {
      go(2);
      logEntry(true);
      modal.close();
    });
    assert((await run(() => db.logs[0].seconds)) >= 10);
    await run(async () => {
      current = db.books[0].id;
      go(3);
      addNote();
      $("textarea").value = "New offline note";
      $("#entry").requestSubmit();
      addNote(0);
      $("textarea").value = "Edited";
      $("#entry").requestSubmit();
    });
    await page.reload();
    assert.deepEqual(
      await run(() => [db.notes[0].text, db.books[0].title, db.logs.length]),
      ["Edited", "Offline", 1],
    );
    console.log(
      "Offline entry + notes + 10s paused/resumed timer with reload and prompt dismissal OK",
    );
    await run(async () => {
      let data = JSON.stringify(db);
      purge(db.books.map((x) => x.id));
      await importFile(new File([data], "backup.json"));
    });
    assert.equal(await run(() => db.notes[0].text), "Edited");
    await run(async () => {
      current = db.books[0].id;
      detail(current);
      book().status = statuses[2];
      syncFinish(book());
      book().review = "First";
      await reread();
      book().status = statuses[2];
      syncFinish(book());
      go(4);
    });
    assert.deepEqual(
      await run(() => [
        db.logs.filter((l) => l.done).length,
        book().reads[0].review,
        book().round,
      ]),
      [2, "First", 2],
    );
    console.log("JSON restore and independent rereads OK");
    await page.context().setOffline(false);
    await page.route("https://openlibrary.org/**", (route) =>
      route.fulfill({
        json: {
          docs: [
            {
              title: "Search result",
              author_name: ["Reader"],
              number_of_pages_median: 220,
            },
          ],
        },
      }),
    );
    await page.route("https://www.googleapis.com/**", (route) =>
      route.fulfill({
        json: { items: [{ volumeInfo: { title: "Google result" } }] },
      }),
    );
    await run(async () => {
      go(1);
      edit();
      await lookup("read");
    });
    assert.equal(await run(() => hits.length), 2);
    await run(() => chooseHit(0));
    await page.locator("dialog button.primary").click();
    assert.equal(await run(() => db.books[0].title), "Search result");
    console.log("Dual catalogue fixture and one-tap add OK");
    await run(async () => {
      go(1);
      artTray(3);
      document.querySelector("dialog button[aria-label]").click();
      toggleEdit();
      save();
    });
    await page.reload();
    assert(await run(() => layout().items.some((x) => x.d === ornament(3, 0))));
    console.log("Original decor placement persisted");
    assert.deepEqual(await run(async()=>{
      await importFile(new File(["New Book (Author)\n- Your Note on page 18 | Added today\n\nA margin note\n=========="],"My Clippings.txt"))
      await importFile(new File(["Book Title,Author,Highlighted Text,Page\nSample,Artist,Third line,12"],"clips.csv"))
      return db.notes.slice(0,2).map(n=>[n.kind,n.page])
    }),[["Highlight",12],["Note",18]])
    assert(await run(async()=>{
      await document.fonts.ready
      go(2);$('#limit').value=30;previewTimer($('#limit'))
      await new Promise(r=>setTimeout(r,700))
      const ok=$('#clock').textContent==='00:30:00'
      settings();$('[name=books]').value=29;$('[name=books]').form.requestSubmit()
      return ok&&yearGoal()===29&&document.fonts.check('16px "Anthropic Serif"')
    }))
    console.log("Kindle and CSV notes, font, countdown and goals OK")
    assert.deepEqual(errors, []);
  } finally {
    await browser.close();
  }
})();

