const $ = (s) => document.querySelector(s),
  main = $("main"),
  modal = $("dialog"),
  esc = (v) =>
    String(v ?? "")
      .replaceAll("&", "&amp;")
      .replaceAll("<", "&lt;")
      .replaceAll('"', "&quot;"),
  day = (d = new Date()) =>
    [
      d.getFullYear(),
      String(d.getMonth() + 1).padStart(2, "0"),
      String(d.getDate()).padStart(2, "0"),
    ].join("-"),
  uid = () => Math.random().toString(36).slice(2);
let statuses = [
    "Want to read",
    "Currently reading",
    "Finished",
    "On hold",
    "Abandoned",
  ],
  colors = [
    "#9a422b",
    "#365673",
    "#476455",
    "#ab792f",
    "#572f39",
    "#2d6769",
    "#70432b",
    "#454052",
  ];
let db = JSON.parse(
  window.initialData ||
    (window.ReactNativeWebView
      ? "null"
      : localStorage.getItem("q04ti-shelf") || localStorage.getItem("folio")) ||
    "null",
) || {
  books: [
    "The Secret Garden|Frances Hodgson Burnett|331",
    "Pride and Prejudice|Jane Austen|432",
    "Little Women|Louisa May Alcott|528",
    "Emma|Jane Austen|474",
    "Jane Eyre|Charlotte Brontë|532",
    "Dracula|Bram Stoker|418",
    "The Odyssey|Homer|541",
    "Persuasion|Jane Austen|249",
  ].map((s, i) => {
    let [title, author, total] = s.split("|");
    return {
      id: "sample" + i,
      title,
      author,
      total: +total,
      page: i ? 0 : 94,
      status: statuses[i ? 0 : 1],
      color: colors[i],
      format: "Physical",
      shelf: "Classics",
      demo: true,
    };
  }),
  logs: [],
  notes: [],
  goal: 20,
  daily: 30,
  decor: [ornament(4, 26)],
};
let tab = 1,
  current = "",
  filter = "",
  query = "",
  sort = "",
  drag = "",
  month = day().slice(0, 7);
function save(readingOnly=false) {
  trackChanges();
  if (native && readingOnly!==true) queueBitmap();
  let data = JSON.stringify(db);
  try {
    if (window.ReactNativeWebView) ReactNativeWebView.postMessage(data);
    else localStorage.setItem("q04ti-shelf", data);
  } catch {
    alert("Storage full. Export a backup before leaving.");
    throw Error("Storage full");
  }
}
function pop(title, html) {
  stopCam();
  modal.innerHTML =
    "<div class=row><h3>" +
    title +
    '</h3><button onclick="dismissSheet()">✕</button></div>' +
    html;
  modal.showModal();
  modal.scrollTop = 0;
}
const find = (id) => db.books.find((b) => b.id === id),
  book = () =>
    find(current) ||
    find(db.timer?.id) ||
    find(db.lastRead) ||
    db.books.find((b) => b.status === statuses[1]) ||
    db.books[0],
  pct = (b) =>
    b.total
      ? Math.min(100, Math.round((100 * b.page) / b.total))
      : b.status === statuses[2]
        ? 100
        : 0,
  options = (a, v) =>
    a
      .map(
        (x) =>
          "<option " + (x === v ? "selected" : "") + ">" + esc(x) + "</option>",
      )
      .join(""),
  pick = () =>
    '<select onchange="current=this.value;render()">' +
    db.books
      .map(
        (b) =>
          '<option value="' +
          b.id +
          '" ' +
          (b === book() ? "selected" : "") +
          ">" +
          esc(b.title) +
          "</option>",
      )
      .join("") +
    "</select>";
