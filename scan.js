let scan, activePhoto;
function canvas(w, h) {
  let c = document.createElement("canvas");
  c.width = w;
  c.height = h;
  return c;
}
function startScan(kind, b = book(), session = null) {
  activePhoto = { kind, b, session };
  pop(
    "Photograph the " + kind,
    `<p>Place the ${kind} upright against a contrasting surface. Keep all four corners visible.</p><div id="camera" style="position:relative"><video autoplay muted playsinline style="width:100%;max-height:50vh"></video><div style="position:absolute;inset:8% ${kind === "spine" ? 43 : 23}%;border:2px solid #ffdb90"></div></div><button id="capture" disabled>Capture</button><label>Use a photo</label><input type=file accept="image/*" onchange="loadScan(this.files[0])">`,
  );
  const v = $("video"),
    btn = $("#capture");
  if (window.ReactNativeWebView) {
    $("#camera").remove();
    btn.disabled = false;
    btn.onclick = () => ReactNativeWebView.postMessage(kind);
    return;
  }
  navigator.mediaDevices
    ?.getUserMedia({ video: { facingMode: { ideal: "environment" } } })
    .then((stream) => {
      if (!v.isConnected || !modal.open) {
        stream.getTracks().forEach((t) => t.stop());
        return;
      }
      v.srcObject = stream;
      v.onloadedmetadata = () => (btn.disabled = false);
      btn.onclick = () => take(v, v.videoWidth, v.videoHeight);
    })
    .catch(() => {
      $("#camera")?.remove();
      btn.remove();
    });
}
function loadCameraImage(src) {
  let im = new Image();
  im.onload = () => take(im, im.width, im.height);
  im.src = src;
}
function stopCam() {
  $("video")
    ?.srcObject?.getTracks()
    .forEach((t) => t.stop());
}
modal.addEventListener("close", stopCam);
function loadScan(f) {
  if (!f) return;
  let im = new Image();
  im.onload = () => {
    take(im, im.width, im.height);
    URL.revokeObjectURL(im.src);
  };
  im.src = URL.createObjectURL(f);
}
function take(im, w, h) {
  stopCam();
  let r = Math.min(1, 1600 / Math.max(w, h));
  scan = canvas(w * r, h * r);
  scan.getContext("2d").drawImage(im, 0, 0, scan.width, scan.height);
  adjust();
}
function detect(c) {
  const { width: w, height: h } = c,
    d = c.getContext("2d").getImageData(0, 0, w, h).data;
  function edge(axis, end, at) {
    let n = axis ? w : h,
      m = axis ? h : w,
      best = 0,
      pos = 0.04 * n;
    for (let i = 3; i < n * 0.49; i += 2) {
      let score = 0;
      for (let j = Math.floor(m * (at - 0.08)); j < m * (at + 0.08); j += 3) {
        let p = end ? n - i : i,
          k = 4 * (axis ? j * w + p : p * w + j),
          step = axis ? 8 : 8 * w;
        for (let ch = 0; ch < 3; ch++)
          score += Math.abs(d[k + ch - step] - d[k + ch + step]);
      }
      if (score > best) {
        pos = i;
        best = score;
      }
    }
    return end ? n - pos : pos;
  }
  return [
    [0, 0],
    [1, 0],
    [1, 1],
    [0, 1],
  ].map(([x, y]) => [
    edge(true, x, y ? 0.78 : 0.22),
    edge(false, y, x ? 0.78 : 0.22),
  ]);
}
function adjust() {
  let pts = detect(scan),
    { width: w, height: h } = scan;
  pop(
    "Adjust corners",
    '<div class=row><button id=again>Retake</button><button class=primary id=keep>Keep</button></div><canvas id=outline style="display:block;max-height:64vh;max-width:100%;touch-action:none;margin:12px auto"></canvas>',
  );
  $("#again").onclick = () =>
    startScan(activePhoto.kind, activePhoto.b, activePhoto.session);
  let c = $("#outline");
  c.width = w;
  c.height = h;
  let ctx = c.getContext("2d"),
    index = -1;
  function draw() {
    ctx.drawImage(scan, 0, 0);
    ctx.strokeStyle = "#ffdb90";
    ctx.lineWidth = (w / c.clientWidth) * 2;
    ctx.beginPath();
    pts.forEach((p) => ctx.lineTo(...p));
    ctx.closePath();
    ctx.stroke();
    ctx.fillStyle = "#ffdb90";
    for (let p of pts) {
      ctx.beginPath();
      ctx.arc(...p, ctx.lineWidth * 5, 0, 7);
      ctx.fill();
    }
  }
  function loc(e) {
    let r = c.getBoundingClientRect();
    return [
      Math.max(0, Math.min(w - 1, ((e.clientX - r.left) * w) / r.width)),
      Math.max(0, Math.min(h - 1, ((e.clientY - r.top) * h) / r.height)),
    ];
  }
  c.onpointerdown = (e) => {
    c.setPointerCapture(e.pointerId);
    let [x, y] = loc(e),
      ds = pts.map(([a, b]) => Math.hypot(x - a, y - b));
    index = ds.indexOf(Math.min(...ds));
  };
  c.onpointermove = (e) => {
    if (index >= 0) {
      pts[index] = loc(e);
      draw();
    }
  };
  c.onlostpointercapture = () => (index = -1);
  draw();
  $("#keep").onclick = () => {
    let valid = pts.every(([x, y], i) => {
      let [a, b] = pts[(i + 1) % 4],
        [u, v] = pts[(i + 2) % 4];
      return (a - x) * (v - y) - (b - y) * (u - x) > 10;
    });
    if (valid) preview(warp(scan, pts));
    else alert("Keep the corners in clockwise order.");
  };
}
function warp(c, pts) {
  let [[x, y], [a, b], [u, v], [l, m]] = pts,
    dx = a - u,
    dy = b - v,
    ex = l - u,
    ey = m - v,
    s = x - a + u - l,
    t = y - b + v - m,
    det = dx * ey - ex * dy,
    g = (s * ey - ex * t) / det,
    k = (dx * t - s * dy) / det;
  let W = Math.max(
      8,
      Math.round((Math.hypot(a - x, b - y) + Math.hypot(u - l, v - m)) / 2),
    ),
    H = Math.max(
      8,
      Math.round((Math.hypot(l - x, m - y) + Math.hypot(u - a, v - b)) / 2),
    ),
    o = canvas(W, H),
    ctx = o.getContext("2d"),
    data = ctx.createImageData(W, H),
    src = c.getContext("2d").getImageData(0, 0, c.width, c.height).data;
  for (let i = 0; i < W * H; i++) {
    let p = (i % W) / W,
      q = Math.floor(i / W) / H,
      z = g * p + k * q + 1,
      X = Math.min(
        c.width - 1,
        Math.max(
          0,
          Math.round((x + (a - x + g * a) * p + (l - x + k * l) * q) / z),
        ),
      ),
      Y = Math.min(
        c.height - 1,
        Math.max(
          0,
          Math.round((y + (b - y + g * b) * p + (m - y + k * m) * q) / z),
        ),
      );
    for (let ch = 0; ch < 4; ch++)
      data.data[i * 4 + ch] = src[(Y * c.width + X) * 4 + ch];
  }
  ctx.putImageData(data, 0, 0);
  return o;
}
function preview(c) {
  let { b, kind } = activePhoto;
  pop(
    "Preview your " + kind,
    `<div id=result></div><label>Brightness</label><input id=bright type=range min=40 max=180 value=100><label>Contrast</label><input id=contrast type=range min=40 max=180 value=110><button id=crop>Crop</button><button id=rotate>Rotate 90°</button> <button id=use class=primary>Use ${kind}</button>`,
  );
  let r = Math.min(1, 850 / Math.max(c.width, c.height)),
    out = canvas(c.width * r, c.height * r),
    ctx = out.getContext("2d");
  out.style = "max-height:42vh;max-width:100%;display:block;margin:auto";
  $("#result").append(out);
  function draw() {
    ctx.filter =
      "brightness(" +
      $("#bright").value +
      "%) contrast(" +
      $("#contrast").value +
      "%)";
    ctx.drawImage(c, 0, 0, out.width, out.height);
  }
  draw();
  $("#bright").oninput = $("#contrast").oninput = draw;
  $("#crop").onclick = () => {
    scan = c;
    adjust();
  };
  $("#rotate").onclick = () => {
    let o = canvas(c.height, c.width),
      cx = o.getContext("2d");
    cx.translate(o.width, 0);
    cx.rotate(Math.PI / 2);
    cx.drawImage(c, 0, 0);
    preview(o);
  };
  $("#use").onclick = () => {
    if (activePhoto.session && activePhoto.session === photoSession)
      return applyPhoto(
        kind === "cover" ? "image" : kind,
        out.toDataURL("image/jpeg", 0.88),
        kind === "cover" ? dominant(out) : null,
      );
    b[kind === "cover" ? "image" : kind] = out.toDataURL("image/jpeg", 0.86);
    if (kind === "cover") b.color = dominant(out);
    if (!b.id) return edit(b);
    b.demo = false;
    save();
    render();
    viewBook(b.id, b.id, kind);
  };
}
function dominant(c) {
  let s = canvas(20, 30),
    ctx = s.getContext("2d");
  ctx.drawImage(c, 0, 0, 20, 30);
  let d = ctx.getImageData(0, 0, 20, 30).data,
    counts = {};
  for (let i = 0; i < d.length; i += 4) {
    let key =
      "#" +
      Array.from(d.slice(i, i + 3), (x) =>
        (Math.floor(x / 32) * 32 + 12).toString(16).padStart(2, "0"),
      ).join("");
    counts[key] = (counts[key] || 0) + 1;
  }
  return Object.keys(counts).sort((a, b) => counts[b] - counts[a])[0];
}
