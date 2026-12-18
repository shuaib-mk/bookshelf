// Keep native form values and validation, with one consistent picker surface.
function chooseValue(field) {
  if (field.disabled || field.readOnly || $("dialog.picker[open]")) return;
  const panel = document.createElement("dialog");
  panel.className = "notice picker";
  const label =
    field.getAttribute("aria-label") ||
    (field.previousElementSibling?.matches("label") &&
      field.previousElementSibling.textContent) ||
    field.name ||
    "Choose";
  panel.innerHTML =
    '<header><h3></h3><button type=button aria-label="Close">×</button></header><section></section>';
  panel.querySelector("h3").textContent = label;
  panel.querySelector("button").onclick = () => panel.close();
  panel.onclose = () => panel.remove();
  document.body.append(panel);
  const area = panel.querySelector("section");
  function apply(value) {
    panel.close();
    if (!field.isConnected || field.value === value) return;
    field.value = value;
    for (const event of ["input", "change"])
      field.dispatchEvent(new Event(event, { bubbles: true }));
  }
  function button(text, action, parent = area) {
    const el = document.createElement("button");
    el.type = "button";
    el.textContent = text;
    el.onclick = action;
    parent.append(el);
    return el;
  }
  if (field.matches("select")) {
    for (const opt of field.options) {
      if (opt.hidden) continue;
      const el = button(opt.text, () => apply(opt.value));
      el.disabled = opt.disabled;
      el.setAttribute("aria-pressed", String(opt.selected));
    }
  } else if (field.type === "color") {
    const grid = document.createElement("div");
    grid.className = "colors";
    area.append(grid);
    const hex = document.createElement("input");
    hex.value = field.value;
    hex.maxLength = 7;
    hex.setAttribute("aria-label", "Hex color");
    for (const c of new Set([
      field.value,
      ...colors,
      "#202020",
      "#555555",
      "#eeeeee",
      "#814338",
      "#245370",
      "#394333",
      "#a68242",
      "#554564",
      "#754b59",
      "#357174",
    ])) {
      const swatch = button(c === field.value ? "✓" : "", () => apply(c), grid);
      swatch.style.background = c;
      swatch.setAttribute("aria-label", c);
    }
    area.append(hex);
    button("Apply color", () => {
      if (/^#[0-9a-f]{6}$/i.test(hex.value)) apply(hex.value);
      else
        (hex.setCustomValidity("Enter six hex digits after #"),
          hex.reportValidity());
    });
    hex.oninput = () => hex.setCustomValidity("");
  } else {
    const cursor = new Date((field.value || day()) + "T12:00:00");
    cursor.setDate(1);
    function calendar() {
      area.replaceChildren();
      const header = document.createElement("div");
      header.className = "monthRow";
      area.append(header);
      function step(n) {
        cursor.setMonth(cursor.getMonth() + n);
        calendar();
      }
      button("‹", () => step(-1), header).setAttribute(
        "aria-label",
        "Previous month",
      );
      const caption = document.createElement("b");
      caption.textContent = cursor.toLocaleDateString(undefined, {
        month: "long",
        year: "numeric",
      });
      header.append(caption);
      button("›", () => step(1), header).setAttribute(
        "aria-label",
        "Next month",
      );
      const grid = document.createElement("div");
      grid.className = "dates";
      area.append(grid);
      for (const ch of "SMTWTFS") {
        const el = document.createElement("small");
        el.textContent = ch;
        grid.append(el);
      }
      const d = new Date(cursor);
      while (d.getMonth() === cursor.getMonth()) {
        const value = day(d);
        const el = button(d.getDate(), () => apply(value), grid);
        if (d.getDate() === 1) el.style.gridColumnStart = d.getDay() + 1;
        el.disabled =
          (field.max && value > field.max) ||
          (field.min && value < field.min) ||
          false;
        el.setAttribute("aria-pressed", String(field.value === value));
        d.setDate(d.getDate() + 1);
      }
      if (!field.max || day() <= field.max) button("Today", () => apply(day()));
      if (!field.required) button("Clear date", () => apply(""));
    }
    calendar();
  }
  panel.showModal();
  panel
    .querySelector("[aria-pressed=true]")
    ?.scrollIntoView({ block: "nearest" });
}
const pickerSelector =
  "select:not([multiple]),input[type=date],input[type=color]";
document.addEventListener(
  "mousedown",
  (e) => {
    if (e.target.matches(pickerSelector)) e.preventDefault();
  },
  true,
);
document.addEventListener(
  "click",
  (e) => {
    if (!e.target.matches(pickerSelector)) return;
    e.preventDefault();
    e.stopPropagation();
    chooseValue(e.target);
  },
  true,
);
document.addEventListener(
  "keydown",
  (e) => {
    if (
      e.target.matches(pickerSelector) &&
      ["Enter", " ", "ArrowDown", "ArrowUp"].includes(e.key)
    ) {
      e.preventDefault();
      chooseValue(e.target);
    }
  },
  true,
);
let validating = false;
document.addEventListener(
  "invalid",
  (e) => {
    e.preventDefault();
    if (validating) return;
    validating = true;
    const f = e.target;
    const label = f.previousElementSibling?.matches("label")
      ? f.previousElementSibling.textContent
      : f.name;
    askUser(
      [label, f.validationMessage].filter(Boolean).join("\n"),
      "OK",
      null,
    ).then(() => {
      validating = false;
      if (f.isConnected) f.focus();
    });
  },
  true,
);
