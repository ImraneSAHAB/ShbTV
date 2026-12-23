'use strict';
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('shbtv', {
  playlistTest: () => ipcRenderer.invoke('playlist-test'),
});