function classicArt(b) {
  if (b.image) return "";
  const titles = [
    "The Secret Garden",
    "Pride and Prejudice",
    "Little Women",
    "Emma",
    "Jane Eyre",
    "Dracula",
    "The Odyssey",
    "Persuasion",
  ];
  let i = titles.indexOf(b.title);
  if (i < 0 || !(b.demo || b.id === "sample" + i)) return "";
  return (
    '<span class="engraving" aria-hidden="true" style="background-position:' +
    ((i % 4) * 100) / 3 +
    "% " +
    (i < 4 ? 0 : 100) +
    '%"></span>'
  );
}
function cover(b, face = true) {
  return `<button draggable=true ondragstart="drag='${b.id}'" ondragover="event.preventDefault()" ondrop="move('${b.id}')" data-book="${b.id}" class="book ${face ? "face" : "spine"}" style="--c:${b.color};${face ? "" : "height:" + (122 + (b.total % 35)) + "px"}" onclick="event.stopPropagation();openCover('${b.id}',this)"><span class=coverTitle>${esc(b.title)}</span>${face ? classicArt(b) : ""}${face && b.image ? '<img draggable=false src="' + esc(b.image) + '" onerror="this.remove()">' : ""}</button>`;
}
function move(id) {
  let b = find(drag);
  if (!b || drag === id) return;
  db.books.splice(db.books.indexOf(b), 1);
  db.books.splice(db.books.indexOf(find(id)), 0, b);
  sort = drag = "";
  save();
  render();
}
/*SHELF*/
const sum = (a, k) => a.reduce((s, x) => s + (+x[k] || 0), 0),
  minutes = (a) => Math.floor(sum(a, "seconds") / 60);
