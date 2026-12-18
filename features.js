let delay,
  searchId = 0,
  notesFilter = "",
  noteQuery = "";
const native = window.ReactNativeWebView;
function buzz() {
  native?.postMessage("buzz");
}
function queueLookup(q) {
  clearTimeout(delay);
  if (q.trim().length > 2) delay = setTimeout(() => lookup(q), 450);
}
async function lookup(q) {
  const el = $("#hits"),
    n = ++searchId;
  if (!el) return;
  if (/^97[89]/.test(q)) $("[name=isbn]").value = q;
  el.textContent = "Searching two catalogues…";
  let key = encodeURIComponent(q);
  const get = async (url) => {
    let r = await fetch(url, { signal: AbortSignal.timeout(12000) });
    if (!r.ok) throw Error();
    return r.json();
  };
  let data = await Promise.allSettled([
    get(
      "https://openlibrary.org/search.json?limit=8&fields=title,author_name,cover_i,number_of_pages_median,isbn,first_publish_year,publisher&q=" +
        key,
    ).then((d) =>
      d.docs.map((x) => ({
        title: x.title,
        author: x.author_name?.join(", "),
        year: x.first_publish_year,
        publisher: x.publisher?.[0],
        isbn: x.isbn?.[0],
        total: x.number_of_pages_median,
        image: x.cover_i
          ? "https://covers.openlibrary.org/b/id/" + x.cover_i + "-M.jpg"
          : "",
      })),
    ),
    get(
      "https://www.googleapis.com/books/v1/volumes?maxResults=8&q=" + key,
    ).then((d) =>
      (d.items || []).map(({ volumeInfo: x }) => ({
        title: x.title,
        author: x.authors?.join(", "),
        publisher: x.publisher,
        year: x.publishedDate?.slice(0, 4),
        isbn: x.industryIdentifiers?.at(-1)?.identifier,
        total: x.pageCount,
        description: x.description,
        language: x.language,
        category: x.categories?.join(", "),
        image: x.imageLinks?.thumbnail?.replace("http:", "https:"),
      })),
    ),
  ]);
  if (n !== searchId) return;
  hits = data.flatMap((r) => r.value || []);
  el.innerHTML =
    hits
      .map(
        (b, i) =>
          `<button type=button style="display:flex;text-align:left;width:100%" onclick="chooseHit(${i})">${b.image ? '<img width=52 src="' + esc(b.image) + '">' : ""}<div>${esc(b.title)} • ${esc(b.author)}<br>${esc(b.year)} · ${esc(b.total || "?")} pages · Physical</div></button>`,
      )
      .join("") ||
    (data.every((r) => r.status === "rejected")
      ? "Catalogues unavailable. Enter details below."
      : "No matches. Enter details below.");
}
function chooseHit(i) {
  pop(
    "Choose a shelf",
    `<h2>${esc(hits[i].title)}</h2><select id=pickShelf>${options(["All books", ...collections()], filter)}</select><button onclick="edit({...hits[${i}],...pickedPhotos(),shelf:$('#pickShelf').selectedIndex?$('#pickShelf').value:''})">Edit details</button><button class=primary onclick="edit({...hits[${i}],...pickedPhotos(),shelf:$('#pickShelf').selectedIndex?$('#pickShelf').value:''});$('dialog form:last-child').requestSubmit()">Add book</button>`,
  );
}
async function cacheImage(b) {
  let im = new Image();
  im.crossOrigin = "anonymous";
  im.src = b.image;
  try {
    await im.decode();
    let c = canvas(260, 390);
    c.getContext("2d").drawImage(im, 0, 0, 260, 390);
    let x = find(b.id);
    if (x && x.image === b.image) {
      x.color = dominant(c);
      x.image = c.toDataURL("image/jpeg", 0.8);
      save();
      render();
    }
  } catch {}
}
function collections() {
  return [
    ...new Set(
      [
        ...(db.collections || []),
        ...db.books.flatMap((b) => [b.shelf, ...(b.shelves || [])]),
      ].filter(Boolean),
    ),
  ];
}
function manage() {
  db.collections = collections();
  pop(
    "Collections",
    '<form onsubmit="event.preventDefault();changeShelf(-1,this.elements.title.value)"><input name=title required placeholder="Shelf name"><button>Create shelf</button></form>' +
      db.collections
        .map(
          (s, i) =>
            `<article><input id=s${i} value="${esc(s)}"><button onclick="changeShelf(${i},$('#s${i}').value)">Rename</button><button onclick="changeShelf(${i},null)">Delete shelf</button>${i ? '<button onclick="up(' + i + ')">↑</button>' : ""}<button onclick="members(${i})">Books</button></article>`,
        )
        .join("") +
      '<button onclick="layout().hidden=[];save();modal.close();render()">Restore hidden items</button>',
  );
}
function up(i) {
  db.collections.splice(i - 1, 0, ...db.collections.splice(i, 1));
  save();
  manage();
  render();
}
async function changeShelf(i, name) {
  let s = db.collections[i];
  if (name !== null) {
    name = name.trim();
    if (
      !name ||
      [...db.collections, ...statuses, "All books"].includes(name) ||
      name in Object.prototype
    )
      return alert("Pick a unique shelf name.");
  }
  if (i < 0) db.collections.push(name);
  else {
    if (!name && !await askUser("Remove this shelf and keep all books?")) return;
    db.collections.splice(i, 1, ...(name ? [name] : []));
    for (let b of db.books) {
      if (b.shelf === s) b.shelf = name || "";
      b.shelves = (b.shelves || [])
        .map((x) => (x === s ? name : x))
        .filter(Boolean);
    }
    if (db.layouts?.[s]) {
      if (name) db.layouts[name] = db.layouts[s];
      delete db.layouts[s];
    }
    if (filter === s) filter = name || "";
    if (db.chosen === s) db.chosen = name || "";
  }
  save();
  manage();
  render();
}
function members(i) {
  let name = db.collections[i];
  pop(
    esc(name),
    db.books
      .map(
        (b) =>
          `<label><input type=checkbox onchange="membership('${b.id}',${i},this.checked)" ${b.shelf === name || b.shelves?.includes(name) ? "checked" : ""}> ${esc(b.title)}</label>`,
      )
      .join("") + '<br><button onclick="manage()">Done</button>',
  );
}
function membership(id, i, yes) {
  let b = find(id),
    name = db.collections[i];
  if (b.shelf === name) b.shelf = "";
  b.shelves = (b.shelves || []).filter((x) => x !== name);
  if (yes) {
    b.shelves.push(name);
    let l = db.layouts?.[name];
    if (l) l.hidden = l.hidden.filter((x) => x !== id);
  }
  save();
  render();
}
function chosenBooks() {
  return db.books.filter(
    (b) =>
      !db.chosen ||
      db.logs.some(
        (l) =>
          l.id === b.id &&
          l.done &&
          db.chosen === l.date.slice(0, 4) + " Finished",
      ) ||
      b.shelf === db.chosen ||
      b.shelves?.includes(db.chosen) ||
      b.status === db.chosen,
  );
}
function detailExtras(b) {
  return `<div class="row overview">${cover(b)}<div class=grow><h3>${esc(b.title)}</h3>${esc(b.author)}<p class=muted>${esc(b.format)} ${b.rating ? " · ★ " + esc(b.rating) : ""}</p></div></div>
 <select onchange="let b=book();b.status=this.value;b.demo=false;syncFinish(b);save();detail(b.id)">${options(statuses, b.status)}</select>
 <div class="row muted"><span id=pagenum>Page ${b.page} of ${b.total || "?"}</span><span id=percent>${pct(b)}%</span></div>
 ${b.total ? `<input aria-label="Reading progress" type=range min=0 max="${b.total}" value="${b.page}" oninput="$('#pagenum').textContent='Page '+this.value+' of '+this.max;$('#percent').textContent=Math.round(100*this.value/this.max)+'%'" onchange="updateProgress(+this.value)">` : ""}
 ${b.started || b.finished ? "<p class=muted>" + [b.started, b.finished].filter(Boolean).map(esc).join(" – ") + "</p>" : ""}`;
}
async function updateProgress(n) {
  const b = book();
  if (n < b.page) {
    if (
      await askUser(
        "Correct progress to page " +
          n +
          "? Previous sessions stay in history.",
      )
    ) {
      b.page = n;
      b.status = statuses[1];
      syncFinish(b);
      save();
    }
    detail(b.id);
    return;
  }
  if (n === b.page) return;
  logEntry();
  let p = $("[name=page]");
  p.value = n;
  p.form.requestSubmit();
  detail(b.id);
}
function memberships(b) {
  return `<details><summary>Collections & lending</summary>${collections()
    .map(
      (s, i) =>
        `<label><input type=checkbox ${b.shelf === s || b.shelves?.includes(s) ? "checked" : ""} onchange="db.collections=collections();membership(current,${i},this.checked)">${esc(s)}</label>`,
    )
    .join(
      "",
    )}<p>${esc(b.lent)} ${b.returned ? "Returned " + esc(b.returned) : b.borrower ? '<button onclick="book().returned=day();save();detail(current)">Mark returned</button>' : ""}</p></details>`;
}
function syncFinish(b) {
  let old = db.logs.find(
    (l) => l.id === b.id && l.done && (l.round || 1) === (b.round || 1),
  );
  if (b.status === statuses[1]) b.started ||= day();
  if (b.status !== statuses[2]) {
    if (old) old.done = false;
    b.finished = "";
    return;
  }
  b.finished ||= day();
  b.page = b.total || b.page;
  if (old) old.date = b.finished;
  else
    db.logs.unshift({
      id: b.id,
      round: b.round || 1,
      date: b.finished,
      seconds: 0,
      pages: 0,
      done: true,
    });
}
async function reread() {
  let b = book();
  if (!await askUser("Save this read and start again?")) return;
  (b.reads ??= []).push({
    started: b.started,
    finished: b.finished,
    rating: b.rating,
    review: b.review,
    page: b.page,
    status: b.status,
  });
  Object.assign(b, {
    round: (b.round || 1) + 1,
    page: 0,
    rating: "",
    review: "",
    started: day(),
    finished: "",
    status: statuses[1],
  });
  save();
  detail(b.id);
}
function estimate(b) {
  let a = db.logs.filter(
      (l) =>
        l.id === b.id &&
        l.seconds >= 60 &&
        l.pages > 0 &&
        l.pages <= l.seconds / 5,
    ),
    rate = sum(a, "pages") / (sum(a, "seconds") || 1);
  return Math.min(
    b.total ? Math.max(b.page, b.total - 1) : Infinity,
    b.page + Math.floor((rate * elapsed()) / 1000),
  );
}
function noteCard(n) {
  let i = db.notes.indexOf(n),
    b = find(n.id);
  if (!b) return "";
  return `<article><div class=row>${cover(b)}<div class=grow><small>${esc(n.kind)} · ${esc(n.date)}</small>${esc(b.title)} · p. ${esc(n.page)}</div></div><h3 style="white-space:pre-wrap">${esc(n.text)}</h3>${n.image ? '<img src="' + esc(n.image) + '">' : ""}<div class=row><button onclick="addNote(${i})">Edit entry</button><button onclick="poster(db.notes[${i}].text,find(db.notes[${i}].id))">Share</button><button onclick="askUser('Delete entry?').then(ok=>{if(ok){db.notes.splice(${i},1);save();modal.close();render()}})">Delete</button></div></article>`;
}
function journal() {
  return (
    "<h1>Notes</h1>" +
    (book()
      ? `<button class=primary onclick="addNote()">＋ New entry</button> <button onclick="backup('md',notesFilter)">Export Markdown</button><select onchange="notesFilter=this.value;render()"><option value="">All books</option>${db.books.map((b) => '<option value="' + b.id + '" ' + (b.id === notesFilter ? "selected" : "") + ">" + esc(b.title) + "</option>").join("")}</select><input placeholder="Search notes" oninput="noteQuery=this.value;$('#cards').innerHTML=cards()" value="${esc(noteQuery)}"><div id=cards>${cards()}</div>`
      : "Add a book to start.")
  );
}
function cards() {
  return (
    db.notes
      .filter(
        (n) =>
          (!notesFilter || notesFilter === n.id) &&
          n.text.toLowerCase().includes(noteQuery.toLowerCase()),
      )
      .map(noteCard)
      .join("") || "<article>Keep a passage you want to revisit.</article>"
  );
}
function addNote(i = -1) {
  let n = db.notes[i] || {
    id: modal.open ? book().id : find(notesFilter)?.id || book().id,
  };
  draft = n.image || "";
  pop(
    "Journal entry",
    `<form id=entry><select name=id onchange="this.form.elements.page.value=find(this.value).page">${db.books.map((b) => '<option value="' + b.id + '" ' + (b.id === n.id ? "selected" : "") + ">" + esc(b.title) + "</option>").join("")}</select><select name=kind>${options(["Quote", "Note", "Highlight", "Photo", "Review"], n.kind)}</select><textarea rows=6 name=text>${esc(n.text)}</textarea>${field("page", n.page ?? find(n.id).page, "number", "min=0")}<input type=file accept="image/*" onchange="photo(this,d=>draft=d)"><button class=primary>Save entry</button></form>`,
  );
  $("#entry").onsubmit = (e) => {
    e.preventDefault();
    let v = values(e.target);
    if (!draft && !v.text.trim()) return alert("Add a photo or text.");
    find(v.id).demo = false;
    let obj = { ...n, ...v, date: n.date || day(), image: draft };
    if (i < 0) db.notes.unshift(obj);
    else db.notes[i] = obj;
    notesFilter = noteQuery = "";
    save();
    go(3);
  };
}
function download(data, kind) {
  if (native) return native.postMessage(JSON.stringify({ export: kind, data }));
  let a = document.createElement("a");
  a.download = "q04ti Shelf." + kind;
  a.href = kind === "png" ? data : URL.createObjectURL(new Blob([data]));
  a.click();
  if (kind !== "png") setTimeout(() => URL.revokeObjectURL(a.href), 10000);
}
function backup(kind = "json", id = "") {
  download(
    kind === "json"
      ? JSON.stringify(db)
      : kind === "md"
        ? db.notes
            .filter((n) => !id || n.id === id)
            .map(
              (n) =>
                "## " +
                find(n.id).title +
                " · " +
                n.kind +
                " · p. " +
                n.page +
                " · " +
                n.date +
                "\n" +
                n.text,
            )
            .join("\n\n")
        : Papa.unparse(db.books, { escapeFormulae: true }),
    kind,
  );
}
function validBackup(v) {
  if (
    !v ||
    !["books", "logs", "notes", "decor"].every((k) => Array.isArray(v[k]))
  )
    return false;
  const safe = (x) => typeof x === "string" && /^[a-zA-Z0-9_-]+$/.test(x);
  return (
    v.books.every(
      (b) =>
        safe(b.id) &&
        typeof b.title === "string" &&
        /^#[a-f0-9]{6}$/i.test(b.color) &&
        Number.isFinite(b.page) &&
        Number.isFinite(b.total),
    ) &&
    v.logs.every(
      (l) =>
        /^\d{4}-\d\d-\d\d$/.test(l.date) &&
        Number.isFinite(l.pages) &&
        Number.isFinite(l.seconds),
    ) &&
    v.notes.every(
      (n) => typeof n.text === "string" && v.books.some((b) => b.id === n.id),
    ) &&
    Object.values(v.layouts || {}).every(
      (l) =>
        Array.isArray(l.hidden) &&
        l.items.every(
          (i) =>
            safe(i.key) && (i.d ? Number.isFinite(i.size) : i.ids.every(safe)),
        ),
    )
  );
}
function homeExtras() {
  let old = filter;
  filter = db.chosen || "";
  const preview = shelf(chosenBooks().slice(0, 8));
  filter = old;
  return `<select aria-label="Home shelf" onchange="db.chosen=this.selectedIndex?this.value:'';save();render()">${options(["All books", ...statuses, ...collections(), ...new Set(db.logs.filter((l) => l.done).map((l) => l.date.slice(0, 4) + " Finished"))], db.chosen)}</select>${preview}<div class="menu"><button onclick="companion()">Reading companion</button><button onclick="edit()">Find by ISBN</button><button onclick="startScan('spine',{})">Scan spine</button></div>`;
}
function previewTimer(input) {
  const m = +input.value;
  if (m >= 0 && m <= 1440)
    $("#clock").textContent = [Math.floor(m / 60), m % 60, 0]
      .map((n) => String(n).padStart(2, "0"))
      .join(":");
}
function streaks(logs = db.logs) {
  let dates = [...new Set(logs.map((l) => l.date))].sort(),
    best = 0,
    n = 0,
    prev;
  for (let d of dates) {
    n = Date.parse(d) - prev === 86400000 ? n + 1 : 1;
    prev = Date.parse(d);
    best = Math.max(best, n);
  }
  return { current: Date.parse(day()) - prev <= 86400000 ? n : 0, best };
}
function yearGoal() {
  return db.goals?.[month.slice(0, 4)] || db.goal;
}
function heat(d) {
  let date = month + "-" + String(d).padStart(2, "0"),
    a = db.logs.filter((l) => l.date === date);
  return `<button style="padding:7px 1px;background:rgba(203,142,62,${a.length ? Math.min(1, 0.25 + (minutes(a) + sum(a, "pages")) / 100) : 0})" onclick="pop('${date}',historyList(db.logs.filter(l=>l.date==='${date}')))">${d}</button>`;
}
function statsExtra(a, m, done) {
  let y = +month.slice(0, 4),
    pace =
      done.length -
      Math.floor(
        yearGoal() *
          Math.max(
            0,
            Math.min(
              1,
              (Date.now() - new Date(y, 0, 1)) /
                (new Date(y + 1, 0, 1) - new Date(y, 0, 1)),
            ),
          ),
      ),
    stats = streaks(),
    formats = ["Physical", "Ebook", "Audiobook"].map(
      (f) =>
        (sum(
          a.filter((l) => find(l.id)?.format === f),
          "seconds",
        ) /
          (sum(a, "seconds") || 1)) *
        100,
    );
  function top(key) {
    let counts = new Map();
    for (let l of a) {
      let k = find(l.id)?.[key];
      if (k) counts.set(k, (counts.get(k) || 0) + l.pages);
    }
    return esc([...counts].sort((a, b) => b[1] - a[1])[0]?.[0] || "—");
  }
  return `<article><div class=row><div class=ring style="background:conic-gradient(#db9177 ${Math.min(100, (done.length / yearGoal()) * 100)}%,#45403a 0)"><b>${done.length}/${yearGoal()}</b></div>
  <div class=grow><b>Annual goal</b><div class=muted>${a.length ? Math.abs(pace) + " books " + (pace < 0 ? "behind" : "ahead of") + " pace" : "Log a book to get started"}</div></div><button onclick="settings()">Edit</button></div>
  <p class=muted>${stats.current} day${stats.current === 1 ? "" : "s"} in a row · Best streak ${stats.best}</p>
  <button class=wide onclick="wrapped(0)">Play ${y} Wrapped</button></article>
  <details><summary>Reading totals</summary>
  <table><thead><tr><th>Period</th><th>Min</th><th>Pages</th><th>Books</th></tr></thead>
  ${[
    ["Today", db.logs.filter((l) => l.date === day())],
    [
      "7 days",
      db.logs.filter(
        (l) =>
          Date.parse(day()) - Date.parse(l.date) < 604800000 && l.date <= day(),
      ),
    ],
    ["Month", m],
    ["Year", a],
    ["All time", db.logs],
  ]
    .map(
      ([label, ls]) =>
        `<tr><td>${label}</td><td>${minutes(ls)}</td><td>${sum(ls, "pages")}</td><td>${ls.filter((l) => l.done).length}</td></tr>`,
    )
    .join("")}</table>
  <p>${(sum(a, "pages") / (new Set(a.map((l) => l.date)).size || 1)).toFixed(1)} pages per reading day</p></details>
  <details><summary>Books & formats</summary><p>Top book · ${top("title")}<br>Author · ${top("author")}<br>Category · ${top("category")}</p>
  ${sum(a, "seconds") ? `<div class=row><div class=ring style="background:conic-gradient(#db9177 ${formats[0]}%,#8faca2 0 ${formats[0] + formats[1]}%,#95677c 0)"><b>Time</b></div><div class=grow>${formats.map((n, i) => ["Physical", "Ebook", "Audiobook"][i] + " · " + Math.round(n) + "%").join("<br>")}</div></div>` : "No timed sessions yet."}</details>`;
}
function wrapped(i) {
  let y = month.slice(0, 4),
    a = db.logs.filter((l) => l.date.startsWith(y)),
    done = a.filter((l) => l.done),
    top = db.books.slice().sort(
      (b, c) =>
        sum(
          a.filter((l) => l.id === c.id),
          "pages",
        ) -
        sum(
          a.filter((l) => l.id === b.id),
          "pages",
        ),
    )[0],
    texts = [
      y + " • " + done.length + " books",
      sum(a, "pages") + " pages in " + minutes(a) + " minutes",
      streaks(a).best + " days in a row",
      a.length ? top.title : "Start a new chapter",
      db.notes.find((n) => n.date.startsWith(y) && n.kind === "Quote")?.text ||
        "Your next story awaits.",
    ];
  pop(
    y + " Wrapped",
    `<article><small>${i + 1} / 5</small><h1>${esc(texts[i])}</h1>${i === 0 ? done.map((l) => cover(find(l.id))).join("") : ""}</article><button id=share>Share card</button> <button class=primary onclick="wrapped(${(i + 1) % 5})">Next →</button>`,
  );
  $("#share").onclick = () =>
    poster(
      texts[i],
      null,
      done.map((l) => find(l.id)),
    );
}
function poster(text = "", b, books = chosenBooks()) {
  let c = canvas(1080, 1350),
    x = c.getContext("2d");
  x.fillStyle = "#211a15";
  x.fillRect(0, 0, 1080, 1350);
  x.fillStyle = "#e9ba72";
  x.font = "48px Georgia";
  x.fillText("❧ q04ti Shelf", 72, 110);
  x.fillStyle = "#fff2db";
  x.font = "60px Georgia";
  let y = 245,
    line = "";
  for (let word of (text || filter || "My library").split(/\s+/)) {
    if (x.measureText(line + word).width > 920) {
      x.fillText(line, 72, y, 930);
      line = "";
      y += 76;
    }
    if (y > 1150) break;
    line += word + " ";
  }
  x.fillText(line, 72, y, 930);
  if (b) {
    x.font = "36px Georgia";
    x.fillText(b.title + " · " + (b.author || ""), 72, 1250, 930);
  } else {
    let left = 76;
    y += 320;
    for (let item of books) {
      if (left > 935) {
        left = 76;
        y += 310;
      }
      if (y > 1320) break;
      let w = width(item) * 2,
        h = 226 + (item.id.charCodeAt(0) % 48);
      x.fillStyle = "#885132";
      x.fillRect(58, y, 960, 22);
      x.fillStyle = item.color;
      x.fillRect(left, y - h, w, h);
      x.save();
      x.translate(left + w * 0.64, y - 14);
      x.rotate(-Math.PI / 2);
      x.font = "23px Georgia";
      x.fillStyle = "#ffdc9a";
      x.fillText(item.title, 0, 0, h - 26);
      x.restore();
      left += w + 6;
    }
  }
  download(monoImage(c), "png");
}
let gain,
  scene = "Rain";
