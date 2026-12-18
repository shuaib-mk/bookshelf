// Account tokens live in memory only. Backups contain no login credentials.
let account = null,
  syncDelay,
  syncing = false,
  dirty = false;
function cloudSettings() {
  pop(
    "Cloud sync",
    account
      ? '<p id=syncStatus></p><button onclick="syncNow()">Sync now</button><button onclick="account=null;modal.close()">Disconnect</button>'
      : `<p>Connect your own Supabase project. Signing in merges this library with your private account, including photos and notes. Sign in again after restarting.</p>
 <form id=login><input required name=url type=url placeholder="https://project.supabase.co"><input required name=key placeholder="Publishable key"><input required name=email type=email placeholder="Email"><input required name=password type=password placeholder="Password"><button class=primary>Sign in & sync</button> <button name=signup>Create account</button></form><p id=syncStatus></p>`,
  );
  if (account) return;
  $("#login").onsubmit = async (e) => {
    e.preventDefault();
    let { url, key, email, password } = values(e.target);
    url = url.replace(/\/$/, "");
    if (!/^https:\/\/[a-z0-9-]+\.supabase\.co$/.test(url))
      return statusSync("Use a Supabase project URL.");
    try {
      let action =
        e.submitter.name === "signup" ? "signup" : "token?grant_type=password";
      let r = await fetch(url + "/auth/v1/" + action, {
          method: "POST",
          headers: { apikey: key, "Content-Type": "application/json" },
          body: JSON.stringify({ email, password }),
        }),
        json = await r.json();
      if (!r.ok) throw Error(json.msg || json.message || "Sign in failed");
      if (!json.access_token)
        return statusSync("Confirm your email, then sign in.");
      account = { url, key, token: json.access_token, user: json.user.id };
      cloudSettings();
      trackChanges();
      syncNow();
    } catch (err) {
      statusSync(err.message);
    }
  };
}
function statusSync(s) {
  if ($("#syncStatus")) $("#syncStatus").textContent = s;
  else if (s.startsWith("Sync failed")) console.warn(s);
}
function rows() {
  let out = new Map();
  for (let group of ["books", "notes", "logs"])
    for (let item of db[group]) {
      let id = group === "books" ? item.id : (item.uuid ??= uid());
      out.set(group + "/" + id, item);
    }
  for (let [k, v] of Object.entries(db.layouts || {}))
    out.set("layouts/" + k, v);
  for (let k of [
    "goal",
    "goals",
    "daily",
    "chosen",
    "theme",
    "wood",
    "collections",
    "decor",
    "face",
  ])
    if (db[k] !== undefined) out.set("prefs/" + k, db[k]);
  return out;
}
function fingerprint(v) {
  let h = 2166136261,
    s = JSON.stringify(v, (k, x) =>
      x && typeof x === "object" && !Array.isArray(x)
        ? Object.fromEntries(
            Object.keys(x)
              .sort()
              .map((k) => [k, x[k]]),
          )
        : x,
    );
  for (let i = 0; i < s.length; i++)
    h = Math.imul(h ^ s.charCodeAt(i), 16777619);
  return h;
}
function stamp() {
  let meta = (db.versions ??= {}),
    all = rows();
  for (let [key, value] of all) {
    let hash = fingerprint(value);
    if (meta[key]?.hash !== hash)
      meta[key] = {
        hash,
        time: Math.max(Date.now(), (meta[key]?.time || 0) + 1),
      };
  }
  for (let [key, v] of Object.entries(meta))
    if (!all.has(key) && v.hash !== null)
      meta[key] = { hash: null, time: Math.max(Date.now(), v.time + 1) };
  return all;
}
function scheduleSync() {
  stamp();
  if (account) {
    dirty = true;
    clearTimeout(syncDelay);
    syncDelay = setTimeout(syncNow, 1500);
  }
}
function merge(remote) {
  let all = stamp(),
    meta = db.versions;
  for (let { key, modified, payload } of remote) {
    if ((meta[key]?.time || 0) >= modified) continue;
    let slash = key.indexOf("/"),
      group = key.slice(0, slash),
      id = key.slice(slash + 1);
    if (group === "layouts") {
      if (id in Object.prototype) continue;
      db.layouts ??= {};
      if (payload === null) delete db.layouts[id];
      else db.layouts[id] = payload;
    } else if (
      group === "prefs" &&
      [
        "goal",
        "goals",
        "daily",
        "chosen",
        "theme",
        "wood",
        "collections",
        "decor",
        "face",
      ].includes(id)
    ) {
      if (payload === null) delete db[id];
      else db[id] = payload;
    } else if (["books", "notes", "logs"].includes(group)) {
      let i = db[group].findIndex(
        (x) => (group === "books" ? x.id : x.uuid) === id,
      );
      if (i !== -1) db[group].splice(i, 1);
      if (payload) db[group].unshift(payload);
    } else continue;
    meta[key] = {
      time: modified,
      hash: payload === null ? null : fingerprint(payload),
    };
  }
  for (let k of ["logs", "notes"])
    db[k] = db[k]
      .filter((x) => find(x.id))
      .sort((a, b) => b.date.localeCompare(a.date));
  if (db.timer && !find(db.timer.id)) delete db.timer;
}
async function syncNow() {
  if (!account || syncing) return;
  let session = account;
  syncing = true;
  dirty = false;
  statusSync("Syncing…");
  const request = async (path, body) => {
    let r = await fetch(session.url + "/rest/v1/" + path, {
      method: body ? "POST" : "GET",
      headers: {
        apikey: session.key,
        Authorization: "Bearer " + session.token,
        "Content-Type": "application/json",
      },
      body: body && JSON.stringify(body),
    });
    if (!r.ok) throw Error("Service returned " + r.status);
    return body ? null : r.json();
  };
  try {
    let remote = [],
      page;
    do {
      page = await request(
        "shelf_records?select=key,modified,payload&order=key&limit=100&offset=" +
          remote.length,
      );
      remote.push(...page);
    } while (page.length === 100);
    if (account !== session) return;
    let prior = structuredClone(db);
    try {
      merge(remote);
      if (!validBackup(db)) throw Error("Invalid library data");
    } catch (e) {
      db = prior;
      throw e;
    }
    let all = stamp(),
      times = new Map(remote.map((r) => [r.key, r.modified])),
      pending = Object.entries(db.versions)
        .filter(([key, v]) => v.time > (times.get(key) || 0))
        .map(([key, v]) => ({
          key,
          modified: v.time,
          payload: all.get(key) ?? null,
        }));
    if (native) {
      native.postMessage(JSON.stringify(db));
      queueBitmap();
    } else localStorage.setItem("q04ti-shelf", JSON.stringify(db));
    render();
    for (let i = 0; i < pending.length && session === account; i += 20)
      await request("rpc/save_shelf", { items: pending.slice(i, i + 20) });
    statusSync("Synced at " + new Date().toLocaleTimeString());
  } catch (e) {
    statusSync("Sync failed. " + e.message);
  } finally {
    syncing = false;
    if (dirty) setTimeout(syncNow, 1000);
  }
}
window.addEventListener("online", syncNow);
setInterval(() => {
  if (account && navigator.onLine && !document.hidden) syncNow();
}, 60000);