function go(i) {
  const changed = tab !== i;
  if (i === 1 && tab === 0) {
    filter = db.chosen || "";
    query = "";
  }
  if (i === 0) current = db.timer?.id || db.lastRead || "";
  editing = false;
  selected = [];
  tab = i;
  modal.close();
  render();
  scrollTo(0, 0);
  if (changed) animateTab(i);
}
function animateTab(i) {
  if (matchMedia("(prefers-reduced-motion:reduce)").matches) return;
  const paths = document.querySelectorAll("nav .active path");
  paths.forEach((path, j) => {
    const timing = { duration: 255, delay: j * 26, easing: "ease-out", fill: "backwards" };
    path.style.transformBox = "fill-box";
    path.style.transformOrigin = "center bottom";
    if (i === 0) path.animate([{ transform: "translateY(2px) scale(.9)" }, { transform: "none" }], timing);
    if (i === 1 && j === 2) path.animate([{ transform: "rotate(12deg)" }, { transform: "none" }], timing);
    if (i === 2 && j < 2) {
      path.style.transformOrigin = j ? "left center" : "right center";
      path.animate([{ transform: "scaleX(.45)" }, { transform: "none" }], timing);
    }
    if (i === 3 && j === 1) path.animate([{ strokeDasharray: "10", strokeDashoffset: 10 }, { strokeDasharray: "10", strokeDashoffset: 0 }], timing);
    if (i === 4) path.animate([{ transform: "scaleY(.22)" }, { transform: "none" }], timing);
  });
}
function render() {
  document.body.dataset.tab = tab;
  document.body.dataset.theme =
    db.theme === "automatic"
      ? new Date().getHours() < 18 && new Date().getHours() > 5
        ? "day"
        : "midnight"
      : db.theme || "walnut";
  document.body.style.setProperty(
    "--wood",
    layout().wood || db.wood || "#484848",
  );
  $("nav").innerHTML = ["Home", "Library", "Reading", "Notes", "Stats"]
    .map(
      (t, i) =>
        `<button class="${tab === i ? "active" : ""}" aria-current="${tab === i ? "page" : "false"}" onclick="go(${i})"><svg width=23 height=23 viewBox="0 0 24 24" fill=none stroke=currentColor stroke-width=1.7 stroke-linejoin=round><path d="${["M3 10L12 3L21 10V21H15V14H9V21H3Z", "M3 4H8V21H3ZM9 4H13V21H9ZM14 5L18 4L22 20L18 21Z", "M12 7Q8 4 2 5V19Q8 18 12 21M12 21Q16 18 22 19V5Q16 4 12 7M12 7V21", "M5 3H20V21H5ZM11 8H17M2 8H8M2 15H8", "M4 21V13H8V21ZM10 21V4H14V21ZM16 21V9H20V21Z"][i].replaceAll(/(?<!^)M/g,'"/><path d="M')}"/></svg>${t}${i === 2 && db.timer ? " •" : ""}</button>`,
    )
    .join("");
  let b = book(),
    today = minutes(db.logs.filter((l) => l.date === day())),
    h = new Date().getHours();
  main.innerHTML = [
    () =>
      `<small>${new Date().toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" })}</small><h1>Good ${h < 12 ? "morning" : h < 18 ? "afternoon" : "evening"}, reader.</h1>${b ? `<section class=hero>${cover(b)}<div class=grow><small>${esc(b.status)}</small><h3>${esc(b.title)}</h3>${esc(b.author)}<progress value="${b.page}" max="${b.total || 1}"></progress><div class=muted>${b.page} / ${b.total || "?"} pages · ${pct(b)}%</div><br><button onclick="go(2)">▶ Read now</button> <button onclick="logEntry()">＋ Log</button></div></section>` : ""}<article class=goal><div class=row><b>Daily reading</b><span>${today} / ${db.daily} min</span></div><progress max="${db.daily}" value="${today}"></progress><p class=muted>${streaks().current} day streak</p></article><div class=row><h2>My bookshelf</h2><button onclick="go(1)">View all →</button></div>${homeExtras()}${db.books.some((x) => x.demo) ? "<p class=muted>Includes sample books. Remove them in settings.</p>" : ""}${db.notes.length ? "<h2>From your journal</h2>" + noteCard(db.notes[Math.floor(Date.now() / 86400000) % db.notes.length]) : ""}`,
    library,
    reader,
    journal,
    insights,
  ][tab]();
  if (tab === 2) {
    main.querySelector("h1").outerHTML =
      '<div class="panorama"><h1>Reading room</h1></div>';
  }
}
let shelfList = false;
function shelfMenu() {
  pop(
    "Library options",
    `<div class=menu><button onclick="modal.close();toggleEdit()">Arrange books</button><button onclick="manage()">Manage collections</button><button onclick="room()">Customize room</button><button onclick="db.face=!db.face;save();modal.close();render()">Show ${db.face ? "spines" : "covers"}</button><button onclick="modal.close();poster('',null,visibleBooks)">Share shelf image</button></div>`,
  );
}
function library() {
  let names = [
    ...new Set([
      "All books",
      ...statuses,
      ...collections(),
      ...db.logs
        .filter((l) => l.done)
        .map((l) => l.date.slice(0, 4) + " Finished"),
      ...db.books.map((b) => b.format),
    ]),
  ];
  if (!names.includes(filter)) filter = "";
  return `<div class=row><h1 class=grow>Library</h1>${editing ? '<button class=primary onclick="toggleEdit()">Done</button>' : `<button class=icon aria-label="Search library" onclick="$('#filters').hidden=!$('#filters').hidden;if(!$('#filters').hidden)$('#search').focus()">${icon("search")}</button><button class=icon aria-label="Library options" onclick="shelfMenu()">${icon("more")}</button>`}</div>
 ${editing ? "<p class=muted>Drag to move. Select 2–6 books to stack.</p>" + toolsBar() : `<div id=filters ${query || sort ? "" : "hidden"}><input id=search type=search placeholder="Search books and authors" value="${esc(query)}" oninput="query=this.value;showShelf()"><select onchange="sort=this.value;showShelf()">${options(["Custom", "Title", "Author", "Rating"], sort)}</select></div><div class="row controls"><select class=grow aria-label="Choose shelf" onchange="filter=this.value;render()">${options(names, filter)}</select><button class=icon aria-label="Switch view" onclick="shelfList=!shelfList;render()">${icon(shelfList ? "books" : "list")}</button><button class=icon aria-label="Arrange books" onclick="toggleEdit()">${icon("edit")}</button></div>`}
 <div id=results>${showShelf(true)}</div>`;
}
let visibleBooks = [];
function showShelf(html = false) {
  let a = db.books.filter(
    (b) =>
      (!filter ||
        filter === "All books" ||
        db.logs.some(
          (l) =>
            l.id === b.id &&
            l.done &&
            filter === l.date.slice(0, 4) + " Finished",
        ) ||
        b.shelves?.includes(filter) ||
        [b.status, b.shelf, b.format].includes(filter)) &&
      [b.title, b.author, b.category, b.series]
        .join(" ")
        .toLowerCase()
        .includes(query.toLowerCase()),
  );
  if (sort === "Rating") a.sort((a, b) => (b.rating || 0) - (a.rating || 0));
  else if (["Title", "Author"].includes(sort))
    a.sort((a, b) =>
      String(a[sort.toLowerCase()]).localeCompare(b[sort.toLowerCase()]),
    );
  a = a.filter((b) => !layout().hidden.includes(b.id));
  visibleBooks = a;
  const ordered = units(a)
    .flatMap((x) => x.ids || [])
    .map(find)
    .filter(Boolean);
  let s =
    "<p class=count>" +
    a.length +
    (a.length === 1 ? " book" : " books") +
    "</p>";
  if (!a.length)
    s +=
      "<article>" +
      (query
        ? "No books found. Try another title."
        : "Your shelf is empty. Add a book to get started.") +
      "</article>";
  s +=
    !shelfList || editing
      ? shelf(a)
      : ordered
          .map(
            (b) =>
              `<section class=listBook onclick="detail('${b.id}')">${cover(b)}<div class=grow><h3>${esc(b.title)}</h3>${esc(b.author)}<p class=muted>${esc(b.status)} · ${pct(b)}%</p></div>›</section>`,
          )
          .join("");
  if (html) return s;
  $("#results").innerHTML = s;
}
function room() {
  pop(
    "Reading room",
    `${roomOptions()}<label>Wood finish</label><input type=color style="height:54px" value="${db.wood || "#484848"}" onchange="db.wood=this.value;layout().wood=this.value;save();render()"><label>Add an ornament</label>${Array.from(
      "🪴🌵🌷🐈🐱🕰🕯🏺🌻🐚🦉🌿🪻🧸🍄🪷",
    )
      .map((d) => `<button onclick="decorate('${d}')">${d}</button>`)
      .join(
        "",
      )}<input type=file accept="image/*" onchange="photo(this,decorate)"><button onclick="layout().items.splice(layout().items.findLastIndex(x=>x.d),layout().items.some(x=>x.d)?1:0);save();render()">Remove last</button>`,
  );
}
function decorate(d) {
  if (tab !== 1) go(1);
  if (!editing) toggleEdit();
  arrange("decor", d);
  modal.close();
}
function photo(input, cb) {
  let f = input.files[0];
  if (!f) return;
  let im = new Image();
  im.onload = () => {
    let c = document.createElement("canvas"),
      r = Math.min(1, 600 / Math.max(im.width, im.height));
    c.width = im.width * r;
    c.height = im.height * r;
    c.getContext("2d").drawImage(im, 0, 0, c.width, c.height);
    cb(c.toDataURL("image/webp", 0.78));
    URL.revokeObjectURL(im.src);
  };
  im.src = URL.createObjectURL(f);
}

