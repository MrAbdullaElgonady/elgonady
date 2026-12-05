# نور الجنيدي للويندوز

Electron app. The UI is the same web build that is already published (`app/`), plus `desktop.js` (the "الكمبيوتر" panel) and the main process.

## Run
```
npm install
npm start
```

## Build the installer (Windows)
```
npm run dist
```
Produces `dist/Nur-Elgonady-Setup-<version>.exe` (NSIS, per-user, choose folder). The installer is unsigned, so Windows shows an "unknown publisher" warning until a code-signing certificate is bought.

## Notes
- Start with Windows is opt-in (`app.setLoginItemSettings`, argument `--hidden` so it opens in the tray).
- Unlock sound uses `powerMonitor` `unlock-screen` and `resume`, is skipped while the adhan plays and for a minute after it.
- Prayer times come from `prayer.js`, the same code as the Android app and the web version; the city/method the user picks in the المواقيت tab is synced to the main process every few seconds.
- All audio is bundled; nothing is downloaded.

## Dev flags
- `electron . --shot <file.png>` captures the window and quits.
- `electron . --selftest` checks the preload bridge, the sound window and the prayer schedule, prints one JSON line and quits.
These are only used for checking a build; nothing runs unless the flag is passed.
