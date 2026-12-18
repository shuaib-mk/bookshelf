let editing = false,
  selected = [],
  layoutKey = () => filter || "All books";
function layout() {
  db.layouts ??= {};
  if (!Object.hasOwn(db.layouts, layoutKey()))
    Object.defineProperty(db.layouts, layoutKey(), {
      writable: true,
      enumerable: true,
      configurable: true,
      value: null,
    });
  return (db.layouts[layoutKey()] ??= {
    items: db.decor.map((d) => ({ key: uid(), d, size: 54 })),
    hidden: [],
  });
}
function units(list) {
  let l = layout(),
    used = new Set(l.hidden),
    map = new Map(list.map((b) => [b.id, b]));
  let arr = l.items
    .map((x) => {
      if (x.d) return x;
      let ids = x.ids.filter((id) => map.has(id) && !used.has(id));
      ids.forEach((i) => used.add(i));
      return ids.length ? { ...x, ids } : null;
    })
    .filter(Boolean);
  for (let b of list) if (!used.has(b.id)) arr.push({ key: b.id, ids: [b.id] });
  if (sort && sort !== "Custom")
    arr.sort(
      (a, b) =>
        list.indexOf(map.get(a.ids?.[0])) - list.indexOf(map.get(b.ids?.[0])),
    );
  return arr;
}
function width(b) {
  return Math.min(44, Math.max(14, Math.round((b.total || 220) * 0.075)));
}
function spine(b, flat = false) {
  let w = width(b),
    h = b.height
      ? Math.max(115, Math.min(165, b.height * 0.7))
      : 128 + (Math.abs(fingerprint(b.id)) % 30);
  const length = flat ? 139 : h;
  const size = Math.max(
    9,
    Math.min(w - 2, 14, ((length - 16) * 1.8) / Math.max(1, b.title.length)),
  );
  return `<div class="binding ${flat ? "flat" : ""}" style="--c:${b.color};width:${flat ? 139 : w}px;height:${flat ? Math.min(26, w) : h}px">${b.spine ? '<img src="' + esc(b.spine) + '">' : '<b style="font-size:' + size + 'px">' + esc(b.title) + "</b>" + ""}</div>`;
}
function shelf(list) {
  let a = units(list),
    rows = [[]],
    space = 0,
    max = Math.floor(Math.min(innerWidth * 0.91, 954) * 0.875) - 3;
  for (let x of a) {
    let b = find(x.ids?.[0]),
      stack = x.ids?.length > 1,
      face = x.face ?? (db.face || b?.face),
      w = x.d ? x.size : stack ? 139 : face ? 94 : width(b);
    if (space + w + 5 > max) {
      rows.push([]);
      space = 0;
    }
    let inner = x.d
      ? x.d.startsWith("data:")
        ? '<img draggable="false" style="object-fit:contain;object-position:bottom" width="' +
          w +
          '" height="' +
          w +
          '" src="' +
          esc(x.d) +
          '">'
        : esc(x.d)
      : stack
        ? x.ids.map((id) => spine(find(id), true)).join("")
        : face
          ? cover(b)
          : spine(b);
    rows
      .at(-1)
      .push(
        `<div data-key="${x.key}" role=button tabindex=0 aria-label="${esc(b?.title || "Decoration")}" class="unit ${selected.includes(x.key) ? "selected" : ""}" style="width:${w}px;font-size:${w * 0.85}px" onclick="choose('${x.key}',this)" onkeydown="if(event.key==='Enter')this.click()">${inner}</div>`,
      );
    space += w + 5;
  }
  return (
    '<div class="case ' +
    (editing ? "editing" : "") +
    '">' +
    rows.map((r) => "<div class=shelf>" + r.join("") + "</div>").join("") +
    "</div>"
  );
}
function choose(key, source) {
  if (tab === 0) filter = db.chosen || "";
  let x = layout().items.find((x) => x.key === key) || { ids: [key] };
  if (editing) {
    selected = selected.includes(key)
      ? selected.filter((k) => k !== key)
      : selected.concat(key);
    showShelf();
    return;
  }
  if (x.d) {
    if (tab !== 1) go(1);
    toggleEdit();
    selected = [key];
    render();
    return;
  }
  if (x.ids.length > 1) {
    stackEditor(x);
    return;
  }
  viewBook(x.ids[0], key, "hero", bookOrigin(source));
}
function arrange(action, d) {
  let l = layout(),
    a = l.items,
    items = a.filter((x) => selected.includes(x.key)),
    x = items[0];
  if (action === "decor") a.push({ key: uid(), d, size: 54 });
  else if (!x) return alert("Select an item first");
  else if (action === "stack") {
    let ids = items.flatMap((i) => i.ids || []);
    if (x.ids?.length > 1 && items.length === 1)
      a.splice(a.indexOf(x), 1, ...ids.map((id) => ({ key: id, ids: [id] })));
    else if (ids.length >= 2 && ids.length <= 6 && items.every((x) => x.ids)) {
      x.ids = ids;
      l.items = a.filter((i) => i === x || !items.includes(i));
    } else return alert("Select 2–6 books or one stack to separate.");
  } else if (action === "face" && x.ids?.length === 1)
    x.face = !(x.face ?? (db.face || find(x.ids[0]).face));
  else if (action === "remove") {
    l.hidden.push(...items.flatMap((i) => i.ids || []));
    l.items = a.filter((i) => !items.includes(i));
  } else if (x.d && action === "size")
    x.size = Math.max(24, Math.min(108, x.size + d));
  selected = [];
  save();
  render();
}
function toolsBar() {
  return editing
    ? `<aside><button onclick="arrange('stack')">Stack / split</button><button onclick="room()">Decor</button><button onclick="arrange('face')">Face</button><button onclick="arrange('size',-10)">−</button><button onclick="arrange('size',10)">+</button><button onclick="arrange('remove')">Remove</button></aside>`
    : "";
}
function toggleEdit() {
  shelfList = false;
  editing = !editing;
  selected = [];
  sort = query = "";
  if (editing) {
    let l = layout();
    l.items = units(db.books.filter((b) => !l.hidden.includes(b.id)));
    save();
  }
  render();
}
let held;
document.addEventListener("pointerdown", (e) => {
  let el = e.target.closest(".editing .unit");
  if (!el) return;
  let rect = el.getBoundingClientRect();
  const items = layout().items;
  const rows = [...document.querySelectorAll(".case .shelf")].map((row) => ({
    rect: row.getBoundingClientRect(),
    slots: [...row.querySelectorAll(".unit")].map((node) => ({
      right: node.getBoundingClientRect().right,
      index: items.findIndex((item) => item.key === node.dataset.key),
    })),
  }));
  held = {
    el,
    key: el.dataset.key,
    x: e.clientX,
    y: e.clientY,
    rect,
    rows,
    scrollY,
    original: items.slice(),
    pointer: e.pointerId,
  };
});
document.addEventListener("pointermove", (e) => {
  if (!held || held.pointer !== e.pointerId) return;
  let h = held;
  if (!h.clone) {
    if (Math.hypot(e.clientX - h.x, e.clientY - h.y) < 6) return;
    buzz();
    h.clone = h.el.cloneNode(true);
    document.body.append(h.clone);
    h.clone.style.cssText +=
      ";position:fixed;pointer-events:none;z-index:20;transform:scale(1.05);filter:drop-shadow(0 10px 12px black)";
  }
  h.clone.style.left = h.rect.left + e.clientX - h.x + "px";
  h.clone.style.top = h.rect.top + e.clientY - h.y + "px";
  if (e.clientY < 70 || e.clientY > innerHeight - 90)
    scrollBy(0, e.clientY < 70 ? -15 : 15);
  // Keep drop slots stable while the books around them animate.
  const y = e.clientY + scrollY - h.scrollY;
  const slots = h.rows.find(
    ({ rect }) => y >= rect.top && y <= rect.bottom,
  )?.slots;
  if (!slots?.length) return;
  let a = layout().items,
    i = a.findIndex((x) => x.key === h.key),
    j = (slots.find((slot) => slot.right >= e.clientX) || slots.at(-1)).index;
  if (i < 0 || j < 0 || i === j) return;
  let before = new Map(
    [...document.querySelectorAll(".case .unit")].map((n) => [
      n.dataset.key,
      n.getBoundingClientRect(),
    ]),
  );
  a.splice(j, 0, ...a.splice(i, 1));
  showShelf();
  document.querySelectorAll(".case .unit").forEach((n) => {
    let r = before.get(n.dataset.key),
      s = n.getBoundingClientRect();
    if (n.dataset.key === h.key) n.style.opacity = 0.15;
    else if (r && !matchMedia("(prefers-reduced-motion:reduce)").matches)
      n.animate(
        [
          {
            transform: "translate(" + (r.x - s.x) + "px," + (r.y - s.y) + "px)",
          },
          { transform: "none" },
        ],
        { duration: 160, easing: "ease-out" },
      );
  });
});
function release(e) {
  if (held?.pointer !== e.pointerId) return;
  if (held?.clone) {
    if (e.type === "pointercancel") layout().items = held.original;
    buzz();
    held.clone.remove();
    save();
    render();
  }
  held = null;
}
document.addEventListener("pointerup", release);
document.addEventListener("pointercancel", release);
function modelMarkup(b) {
  const w = Math.min(53, Math.max(15, 8 + (b.total || 220) * 0.087));
  // Quarter-round joins between the spine and the two boards.
  const binding = [-1, 1]
    .flatMap((sign) =>
      Array.from({ length: 5 }, (_, i) => {
        const a = ((i + 0.5) * Math.PI) / 10;
        const x = -90 - 4 * Math.cos(a),
          z = sign * (w / 2 - 4 + 4 * Math.sin(a));
        return (
          '<i class="join" style="transform:translate3d(' +
          x +
          "px,0," +
          z +
          "px) rotateY(" +
          (-90 + (sign * a * 180) / Math.PI) +
          "deg);--tone:" +
          (0.09 + 0.32 * Math.cos(a)) +
          '"></i>'
        );
      }),
    )
    .join("");
  return `<div class=model style="--depth:${w}px;--c:${b.color}"><div class=front>${jacket(b, "image")}</div><div class=back>${jacket(b, "back")}</div><div class=side>${jacket(b, "spine")}</div>${binding}<i class="board recto"><i></i></i><i class="board verso"><i></i></i><div class=edges></div><div class=topEdge></div><div class=bottomEdge></div></div>`;
}
function viewBook(id, key, initial = "hero", origin) {
  let b = find(id);
  if (!b) return;
  current = id;

  pop(
    "",
    `<div class=stage>${modelMarkup(b)}</div><h2>${esc(b.title)}</h2>${esc(b.author)}<div class=angles><button id=frontView>Front</button><button id=turn>Spine</button><button id=backView>Back</button></div><aside><button onclick="detail('${id}',bookOrigin(document.querySelector('.model')))">Details</button><button onclick="editPhotos(book())">Photos</button><button id=hide>Remove</button></aside>`,
  );
  if (!b.back && b.isbn && $(".code")) {
    try {
      let c = canvas(160, 40);
      JsBarcode(c, b.isbn, { height: 38, displayValue: false, margin: 3 });
      c.style.width = "100%";
      $(".code").replaceWith(c);
    } catch {}
  }
  if (b.image) {
    let glow = new Image();
    glow.src = b.image;
    glow.className = "glow";
    modal.prepend(glow);
  }

  let m = $(".model"),
    s = $(".stage"),
    x = initial === "hero" ? -12 : 0,
    y = { hero: 34, cover: 0, spine: 90, back: 180 }[initial] ?? 34,
    z = 1,
    p = new Map(),
    last = null,
    tap = null,
    dist = 0;
  const read = document.createElement("button");
  read.textContent = "Read";
  read.onclick = () => openPaper(b);
  $("#hide").before(read);
  let poseFrame = 0;
  function pose() {
    poseFrame = 0;
    if (!m.isConnected || !modal.open) return;
    const angle = (y * Math.PI) / 180;
    m.style.setProperty(
      "--pageLight",
      0.09 + 0.35 * Math.max(0, Math.cos(angle)),
    );
    m.style.setProperty(
      "--tiltLight",
      0.12 + 0.24 * Math.cos((x * Math.PI) / 180),
    );
    m.style.setProperty("--shine", 50 + 42 * Math.sin(angle) + "%");
    m.style.setProperty("--shade", 0.07 + 0.34 * Math.abs(Math.sin(angle)));
    s.style.setProperty(
      "--shadowWidth",
      Math.max(64, Math.abs(Math.cos(angle)) * 200 * z) + "px",
    );
    s.style.setProperty("--cast", 12 * Math.sin(angle) + "px");
    for (const [id, deg] of [
      ["frontView", 0],
      ["turn", 90],
      ["backView", 180],
    ])
      $("#" + id).setAttribute(
        "aria-pressed",
        String(Math.cos(angle - (deg * Math.PI) / 180) > 0.96),
      );
    m.style.transform =
      "rotateX(" + x + "deg) rotateY(" + y + "deg) scale3d(" + [z, z, z] + ")";
  }
  pose();
  flyBook(b, origin, m);
  function rotateTo(deg) {
    x = 0;
    z = 1;
    y = deg + 360 * Math.round((y - deg) / 360);
    m.style.transition = "transform 235ms ease-out";
    pose();
  }
  $("#frontView").onclick = () => rotateTo(0);
  $("#turn").onclick = () =>
    rotateTo(Math.abs((((y % 360) + 360) % 360) - 90) < 1 ? 0 : 90);
  $("#backView").onclick = () => rotateTo(180);
  $("#hide").onclick = () => {
    let l = layout();
    l.hidden.push(id);
    save();
    render();
    pop("Removed from shelf", "<button id=undo>Undo</button>");
    $("#undo").onclick = () => {
      l.hidden = l.hidden.filter((i) => i !== id);
      save();
      modal.close();
      render();
    };
  };
  s.onpointerdown = (e) => {
    m.style.transition = "none";
    s.setPointerCapture(e.pointerId);
    p.set(e.pointerId, e);
    tap =
      p.size === 1 ? { x: e.clientX, y: e.clientY, time: Date.now() } : null;
    if (!tap) last = null;
  };
  s.onpointermove = (e) => {
    let a = p.get(e.pointerId);
    if (!a) return;
    if (tap && Math.hypot(tap.x - e.clientX, tap.y - e.clientY) > 6) {
      tap = null;
      last = null;
    }
    p.set(e.pointerId, e);
    if (p.size === 2) {
      let [a, b] = p.values(),
        d = Math.hypot(a.clientX - b.clientX, a.clientY - b.clientY);
      if (dist) z = Math.min(1.6, Math.max(0.5, (z * d) / dist));
      dist = d;
    } else {
      y += (e.clientX - a.clientX) * 0.8;
      x = Math.max(-85, Math.min(85, x - (e.clientY - a.clientY) * 0.5));
    }
    if (!poseFrame) poseFrame = requestAnimationFrame(pose);
  };
  s.onpointerup = s.onpointercancel = (e) => {
    if (e.type === "pointerup" && tap && Date.now() - tap.time < 240) {
      if (
        last &&
        tap.time - last.time < 300 &&
        Math.hypot(tap.x - last.x, tap.y - last.y) < 28
      ) {
        rotateTo(Math.cos((y * Math.PI) / 180) < 0 ? 0 : 180);
        last = null;
      } else last = tap;
    }
    tap = null;
    p.delete(e.pointerId);
    dist = 0;
  };
}
function openCover(id, source) {
  const unit = source.closest(".unit");
  if (unit) return choose(unit.dataset.key, unit);
  if (source.closest(".overview"))
    return viewBook(id, id, "hero", bookOrigin(source));
  detail(id, bookOrigin(source));
}
function bookOrigin(node) {
  if (!node || matchMedia("(prefers-reduced-motion:reduce)").matches) return;
  const r = (
    node.matches(".model") ? node.parentElement : node
  ).getBoundingClientRect();
  return {
    r,
    node,
    inMain: main.contains(node),
    angle: node.matches(".model")
      ? node.style.transform
      : node.querySelector(".binding")
        ? "rotateY(90deg)"
        : "rotateY(0deg)",
  };
}
let returnSpot, finishFlight;
function returnBook() {
  const source = modal.querySelector(".stage>.model,.overview .book");
  if (!source || !returnSpot || returnSpot.id !== current) return false;
  finishFlight?.();
  const from = bookOrigin(source),
    spot = returnSpot;
  returnSpot = null;
  if (!from) return false;
  const node = spot.node.isConnected
    ? spot.node
    : [...main.querySelectorAll(".unit,[data-book]")].find((n) =>
        spot.key ? n.dataset.key === spot.key : n.dataset.book === spot.id,
      );
  const r = node?.getBoundingClientRect();
  if (!r || !r.width || r.bottom < 35 || r.top > innerHeight - 80) {
    const fade = modal.animate([{ opacity: 1 }, { opacity: 0 }], {
      duration: 155,
    });
    fade.onfinish = () => {
      if (source.isConnected) modal.close();
    };
    return true;
  }
  modal.close();
  flyBook(book(), from, node, true);
  return true;
}
function flyBook(b, from, target, returning = false) {
  if (!from || !target || !from.r.width) return;
  finishFlight?.();
  if (!returning && from.inMain)
    returnSpot = { id: b.id, key: from.node.dataset.key, node: from.node };
  const toDetails = !!target.closest(".overview");
  if (toDetails) {
    for (const node of modal.querySelectorAll(
      ":scope > :not(.overview),.overview > .grow",
    )) {
      node.animate(
        [
          { opacity: 0, transform: "translateY(6px)" },
          { opacity: 1, transform: "none" },
        ],
        { duration: 270, delay: 55, easing: "ease-out", fill: "backwards" },
      );
    }
  }
  const isModel = target.matches(".model");
  // Keep the final cover on screen throughout the Home transition. No texture
  // swap, extra modal or hidden frame at either endpoint.
  if (from.node.matches(".book.face") && target.matches(".book.face")) {
    target.getAnimations().forEach((animation) => animation.cancel());
    const dest = target.getBoundingClientRect();
    const dx = from.r.left + from.r.width / 2 - dest.left - dest.width / 2;
    const dy = from.r.top + from.r.height / 2 - dest.top - dest.height / 2;
    const sx = from.r.width / dest.width,
      sy = from.r.height / dest.height;
    const frame = (p, angle) => ({
      transform:
        "translate3d(" +
        dx * (1 - p) +
        "px," +
        dy * (1 - p) +
        "px,0) perspective(760px) rotateY(" +
        angle +
        "deg) scale(" +
        (sx + (1 - sx) * p) +
        "," +
        (sy + (1 - sy) * p) +
        ")",
      zIndex: 4,
    });
    target.animate(
      [
        frame(0, 0),
        { ...frame(0.46, returning ? -15 : 17), offset: 0.46 },
        frame(1, 0),
      ],
      {
        duration: 390,
        easing: "cubic-bezier(.32,.08,.18,1)",
      },
    );
    return;
  }
  const r = (isModel ? target.parentElement : target).getBoundingClientRect();
  const layer = document.createElement("div");
  layer.className = "flight";
  const model = isModel
    ? target
    : from.node.matches(".model")
      ? from.node
      : null;
  if (model) layer.append(model.cloneNode(true));
  else layer.innerHTML = modelMarkup(b);
  (returning ? document.body : modal).append(layer);
  if (returning)
    layer.animate(
      [{ backgroundColor: "#141414db" }, { backgroundColor: "transparent" }],
      { duration: 330, easing: "ease-out" },
    );
  const copy = layer.firstElementChild;
  copy.style.transition = "none";
  const slot = returning ? target : from.node;
  const shelfItem = slot.matches(".unit");
  const spine = !!slot.querySelector(".binding");
  const slotRect = returning ? r : from.r;
  const lean = shelfItem ? getComputedStyle(slot).transform : "none";
  const depth = parseFloat(copy.style.getPropertyValue("--depth"));
  const fit = (rect, angle, scale) => {
    if (!shelfItem) return pos(rect, angle, scale);
    const perspective =
      1 / (1 + ((spine ? 94 : depth / 2) * slot.offsetHeight) / 270000);
    return pos(rect, angle, 1).replace(
      "scale3d(1,1,1)",
      (lean === "none" ? "" : lean) +
        " scale3d(" +
        [
          (slot.offsetWidth / (spine ? depth : 182)) * perspective,
          (slot.offsetHeight / 270) * perspective,
          (slot.offsetHeight / 270) * perspective,
        ] +
        ")",
    );
  };
  const pos = (rect, rotation, scale) =>
    "translate3d(" +
    (rect.left + rect.width / 2 - 91) +
    "px," +
    (rect.top + rect.height / 2 - 135) +
    "px,0) perspective(1000px) scale3d(" +
    [scale, scale, scale] +
    ") " +
    rotation;
  const mid = {
    left: (from.r.left + from.r.width / 2 + r.left + r.width / 2) / 2,
    top: (from.r.top + from.r.height / 2 + r.top + r.height / 2) / 2 - 12,
    width: 0,
    height: 0,
  };
  const end = isModel ? 1 : r.height / 270;
  const start = from.node.matches(".model") ? 1 : from.r.height / 270;
  const timing = {
    duration: toDetails ? 395 : 380,
    easing: "cubic-bezier(.25,.65,.32,1)",
  };
  if (shelfItem) {
    // The shelf label and photo are the actual first and last frames.
    const holder = document.createElement("div");
    holder.className = "case snapshot";
    const visual = slot.cloneNode(true);
    visual.style.cssText += ";transform:none;translate:none;visibility:visible";
    holder.append(visual);
    layer.append(holder);
    const snapshotFrame = (p) => ({
      transform:
        "translate3d(" +
        (slotRect.left +
          slotRect.width / 2 -
          slot.offsetWidth / 2 +
          (mid.left - slotRect.left - slotRect.width / 2) * p) +
        "px," +
        (slotRect.top +
          slotRect.height / 2 -
          slot.offsetHeight / 2 +
          (mid.top - slotRect.top - slotRect.height / 2) * p) +
        "px,0) " +
        (lean === "none" ? "" : lean) +
        " scale(" +
        (1 + p * 0.45) +
        ")",
      opacity: p === 0 ? 1 : 0,
    });
    holder.animate(
      returning
        ? [
            snapshotFrame(0.36),
            { ...snapshotFrame(0.36), offset: 0.84 },
            snapshotFrame(0),
          ]
        : [
            snapshotFrame(0),
            { ...snapshotFrame(0.36), offset: 0.16 },
            { ...snapshotFrame(0.36), offset: 1 },
          ],
      timing,
    );
    // Opacity on the preserve-3d element flattens its faces during rotation.
    const fadeLayer = document.createElement("div");
    fadeLayer.style.cssText = "position:absolute;inset:0";
    layer.prepend(fadeLayer);
    fadeLayer.append(copy);
    fadeLayer.animate(
      returning
        ? [{ opacity: 1 }, { opacity: 1, offset: 0.84 }, { opacity: 0 }]
        : [{ opacity: 0 }, { opacity: 1, offset: 0.16 }, { opacity: 1 }],
      timing,
    );
  }
  const anim = copy.animate(
    [
      { transform: (returning ? pos : fit)(from.r, from.angle, start) },
      {
        transform: pos(
          mid,
          "rotateX(-7deg) rotateY(" +
            (spine || from.angle === "rotateY(90deg)" ? 58 : 24) +
            "deg)",
          (start + end) * (toDetails ? 0.535 : 0.56),
        ),
        offset: 0.44,
      },
      {
        transform: (returning ? fit : pos)(
          r,
          isModel
            ? target.style.transform
            : target.querySelector(".binding")
              ? "rotateY(90deg)"
              : "rotateY(0deg)",
          end,
        ),
      },
    ],
    timing,
  );
  target.style.visibility = "hidden";
  from.node.style.visibility = "hidden";
  const finish = () => {
    if (finishFlight !== finish) return;
    finishFlight = null;
    target.style.visibility = from.node.style.visibility = "";
    layer.remove();
    modal.removeEventListener("pointerdown", finish, true);
    modal.removeEventListener("close", finish);
  };
  finishFlight = finish;
  if (!returning) modal.addEventListener("pointerdown", finish, true);
  if (!returning) modal.addEventListener("close", finish);
  anim.onfinish = anim.oncancel = finish;
}
