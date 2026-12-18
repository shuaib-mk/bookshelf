// Text is paginated once. During a gesture only the two adjacent bitmaps are used.
function openPaper(b, edit = false) {
  if (!b.paperText || edit) {
    pop(
      "Reading text",
      `<p>Paste text or choose a UTF-8 .txt file. It becomes part of this book in your library and backups.</p>
 <input type=file id=txtFile accept=".txt,text/plain"><textarea id=manuscript rows=8 placeholder="Paste a chapter here" maxlength=1000000></textarea>
 <button class=wide id=startPaper>Read text</button>${b.paperText ? "<button class=wide id=resumePaper>Cancel</button>" : ""}`,
    );
    const field = $("#manuscript");
    field.value = b.paperText || "";
    $("#txtFile").onchange = async (e) => {
      const f = e.target.files[0];
      if (!f) return;
      try {
        if (f.size > 4000000) throw Error();
        const t = await f.text();
        if (t.length > 1000000 || t.includes("\0")) throw Error();
        field.value = t;
      } catch {
        alert("Choose a plain text file under one million characters.");
      }
    };
    if ($("#resumePaper")) $("#resumePaper").onclick = () => openPaper(b);
    $("#startPaper").onclick = () => {
      let text = field.value.trim();
      if (!text) return alert("Add some text first.");
      if (text !== b.paperText) {
        b.paperText = text;
        b.paperIndex = 0;
        b.paperOffset = 0;
        b.demo = false;
        save(true);
      }
      openPaper(b);
    };
    return;
  }
  pop(
    esc(b.title),
    `<canvas id=leaf aria-label="Reading page"></canvas>
 <div class=paperNav><button id=prevLeaf aria-label="Previous page">‹</button><button id=editLeaf>Text</button><small id=folioNumber></small><button id=typeLeaf aria-label="Reading settings">Aa</button><button id=nextLeaf aria-label="Next page">›</button></div>
 <button id=showTools aria-label="Show reading controls">Aa</button>
 <div id=readingPrefs hidden>
 <label>Text size<input id=point type=range min=14 max=30></label>
 <label>Line spacing<input id=leading type=range min=12 max=20></label>
 <label>Margins<input id=inset type=range min=12 max=48></label>
 <div class=row><button id=nightLeaf></button><button id=doneLeaf>Done</button></div></div>`,
  );
  const leaf = $("#leaf"),
    ctx = leaf.getContext("2d"),
    W = 720;
  const settings = $("#readingPrefs");
  const opts = (db.readingStyle ??= {
    point: 20,
    leading: 15,
    inset: 24,
    night: false,
  });
  const tools = (visible) => {
    leaf.classList.toggle("tools", visible);
    settings.hidden = true;
  };
  $("#showTools").onclick = () => {
    tools(true);
    settings.hidden = false;
  };
  $("#typeLeaf").onclick = () => (settings.hidden = !settings.hidden);
  $("#doneLeaf").onclick = () => tools(false);
  let H,
    face,
    rows,
    step,
    inset,
    size,
    lines,
    count,
    index,
    drag,
    busy = false,
    current;
  function paginate() {
    const ratio = W / Math.max(leaf.clientWidth, 1);
    H = leaf.height = Math.round(Math.max(1, leaf.clientHeight) * ratio);
    size = opts.point * ratio;
    inset = Math.min(opts.inset * ratio, W * 0.23);
    step = (size * opts.leading) / 10;
    rows = Math.max(1, Math.floor((H - 82 * ratio) / step));
    face = size + 'px "Anthropic Serif",Georgia,serif';
    ctx.font = face;
    lines = [];
    const limit = W - 2 * inset,
      space = ctx.measureText(" ").width,
      cache = new Map();
    // Cache individual word advances instead of measuring every partial line.
    for (const para of b.paperText.split(/\r?\n/)) {
      let line = "",
        used = 0;
      for (const word of para.split(/\s+/)) {
        if (!word) continue;
        let w = cache.get(word);
        if (w === undefined) {
          w = ctx.measureText(word).width;
          if (cache.size < 15000) cache.set(word, w);
        }
        if (line && used + space + w > limit) {
          lines.push(line);
          line = "";
          used = 0;
        }
        if (w <= limit) {
          used += w + (line ? space : 0);
          line += (line ? " " : "") + word;
          continue;
        }
        for (const ch of word) {
          const advance = ctx.measureText(ch).width;
          if (used + advance > limit) {
            lines.push(line);
            line = "";
            used = 0;
          }
          line += ch;
          used += advance;
        }
      }
      lines.push(line);
    }
    count = Math.ceil(lines.length / rows);
    let offset = 0,
      lineNo = 0;
    while (
      lineNo < lines.length - 1 &&
      offset + lines[lineNo].length + 1 <= (b.paperOffset || 0)
    )
      offset += lines[lineNo++].length + 1;
    index = Math.max(
      0,
      Math.min(
        count - 1,
        b.paperOffset == null ? b.paperIndex | 0 : Math.floor(lineNo / rows),
      ),
    );
    refresh();
  }
  for (const key of ["point", "leading", "inset"]) {
    const input = $("#" + key);
    input.value = opts[key];
    input.onchange = () => {
      opts[key] = Number(input.value);
      paginate();
      save(true);
    };
  }
  $("#nightLeaf").onclick = () => {
    opts.night = !opts.night;
    refresh();
    save(true);
  };
  function pageAt(n) {
    const sheet = document.createElement("canvas");
    sheet.width = W;
    sheet.height = H;
    const c = sheet.getContext("2d");
    c.fillStyle = opts.night ? "#181818" : "#f6f6f4";
    c.fillRect(0, 0, W, H);
    c.fillStyle = opts.night ? "#e0e0df" : "#232323";
    c.font = face;
    lines
      .slice(n * rows, (n + 1) * rows)
      .forEach((line, i) =>
        c.fillText(
          line,
          inset,
          size + (W / leaf.clientWidth) * 40 + i * step,
          W - 2 * inset,
        ),
      );
    c.font = '24px "Anthropic Serif"';
    c.textAlign = "center";
    c.globalAlpha = 0.65;
    c.fillText(n + 1 + "   /   " + count, W / 2, H - 31);
    return sheet;
  }
  function refresh(sheet) {
    $("#nightLeaf").textContent = opts.night ? "Light paper" : "Dark paper";
    leaf.classList.toggle("night", !!opts.night);
    current = sheet || pageAt(index);
    ctx.drawImage(current, 0, 0);
    leaf.setAttribute(
      "aria-label",
      lines.slice(index * rows, (index + 1) * rows).join(" "),
    );
    $("#folioNumber").textContent = index + 1 + " / " + count;
    $("#prevLeaf").disabled = index === 0;
    $("#nextLeaf").disabled = index === count - 1;
  }
  leaf.width = W;
  paginate();
  const observer = new ResizeObserver(() => {
    if (!leaf.isConnected || !modal.open) {
      observer.disconnect();
      return;
    }
    if (
      leaf.clientWidth &&
      Math.abs(H - (W * leaf.clientHeight) / leaf.clientWidth) > 2
    )
      paginate();
  });
  observer.observe(leaf);
  modal.addEventListener("close", () => observer.disconnect(), { once: true });

  const reduced = matchMedia("(prefers-reduced-motion:reduce)").matches;
  function start(dir, y = H * 0.95) {
    if (index + dir < 0 || index + dir >= count) return null;
    const reverse = document.createElement("canvas");
    reverse.width = W;
    reverse.height = H;
    const c = reverse.getContext("2d");
    c.fillStyle = opts.night ? "#292929" : "#ecece9";
    c.fillRect(0, 0, W, H);
    c.globalAlpha = 0.066;
    c.drawImage(current, 0, 0);
    return {
      dir,
      top: current,
      under: pageAt(index + dir),
      reverse,
      t: 0,
      y,
      angle: 0,
    };
  }
  // Rotate into fold coordinates. The crease bisects the line from the
  // grabbed edge to the finger. Each strip retains its original paper UVs.
  function draw(d, t, angle) {
    d.t = t;
    d.angle = angle;
    if (reduced) return;
    if (t === 0) {
      ctx.drawImage(current, 0, 0);
      return;
    }
    ctx.drawImage(d.under, 0, 0);
    const nx = d.dir * Math.cos(angle),
      ny = Math.sin(angle);
    const radius = Math.min(52, Math.sqrt(t) * 105, (1 - t) * 240);
    const edgeX = d.dir > 0 ? W : 0;
    const distance = (W * t) / Math.abs(nx);
    const fx = edgeX - nx * distance,
      fy = d.y - ny * distance;
    ctx.save();
    ctx.transform(nx, ny, -ny, nx, fx, fy);
    const L = W + H + 400;
    function strip(bitmap, left, right, source, scale, shade) {
      ctx.save();
      ctx.beginPath();
      ctx.rect(left, -L, right - left, L * 2);
      ctx.clip();
      ctx.translate(left, 0);
      ctx.scale(scale, 1);
      ctx.translate(-source, 0);
      ctx.transform(nx, -ny, ny, nx, -fx * nx - fy * ny, fx * ny - fy * nx);
      ctx.drawImage(bitmap, 0, 0);
      if (shade) {
        ctx.fillStyle = shade;
        ctx.fillRect(0, 0, W, H);
      }
      ctx.restore();
    }
    const arc = (Math.PI * radius) / 2;
    strip(d.top, -L, -arc, -L, 1);
    if (radius > 0.1) {
      const edge = radius - arc;
      let g = ctx.createLinearGradient(edge, 0, edge + radius * 1.9, 0);
      g.addColorStop(0, "#0007");
      g.addColorStop(0.35, "#0003");
      g.addColorStop(1, "#0000");
      ctx.fillStyle = g;
      ctx.fillRect(edge, -L, radius * 1.9, 2 * L);
      const strips = 2 * Math.max(4, Math.ceil(radius / 4));
      for (let i = 0; i < strips; i++) {
        const a = (i * Math.PI) / strips,
          b = ((i + 1) * Math.PI) / strips;
        const x = radius * Math.sin(a) - arc,
          x2 = radius * Math.sin(b) - arc;
        const s = (x2 - x) / (radius * (b - a));
        const light =
          i < strips / 2
            ? "rgba(0,0,0," + 0.27 * Math.sin(a) ** 3 + ")"
            : "rgba(255,255,255," + 0.58 * Math.sin(a) ** 3 + ")";
        strip(
          i < strips / 2 ? d.top : d.reverse,
          Math.min(x, x2),
          Math.max(x, x2) + 1.2,
          radius * (s < 0 ? b : a) - arc,
          s,
          light,
        );
      }
    }
    // Reflect the flat reverse side about the same moving crease.
    ctx.save();
    ctx.beginPath();
    ctx.rect(-L, -L, L - arc + 1, 2 * L);
    ctx.clip();
    ctx.scale(-1, 1);
    ctx.transform(nx, -ny, ny, nx, -fx * nx - fy * ny, fx * ny - fy * nx);
    ctx.shadowColor = "#0006";
    ctx.shadowBlur = radius * 0.7;
    ctx.shadowOffsetX = d.dir * radius * 0.3;
    ctx.drawImage(d.reverse, 0, 0);
    ctx.restore();
    ctx.restore();
  }

  function settle(d, commit = true) {
    if (!d || busy) return;
    busy = true;
    const tilt = d.angle,
      from = d.t,
      target = Number(commit),
      time = performance.now();
    function frame(now) {
      if (!leaf.isConnected || !modal.open) return;
      const u = reduced
        ? 1
        : Math.min(
            1,
            (now - time) / Math.max(80, 395 * Math.abs(target - from)),
          );
      if (u < 1) {
        draw(
          d,
          from + (target - from) * (1 - (1 - u) ** 2),
          tilt * (1 - u) + (from === 0 ? 0.38 * Math.sin(Math.PI * u) : 0),
        );
        requestAnimationFrame(frame);
        return;
      }
      if (commit) {
        index += d.dir;
        b.paperIndex = index;
        b.paperOffset = 0;
        for (let i = 0; i < index * rows; i++)
          b.paperOffset += lines[i].length + 1;
        save(true);
      }
      refresh(commit ? d.under : d.top);
      busy = false;
    }
    requestAnimationFrame(frame);
  }
  $("#prevLeaf").onclick = () => settle(start(-1));
  $("#nextLeaf").onclick = () => settle(start(1));
  $("#editLeaf").onclick = () => openPaper(b, true);
  let pendingFrame;
  leaf.onpointerdown = (e) => {
    if (!busy && e.isPrimary) {
      leaf.setPointerCapture(e.pointerId);
      drag = {
        x: e.clientX,
        y: e.clientY,
        anchor: (e.offsetY / leaf.clientHeight) * H,
        id: e.pointerId,
      };
    }
  };
  leaf.onpointermove = (e) => {
    if (drag?.id !== e.pointerId) return;
    const dx = drag.x - e.clientX;
    if (!drag.d && Math.abs(dx) > 5)
      drag.d = start(
        drag.x - leaf.getBoundingClientRect().left < leaf.clientWidth / 2
          ? -1
          : 1,
        drag.anchor,
      );
    if (drag.d) {
      const progress = Math.max(0, (dx * drag.d.dir) / leaf.clientWidth);
      const dy = ((drag.y - e.clientY) / leaf.clientHeight) * H;
      const tilt = Math.max(
        -0.92,
        Math.min(0.92, Math.atan2(dy, Math.max(42, progress * W))),
      );
      drag.d.t = Math.min(0.72, progress / 2);
      drag.d.angle = tilt;
      if (!pendingFrame)
        pendingFrame = requestAnimationFrame(() => {
          pendingFrame = 0;
          if (drag?.d) draw(drag.d, drag.d.t, drag.d.angle);
        });
    }
  };
  leaf.onpointerup = (e) => {
    if (drag?.id !== e.pointerId) return;
    if (drag.d) settle(drag.d, drag.d.t > 0.13);
    else if (
      Math.abs(drag.x - e.clientX) < 6 &&
      e.offsetX > leaf.clientWidth * 0.32 &&
      e.offsetX < leaf.clientWidth * 0.68
    )
      tools(!leaf.classList.contains("tools"));
    else if (Math.abs(drag.x - e.clientX) < 6)
      settle(start(e.offsetX < leaf.clientWidth / 2 ? -1 : 1, drag.anchor));
    drag = null;
  };
  leaf.onpointercancel = () => {
    drag = null;
    ctx.drawImage(current, 0, 0);
  };
}
function askUser(message, yes = "Continue", no = "Cancel") {
  return new Promise((resolve) => {
    const box = document.createElement("dialog");
    box.className = "notice";
    box.innerHTML =
      "<p></p><div class=row>" +
      (no ? "<button class=reject></button>" : "") +
      "<button class=accept></button></div>";
    box.querySelector("p").textContent = message;
    if (no) box.querySelector(".reject").textContent = no;
    const accept = box.querySelector(".accept");
    accept.textContent = yes;
    box.onclick = (e) => {
      if (e.target.tagName === "BUTTON")
        box.close(e.target === accept ? "yes" : "no");
    };
    box.onclose = () => {
      box.remove();
      resolve(box.returnValue === "yes");
    };
    document.body.append(box);
    box.showModal();
  });
}
window.alert = (message) => askUser(message, "OK", null);
if (native) {
  let immersive = false;
  new MutationObserver(() => {
    const reading = modal.open && !!modal.querySelector("#leaf");
    if (reading === immersive) return;
    immersive = reading;
    native.postMessage(reading ? "reader:enter" : "reader:exit");
  }).observe(modal, {attributes:true, attributeFilter:["open"], childList:true});
}
