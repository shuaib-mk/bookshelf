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
  const preview = typeof webStock === "function";
  pop(
    esc(b.title),
    `<canvas id=leaf aria-label="Reading page"></canvas>
 <div class=paperNav><button id=prevLeaf aria-label="Previous page">‹</button><button id=editLeaf>Text</button><small id=folioNumber></small><button id=typeLeaf aria-label="Reading settings">Aa</button><button id=nextLeaf aria-label="Next page">›</button></div>
 <button id=showTools aria-label="Show reading controls">Aa</button>
 <div id=readingPrefs hidden>
 <label>Text size<input id=point type=range min=14 max=${preview?32:30}></label>
 <label>Line spacing<input id=leading type=range ${preview?"min=10.5 max=16.5 step=0.5":"min=12 max=20"}></label>
 <label>Margins<input id=inset type=range min=12 max=${preview?46:48}></label>
 ${preview ? '<label>Paper<select id=stock><option>Classic</option><option>Fine</option><option>Linen</option><option>Recycled</option></select></label><label>Texture<input type=range min=0 max=100 id=strength></label><label>Page sounds<input type=checkbox id=bookSounds></label>' : ""}
 <div class=row><button id=nightLeaf></button><button id=doneLeaf>Done</button></div></div>`,
  );
  const leaf = $("#leaf"),
    ctx = leaf.getContext("2d"),
    W = 720;
  const settings = $("#readingPrefs");
  const opts = (db.readingStyle ??= {
    point: preview ? 17 : 20,
    leading: preview ? 11.5 : 15,
    inset: preview ? 20 : 24,
    night: false,
  });
  if(preview){
    $("#bookSounds").checked=!!db.bookSounds;
    $("#bookSounds").onchange=e=>{db.bookSounds=e.target.checked;save(true)};
    opts.stock ??= "Recycled";
    opts.strength ??= 70;
    for(const key of ["stock","strength"]){
      const control=$("#"+key);
      control.value=opts[key];
      control.onchange=()=>{
        opts[key]=key==="strength"?Number(control.value):control.value;
        refresh();
        save(true);
      };
    }
  }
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
    offsets,
    printing,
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
    step = (size * opts.leading) / 10 * (preview ? 1.18 : 1);
    if(preview) inset=Math.max(inset,(W-(opts.point*34+40)*ratio)/2+opts.inset*ratio);
    rows = Math.max(1, Math.floor((H - 82 * ratio) / step));
    face = size + 'px "Anthropic Serif",Georgia,serif';
    ctx.font = face;
    lines = [];
    const limit = W - 2 * inset,
      space = ctx.measureText(" ").width,
      cache = new Map();
    // Cache individual word advances instead of measuring every partial line.
    if(preview)printing=printInfo(b.paperText);
    const body=printing?.body??b.paperText;
    offsets=[];
    let cursor=0;
    for (const para of body.split("\n")) {
      let start=cursor;
      cursor+=para.length+1;
      if(printing?.layout(ctx,para,start,lines,offsets,size,face,limit,rows))continue;
      const indent=para.startsWith("\u2003")?"\u2003":"";
      let line = indent, used = indent ? size : 0;
      let first=true;
      for (const match of para.matchAll(/\S+/g)) {
        const word=match[0];
        const wordStart=cursor-para.length-1+match.index;
        if (!word) continue;
        let w = cache.get(word);
        if (w === undefined) {
          w = ctx.measureText(word).width;
          if (cache.size < 15000) cache.set(word, w);
        }
        if (!first && used + space + w > limit) {
          offsets.push(start);
          start=wordStart;
          first=true;
          lines.push(line);
          line = "";
          used = 0;
        }
        if (w <= limit) {
          used += w + (first ? 0 : space);
          line += (first ? "" : " ") + word;
          first=false;
          continue;
        }
        let pos=wordStart;
        first=false;
        for (const ch of word) {
          const advance = ctx.measureText(ch).width;
          if (used + advance > limit) {
            offsets.push(start);
            start=pos;
            lines.push(line);
            line = "";
            used = 0;
          }
          pos+=ch.length;
          line += ch;
          used += advance;
        }
      }
      offsets.push(start);
      lines.push(line);
    }
    count = Math.ceil(lines.length / rows);
    let lineNo=0;
    while(lineNo+1<offsets.length && offsets[lineNo+1]<=(b.paperOffset||0)) lineNo++;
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
    if(preview) webStock(c,opts,b.id,n,W/leaf.clientWidth);
    c.fillStyle = opts.night ? "#e0e0df" : "#232323";
    c.font = face;
    lines
      .slice(n * rows, (n + 1) * rows)
      .forEach((line, i) => printing
        ? printing.draw(c,line,n*rows+i,inset,size+(W/leaf.clientWidth)*40+i*step,W-2*inset,size)
        : c.fillText(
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
    if(preview)webStock(c,opts,b.id,index,W/leaf.clientWidth);
    c.globalAlpha = preview ? .106 : .066;
    c.drawImage(current, 0, 0);
    return {
      dir,
      top: current,
      under: pageAt(index + dir),
      reverse,
      t: 0,
      y,
      angle: preview ? (y<H/2?-.42:.42) : 0,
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
    const distance = preview ? W*t : (W * t) / Math.abs(nx);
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

  function settle(d, commit = true, speed = 0) {
    if (!d || busy) return;
    busy = true;
    leaf.setAttribute("aria-busy","true");
    if(preview && db.bookSounds && (commit || d.t>.06)){
      const flick=Math.min(1,Math.abs(speed)/1800);
      const audio=new Audio(!commit?"riffle.wav":flick>.78?"flutter.wav":"paper.wav");
      const rate={Fine:1.13,Linen:.94,Recycled:.88}[opts.stock]||1;
      audio.volume=!commit?.17:flick>.78?.29:.48;
      audio.playbackRate=commit?Math.min(1.31,Math.max(1,rate+.12+flick*.18)):.87;
      audio.play().catch(()=>{});
    }
    const tilt = d.angle,
      from = d.t,
      target = Number(commit),
      time = performance.now();
    function frame(now) {
      if (!leaf.isConnected || !modal.open) return;
      let u = reduced
        ? 1
        : Math.min(
            1,
            (now - time) / (preview ? (commit?470:280) : Math.max(80, 395 * Math.abs(target - from))),
          );
      if(preview)u=turnEase(Math.max(0,u));
      if (u < 1) {
        draw(
          d,
          from + (target - from) * (preview ? u : 1 - (1 - u) ** 2),
          tilt * (1 - u) + (!preview && from === 0 ? 0.38 * Math.sin(Math.PI * u) : 0),
        );
        requestAnimationFrame(frame);
        return;
      }
      if (commit) {
        index += d.dir;
        b.paperIndex = index;
        b.paperOffset = offsets[index * rows];
        save(true);
      }
      refresh(commit ? d.under : d.top);
      busy = false;
      leaf.setAttribute("aria-busy","false");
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
        lastX:e.clientX, lastTime:e.timeStamp, speed:0,
        id: e.pointerId,
      };
    }
  };
  leaf.onpointermove = (e) => {
    if (drag?.id !== e.pointerId) return;
    const dx = drag.x - e.clientX;
    if(preview && e.timeStamp>drag.lastTime){
      drag.speed=.35*drag.speed+.65*1000*(drag.lastX-e.clientX)/(e.timeStamp-drag.lastTime);
      drag.lastTime=e.timeStamp;
      drag.lastX=e.clientX;
    }
    if (!drag.d && Math.abs(dx) > (preview?3:5))
      drag.d = start(
        preview ? Math.sign(dx) : drag.x - leaf.getBoundingClientRect().left < leaf.clientWidth / 2
          ? -1
          : 1,
        preview ? (drag.anchor<H/2?0:H) : drag.anchor,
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
      if(preview){
        const width=leaf.clientWidth, x=Math.max(0,dx*drag.d.dir-2);
        const sense=drag.d.y===0?-1:1;
        const weight=Math.min(1,Math.abs(drag.anchor/H-.5)*2);
        const curl=(.22+.12*weight)*(1-.54*Math.min(1,x/width));
        const manual=Math.atan2(sense*Math.max(0,sense*(drag.y-e.clientY)),Math.max(x,36));
        drag.d.angle=Math.max(-.82,Math.min(.82,manual*(.48+.52*weight)+sense*curl*(1-Math.min(1,Math.abs(manual)))));
        drag.d.t=Math.min(.7,x/(2*width*Math.cos(drag.d.angle)));
      }
      if (!pendingFrame)
        pendingFrame = requestAnimationFrame(() => {
          pendingFrame = 0;
          if (drag?.d) draw(drag.d, drag.d.t, drag.d.angle);
        });
    }
  };
  leaf.onpointerup = (e) => {
    if (drag?.id !== e.pointerId) return;
    if (drag.d && preview) {
      const fraction=drag.d.t*2*Math.cos(drag.d.angle);
      const speed=e.timeStamp-drag.lastTime>90?0:drag.speed*drag.d.dir;
      settle(drag.d,(fraction>=.27&&speed> -450)||(fraction>=.14&&speed>=720),speed);
    } else if (drag.d) settle(drag.d, drag.d.t > 0.13);
    else if (
      Math.abs(drag.x - e.clientX) < 6 &&
      e.offsetX > leaf.clientWidth * 0.32 &&
      e.offsetX < leaf.clientWidth * 0.68
    )
      tools(!leaf.classList.contains("tools"));
    else if (Math.abs(drag.x - e.clientX) < 6)
      settle(start(e.offsetX < leaf.clientWidth / 2 ? -1 : 1, preview ? (drag.anchor<H/2?0:H) : drag.anchor));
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
