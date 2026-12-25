'use strict';
/* نور الجنيدي — نسخة الويندوز. كل حاجة محلية: مفيش حساب ومفيش إنترنت. */
const { app, BrowserWindow, Tray, Menu, Notification, ipcMain, powerMonitor, protocol, net, nativeImage, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const crypto = require('crypto');
const { pathToFileURL } = require('url');
const { CITIES, prayerTimes } = require('./prayer');

const PRAYERS = ['الفجر', 'الشروق', 'الظهر', 'العصر', 'المغرب', 'العشاء'];
const ICON = path.join(__dirname, 'build', 'icon.png');
const TRAY_ICON = path.join(__dirname, 'build', 'tray.png');
const APP_DIR = path.join(__dirname, 'app');
const AUDIO_DIR = path.join(__dirname, 'assets', 'audio');

const DEFAULTS = {
  startWithWindows: false,
  adhanEnabled: true,
  adhanSound: 'adhan1',
  unlockSound: '',
  city: 0, method: 0, hanafi: false, adj: [0, 0, 0, 0, 0, 0], gps: null
};
let S = Object.assign({}, DEFAULTS);
let VOICES = { unlock: [], adhan: [] };

function settingsFile() { return path.join(app.getPath('userData'), 'settings.json'); }
function loadSettings() {
  try { S = Object.assign({}, DEFAULTS, JSON.parse(fs.readFileSync(settingsFile(), 'utf8'))); } catch (e) { }
  if (!Array.isArray(S.adj) || S.adj.length !== 6) S.adj = [0, 0, 0, 0, 0, 0];
}
function saveSettings() {
  try { fs.mkdirSync(path.dirname(settingsFile()), { recursive: true }); fs.writeFileSync(settingsFile(), JSON.stringify(S, null, 2)); } catch (e) { }
}
function loadVoices() {
  try { VOICES = JSON.parse(fs.readFileSync(path.join(__dirname, 'voices-desktop.json'), 'utf8')); } catch (e) { VOICES = { unlock: [], adhan: [] }; }
}

let win = null, tray = null, audioWin = null, quitting = false, balloonShown = false;
let timers = [];
let playingUntil = 0;
let lastUnlockAt = 0;

/* ------------------------------------------------------------------ window */

function createWindow(showNow) {
  win = new BrowserWindow({
    width: 1120, height: 860, minWidth: 900, minHeight: 620,
    show: false, backgroundColor: '#F4FBF7', title: 'نور الجنيدي', icon: ICON,
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true, nodeIntegration: false, sandbox: false, spellcheck: false,
      additionalArguments: ['--nur-version=' + app.getVersion()]
    }
  });
  win.loadURL('nur://app/index.html');
  win.once('ready-to-show', () => { if (showNow) win.show(); });
  win.on('close', (e) => {
    if (quitting) return;
    e.preventDefault();
    win.hide();
    if (!balloonShown) {
      balloonShown = true;
      try { if (tray && tray.displayBalloon) tray.displayBalloon({ title: 'نور الجنيدي', content: 'التطبيق شغّال في الشريط تحت، عشان الأذان يوصل في معاده. اقفل من هنا في أي وقت.' }); } catch (e) { }
    }
  });
  win.on('closed', () => { win = null; });
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:/i.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });
}

function showWindow() {
  if (!win) { createWindow(true); return; }
  if (win.isMinimized()) win.restore();
  win.show();
  win.focus();
}

/* ------------------------------------------------------------------- audio */

function ensureAudioWindow() {
  if (audioWin && !audioWin.isDestroyed()) return audioWin;
  audioWin = new BrowserWindow({
    show: false, width: 240, height: 140,
    webPreferences: { backgroundThrottling: false, contextIsolation: true, nodeIntegration: false }
  });
  audioWin.loadFile(path.join(__dirname, 'audio.html'));
  audioWin.on('closed', () => { audioWin = null; });
  return audioWin;
}