function literary() {
  let now = new Date(),
    time = now.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  return (
    time +
    " • " +
    (now.getHours() === 0 && !now.getMinutes()
      ? "“Once upon a midnight dreary…” — Edgar Allan Poe"
      : now.getHours() === 13 && !now.getMinutes()
        ? "“The clocks were striking thirteen.” — George Orwell"
        : "A little time to read.")
  );
}
function ambience() {
  return `<details><summary>Literary clock</summary><h3 id=literary>${literary()}</h3></details><select onchange="scene=this.value;if(noise){noise.stop();noise=null;playScene()}">${options(["Rain", "Fireplace", "Café", "Library"], scene)}</select><input aria-label=Volume type=range value="${db.volume ?? 50}" oninput="db.volume=+this.value;if(gain)gain.gain.value=this.value/100" onchange="save()"><button onclick="playScene()">${noise ? "Stop" : "Play ambience"}</button>`;
}
function playScene() {
  sound();
  if (noise) {
    noise.stop();
    noise = null;
    render();
    return;
  }
  let hz = audio.sampleRate,
    buf = audio.createBuffer(1, hz * 10, hz),
    a = buf.getChannelData(0),
    x = 0,
    p = 0;
  for (let i = 0; i < a.length; i++) {
    let t = i / hz;
    x = 0.94 * x + 0.032 * (Math.random() - 0.5);
    p *= 0.998;
    if (Math.random() < 0.0001) p = 1;
    a[i] =
      scene === "Rain"
        ? x
        : scene === "Fireplace"
          ? x * 0.4 + p * (Math.random() - 0.5) * 0.35
          : scene === "Library"
            ? x * (0.1 + p)
            : x * 0.5 +
              0.012 *
                Math.sin(t * 1100 + Math.sin(t * 5) * 50) *
                Math.sin(t * 4);
  }
  gain = audio.createGain();
  gain.gain.value = (db.volume ?? 50) / 100;
  noise = audio.createBufferSource();
  noise.buffer = buf;
  noise.loop = true;
  noise.connect(gain);
  gain.connect(audio.destination);
  noise.start();
  render();
}
function roomOptions() {
  return `<button class=primary onclick="artTray()">Browse 512 ornaments</button><label>Wall</label><select onchange="db.theme=this.value;save();render()">${options(["graphite", "slate", "ink", "automatic"], db.theme)}</select><label>Decor</label>${Object.entries(
    {
      Plants: "🌱🌲🌳🌴🌵🌷🌼🌺",
      Figures: "🐈🐕🐦🦊🐇🦋🦖",
      Objects: "🗿🏺☕🖼🕯🕰🌎",
    },
  )
    .map(
      ([name, s]) =>
        "<details><summary>" +
        name +
        "</summary>" +
        Array.from(
          s,
          (d) => `<button onclick="decorate('${d}')">${d}</button>`,
        ).join("") +
        "</details>",
    )
    .join("")}`;
}
function preferences() {
  return '<button onclick="cloudSettings()">Cloud sync</button><button onclick="room()">Reading room</button>';
}
function trackChanges() {
  if (typeof scheduleSync === "function") scheduleSync();
}

