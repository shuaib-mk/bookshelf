// Bundled exclusively in app.q04ti.shelf.isolated
setTimeout(async () => {
  const report = [],
    assert = (x, label) => {
      if (!x) throw Error(label);
      report.push(label);
    };
  const show = () => {
    modal.close();
    document.body.innerHTML =
      '<h2>q04ti • Android QA</h2><div style="font-size:14px;line-height:1.6">' +
      report.map(esc).join("<br>") +
      "</div>";
  };
  try {
    if (db.androidQA) {
      assert(
        db.books.some((b) => b.title === "QA book") &&
          db.notes[0]?.text === "QA passage" &&
          db.logs.some((l) => l.done) &&
          db.layouts["All books"]?.items?.length,
        "SQLite cold restart",
      );
      go(1);
      return;
    }
    await document.fonts.ready;
    window.askUser = async () => true;
    window.alert = (m) => report.push(String(m).slice(0, 70));
    for (let i = 0; i < 5; i++) go(i);
    go(1);
    assert(
      $(".case") && document.fonts.check('16px "Anthropic Serif"'),
      "Navigation",
    );
    edit();
    $("[name=title]").value = "QA book";
    $("[name=total]").value = 220;
    $("[name=title]").form.requestSubmit();
    assert(book().title === "QA book", "Manual entry");
    toggleEdit();
    selected = db.books.slice(0, 4).map((x) => x.id);
    arrange("stack");
    assert(document.querySelectorAll(".flat").length === 4, "4-book stack");
    selected = [layout().items.find((x) => x.ids?.length === 4).key];
    arrange("stack");
    arrange("decor", ornament(5, 2));
    arrange("decor", ornament(7, 3));
    arrange("decor", ornament(4, 1));
    selected = [book().id];
    arrange("face");
    assert($(".case .face"), "Decor and face-out");
    toggleEdit();
    viewBook(book().id, book().id);
    $("#turn").click();
    assert($(".model").style.transform.includes("90deg"), "3D spine");
    $("#hide").click();
    $("#undo").click();
    assert(!layout().hidden.includes(book().id), "Remove and undo");
    let c = canvas(400, 600),
      x = c.getContext("2d");
    x.fillStyle = "#fff";
    x.fillRect(0, 0, 400, 600);
    x.fillStyle = "#a92828";
    x.fillRect(151, 45, 100, 510);
    activePhoto = { kind: "spine", b: book() };
    take(c, 400, 600);
    $("#keep").click();
    $("#use").click();
    assert($(".side img"), "Photo warp and apply");
    go(2);
    db.timer = { id: book().id, start: Date.now() - 10000, limit: 0, ms: 0 };
    logEntry(true);
    $("[name=page]").value = 220;
    $("[name=page]").form.requestSubmit();
    assert(
      db.logs[0].done && db.logs[0].seconds >= 10,
      "Timer, progress, finish",
    );
    go(3);
    addNote();
    $("textarea").value = "QA passage";
    $("#entry").requestSubmit();
    assert(db.notes[0].text === "QA passage", "Notes");
    go(4);
    wrapped(0);
    assert($(".ring") && $("dialog article"), "Goal and Wrapped");
    go(1);
    await importFile(
      new File(
        ["Title,Author,Exclusive Shelf\nTrial,A,read\nTrial,A,read"],
        "test.csv",
      ),
    );
    assert(
      db.books.filter((b) => b.title === "Trial").length === 1,
      "CSV duplicates",
    );
    assert(validBackup(JSON.parse(JSON.stringify(db))), "JSON validation");
    const prior = db.books;
    db.books = Array.from({ length: 100 }, (_, i) => ({
      ...prior[1],
      id: "test" + i,
      total: 100 + i * 5,
      face: false,
      spine: "",
    }));
    render();
    assert(document.querySelectorAll(".binding").length === 100, "100 spines");
    db.books = prior;
    go(1);
    edit();
    await lookup("9780141439518");
    report.push("Live catalogue: " + hits.length + " matches");
    go(1);
    settings();
    $("[name=books]").value = 35;
    $("[name=minutes]").value = 45;
    $("[name=books]").form.requestSubmit();
    assert(yearGoal() === 35 && db.daily === 45, "Goal updates");
    go(2);
    $("#limit").value = 20;
    previewTimer($("#limit"));
    assert($("#clock").textContent === "00:20:00", "Countdown preview");
    go(1);
    shelfList = true;
    render();
    assert($(".listBook"), "List view");
    shelfList = false;
    go(1);
    manage();
    changeShelf(-1, "Tests");
    assert(collections().includes("Tests"), "Custom shelf");
    go(1);
    current = db.books.find((b) => b.title === "QA book").id;
    detail(current);
    await reread();
    assert(book().reads.length === 1, "Reread archive");
    const saved=book()
    editPhotos(saved)
    for(const key of ['image','back']){
      const mock=canvas(150,225),ctx=mock.getContext('2d')
      ctx.fillStyle=key==='image'?'#363636':'#dddddd'
      ctx.fillRect(0,0,150,225)
      ctx.fillStyle='#777'
      ctx.fillText(key,30,60)
      applyPhoto(key,mock.toDataURL())
    }
    finishPhotos()
    assert($('.front img')&&$('.back img')&&$('.side img')&&getComputedStyle($('.model')).filter==='none','Three textures and 3D depth')
    $('#backView').click()
    assert($('.model').style.transform.includes('180deg'),'Back view')
    edit()
    $('[name=title]').value='Unfinished draft'
    editPhotos(null,'spine')
    applyPhoto('spine',saved.spine)
    finishPhotos()
    assert($('[name=title]').value==='Unfinished draft'&&newBook.spine,'Photo draft preserved')
    modal.close()
    openPaper(saved)
    $("#manuscript").value="The afternoon light fell through the tall windows. Across the room, a page turned. ".repeat(60)
    $("#startPaper").click()
    $("#nextLeaf").click()
    await new Promise(r=>setTimeout(r,700))
    assert(saved.paperIndex===1,"Page turn")
    modal.close()
    db.androidQA = true;
    save();
    report.push("Suite complete");
  } catch (e) {
    report.push("FAIL " + e.message + " " + String(e.stack).slice(0, 155));
  }
  show();
}, 1100);
