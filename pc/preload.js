'use strict';
const { contextBridge, ipcRenderer, webFrame } = require('electron');

contextBridge.exposeInMainWorld('shbtv', {
  playlistTest: () => ipcRenderer.invoke('playlist-test'),
  taille: (n) => webFrame.setZoomFactor(n),
  barre: (couleurs) => ipcRenderer.send('barre', couleurs),
  pleinEcran: (on) => ipcRenderer.send('plein-ecran', on),
  surPleinEcran: (f) => ipcRenderer.on('plein-ecran', (_, on) => f(on)),
  version: () => ipcRenderer.invoke('version'),
  chercherMaj: () => ipcRenderer.invoke('maj-chercher'),
  installerMaj: () => ipcRenderer.invoke('maj-installer'),
  surAvanceMaj: (f) => ipcRenderer.on('maj-avance', (_, n) => f(n)),
});