function stackEditor(x) {
  x.ids = x.ids.filter(find);
  pop(
    "Stack",
    x.ids
      .map(
        (id, i) =>
          `<article>${esc(find(id).title)} <button onclick="detail('${id}')">Open</button> ${i ? '<button data-up="' + i + '">↑</button>' : ""} <button data-out="${i}">Separate</button></article>`,
      )
      .join(""),
  );
  modal.querySelectorAll("[data-up]").forEach(
    (btn) =>
      (btn.onclick = () => {
        let i = +btn.dataset.up;
        x.ids.splice(i - 1, 0, ...x.ids.splice(i, 1));
        save();
        render();
        stackEditor(x);
      }),
  );
  modal.querySelectorAll("[data-out]").forEach(
    (btn) =>
      (btn.onclick = () => {
        let [id] = x.ids.splice(+btn.dataset.out, 1),
          a = layout().items;
        x.key = uid();
        a.splice(a.indexOf(x) + 1, 0, { key: id, ids: [id] });
        save();
        render();
        modal.close();
      }),
  );
}
let widgetDelay;
function queueBitmap() {
  clearTimeout(widgetDelay);
  widgetDelay = setTimeout(async () => {
    let c = canvas(720, 360),
      ctx = c.getContext("2d");
    ctx.fillStyle = db.wood || "#333333";
    ctx.fillRect(0, 0, 720, 360);
    for (let y of [164, 342]) {
      let g = ctx.createLinearGradient(0, y - 160, 0, y);
      g.addColorStop(0, "#000b");
      g.addColorStop(0.9, "#0002");
      g.addColorStop(1, "#0007");
      ctx.fillStyle = g;
      ctx.fillRect(0, y - 164, 720, 164);
    }
    const wood = new Image();
    wood.src = getComputedStyle(document.documentElement)
      .getPropertyValue("--walnut")
      .trim()
      .slice(5, -2);
    try {
      await wood.decode();
      ctx.drawImage(wood, 0, 0, 720, 180);
      ctx.drawImage(wood, 0, 180, 720, 180);
    } catch {}
    let left = 44,
      y = 164,
      old = filter;
    filter = db.chosen || "";
    let a = units(chosenBooks()).flatMap((item) =>
      item.ids?.length > 1 ? item.ids.map((id) => ({ ids: [id] })) : [item],
    );
    filter = old;
    for (let item of a) {
      let b = find(item.ids?.[0]);
      if (!b && !item.d) continue;
      let w = b ? width(b) : item.size,
        h = b ? 115 + (b.id.charCodeAt(0) % 30) : w;
      if (left + w > 675) {
        left = 44;
        y += 178;
      }
      if (y > 350) break;
      let url = b?.spine || item.d;
      if (url?.startsWith("data:")) {
        let im = new Image();
        im.src = url;
        try {
          await im.decode();
          ctx.drawImage(im, left, y - h, w, h);
        } catch {}
      } else if (!b) {
        ctx.font = w * 0.8 + "px sans-serif";
        ctx.fillText(item.d, left, y - 4, w);
      } else {
        ctx.fillStyle = b.color;
        ctx.fillRect(left, y - h, w, h);
        ctx.save();
        ctx.translate(left + w * 0.65, y - 7);
        ctx.rotate(-Math.PI / 2);
        ctx.fillStyle = "#ffeab8";
        ctx.font = '15px "Anthropic Serif"';
        ctx.fillText(b.title, 0, 0, h - 14);
        ctx.restore();
      }
      left += w + 4;
    }
    native.postMessage(JSON.stringify({ bitmap: monoImage(c) }));
  }, 450);
}
function monoImage(c) {
  let result = canvas(c.width, c.height),
    ctx = result.getContext("2d");
  ctx.filter = "grayscale(1)";
  ctx.drawImage(c, 0, 0);
  return result.toDataURL();
}
if (native) {
  queueBitmap();
  window.addEventListener("message", nativeCommand);
  document.addEventListener("message", nativeCommand);
}
function nativeCommand(e) {
  if (e.data === "reading") go(2);
  if (e.data === "pause" && db.timer) {
    go(2);
    pause();
  }
  if (e.data === "stop" && db.timer) {
    go(2);
    logEntry(true);
  }
  if (e.data === "shelf") {
    filter = db.chosen || "";
    go(1);
  }
}