/** Plays one of the bundled sounds. Returns how long it lasts, in ms. */
function playSound(id, kind) {
  const list = VOICES[kind] || [];
  const v = list.find(x => x.id === id);
  if (!v || !v.file) return 0;
  const file = path.join(AUDIO_DIR, v.file);
  if (!fs.existsSync(file)) return 0;
  const url = pathToFileURL(file).href;
  const w = ensureAudioWindow();
  const run = () => w.webContents.executeJavaScript('window.playSound(' + JSON.stringify(url) + ')').catch(() => { });
  if (w.webContents.isLoading()) w.webContents.once('did-finish-load', run); else run();
  const ms = Math.max(1000, Math.round((v.seconds || 30) * 1000));
  playingUntil = Math.max(playingUntil, Date.now() + ms);
  return ms;
}

/* ------------------------------------------------------------------ prayer */

function placeCoords() {
  if (S.gps && S.gps.lat && S.gps.lng) return { lat: S.gps.lat, lng: S.gps.lng };
  const c = CITIES[S.city] || CITIES[0];
  return { lat: c[1], lng: c[2] };
}

function clearTimers() { timers.forEach(t => clearTimeout(t)); timers = []; }

function msUntilMidnight() {
  const n = new Date();
  const m = new Date(n.getFullYear(), n.getMonth(), n.getDate() + 1, 0, 0, 5, 0);
  return Math.max(60000, m.getTime() - n.getTime());
}

function schedulePrayers() {
  clearTimers();
  const p = placeCoords();
  const now = Date.now();
  for (let d = 0; d < 2; d++) {
    const day = new Date(); day.setDate(day.getDate() + d);
    const tz = -day.getTimezoneOffset() / 60;
    let t;
    try { t = prayerTimes(day, p.lat, p.lng, tz, S.method, S.hanafi); } catch (e) { continue; }
    const base = new Date(day.getFullYear(), day.getMonth(), day.getDate(), 0, 0, 0, 0).getTime();
    for (let i = 0; i < 6; i++) {
      if (i === 1 || isNaN(t[i])) continue; // no sound at shuruq
      const at = base + Math.round((t[i] + (S.adj[i] || 0) / 60) * 60) * 60000;
      if (at <= now + 1000) continue;
      timers.push(setTimeout(() => onPrayer(i), at - now));
    }
  }
  timers.push(setTimeout(schedulePrayers, msUntilMidnight()));
}

function onPrayer(i) {
  try {
    if (S.adhanEnabled) {
      playSound(S.adhanSound, 'adhan');
      playingUntil = Math.max(playingUntil, Date.now() + 60_000); // quiet window after the adhan
      if (Notification.isSupported()) {
        const n = new Notification({ title: 'حان وقت صلاة ' + PRAYERS[i], body: 'نور الجنيدي', icon: ICON, silent: true });
        n.on('click', showWindow);
        n.show();
      }
    }
  } catch (e) { }
  schedulePrayers();
}

function onUnlock() {
  const now = Date.now();
  if (now - lastUnlockAt < 20_000) return;
  lastUnlockAt = now;
  if (!S.unlockSound) return;
  if (now < playingUntil) return; // never talk over the adhan, or right after it
  playSound(S.unlockSound, 'unlock');
}

/* -------------------------------------------------------------------- tray */

function buildTrayMenu() {
  return Menu.buildFromTemplate([
    { label: 'افتح نور الجنيدي', click: showWindow },
    {
      label: 'الأذان في المواقيت', type: 'checkbox', checked: !!S.adhanEnabled,
      click: (m) => { S.adhanEnabled = m.checked; saveSettings(); pushSettings(); }
    },
    {
      label: 'الصوت بعد فتح الجهاز', type: 'checkbox', checked: !!S.unlockSound,
      click: (m) => { S.unlockSound = m.checked ? (S.unlockSound || 'bas_1') : ''; saveSettings(); pushSettings(); }
    },
    { type: 'separator' },
    { label: 'إعدادات الكمبيوتر', click: () => { showWindow(); sendToRenderer('desktop:open-panel'); } },
    { label: 'خروج', click: () => { quitting = true; app.quit(); } }
  ]);
}

