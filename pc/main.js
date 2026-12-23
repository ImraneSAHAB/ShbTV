'use strict';
const { app, BrowserWindow, Menu, ipcMain, session } = require('electron');
const { readFile } = require('node:fs/promises');
const path = require('node:path');

const playlistTest = app.isPackaged ? path.join(process.resourcesPath, 'test.m3u') : path.join(__dirname, '..', 'exemples', 'test.m3u');

/**
 * Un lecteur vidéo n'a pas à demander au serveur IPTV le droit de lire son flux, un navigateur si.
 * On retire donc cette barrière, seulement pour les réponses http(s) reçues par la page de l'appli.
 */
function ouvrirLesFlux(ses) {
  const web = { urls: ['http://*/*', 'https://*/*'] };
  ses.webRequest.onBeforeSendHeaders(web, ({ requestHeaders }, suite) => {
    delete requestHeaders.Origin;
    suite({ requestHeaders });
  });
  ses.webRequest.onHeadersReceived(web, ({ method, statusLine, responseHeaders = {} }, suite) => {
    for (const nom of Object.keys(responseHeaders)) {
      if (/^(access-control-|cross-origin-resource-policy$)/i.test(nom)) delete responseHeaders[nom];
    }
    responseHeaders['Access-Control-Allow-Origin'] = ['*'];
    responseHeaders['Access-Control-Allow-Headers'] = ['*'];
    suite({ responseHeaders, statusLine: method === 'OPTIONS' ? 'HTTP/1.1 204 No Content' : statusLine });
  });
  // Certains serveurs refusent les lecteurs qu'ils ne connaissent pas : on garde l'identité de Chrome.
  ses.setUserAgent(ses.getUserAgent().replace(/ (Electron|shbtv)\/\S+/gi, ''));
  ses.setPermissionRequestHandler((_page, droit, reponse) => reponse(droit === 'fullscreen'));
}

function creerFenetre() {
  const f = new BrowserWindow({
    width: 1400,
    height: 900,
    minWidth: 420,
    minHeight: 560,
    show: false,
    backgroundColor: '#b8e0fc',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      autoplayPolicy: 'no-user-gesture-required',
    },
  });
  f.once('ready-to-show', () => f.show());
  f.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  f.webContents.on('will-navigate', (e) => e.preventDefault());
  f.webContents.on('before-input-event', (e, touche) => {
    if (touche.type === 'keyDown' && touche.key === 'F11') {
      f.setFullScreen(!f.isFullScreen());
      e.preventDefault();
    }
  });
  f.loadFile(path.join(__dirname, 'app', 'index.html'));
  return f;
}

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', () => {
    const [f] = BrowserWindow.getAllWindows();
    if (f?.isMinimized()) f.restore();
    f?.focus();
  });
  app.whenReady().then(() => {
    Menu.setApplicationMenu(null);
    ouvrirLesFlux(session.defaultSession);
    ipcMain.handle('playlist-test', () => readFile(playlistTest, 'utf8'));
    creerFenetre();
  });
  app.on('window-all-closed', () => app.quit());
}
