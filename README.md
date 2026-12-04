# نور الجنيدي (Nur Al-Gunaidy)
Offline Android app (no accounts, no subscriptions, everything unlocked).

Features: rotating Quran-ayah wallpapers (22 themes, time-of-day theme, own photo background, fonts, categories, favorites,
custom text), ayah of the day with short tafsir, morning/evening adhkar notifications, widgets, change-on-lock/unlock mode,
battery-optimisation help, and prayer times (offline calculation, adhan alerts, Qibla compass, widget).

Build: GitHub Actions -> Releases (debug-signed APK, fixed keystore app/debug.keystore so updates install over old versions). No secrets.

## Prayer times
Own implementation of the standard solar-position algorithm (`PrayerCalc.java`). Method angles follow PrayTimes.org
(Egyptian General Authority 19.5/17.5 by default; MWL, Umm al-Qura, Karachi, ISNA, Kuwait, Qatar). Asr: majority (1x shadow) or Hanafi (2x).
Times assume the phone's time zone. City coordinates in `Cities.java` are approximate city-centre values.
Alerts use AlarmManager.setAlarmClock when exact alarms are allowed, otherwise an inexact alarm; re-armed after boot, time or time-zone change.
Compare against your local mosque / official timetable and use the minute adjustments if needed.

## Sources and licenses (see NOTICE.md)
Adhan audio: 7 recordings under CC0 / CC BY plus a generated soft chime, and a picker for your own audio file. Details in NOTICE.md.
Whole Quran offline (6236 ayat) with pools: curated, whole Quran, surah, juz, favorites; long ayat are split into readable parts.
Package id stays com.elgonady.ayahwall so updates install over earlier versions.

v6: olive-green identity; remembrance card after unlock (opt-in; types: salat on the Prophet, ayah, hadith, dhikr, basmala; frequency; optional repeat; overlay with a quiet heads-up notification fallback); basmala wallpaper source.
