const faces = [
  ["image", "Front"],
  ["spine", "Spine"],
  ["back", "Back"],
];
let photoSession = null;
const sideName = (k) => (k === "image" ? "cover" : k);
const classicBlurbs = {
  "The Secret Garden":
    "Mary Lennox arrives at a house full of locked rooms. Outside, a robin leads her to a door hidden beneath the ivy.",
  "Pride and Prejudice":
    "Elizabeth Bennet trusts her first impressions. A disastrous dance, an unexpected proposal and a letter will put that confidence to the test.",
  "Little Women":
    "Four sisters grow up in a New England household where money is scarce and each has a different idea of what a happy life might be.",
  Emma: "Emma Woodhouse has a gift for arranging other people’s lives. Her latest attempt at matchmaking brings a quiet village to the brink of scandal.",
  "Jane Eyre":
    "An orphan takes a position as governess at Thornfield Hall. The house holds a secret that will test her hard-won independence.",
  Dracula:
    "A young solicitor journeys into the mountains of Transylvania. His journal is the first piece of a story told in letters, diaries and newspaper cuttings.",
  "The Odyssey":
    "A sailor struggles to return to Ithaca. At home, his wife and son face their own battle to keep his household from falling apart.",
  Persuasion:
    "Eight years after Anne Elliot was persuaded to break an engagement, the man she refused returns to her circle.",
};
function jacket(b, key) {
  const title = esc(b.title),
    author = esc(b.author);
  let html;
  if (key === "image") {
    html =
      classicArt(b) ||
      `<div class="typeset"><small>q04ti editions</small><strong>${title}</strong><span>✦</span><i>${author}</i></div>`;
  } else if (key === "back") {
    const info = [
      b.publisher,
      b.year,
      b.language,
      b.total ? b.total + " pages" : "",
    ]
      .filter(Boolean)
      .join(" · ");
    const description =
      b.description ||
      ((b.demo || b.id?.startsWith("sample")) && classicBlurbs[b.title]) ||
      "";
    html = `<div class="blurb"><small>${esc(b.series || b.category || "q04ti Shelf")}</small><strong>${title}</strong><i>${author}</i><p>${description ? esc(description.slice(0, 230)) : '<span class="printerMark">❦</span>'}</p><footer>${esc(info)}${b.isbn ? "<div class=code></div>" + esc(b.isbn) : ""}</footer></div>`;
  } else html = `<span class=spineLabel>${title}</span>`;
  if (!b[key]) return html;
  return (
    html + '<img alt="" src="' + esc(b[key]) + '" onerror="this.remove()">'
  );
}
function photoRows(b, inForm = false) {
  return `${inForm ? "<p class=muted>Book photos · Optional</p>" : ""}<div class=triptych>${faces
    .map(([key, name]) => {
      const art = key === "image" ? classicArt(b) : "";
      return `<button type=button onclick="${inForm ? "editPhotos(null," : "photoAction("}'${key}')"><span class="swatch sw-${key}">${b[key] ? '<img src="' + esc(b[key]) + '" alt="' + name + '">' : art || "+"}</span><span>${name}</span></button>`;
    })
    .join("")}</div>`;
}
function editPhotos(b = null, key) {
  const f = $("#metadata");
  if (f) {
    const vals = values(f);
    const updated = {
      ...newBook,
      ...vals,
      face: f.elements.face.checked,
      image: draft,
    };
    photoSession = {
      form: true,
      b: updated,
      offset: modal.scrollTop,
      query: $("#catalog [name=q]")?.value || "",
      expanded: Array.from(f.querySelectorAll("details"), (item) => item.open),
    };
  } else if (b) photoSession = { form: false, b };
  if (!photoSession) return;
  if (key) return photoAction(key);
  const item = photoSession.b;
  pop(
    "Book photos",
    `<p>${esc(item.title || "New book")}</p>${photoRows(item)}
 <p class=muted>Choose a side to photograph it or use an image from your gallery. Missing sides use a matching design.</p>
 <button class="wide primary" onclick="finishPhotos()">Done</button>`,
  );
}
function finishPhotos() {
  const session = photoSession;
  if (!session) return modal.close();
  photoSession = null;
  if (session.form) {
    edit(session.b);
    if ($("#catalog [name=q]")) $("#catalog [name=q]").value = session.query;
    document
      .querySelectorAll("#metadata details")
      .forEach((node, i) => (node.open = session.expanded[i]));
    modal.scrollTop = session.offset;
  } else viewBook(session.b.id, session.b.id, session.last || "hero");
}
function applyPhoto(key, src, color) {
  const { b, form } = photoSession;
  b[key] = src;
  if (color) b.color = color;
  if (key === "image") {
    draft = src;
    if (src.startsWith("https:") && !form) cacheImage({ ...b });
  }
  photoSession.last = sideName(key);
  if (!form) {
    b.demo = false;
    save();
    render();
  }
  editPhotos();
}
function photoAction(key) {
  const { b } = photoSession;
  const label = faces.find((a) => a[0] === key)[1];
  pop(
    label + (key === "spine" ? "" : " cover"),
    `<div class=menu>
 <button id=takePhoto>Take photo</button>
 <button onclick="$('#gallery').click()">Choose from gallery</button>
 <input hidden id=gallery type=file accept="image/*" onchange="activePhoto={kind:'${sideName(key)}',b:photoSession.b,session:photoSession};loadScan(this.files[0])">
 ${key === "image" ? "<button id=findCover>Find cover by ISBN or title</button>" : ""}
 ${b[key] ? "<button id=clearPhoto>Remove image</button>" : ""}
 </div><button class=wide onclick="editPhotos()">All sides</button><div id=coverOptions></div>`,
  );
  $("#takePhoto").onclick = () => {
    startScan(sideName(key), b, photoSession);
    if (native) $("#capture").click();
  };
  if ($("#clearPhoto"))
    $("#clearPhoto").onclick = async () => {
      if (await askUser("Remove this image?")) applyPhoto(key, "");
    };
  if ($("#findCover")) $("#findCover").onclick = () => fetchJackets(b);
}
async function fetchJackets(b) {
  const el = $("#coverOptions"),
    q = encodeURIComponent(
      b.isbn || [b.title, b.author].filter(Boolean).join(" "),
    );
  if (!q) {
    el.textContent = "Enter a title or ISBN first.";
    return;
  }
  el.textContent = "Looking up editions…";
  const urls = [
    "https://openlibrary.org/search.json?limit=10&fields=cover_i,title,first_publish_year&q=" +
      q,
    "https://www.googleapis.com/books/v1/volumes?q=" + q,
  ];
  const loaded = await Promise.allSettled(
    urls.map(async (url) => {
      const r = await fetch(url, { signal: AbortSignal.timeout(12000) });
      if (!r.ok) throw Error();
      return r.json();
    }),
  );
  if (!el.isConnected) return;
  const ol = (loaded[0].value?.docs || [])
    .filter((i) => i.cover_i)
    .map((i) => "https://covers.openlibrary.org/b/id/" + i.cover_i + "-M.jpg");
  const google = (loaded[1].value?.items || [])
    .map((i) => i.volumeInfo.imageLinks?.thumbnail?.replace("http:", "https:"))
    .filter(Boolean);
  const choices = [...new Set([...ol, ...google])];
  el.textContent = choices.length
    ? "Select the cover that matches your edition."
    : "No matching covers. Try a different ISBN or use a photo.";
  const grid = document.createElement("div");
  grid.className = "coverChoices";
  el.append(grid);
  for (const url of choices) {
    const btn = document.createElement("button"),
      im = new Image();
    im.alt = "Book cover";
    im.src = url;
    im.onerror = () => {
      btn.remove();
      if (!grid.childElementCount)
        el.textContent = "Could not load covers. Try a photo instead.";
    };
    btn.append(im);
    grid.append(btn);
    btn.onclick = async () => {
      let src = url;
      try {
        const r = await fetch(url, { signal: AbortSignal.timeout(9000) });
        if (!r.ok) throw Error();
        const blob = await r.blob();
        if (!blob.type.startsWith("image/")) throw Error();
        src = await new Promise((resolve, reject) => {
          let reader = new FileReader();
          reader.onload = () => resolve(reader.result);
          reader.onerror = reject;
          reader.readAsDataURL(blob);
        });
      } catch {}
      if (el.isConnected) applyPhoto("image", src);
    };
  }
}
function dismissSheet() {
  if(!photoSession&&returnBook())return;
  if (photoSession && modal.open) {
    if ($("#metadata")) {
      photoSession = null;
      modal.close();
    } else if ($(".triptych")) finishPhotos();
    else editPhotos();
  } else modal.close();
}
modal.addEventListener("cancel", (e) => {
  if (photoSession || returnSpot) {
    e.preventDefault();
    dismissSheet();
  }
});
modal.addEventListener("close", () => {
  if (!modal.open) photoSession = null;
});

function pickedPhotos() {
  let out = {};
  for (const [key] of faces) if (newBook[key]) out[key] = newBook[key];
  return out;
}