let draft = "",
  hits = [],
  newBook = {};
const field = (k, v = "", type = "text", attrs = "") =>
    `<label>${{ total: "Total pages", page: "Current page", seriesIndex: "Series number", height: "Height (mm)", rating: "Rating out of 5", books: "Books this year", minutes: "Minutes", isbn: "ISBN" }[k] || k}</label><input name="${k}" value="${esc(v)}" type="${type}" ${attrs}>`,
  values = (f) => Object.fromEntries(new FormData(f));
function edit(b = {}) {
  newBook = { ...b };
  draft = b.image || "";
  const text = (k) => field(k, b[k]);
  pop(
    b.id ? "Edit book" : "Add book",
    `${b.id ? "" : `<form id=catalog onsubmit="event.preventDefault();lookup(this.q.value)"><div class=row><input class=grow name=q placeholder="Title, author or ISBN" oninput="queueLookup(this.value)" required><button>Search</button></div><div class=row>${native ? '<button type=button onclick="ReactNativeWebView.postMessage(&quot;isbn&quot;)">ISBN scan</button>' : ""}<button type=button onclick="editPhotos()">Book photos</button></div><div id=hits></div></form>`}
 <form id=metadata onsubmit="event.preventDefault();storeBook(this,'${b.id || ""}')">
 ${field("title", b.title, "text", "required") + text("author")}
 <div class=pair><div>${field("total", b.total, "number", "min=0")}</div><div>${field("page", b.page || 0, "number", "min=0")}</div></div>
 <label>Reading status</label><select name=status>${options(statuses, b.status)}</select>
 <label>Format</label><select name=format>${options(["Physical", "Ebook", "Audiobook"], b.format)}</select>
 <details><summary>Collection & book details</summary>${["shelf", "series", "seriesIndex", "publisher", "year", "height", "language", "description", "category", "isbn"].map(text).join("")}</details>
 <details><summary>Dates, rating & review</summary>${["started", "finished"].map((k) => field(k, b[k], "date")).join("") + field("rating", b.rating, "number", "min=0 max=5 step=.5")}<textarea placeholder="Review" name=review>${esc(b.review)}</textarea></details>
 <div class=photoEditor>${photoRows(newBook, true)}</div><details><summary>Shelf appearance</summary>${field("color", b.color || colors[db.books.length % 8], "color", 'style="height:50px"')}<label><input type=checkbox name=face ${b.face ? "checked" : ""}> Display face out</label></details>
 <details><summary>Lending</summary>${text("borrower") + ["lent", "returned"].map((k) => field(k, b[k], "date")).join("")}</details>
 <button class="primary wide">Save book</button></form>`,
  );
}
function duplicate(b) {
  return db.books.some(
    (x) =>
      x.id !== b.id &&
      ((b.isbn && b.isbn === x.isbn) ||
        [x.title, x.author].join().toLowerCase() ===
          [b.title, b.author].join().toLowerCase()),
  );
}
async function storeBook(f, id) {
  let b = { ...newBook, ...values(f), id: id || uid(), image: draft };
  b.total = +b.total;
  b.page = +b.page;
  if (b.total && b.page > b.total) return alert("Page exceeds length");
  if (
    duplicate(b) &&
    !await askUser("This book may already be on your shelf.", "Add anyway", "Open existing")
  )
    return detail(
      db.books.find(
        (x) =>
          x.id !== b.id &&
          ((b.isbn && b.isbn === x.isbn) ||
            [x.title, x.author].join().toLowerCase() ===
              [b.title, b.author].join().toLowerCase()),
      ).id,
    );
  b.face = f.elements.face.checked;
  if (b.status === statuses[2]) b.page = b.total || b.page;
  syncFinish(b);
  if (b.image?.startsWith("https:")) cacheImage({ ...b });
  if (b.borrower !== newBook.borrower && b.borrower) {
    b.returned = "";
    b.lent = day();
  }
  if (id) Object.assign(find(id), b, { face: !!b.face, demo: false });
  else db.books.unshift(b);
  current = b.id;
  if (!id) {
    filter = query = "";
    shelfList = false;
    tab = 1;
    editing = false;
  }
  save();
  modal.close();
  render();
}
function detail(id, origin) {
  if (!find(id)) return;
  current = id;
  let b = book();
  pop(
    "Book details",
    `${detailExtras(b)}
 <div class=row><button class=primary onclick="go(2)">Read</button><button onclick="logEntry()">Log pages</button><button onclick="addNote()">Note</button><button onclick="edit(book())">Edit</button></div>
 ${b.review ? "<article>" + esc(b.review) + '<p><button onclick="poster(book().review,book())">Share review</button></p></article>' : ""}
 <button class="wide" onclick="editPhotos(book())">Front, spine & back</button>
 ${memberships(b)}
 <details><summary>Reading history</summary><button onclick="reread()">Start another read</button><h2>History</h2>${(b.reads || []).map((r) => "<article>" + esc(r.started) + " – " + esc(r.finished) + " ★ " + esc(r.rating) + "<p>" + esc(r.review) + "</p></article>").join("")}${historyList(db.logs.filter((l) => l.id === id))}</details>${db.notes
   .filter((n) => n.id === id)
   .map(noteCard)
   .join(
     "",
   )}<button class="danger wide" onclick="removeBook()">Delete book</button>`,
  );
  if (!origin?.inMain) render();
  flyBook(b,origin,$(".overview .book"));
}

