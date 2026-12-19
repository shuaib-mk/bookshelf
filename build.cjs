const fs = require("fs"),
  read = (f) => fs.readFileSync(f, "utf8");
const libs = [
  "papaparse/papaparse.min.js",
  "jsbarcode/dist/JsBarcode.all.min.js",
]
  .map((f) => "<script>" + read("node_modules/" + f) + "</script>")
  .join("");
const html = read("index.html")
  .replace("/*STYLES*/", () =>
    read("styles.css")
      .replace("USER_SERIF", () =>
        fs.readFileSync("assets/AnthropicSerif.ttf").toString("base64"),
      )
      .replace(
        /asset\((\w+)\)/g,
        (_, name) =>
          'url("data:image/jpeg;base64,' +
          fs.readFileSync("assets/" + name + ".jpg").toString("base64") +
          '")',
      ),
  )
  .replace("/*READER*/", () => read("reader.js"))
  .replace("/*SHELF*/", () => read("shelf.js"))
  .replace("<script>", () => libs + "<script>")
  .replace("/*MODULES*/", () =>
    ["scan", "features", "cloud","controls","paper","jackets"].map((n) => read(n + ".js")).join("\n"),
  );
module.exports = html;
if (require.main === module) {
  const mobile =
    process.env.SHELF_QA === "1"
      ? html
          .replace("</body>", "")
          .concat("<script>", read("phone-test.js"), "</script>")
      : html;
  fs.writeFileSync("screen.js", "export default " + JSON.stringify(mobile));
  fs.writeFileSync("q04ti-shelf.html", html);
}