function refreshTray() {
  if (!tray) return;
  tray.setContextMenu(buildTrayMenu());
}

function createTray() {
  try {
    let img = nativeImage.createFromPath(TRAY_ICON);
    if (img.isEmpty()) img = nativeImage.createFromPath(ICON);
    tray = new Tray(img);
    tray.setToolTip('نور الجنيدي');
    refreshTray();
    tray.on('click', showWindow);
  } catch (e) { tray = null; }
}

/* ------------------------------------------------------------------- wiring */

function pushSettings() {
  sendToRenderer('settings:changed', publicSettings());
}

function sendToRenderer(channel, payload) {
  if (win && !win.isDestroyed()) win.webContents.send(channel, payload);
}

function publicSettings() {
  return {
    startWithWindows: !!S.startWithWindows,
    adhanEnabled: !!S.adhanEnabled,
    adhanSound: S.adhanSound,
    unlockSound: S.unlockSound,
    city: S.city, method: S.method, hanafi: !!S.hanafi,
    voices: VOICES
  };
}

function applyLoginItem() {
  if (process.platform !== 'win32') return;
  try { app.setLoginItemSettings({ openAtLogin: !!S.startWithWindows, args: ['--hidden'] }); } catch (e) { }
}

function registerIpc() {
  ipcMain.handle('settings:get', () => publicSettings());
  ipcMain.handle('settings:set', (_e, patch) => {
    if (!patch || typeof patch !== 'object') return publicSettings();
    const prayerKeys = ['city', 'method', 'hanafi', 'adj', 'gps'];
    const touchedPrayer = prayerKeys.some(k => k in patch);
    Object.assign(S, patch);
    if (!Array.isArray(S.adj) || S.adj.length !== 6) S.adj = [0, 0, 0, 0, 0, 0];
    saveSettings();
    if ('startWithWindows' in patch) applyLoginItem();
    if (touchedPrayer) schedulePrayers();
    refreshTray();
    pushSettings();
    return publicSettings();
  });
  ipcMain.handle('sound:test', (_e, arg) => {
    if (!arg) return false;
    const ms = playSound(arg.id, arg.kind);
    if (arg.kind === 'adhan' && ms) playingUntil = Math.max(playingUntil, Date.now() + 5000);
    return ms > 0;
  });
  ipcMain.handle('prayer:sync', (_e, p) => {
    if (!p || typeof p !== 'object') return false;
    let changed = false;
    ['city', 'method', 'hanafi', 'adj', 'gps'].forEach(k => {
      if (!(k in p)) return;
      if (JSON.stringify(S[k]) !== JSON.stringify(p[k])) { S[k] = p[k]; changed = true; }
    });
    if (changed) { saveSettings(); schedulePrayers(); }
    return changed;
  });
  ipcMain.handle('app:quit', () => { quitting = true; app.quit(); });
  ipcMain.handle('app:hide', () => { if (win) win.hide(); return true; });
  ipcMain.handle('wall:set', async (_e, dataUrl) => {
    try {
      const m = /^data:image\/(png|jpeg);base64,(.+)$/.exec(String(dataUrl || ''));
      if (!m) return { ok: false };
      const dir = path.join(app.getPath('userData'), 'wallpaper');
      fs.mkdirSync(dir, { recursive: true });
      const file = path.join(dir, 'nur-wallpaper.' + (m[1] === 'jpeg' ? 'jpg' : 'png'));
      fs.writeFileSync(file, Buffer.from(m[2], 'base64'));
      const ps = "Add-Type -TypeDefinition 'using System.Runtime.InteropServices; public class NurWall { [DllImport(\"user32.dll\", CharSet=CharSet.Auto, SetLastError=true)] public static extern int SystemParametersInfo(int uAction, int uParam, string lpvParam, int fuWinIni); }'; [NurWall]::SystemParametersInfo(20, 0, '" + file.replace(/'/g, "''") + "', 3) | Out-Null";
      await new Promise((resolve, reject) => {
        require('child_process').execFile('powershell.exe',
          ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-Command', ps],
          { windowsHide: true, timeout: 20000 },
          (err) => err ? reject(err) : resolve());
      });
      return { ok: true };
    } catch (e) {
      return { ok: false, msg: String((e && e.message) || e) };
    }
  });
}

