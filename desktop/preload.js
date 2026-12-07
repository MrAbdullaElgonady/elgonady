'use strict';
const { contextBridge, ipcRenderer } = require('electron');

const VER_ARG = (process.argv.find(function (a) { return a.indexOf('--nur-version=') === 0; }) || '').split('=')[1] || '';

contextBridge.exposeInMainWorld('nurDesktop', {
  version: VER_ARG,
  get: () => ipcRenderer.invoke('settings:get'),
  set: (patch) => ipcRenderer.invoke('settings:set', patch),
  test: (kind, id) => ipcRenderer.invoke('sound:test', { kind, id }),
  syncPrayer: (p) => ipcRenderer.invoke('prayer:sync', p),
  quit: () => ipcRenderer.invoke('app:quit'),
  hide: () => ipcRenderer.invoke('app:hide'),
  setWallpaper: (dataUrl) => ipcRenderer.invoke('wall:set', dataUrl),
  onSettings: (cb) => ipcRenderer.on('settings:changed', (_e, s) => cb(s)),
  onOpenPanel: (cb) => ipcRenderer.on('desktop:open-panel', () => cb()),
  updCheck: () => ipcRenderer.invoke('update:check'),
  updDownload: () => ipcRenderer.invoke('update:download'),
  updInstall: () => ipcRenderer.invoke('update:install'),
  onUpdate: (cb) => ipcRenderer.on('app:update', (_e, evt) => cb(evt))
});