async function removeBook() {
  if (await askUser("Delete this book and its notes and logs?")) {
    purge([current]);
    modal.close();
  }
}
function purge(ids) {
  for (let l of Object.values(db.layouts || {})) {
    for (let item of l.items)
      if (item.ids) item.ids = item.ids.filter((id) => !ids.includes(id));
    l.items = l.items.filter((item) => item.d || item.ids.length);
    l.hidden = l.hidden.filter((id) => !ids.includes(id));
  }
  for (let k of ["books", "logs", "notes"])
    db[k] = db[k].filter((x) => !ids.includes(x.id));
  if (ids.includes(db.timer?.id)) delete db.timer;
  if (ids.includes(notesFilter)) notesFilter = "";
  current = filter = "";
  save();
  render();
}
function durationText(seconds) {
  let s = Math.max(0, Math.round(seconds));
  return (
    [
      Math.floor(s / 3600) + "h",
      Math.floor((s % 3600) / 60) + "m",
      (s % 60) + "s",
    ]
      .filter((x) => !x.startsWith("0"))
      .join(" ") || "0s"
  );
}
function historyList(a) {
  return (
    a
      .map(
        (l) =>
          `<article>${esc(find(l.id)?.title)} · Read ${esc(l.round || 1)}<p>${esc(l.date)} · ${durationText(l.seconds)} · ${l.pages} pages ${l.done ? "✓" : ""}</p></article>`,
      )
      .join("") || "No sessions yet."
  );
}
function reader() {
  let t = db.timer;
  if (t) current = t.id;
  return (
    "<h1>Reading room</h1>" +
    (!book()
      ? "Add a book to start."
      : `<article>${t ? esc(book().title) : pick()}<div id=clock>${clockText()}</div><div class=row>${t ? `<button onclick="pause()">${t.start ? "Pause" : "Resume"}</button><button class=primary onclick="logEntry(true)">Finish session</button><button onclick="askUser('Discard timer?').then(ok=>{if(ok){delete db.timer;save();render()}})">Discard</button>` : `<div class=duration><button onclick="$('#limit').value='';$('#clock').textContent=clockText()">∞</button>${[10, 20, 30, 60].map((n) => `<button onclick="$('#limit').value=${n};$('#limit').dispatchEvent(new Event('input'))">${n}m</button>`).join("")}</div><input id=limit oninput="previewTimer(this)" type=number min=0 placeholder="Custom minutes" aria-label="Minutes for countdown"><button class=primary onclick="start()">Start reading</button><button onclick="logEntry()">Manual log</button>`}</div><details><summary>Sound & clock</summary>${ambience()}</details></article><h2>Recent sessions</h2>${
          [...new Set(db.logs.map((l) => l.date))]
            .sort()
            .reverse()
            .map(
              (d) =>
                "<small>" +
                d +
                "</small>" +
                historyList(db.logs.filter((l) => l.date === d)),
            )
            .join("") || "Start a session to build your streak."
        }`)
  );
}
let audio, noise;
function sound() {
  audio ??= new AudioContext();
  audio.resume();
}