/* --------------------------------------------------------------------- boot */

/* ---------------- التحديث من جوه التطبيق ---------------- */
// النسخة الأحدث بتتقرأ من ملف الإصدارات على الموقع، والمقارنة بتحصل مع نسخة التطبيق نفسها.
const UPDATE_JSON = 'https://elgonady.com/downloads/nur-version.json';
/* التحديث بيتنزّل ويتشغّل تلقائيًا، فمينفعش نثق في أي دومين أو أي ملف من غير بصمة. */
const UPDATE_HOSTS = ['elgonady.com', 'www.elgonady.com', 'github.com', 'objects.githubusercontent.com', 'api.github.com'];
function safeUpdateUrl(u) {
  try {
    const x = new URL(String(u));
    if (x.protocol !== 'https:') return null;
    if (!UPDATE_HOSTS.includes(x.hostname.toLowerCase())) return null;
    return x.toString();
  } catch (e) { return null; }
}
function normSha(v) {
  const m = /^(?:sha256:)?([0-9a-f]{64})$/i.exec(String(v || '').trim());
  return m ? m[1].toLowerCase() : null;
}
function sha256Hex(buf) { return crypto.createHash('sha256').update(buf).digest('hex'); }
let updateInfo = null;
let updateFile = null;
let updateVerified = false;

function sendUpdate(evt) {
  try { if (win && win.webContents) win.webContents.send('app:update', evt); } catch (e) { }
}

function verParts(v) {
  return String(v || '').replace(/^v/, '').split('.').map(n => parseInt(n, 10) || 0);
}

function isNewer(candidate, current) {
  const a = verParts(candidate);
  const b = verParts(current);
  const len = Math.max(a.length, b.length);
  for (let i = 0; i < len; i++) {
    const x = a[i] || 0;
    const y = b[i] || 0;
    if (x > y) return true;
    if (x < y) return false;
  }
  return false;
}

/* لو ملف الإصدارات على الموقع مش متحدّث، بنسأل جيت هاب نفسه عن آخر نسخة ويندوز. */
async function githubLatest() {
  try {
    const res = await net.fetch('https://api.github.com/repos/MrAbdullaElgonady/elgonady/releases?per_page=20', {
      headers: { 'User-Agent': 'Nur-Elgonady', Accept: 'application/vnd.github+json' }
    });
    if (!res.ok) return null;
    const list = await res.json();
    for (const rel of (Array.isArray(list) ? list : [])) {
      // التاج بيبقى desktop-v1.41.0.26 ونسخة التطبيق 1.41 — لازم نقارن الرقم كامل، وإلا التحديث عمره ما يظهر
      const m = /^desktop-v?(\d+(?:\.\d+)+)/.exec(String(rel.tag_name || ''));
      if (!m) continue;
      const exe = (rel.assets || []).find(a => /\.exe$/i.test(String(a.name || '')));
      if (!exe) continue;
      return { version: m[1], url: exe.browser_download_url, size: Number(exe.size) || 0, notes: [], sha: normSha(exe.digest) };
    }
  } catch (e) { }
  return null;
}

