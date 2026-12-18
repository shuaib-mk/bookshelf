import React, { useRef, useState, useEffect } from "react";
import { registerRootComponent } from "expo";
import {
  SafeAreaProvider,
  useSafeAreaInsets,
  initialWindowMetrics,
} from "react-native-safe-area-context";
import { WebView } from "react-native-webview";
import { CameraView, useCameraPermissions } from "expo-camera";
import {
  Button,
  NativeModules,

  Linking,
  Platform,
  View,
  BackHandler,
} from "react-native";
import { openDatabaseSync } from "expo-sqlite";
import * as Haptics from "expo-haptics";
import * as Sharing from "expo-sharing";
import * as FS from "expo-file-system/legacy";
import * as N from "expo-notifications";
import { refresh } from "./widgets";
import html from "./screen";
const db = openDatabaseSync("shelf.db");
db.execSync(
  "CREATE TABLE IF NOT EXISTS state(id INTEGER PRIMARY KEY,data TEXT)",
);
const read = () =>
  db.getFirstSync("SELECT data FROM state WHERE id=1")?.data || "null";
N.setNotificationHandler({
  handleNotification: async () => ({
    shouldShowBanner: true,
    shouldShowList: true,
    shouldPlaySound: true,
    shouldSetBadge: false,
  }),
});
let lastTimer,
  notifications = Promise.resolve();