function start() {
  if (!$("#limit").checkValidity() || +$("#limit").value > 1440)
    return alert("Enter up to 1,440 minutes.");
  buzz();
  sound();
  book().demo = false;
  db.lastRead = book().id;
  book().started ||= day();
  if (book().status !== statuses[2]) book().status = statuses[1];
  db.timer = {
    id: book().id,
    start: Date.now(),
    ms: 0,
    limit: Math.max(0, +$("#limit").value) * 60000,
  };
  save();
  render();
}
function elapsed(t = db.timer) {
  return t ? t.ms + (t.start ? Date.now() - t.start : 0) : 0;
}
function pause() {
  let t = db.timer;
  t.ms = elapsed();
  t.start = t.start ? 0 : Date.now();
  save();
  render();
}
function clockText() {
  let t = db.timer,
    s = Math.floor(
      (t?.limit ? Math.max(0, t.limit - elapsed()) : elapsed()) / 1000,
    );
  return [Math.floor(s / 3600), Math.floor(s / 60) % 60, s % 60]
    .map((x) => String(x).padStart(2, "0"))
    .join(":");
}
setInterval(() => {
  let t = db.timer;
  if (t?.start && t.limit && elapsed() >= t.limit) {
    t.ms = t.limit;
    t.start = 0;
    save();
    go(2);
    logEntry(true);
    if (audio) {
      let o = audio.createOscillator();
      o.connect(audio.destination);
      o.start();
      o.stop(audio.currentTime + 0.3);
    }
  }
  if ($("#literary")) $("#literary").textContent = literary();
  if (db.timer && $("#clock")) $("#clock").textContent = clockText();
}, 500);
function logEntry(timer = false) {
  if (timer) current = db.timer.id;
  if (timer && db.timer.start) pause();
  let b = book(),
    duration = elapsed(),
    suggested = timer ? estimate(b) : b.page;
  if (timer) {
    const uuid = uid(),
      endedAt = Date.now();
    db.logs.unshift({
      id: b.id,
      uuid,
      source: "timer",
      date: day(),
      round: b.round || 1,
      seconds: Math.round(duration / 1000),
      pages: 0,
      done: false,
      endedAt,
      startedAt: endedAt - duration,
    });
    delete db.timer;
    save();
    render();
    timer = uuid;
  }
  pop(
    "Log reading",
    `<form onsubmit="event.preventDefault();commitLog(this,'${b.id}','${timer || ""}')">${esc(b.title)}${field("date", day(), "date", "required max=" + day()) + (timer ? `<p>Duration · ${durationText(duration / 1000)}</p><input type=hidden name=minutes value="${duration / 60000}">` : field("minutes", 0, "number", "min=0 step=any required")) + field("page", suggested, "number", "required min=" + b.page + (b.total ? " max=" + b.total : ""))}<label><input type=checkbox name=done> Finished book</label><br><button class=primary>Save session</button></form>`,
  );
}
function commitLog(f, id, timer) {
  db.lastRead = id;
  buzz();
  let v = values(f),
    b = find(id),
    done = !!v.done || (!!b.total && +v.page === b.total),
    page = done && b.total ? b.total : +v.page;
  const original = timer ? db.logs.find((l) => l.uuid === timer) : null;
  if (timer) db.logs = db.logs.filter((l) => l.uuid !== timer);
  db.logs.unshift({
    uuid: timer || uid(),
    id,
    date: v.date,
    source: timer ? "timer" : "manual",
    endedAt: original?.endedAt || Date.now(),
    startedAt:
      original?.startedAt || Date.now() - Math.round(v.minutes * 60000),
    seconds: Math.round(v.minutes * 60),
    pages: page - b.page,
    done: done && b.status !== statuses[2],
    round: b.round || 1,
  });
  b.started ||= v.date;
  if (done) b.finished = v.date;
  b.demo = false;
  b.page = page;
  b.status = statuses[done ? 2 : 1];
  save();
  modal.close();
  render();
}