async function checkUpdate() {
  let v = '', url = '', size = 0, notes = [], sha = null;
  try {
    const res = await net.fetch(UPDATE_JSON + '?t=' + Date.now(), { headers: { 'User-Agent': 'Nur-Elgonady', 'Cache-Control': 'no-cache' } });
    if (res.ok) {
      const d = await res.json();
      const w = (d && d.windows) || {};
      v = String(w.version || ''); url = safeUpdateUrl(w.url) || ''; size = Number(w.size) || 0;
      sha = normSha(w.sha256);
      notes = Array.isArray(w.notes) ? w.notes.slice(0, 3) : [];
    }
  } catch (e) { }
  if (!v || !url || !sha || !isNewer(v, app.getVersion())) {
    const g = await githubLatest();
    if (g) { v = g.version; url = safeUpdateUrl(g.url) || ''; size = g.size; notes = g.notes; sha = g.sha; }
  }
  // مفيش بصمة = مفيش تحديث. مش بنعرض على المستخدم حاجة مش قادرين نتأكد منها.
  if (!v || !url || !sha || !isNewer(v, app.getVersion())) { sendUpdate({ type: 'upd', none: true }); return; }
  updateInfo = { tag: v, url, size, notes, sha };
  sendUpdate({ type: 'upd', tag: v, notes, size });
}

async function downloadUpdate() {
  try {
    if (!updateInfo) await checkUpdate();
    if (!updateInfo) return;
    const dir = path.join(app.getPath('userData'), 'updates');
    fs.mkdirSync(dir, { recursive: true });
    const dest = path.join(dir, 'Nur-Elgonady-Setup-' + updateInfo.tag.replace(/^v/, '') + '.exe');
    const res = await net.fetch(updateInfo.url);
    if (!res.ok || !res.body) throw new Error('HTTP ' + res.status);
    // بعد التحويل لازم يكون على دومين مسموح كمان
    if (res.url && !safeUpdateUrl(res.url)) throw new Error('دومين غير مسموح');
    const total = Number(res.headers.get('content-length')) || updateInfo.size || 0;
    const chunks = [];
    let got = 0;
    let lastPct = -1;
    const reader = res.body.getReader();
    for (;;) {
      const step = await reader.read();
      if (step.done) break;
      chunks.push(Buffer.from(step.value));
      got += step.value.length;
      const pct = total ? Math.round(got * 100 / total) : 0;
      if (pct !== lastPct) { lastPct = pct; sendUpdate({ type: 'updProgress', pct: pct }); }
    }
    const buf = Buffer.concat(chunks);
    const gotHash = sha256Hex(buf);
    if (!updateInfo.sha || gotHash !== updateInfo.sha) {
      try { fs.unlinkSync(dest); } catch (e) { }
      updateFile = null; updateVerified = false;
      sendUpdate({ type: 'updError', msg: 'ملف التحديث مش مطابق للبصمة — اترفض' });
      return;
    }
    fs.writeFileSync(dest, buf);
    updateFile = dest;
    updateVerified = true;
    sendUpdate({ type: 'updDone' });
  } catch (e) {
    sendUpdate({ type: 'updError', msg: 'التنزيل وقف' });
  }
}

function installUpdate() {
  try {
    if (!updateFile || !fs.existsSync(updateFile)) { sendUpdate({ type: 'updError', msg: 'ملف التحديث مش موجود' }); return; }
    if (!updateVerified) { sendUpdate({ type: 'updError', msg: 'ملف التحديث مش متحقق منه' }); return; }
    require('child_process').spawn(updateFile, [], { detached: true, stdio: 'ignore' }).unref();
    setTimeout(() => { quitting = true; app.quit(); }, 600);
  } catch (e) {
    sendUpdate({ type: 'updError', msg: 'مش قادر أشغّل المثبّت' });
  }
}

