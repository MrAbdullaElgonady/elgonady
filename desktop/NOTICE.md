# نور الجنيدي — نسخة الويندوز: المصادر والتراخيص

Same content, fonts and audio as the Android app (`app/src/main/assets`, `app/src/main/res/raw`). Nothing new is bundled here.

## Text
- Quran text (Uthmani, Tanzil), tafsir (التفسير الميسر، مجمع الملك فهد), adhkar (حصن المسلم via rn0x/Adhkar-json), hadith (fawazahmed0/hadith-api checked against AhmedBaset/hadith-json): the same files the Android app uses, copied unchanged into `app/data/`.
- Fonts: Noto Naskh Arabic and Amiri Quran, SIL Open Font License 1.1.

## Audio (same files and licences as the Android app)
- bas_1..bas_5 (basmala) and sal_1, sal_2 (salawat): Wikimedia Commons / Lingua Libre recordings under CC0, CC BY 4.0 or CC BY-SA 4.0; each voice's credit line is stored in `voices-desktop.json` and shown inside "حقوق وتراخيص" in the app.
- adhan1..adhan7 and soft_alert: the same adhan recordings listed in the Android NOTICE.md (Wikimedia Commons and Internet Archive, CC0, plus adhan7 under CC BY 3.0 by ejaz215); soft_alert is synthesised for this project.
- The full per-file credit and source URL for each sound is in the Android `NOTICE.md` and repeated in `voices-desktop.json`.

## Prayer times
Own code, shared with the app and the web version (`prayer.js`); method angles from the public PrayTimes.org table.

## What the desktop build adds
- Electron main process: window, tray, start-with-Windows (opt-in, off by default), session unlock detection through Electron's `powerMonitor`, adhan scheduling and audio playback.
- No accounts, no telemetry, no network calls. The update check of the Android app is not part of this build.