async function notify(data) {
  const t = data.timer,
    k = JSON.stringify(t);
  if (k === lastTimer) return;
  lastTimer = k;
  for (let id of ["session", "alarm"]) {
    await N.cancelScheduledNotificationAsync(id);
    await N.dismissNotificationAsync(id);
  }
  if (!t || !(await N.requestPermissionsAsync()).granted) return;
  if (Platform.OS === "android")
    await N.setNotificationChannelAsync("reading", {
      name: "Reading timer",
      importance: N.AndroidImportance.DEFAULT,
    });
  await N.setNotificationCategoryAsync("timer", [
    {
      identifier: "pause",
      buttonTitle: t.start ? "Pause" : "Resume",
      options: { opensAppToForeground: true },
    },
    {
      identifier: "stop",
      buttonTitle: "Finish",
      options: { opensAppToForeground: true },
    },
  ]);
  const title = data.books.find((b) => b.id === t.id)?.title || "q04ti Shelf";
  await N.scheduleNotificationAsync({
    identifier: "session",
    content: {
      title,
      body: t.start
        ? "Reading since " + new Date(t.start).toLocaleTimeString()
        : "Paused",
      categoryIdentifier: "timer",
      sticky: true,
      autoDismiss: false,
    },
    trigger: null,
  });
  if (t.start && t.limit && t.start + t.limit - t.ms > Date.now())
    await N.scheduleNotificationAsync({
      identifier: "alarm",
      content: { title, body: "Reading time complete", sound: "default" },
      trigger: {
        type: N.SchedulableTriggerInputTypes.DATE,
        date: new Date(t.start + t.limit - t.ms),
        channelId: "reading",
      },
    });
}
function App() {
  return (
    <SafeAreaProvider initialMetrics={initialWindowMetrics}>
      <ShelfScreen />
    </SafeAreaProvider>
  );
}
function ShelfScreen() {
  const insets = useSafeAreaInsets();
  const safeScript = `document.documentElement.style.cssText="--top:${insets.top}px;--bottom:${insets.bottom}px;--left:${insets.left}px;--right:${insets.right}px";true;`;
  const notifyUser = message => ref.current?.injectJavaScript("window.alert("+JSON.stringify(message)+");true;");
  const ref = useRef(),
    busy = useRef(false),
    lens = useRef();
  async function photograph() {
    if (busy.current) return;
    busy.current = true;
    try {
      let photo = await lens.current.takePictureAsync({
        quality: 0.65,
        base64: true,
      });
      setCamera(false);
      ref.current.injectJavaScript(
        "loadCameraImage('data:image/jpeg;base64," + photo.base64 + "');true;",
      );
    } catch (e) {
      setCamera(false);notifyUser("Capture failed. Try taking another photo.");
    } finally {
      busy.current = false;
    }
  }
  const [source] = useState(() => ({
    html: html.replace(
      "<script>",
      () =>
        "<script>window.initialData=" +
        JSON.stringify(read()).replaceAll("<", "\\u003c") +
        "</script><script>",
    ),
  }));
  const [camera, setCamera] = useState(false),
    [perm, ask] = useCameraPermissions();
  useEffect(() => {
    ref.current?.injectJavaScript(safeScript);
  }, [safeScript]);
  useEffect(() => {
    const listener = BackHandler.addEventListener("hardwareBackPress", () => {
      if (camera) setCamera(false);
      else ref.current?.injectJavaScript("handleAndroidBack();true;");
      return true;
    });
    return () => listener.remove();
  }, [camera]);
  useEffect(() => {
    let a = N.addNotificationResponseReceivedListener((r) =>
      ref.current?.postMessage(r.actionIdentifier),
    );
    let b = Linking.addEventListener("url", ({ url }) => {
      if (["q04tishelf://reading", "q04tishelf://shelf"].includes(url))
        ref.current?.postMessage(url.split("//")[1]);
    });
    return () => {
      a.remove();
      b.remove();
    };
  }, []);
  async function receive({ nativeEvent: { data } }) {
    if(data==="reader:enter" || data==="reader:exit"){
      NativeModules.ReaderWindow.setReading(data==="reader:enter");
      return;
    }
    if (data === "exit") {
      BackHandler.exitApp();
      return;
    }
    try {
      if (data === "buzz") {
        await Haptics.selectionAsync();
        return;
      }
      if (["isbn", "cover", "spine", "back"].includes(data)) {
        if (perm?.granted || (await ask()).granted) {
          busy.current = false;
          setCamera(data);
        } else notifyUser("Allow camera access in Android settings to take a photo.");
        return;
      }
      let msg = JSON.parse(data);
      if (["png", "json", "csv", "md"].includes(msg.export)) {
        let path = FS.cacheDirectory + "q04ti-shelf." + msg.export;
        await FS.writeAsStringAsync(
          path,
          msg.export === "png" ? msg.data.split(",")[1] : msg.data,
          { encoding: msg.export === "png" ? "base64" : "utf8" },
        );
        await Sharing.shareAsync(path);
        return;
      }
      if (msg.bitmap) {
        db.runSync("INSERT OR REPLACE INTO state VALUES(2,?)", msg.bitmap);
        let state = JSON.parse(read());
        if (state) await refresh(state);
        return;
      }
      if (!Array.isArray(msg.books)) return;
      db.runSync("INSERT OR REPLACE INTO state VALUES(1,?)", data);
      if (!html.includes("Bundled exclusively in app.q04ti.shelf.isolated"))
        notifications = notifications
          .then(() => notify({ timer: msg.timer, books: msg.books }))
          .catch(console.warn);
    } catch (e) {
      notifyUser(String(e));
    }
  }
  return (
    <View style={{ flex: 1, backgroundColor: "#141414" }}>
      <WebView
        overScrollMode="never"
        bounces={false}
        ref={ref}
        originWhitelist={["*"]}
        source={source}
        style={{ backgroundColor: "#141414" }}
        injectedJavaScriptBeforeContentLoaded={safeScript}
        onMessage={receive}
        onLoadEnd={() => {
          ref.current?.injectJavaScript(safeScript);
          Linking.getInitialURL().then((url) => {
            if (["q04tishelf://reading", "q04tishelf://shelf"].includes(url))
              ref.current?.postMessage(url.split("//")[1]);
          });
        }}
        onShouldStartLoadWithRequest={(r) =>
          r.url === "about:blank" || r.url.startsWith("data:text/html")
        }
      />
      {camera && (
        <View
          style={{
            position: "absolute",
            inset: 0,
            justifyContent: "center",
            paddingTop: insets.top,
            paddingBottom: insets.bottom,
          }}
        >
          <CameraView
            ref={lens}
            style={{ position: "absolute", inset: 0 }}
            barcodeScannerSettings={{ barcodeTypes: ["ean13"] }}
            onBarcodeScanned={({ data }) => {
              if (
                camera !== "isbn" ||
                busy.current ||
                !/^97[89]\d{10}$/.test(data)
              )
                return;
              busy.current = true;
              setCamera(false);
              ref.current.injectJavaScript(
                "lookup(" + JSON.stringify(data) + ");true;",
              );
            }}
          />
          <View
            style={{
              margin: 25,
              alignSelf: "center",
              width: camera === "spine" ? "18%" : "78%",
              height: camera === "isbn" ? 150 : "60%",
              borderWidth: 2,
              borderColor: "#eeeeee",
            }}
          />
          {camera !== "isbn" && (
            <Button title={"Photograph " + camera} onPress={photograph} />
          )}
          <Button title="Cancel" onPress={() => setCamera(false)} />
        </View>
      )}
    </View>
  );
}
registerRootComponent(App);
