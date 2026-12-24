'use strict';
const { app, BrowserWindow, Menu, ipcMain, nativeTheme, net, session, shell } = require('electron');
const { spawn } = require('node:child_process');
const { readFile, rm } = require('node:fs/promises');
const path = require('node:path');
const maj = require('./maj.js');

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

/**
 * Chrome garde la mémoire libérée tant que le PC n'en manque pas. On limite la zone des objets temporaires,
 * et la page peut demander un nettoyage après un gros travail, voir menage() dans app.js.
 */
app.commandLine.appendSwitch('js-flags', '--max-semi-space-size=2 --expose-gc');

function creerFenetre() {
  const [fond, encre] = nativeTheme.shouldUseDarkColors ? ['#1d2145', '#f1f5ff'] : ['#b8e0fc', '#221c2b'];
  const f = new BrowserWindow({
    width: 1400,
    height: 900,
    minWidth: 720,
    minHeight: 560,
    show: false,
    backgroundColor: fond,
    titleBarStyle: 'hidden',
    titleBarOverlay: { color: fond, symbolColor: encre, height: 64 },
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      autoplayPolicy: 'no-user-gesture-required',
      // Le correcteur orthographique charge ses dictionnaires pour rien : on ne tape que des noms de chaînes.
      spellcheck: false,
    },
  });
  // Épinglé à la barre des tâches, ShbTV doit rouvrir l'exe, pas le dossier de cette version, effacé à la suivante.
  if (process.platform === 'win32' && exeRange) {
    f.setAppDetails({
      appId: 'fr.isahab.shbtv',
      appIconPath: exeRange,
      relaunchCommand: `"${exeRange}"`,
      relaunchDisplayName: 'ShbTV',
    });
  }
  f.once('ready-to-show', () => f.show());
  f.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  f.webContents.on('will-navigate', (e) => e.preventDefault());
  f.webContents.on('before-input-event', (e, touche) => {
    if (touche.type === 'keyDown' && touche.key === 'F11') {
      f.setFullScreen(!f.isFullScreen());
      e.preventDefault();
    }
  });
  f.on('enter-full-screen', () => f.webContents.send('plein-ecran', true));
  f.on('leave-full-screen', () => f.webContents.send('plein-ecran', false));
  f.loadFile(path.join(__dirname, 'app', 'index.html'));
  return f;
}

/**
 * L'appli tourne dans un dossier à part : lanceur.nsi et l'AppImage indiquent ici où est le fichier ouvert.
 * Une appli ouverte depuis une autre AppImage reçoit aussi ces variables : on vérifie que c'est bien nous.
 */
const { APPDIR, APPIMAGE, PORTABLE_EXECUTABLE_FILE } = process.env;
const appImage = APPDIR && process.execPath.startsWith(`${APPDIR}/`) ? APPIMAGE : undefined;
const exeOuvert = PORTABLE_EXECUTABLE_FILE ?? appImage;
const fichierMaj = process.platform === 'win32' ? 'ShbTV-PC.exe' : appImage ? 'ShbTV.AppImage' : 'ShbTV.deb';
const exeARemplacer = process.env.SHBTV_REMPLACE;
const exeRange = exeARemplacer ?? exeOuvert;
const dossierMaj = path.join(app.getPath('userData'), 'maj');
delete process.env.SHBTV_REMPLACE;

async function finirMaj() {
  if (!exeOuvert) return;
  if (exeARemplacer) await maj.remplacer(exeOuvert, exeARemplacer);
  else if (!exeOuvert.startsWith(dossierMaj)) await rm(dossierMaj, { recursive: true, force: true });
}

function repondre() {
  let trouvee = null;
  const fenetre = (e) => BrowserWindow.fromWebContents(e.sender);
  const fetch = (...a) => net.fetch(...a);

  ipcMain.handle('playlist-test', () => readFile(playlistTest, 'utf8'));
  ipcMain.handle('version', () => app.getVersion());
  ipcMain.on('plein-ecran', (e, on) => fenetre(e)?.setFullScreen(on === true));
  ipcMain.on('barre', (e, { fond, encre, hauteur }) => {
    if (process.platform !== 'darwin') fenetre(e)?.setTitleBarOverlay({ color: fond, symbolColor: encre, height: hauteur });
  });
  ipcMain.handle('maj-chercher', async () => {
    trouvee = await maj.chercher(fetch, app.getVersion(), fichierMaj);
    return trouvee && { version: trouvee.version, taille: trouvee.taille };
  });
  /** @return vrai si ShbTV se relance tout seul, faux s'il reste un paquet à ouvrir. */
  ipcMain.handle('maj-installer', async (e) => {
    let vu = -1;
    const exe = await maj.telecharger(fetch, trouvee, dossierMaj, (part) => {
      const pourcent = Math.floor(part * 100);
      if (pourcent !== vu) e.sender.send('maj-avance', (vu = pourcent));
    });
    if (!exeOuvert) {
      shell.showItemInFolder(exe);
      return false;
    }
    app.releaseSingleInstanceLock();
    const env = { ...process.env, SHBTV_REMPLACE: exeRange };
    spawn(exe, [], { detached: true, stdio: 'ignore', env }).unref();
    app.quit();
    return true;
  });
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
    repondre();
    creerFenetre();
    finirMaj().catch((e) => console.error('Mise à jour non terminée :', e.message));
  });
  app.on('window-all-closed', () => app.quit());
}