function insights() {
  let year = month.slice(0, 4),
    a = db.logs.filter((l) => l.date.startsWith(year)),
    m = a.filter((l) => l.date.startsWith(month)),
    days = new Set(db.logs.map((l) => l.date)),
    d = new Date(),
    streak = 0;
  if (!days.has(day(d))) d.setDate(d.getDate() - 1);
  while (days.has(day(d))) {
    streak++;
    d.setDate(d.getDate() - 1);
  }
  let start = new Date(month + "-01T12:00"),
    count = new Date(+year, +month.slice(5), 0).getDate(),
    done = a.filter((l) => l.done);
  return `<h1>Stats</h1><input type=month value="${month}" onchange="if(this.value){month=this.value;render()}"><h2>${year} in books</h2>${statsExtra(a, m, done)}<h2>Calendar</h2><article>${durationText(sum(m, "seconds"))} · ${sum(m, "pages")} pages this month<p class=calendar>${Array.from("SMTWTFS", (x) => "<span>" + x + "</span>").join("") + "<i></i>".repeat(start.getDay()) + Array.from({ length: count }, (_, i) => heat(i + 1)).join("")}</p></article>${["Physical", "Ebook", "Audiobook"].map((f) => f + " · " + minutes(a.filter((l) => find(l.id)?.format === f)) + " min").join("　")}<h2>Finished reads</h2>${done.map((l) => cover(find(l.id))).join(" ") || "Log a finish to see it here."}<details><summary>Monthly history</summary>${historyList(m)}</details><details><summary>Achievements</summary><div class=grid>${achievements()}</div></details>`;
}

function settings() {
  pop(
    "Settings",
    `<form onsubmit="event.preventDefault();(db.goals??={})[month.slice(0,4)]=+this.elements.books.value;db.daily=+this.elements.minutes.value;save();go(tab)">${field("books", yearGoal(), "number", "min=1 required") + field("minutes", db.daily, "number", "min=1 required")}<button>Save goals</button></form><details><summary>Room & cloud sync</summary><div class=menu>${preferences()}</div></details><details><summary>Backups & imports</summary><div class=menu><button onclick="backup()">Export JSON</button><button onclick="backup('csv')">CSV</button><button onclick="backup('md')">Notes</button><label>Restore JSON or import CSV / Kindle clippings</label><input type=file onchange="importFile(this.files[0])"></div></details><button class="wide danger" onclick="askUser('Remove unchanged sample books?').then(ok=>{if(ok){purge(db.books.filter(b=>b.demo).map(b=>b.id));modal.close()}})">Remove samples</button><details><summary>Licenses &amp; credits</summary>${readifyCredits}</details>`,
  );
}

