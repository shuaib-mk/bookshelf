import React from "react";
import {
  FlexWidget,
  ImageWidget,
  TextWidget,
  registerWidgetTaskHandler,
  requestWidgetUpdate,
} from "react-native-android-widget";
import { openDatabaseSync } from "expo-sqlite";
function render({ widgetName: name, width, height }) {
  let sql = openDatabaseSync("shelf.db"),
    data = JSON.parse(
      sql.getFirstSync("SELECT data FROM state WHERE id=1")?.data || "{}",
    ),
    image = sql.getFirstSync("SELECT data FROM state WHERE id=2")?.data;
  let b =
    data.books?.find((b) => b.id === data.timer?.id) ||
    data.books?.find((b) => b.status === "Currently reading") ||
    data.books?.[0];
  let dates = new Set(data.logs?.map((l) => l.date)),
    n = 0,
    d = new Date(),
    day = () =>
      [
        d.getFullYear(),
        String(d.getMonth() + 1).padStart(2, "0"),
        String(d.getDate()).padStart(2, "0"),
      ].join("-");
  let mins = Math.floor(
    (data.logs || [])
      .filter((l) => l.date === day())
      .reduce((s, l) => s + l.seconds, 0) / 60,
  );
  if (!dates.has(day())) d.setDate(d.getDate() - 1);
  while (dates.has(day())) {
    n++;
    d.setDate(d.getDate() - 1);
  }
  let text =
    name === "Progress" && b
      ? b.title +
        "\n" +
        Math.max(0, b.total - b.page) +
        " pages left\n" +
        "▰".repeat(Math.min(10, Math.floor((10 * b.page) / (b.total || 1))))
      : name === "Streak"
        ? n + " day streak • " + mins + " min today"
        : name === "Notes" && data.notes?.length
          ? data.notes[Math.floor(Date.now() / 86400000) % data.notes.length]
              .text
          : "Open q04ti Shelf";
  if (name === "Bookshelf" && image)
    return (
      <ImageWidget
        image={image}
        imageWidth={width}
        imageHeight={height}
        resizeMode="stretch"
        clickAction="OPEN_URI"
        clickActionData={{ uri: "q04tishelf://shelf" }}
      />
    );
  return (
    <FlexWidget
      clickAction="OPEN_APP"
      style={{
        backgroundColor: "#191919",
        width: "match_parent",
        height: "match_parent",
        padding: 12,
        justifyContent: "center",
      }}
    >
      {name === "Progress" && b?.image?.startsWith("data:") ? (
        <ImageWidget image={b.image} imageWidth={34} imageHeight={48} />
      ) : null}
      <TextWidget
        text={text}
        style={{ color: "#f4f4f4", fontSize: 16 }}
        maxLines={5}
      />
    </FlexWidget>
  );
}
registerWidgetTaskHandler(
  async ({ widgetAction, widgetInfo, renderWidget }) => {
    if (widgetAction !== "WIDGET_DELETED")
      await renderWidget(render(widgetInfo));
  },
);
export function refresh() {
  for (let widgetName of ["Bookshelf", "Progress", "Notes", "Streak"])
    requestWidgetUpdate({ widgetName, renderWidget: render }).catch(
      console.warn,
    );
}