const artTypes = [
  "Vases",
  "Mugs",
  "Candles",
  "Clocks",
  "Planters",
  "Frames",
  "Globes",
  "Cats",
];
function ornament(type, n) {
  const color = [
      "#507972",
      "#a8573b",
      "#d7994a",
      "#47658d",
      "#956477",
      "#939761",
      "#81523b",
      "#d7ba93",
    ][n % 8],
    shape = Math.floor(n / 8),
    gold = "#f6d493",
    ink = "#382825",
    h = shape * 2;
  let bands = Array.from(
    { length: shape + 1 },
    (_, i) =>
      '<path d="M36 ' +
      (78 - i * 3) +
      'h28" stroke="' +
      gold +
      '" stroke-width="1.5"/>',
  ).join("");
  let art = [
    `<path fill="${color}" d="M32 12h36l-7 19Q${100 - h} 55 69 94H31Q${h} 55 39 31Z"/><path d="M31 12h38M33 92h34" stroke="${gold}" stroke-width="4"/>${bands}`,
    `<ellipse cx="77" cy="66" rx="16" ry="17" fill="none" stroke="${color}" stroke-width="9"/><path fill="${color}" d="M13 ${47 - h}H79L73 88Q50 99 20 88Z"/><ellipse cx="46" cy="${47 - h}" rx="33" ry="6" fill="#ecd5aa"/><ellipse cx="46" cy="${49 - h}" rx="29" ry="4" fill="#3f2216"/>${bands}`,
    `<rect x="27" y="${38 - h}" width="46" height="${57 + h}" rx="5" fill="${color}"/><path d="M50 ${42 - h}v-11" stroke="#322010" stroke-width="3"/><path fill="#ffc342" d="M50 ${32 - h}q-15 -5 0 -17q15 12 0 17"/>${bands}`,
    `<path d="M17 94h66L70 72H30Z" fill="${color}"/><circle cx="50" cy="51" r="39" fill="${color}"/><circle cx="50" cy="51" r="31" fill="#f7e4bb" stroke="${gold}" stroke-width="4"/><path d="M50 51v-24M50 51v18" transform="rotate(${shape * 40} 50 51)" stroke="${ink}" stroke-width="4"/><circle cx="50" cy="51" r="3" fill="${color}"/>`,
    `<path d="M50 68V17" stroke="#6c8758" stroke-width="4"/>${Array.from({ length: 4 + shape }, (_, i) => '<ellipse cx="50" cy="32" rx="10" ry="23" transform="rotate(' + (((i * 137) % 150) - 75) + ' 50 55)" fill="' + (i % 2 ? "#598056" : "#9aa86b") + '"/>').join("")}<path d="M19 56H81L70 94H30Z" fill="${color}"/>${bands}`,
    `<rect x="13" y="9" width="74" height="86" fill="${color}" rx="3"/><rect x="20" y="16" width="60" height="72" fill="#e1c294" stroke="${gold}"/><circle cx="${32 + h * 2}" cy="36" r="10" fill="#c66336"/><path d="M20 78L37 ${48 + h}L51 66L66 52L80 77V88H20Z" fill="#455c53"/>`,
    `<path d="M30 93h40M50 90V69" stroke="${gold}" stroke-width="6"/><circle cx="50" cy="43" r="36" fill="${color}" stroke="${gold}" stroke-width="3"/><g transform="rotate(${shape * 22} 50 43)" stroke="${gold}" fill="none"><ellipse cx="50" cy="43" rx="18" ry="36"/><ellipse cx="50" cy="43" rx="35" ry="11"/><path d="M14 43H86M50 7V79"/></g>`,
    `<path d="M60 86Q103 92 84 ${55 - h}" fill="none" stroke="${color}" stroke-width="9" stroke-linecap="round"/><ellipse cx="47" cy="68" rx="27" ry="27" fill="${color}"/><path fill="${color}" d="M18 39L20 ${6 + h}L37 24H55L73 ${7 + h}L75 39Q74 62 46 62Q18 60 18 39"/><path d="M28 39h9m17 0h9M42 46h7l-3 3Z" stroke="${ink}" stroke-width="3"/>${bands}`,
  ][type];
  return (
    "data:image/svg+xml;charset=utf-8," +
    encodeURIComponent(
      '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="200" height="200"><ellipse cx="50" cy="94" rx="41" ry="5" fill="#130900" opacity=".29"/>' +
        art +
        "</svg>",
    ).replaceAll("'", "%27")
  );
}
function artTray(type = 0) {
  pop(
    "Shelf ornaments",
    `<select onchange="artTray(+this.value)">${artTypes.map((t, i) => '<option value="' + i + '" ' + (type === i ? "selected" : "") + ">" + t + "</option>").join("")}</select><div style="display:grid;grid-template-columns:repeat(4,1fr);gap:4px">${Array.from({ length: 64 }, (_, i) => '<button aria-label="' + artTypes[type] + " " + (i + 1) + '" onclick="decorate(ornament(' + type + "," + i + '))"><img src="' + ornament(type, i) + '"></button>').join("")}</div>`,
  );
}
function achievements() {
  return [
    ["First session", db.logs.length],
    ["Seven days", streaks().best >= 7],
    ["Archivist", db.notes.length >= 10],
    ["1,000 pages", sum(db.logs, "pages") >= 1000],
    ["Book club", db.books.some((b) => b.borrower)],
  ]
    .map(
      ([t, on]) =>
        '<article style="opacity:' +
        (on ? 1 : 0.55) +
        '">' +
        (on ? "✦ " : "○ ") +
        t +
        "</article>",
    )
    .join("");
}
function companion() {
  let b = book();
  if (!b) return;
  let ranked = db.books
    .filter((x) => x.id !== b.id && x.status === statuses[0])
    .map((x) => [
      x,
      db.books
        .filter((y) => y.id !== x.id)
        .reduce(
          (total, y) =>
            total +
            (y.rating || y.id === b.id ? Number(y.rating || 3) : 0) *
              ((!!y.author && y.author === x.author ? 2 : 0) +
                (x.category && x.category === y.category ? 1 : 0) +
                (x.series && x.series === y.series ? 3 : 0)),
          0,
        ),
    ])
    .sort((a, b) => b[1] - a[1]);
  pop(
    "Reading companion",
    `<p>Next from your shelves, ranked by series, author and ratings</p>${ranked
      .slice(0, 3)
      .map(([x]) => cover(x))
      .join(
        " ",
      )}<h3>${esc(b.title)} · page ${b.page}</h3><p>Discuss only your notes up to the current page. Local AI requires a browser with an available language model.</p><form id=ask><textarea required placeholder="What themes recur in my notes?" name=q></textarea><button>Ask locally</button></form><p id=reply></p>`,
  );
  $("#ask").onsubmit = async (e) => {
    e.preventDefault();
    let out = $("#reply"),
      notes = db.notes
        .filter((n) => n.id === b.id && +n.page <= b.page)
        .map((n) => n.text)
        .join("\n");
    if (!notes) {
      out.textContent = "Add a note for this book first.";
      return;
    }
    if (!window.LanguageModel) {
      out.textContent =
        "No local model available here. Your notes stay on this device.";
      return;
    }
    try {
      out.textContent = "Preparing model…";
      let model = await LanguageModel.create();
      out.textContent = await model.prompt(
        "Use only these excerpts. No outside plot or spoilers. If unknown say so.\n" +
          notes +
          "\nQuestion: " +
          e.target.q.value,
      );
      model.destroy();
    } catch (e) {
      out.textContent = e.message;
    }
  };
}
function importDate(raw) {
  let d = new Date(raw);
  return raw && Number.isFinite(d.getTime()) ? day(d) : day();
}
function mapStatus(s = "") {
  s = s.toLowerCase();
  if (["read", "finished", "completed"].includes(s)) return statuses[2];
  if (s.includes("reading")) return statuses[1];
  return statuses.find((x) => x.toLowerCase() === s) || statuses[0];
}
function icon(name) {
  const paths = {
    search: "M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0M15 15l6 6",
    edit: "M4 16L16 4Q18 2 20 4Q22 6 20 8L8 20L3 21ZM14 6L18 10",
    books: "M4 4v16M9 4v16M14 5l5 14",
    list: "M4 6h16M4 12h16M4 18h16",
    more: "M5 12h.3M12 12h.3M19 12h.3",
    settings:
      "M3 7h4m4 0h10M3 17h10m4 0h4M11 7a2 2 0 1 1-4 0 2 2 0 0 1 4 0M17 17a2 2 0 1 1-4 0 2 2 0 0 1 4 0",
  };
  return (
    '<svg aria-hidden=true width=22 height=22 viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="' +
    (name === "more" ? 3.4 : 1.65) +
    '" stroke-linecap="round" stroke-linejoin="round"><path d="' +
    paths[name] +
    '"/></svg>'
  );
}
$("header button").innerHTML = icon("settings");
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape" && !modal.open && editing) toggleEdit();
});
modal.addEventListener("click", (e) => {
  if (e.target !== modal) return;
  let r = modal.getBoundingClientRect();
  if (
    e.clientX < r.left ||
    e.clientX > r.right ||
    e.clientY < r.top ||
    e.clientY > r.bottom
  )
    dismissSheet();
});

function handleAndroidBack() {
  if ($("dialog.notice[open]")) return $("dialog.notice[open]").close();
  if (modal.open) {
    dismissSheet();
    return;
  }
  if (editing) {
    toggleEdit();
    return;
  }
  if (tab !== 1) {
    go(1);
    return;
  }
  if (query || filter || sort || shelfList) {
    query = filter = sort = "";
    shelfList = false;
    render();
    return;
  }
  native?.postMessage("exit");
}
