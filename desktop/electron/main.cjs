const { app, BrowserWindow, protocol, net, shell, session } = require("electron");
const fs = require("node:fs");
const path = require("node:path");
const { pathToFileURL } = require("node:url");

const APP_SCHEME = "app";
const APP_HOST = "orion";
const DIST_DIR = path.resolve(__dirname, "../dist");

protocol.registerSchemesAsPrivileged([
  {
    scheme: APP_SCHEME,
    privileges: {
      standard: true,
      secure: true,
      supportFetchAPI: true,
      allowServiceWorkers: true,
      corsEnabled: true,
      stream: true,
    },
  },
]);

let mainWindow;

function isInternalUrl(value) {
  try {
    const url = new URL(value);
    return (url.protocol === `${APP_SCHEME}:` && url.hostname === APP_HOST) ||
      (!app.isPackaged && url.origin === "http://127.0.0.1:5173");
  } catch {
    return false;
  }
}

async function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1540,
    height: 960,
    minWidth: 1100,
    minHeight: 700,
    show: false,
    autoHideMenuBar: true,
    backgroundColor: "#080b13",
    title: "ORION AI — Command Center",
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      allowRunningInsecureContent: false,
      webviewTag: false,
    },
  });

  mainWindow.once("ready-to-show", () => mainWindow.show());
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https:\/\//i.test(url)) shell.openExternal(url);
    return { action: "deny" };
  });
  mainWindow.webContents.on("will-navigate", (event, url) => {
    if (!isInternalUrl(url)) event.preventDefault();
  });

  const startUrl = app.isPackaged
    ? `${APP_SCHEME}://${APP_HOST}/`
    : "http://127.0.0.1:5173";
  await mainWindow.loadURL(startUrl);
  mainWindow.on("closed", () => {
    mainWindow = null;
  });
}

app.setAppUserModelId("ai.orion.commandcenter");

const hasSingleInstance = app.requestSingleInstanceLock();
if (!hasSingleInstance) {
  app.quit();
} else {
  app.on("second-instance", () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.focus();
    }
  });

  app.whenReady().then(async () => {
    if (app.isPackaged && !fs.existsSync(path.join(DIST_DIR, "index.html"))) {
      throw new Error("ORION UI build is missing. Run npm run build before packaging.");
    }

    // The renderer asks the user before starting speech input. Only allow
    // microphone requests from this app's own origin (or its local dev URL).
    session.defaultSession.setPermissionRequestHandler((webContents, permission, callback, details) => {
      const requestedMedia = Array.isArray(details?.mediaTypes) ? details.mediaTypes : [];
      const audioOnly = requestedMedia.includes("audio") && !requestedMedia.includes("video");
      const allowed = permission === "media" && audioOnly && webContents && isInternalUrl(webContents.getURL());
      callback(Boolean(allowed));
    });

    protocol.handle(APP_SCHEME, async (request) => {
      const requestUrl = new URL(request.url);
      if (requestUrl.hostname !== APP_HOST) {
        return new Response("Not found", { status: 404 });
      }

      let relativePath = decodeURIComponent(requestUrl.pathname).replace(/^\/+/, "");
      if (!relativePath) relativePath = "index.html";

      const candidate = path.resolve(DIST_DIR, relativePath);
      if (!candidate.startsWith(DIST_DIR + path.sep)) {
        return new Response("Not found", { status: 404 });
      }

      const filePath =
        fs.existsSync(candidate) && fs.statSync(candidate).isFile()
          ? candidate
          : path.join(DIST_DIR, "index.html");

      return net.fetch(pathToFileURL(filePath).toString());
    });

    await createWindow();
  });

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });

  app.on("window-all-closed", () => {
    if (process.platform !== "darwin") app.quit();
  });
}