ipcMain.handle('update:check', () => { checkUpdate(); return true; });
ipcMain.handle('update:download', () => { downloadUpdate(); return true; });
ipcMain.handle('update:install', () => { installUpdate(); return true; });


protocol.registerSchemesAsPrivileged([{
  scheme: 'nur',
  privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true, stream: true }
}]);

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', () => showWindow());

  app.whenReady().then(() => {
    loadSettings();
    loadVoices();

    protocol.handle('nur', (req) => {
      let rel = '/';
      try { rel = decodeURIComponent(new URL(req.url).pathname || '/'); } catch (e) { }
      rel = rel.replace(/^\/+/, '');
      if (!rel) rel = 'index.html';
      const file = path.normalize(path.join(APP_DIR, rel));
      if (!file.startsWith(APP_DIR)) return new Response('not found', { status: 404 });
      return net.fetch(pathToFileURL(file).href);
    });

    registerIpc();
    const hiddenStart = process.argv.includes('--hidden');
    createWindow(!hiddenStart);
    createTray();
    applyLoginItem();
    schedulePrayers();
    setTimeout(checkUpdate, 8000);
    setInterval(checkUpdate, 6 * 60 * 60 * 1000);

    try { powerMonitor.on('unlock-screen', onUnlock); } catch (e) { }
    try { powerMonitor.on('resume', () => { setTimeout(onUnlock, 2500); schedulePrayers(); }); } catch (e) { }

    app.on('activate', () => showWindow());

    // Dev-only: --selftest checks the bridge, the sound window and the schedule, prints JSON and quits.
    if (process.argv.includes('--selftest') && win) {
      win.webContents.once('did-finish-load', async () => {
        await new Promise(r => setTimeout(r, 3500));
        let r = {};
        try {
          r = await win.webContents.executeJavaScript(`(async () => {
            const s = await window.nurDesktop.get();
            const played = await window.nurDesktop.test('unlock', 'bas_1');
            const after = await window.nurDesktop.set({ adhanSound: 'adhan3' });
            const synced = await window.nurDesktop.syncPrayer({ city: 2, method: 1, hanafi: true, adj: [0,0,0,0,0,0], gps: null });
            return { bridge: !!window.nurDesktop, unlockVoices: s.voices.unlock.length, adhanVoices: s.voices.adhan.length, played: played, adhanAfterSet: after.adhanSound, synced: synced };
          })()`);
        } catch (e) { r = { error: String(e) }; }
        await new Promise(r2 => setTimeout(r2, 1500));
        let audio = 'no-window';
        try {
          if (audioWin) audio = await audioWin.webContents.executeJavaScript('(() => { const a = document.getElementById("a"); return { paused: a.paused, tail: a.src.slice(-18), at: Math.round(a.currentTime * 10) / 10 }; })()');
        } catch (e) { audio = 'error'; }
        console.log('SELFTEST ' + JSON.stringify({ r, audio, timers: timers.length, settings: { city: S.city, method: S.method, hanafi: S.hanafi } }));
        quitting = true; app.quit();
      });
    }

    // Dev-only: --shot <file> captures the window and quits (used to check the layout on a real render).
    const shotAt = process.argv.indexOf('--shot');
    if (shotAt > -1 && win) {
      const out = process.argv[shotAt + 1] || '/tmp/shot.png';
      const withPanel = process.argv.includes('--shot-panel');
      win.webContents.once('did-finish-load', () => setTimeout(async () => {
        try {
          if (withPanel) await win.webContents.executeJavaScript('window.desktopSheet && window.desktopSheet()');
          await new Promise(r => setTimeout(r, withPanel ? 1500 : 500));
          const img = await win.webContents.capturePage();
          fs.writeFileSync(out, img.toPNG());
        } catch (e) { }
        quitting = true; app.quit();
      }, 5000));
    }
  });

  app.on('window-all-closed', () => { /* stays in the tray */ });
  app.on('before-quit', () => { quitting = true; });
}
