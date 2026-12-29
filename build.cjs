const fs = require("fs"),
  read = (f) => fs.readFileSync(f, "utf8").replace(/\r\n/g, "\n");
const libs = [
  "papaparse/papaparse.min.js",
  "jsbarcode/dist/JsBarcode.all.min.js",
]
  .map((f) => "<script>" + read("node_modules/" + f) + "</script>")
  .join("");
const credits = read("native/src/main/assets/credits.txt").replace(/\r/g,"").split("\n====\n").map(section=>{
  const safe = section.replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;");
  const [label,...body] = safe.split("\n");
  return '<details><summary>'+label+'</summary><div style="white-space:pre-wrap;overflow-wrap:anywhere;user-select:text">'+body.join("\n")+'</div></details>';
}).join("");
const html = read("index.html")
  .replace("/*STYLES*/", () =>
    read("styles.css")
      .replace("USER_SERIF", () =>
        fs.readFileSync("assets/q04tiText-Regular.ttf").toString("base64"),
      )
      .replace(
        /asset\((\w+)\)/g,
        (_, name) =>
          'url("data:image/jpeg;base64,' +
          fs.readFileSync("assets/" + name + ".jpg").toString("base64") +
          '")',
      ),
  )
  .replace("/*READER*/", () => "const readvynCredits="+JSON.stringify(credits)+";\n"+read("reader.js"))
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
