'use strict';
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('nurDesktop', {
  get: () => ipcRenderer.invoke('settings:get'),
  set: (patch) => ipcRenderer.invoke('settings:set', patch),
  test: (kind, id) => ipcRenderer.invoke('sound:test', { kind, id }),
  syncPrayer: (p) => ipcRenderer.invoke('prayer:sync', p),
  quit: () => ipcRenderer.invoke('app:quit'),
  hide: () => ipcRenderer.invoke('app:hide'),
  onSettings: (cb) => ipcRenderer.on('settings:changed', (_e, s) => cb(s)),
  onOpenPanel: (cb) => ipcRenderer.on('desktop:open-panel', () => cb())
});