async function importFile(f) {
  if (!f) return;
  let str = await f.text();
  try {
    if (f.name.endsWith(".json")) {
      let v = JSON.parse(str);
      if (!validBackup(v)) throw Error();
      if (
        !["books", "logs", "notes", "decor"].every((k) =>
          Array.isArray(v[k]),
        ) ||
        v.books.some((b) => !/^\w+$/.test(b.id) || !b.title) ||
        v.logs.some((l) => !v.books.some((b) => b.id === l.id))
      )
        throw Error();
      if (await askUser("Replace your library?")) {
        db = v;
        current = filter = query = "";
        save();
        go(1);
      }
      return;
    }
    let rows = f.name.toLowerCase().endsWith(".txt")
      ? str
          .split("==========")
          .map((x) => x.trim().split(/\r?\n/))
          .filter((a) => a.length >= 3)
          .map((a) => ({
            title: a[0].replace(/ \([^)]*\)$/, ""),
            author: a[0].match(/\(([^()]*)\)$/)?.[1],
            pageNumber: a[1].match(/page\s+(\d+)/i)?.[1],
            noteKind: /your note/i.test(a[1]) ? "Note" : "Highlight",
            highlight: a.slice(2).join("\n").trim(),
          }))
      : Papa.parse(str, { header: true, skipEmptyLines: true }).data;
    let books = [],
      notes = [],
      logs = [],
      skip = 0;
    for (let r of rows) {
      r.highlight ||=
        r.Highlight ||
        r["Highlighted Text"] ||
        r["划线内容"] ||
        r["摘录"] ||
        r["笔记内容"] ||
        r.Quote ||
        r.Note;
      let title =
          r.Title ||
          r.title ||
          r["Book Title"] ||
          r.Name ||
          r.Book ||
          r.bookName ||
          r["书名"] ||
          r["图书名称"],
        author =
          r.Author ||
          r.author ||
          r.Authors ||
          r["Author(s)"] ||
          r.bookAuthor ||
          r["作者"] ||
          "",
        isbn = (r.ISBN13 || r.isbn || r.ISBN || "").replace(/[^0-9X]/g, ""),
        status =
          { read: statuses[2], "currently-reading": statuses[1] }[
            r["Exclusive Shelf"]
          ] || mapStatus(r.status || r.Status || r["Reading Status"]),
        total =
          +(r["Number of Pages"] || r.Pages || r.pages || r.total || 0) || 0;
      if (!title) {
        skip++;
        continue;
      }
      let norm = (s) =>
          s
            .normalize("NFKD")
            .toLowerCase()
            .replace(/[^\p{L}\p{N}]/gu, ""),
        b = db.books
          .concat(books)
          .find(
            (b) =>
              (isbn && b.isbn === isbn) ||
              norm(b.title + b.author) === norm(title + author),
          );
      if (!b) {
        b = {
          id: uid(),
          title,
          author,
          isbn,
          total,
          page: Math.max(
            0,
            Math.min(
              total || Infinity,
              +r.page || (status === statuses[2] ? total : 0),
            ),
          ),
          status,
          format: r.format || r.Format || (r.highlight ? "Ebook" : "Physical"),
          color: colors[books.length % 8],
          rating: r["My Rating"] || r.rating,
          review: r["My Review"] || r.review,
          shelf: r.Bookshelves?.split(",")[0].trim() || r.shelf || r.Collection,
          shelves:
            r.Bookshelves?.split(",")
              .slice(1)
              .map((n) => n.trim())
              .filter(Boolean) || [],
        };
        books.push(b);
        if (status === statuses[2])
          logs.push({
            id: b.id,
            date: importDate(r["Date Read"] || r.finished),
            seconds: 0,
            pages: 0,
            done: true,
          });
      } else if (!r.highlight) {
        skip++;
        continue;
      }
      if (r.highlight) {
        if (
          notes
            .concat(db.notes)
            .some((n) => n.id === b.id && n.text === r.highlight)
        )
          skip++;
        else
          notes.push({
            id: b.id,
            text: r.highlight,
            date: day(),
            kind: r.noteKind || (r.Note && !r.Highlight ? "Note" : "Highlight"),
            page: parseInt(r.pageNumber || r.Page || r["页码"], 10) || 0,
          });
      }
    }
    let msg =
      books.length +
      " books, " +
      notes.length +
      " highlights, " +
      skip +
      " skipped";
    if (
      await askUser(
        msg +
          "\n" +
          books
            .slice(0, 5)
            .map((b) => b.title)
            .join("\n") +
          "\nImport?",
      )
    ) {
      db.books.push(...books);
      db.notes.unshift(...notes);
      db.logs.push(...logs);
      filter = query = sort = "";
      save();
      go(1);
      alert(msg);
    }
  } catch {
    alert("Cannot read this file");
  }
}
/*MODULES*/
render();
