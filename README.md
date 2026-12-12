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

## Prayer log (صلواتي)
`SalahPage.java` is a drawer screen of its own ("صلواتي", tab 10), and `PrayerPage` carries the same logging card right
under the times, so a prayer is logged where it is seen. Each of the five is marked on time, late, or missed.

- The log is one five-digit string per day in shared prefs (`SalahLog`, key `sl<yyyymmdd>`, digits 0 none, 1 on time,
  2 late, 3 missed and still owed, 4 made up later). Nothing leaves the phone.
- A day counts for the streak once all five were prayed on their own day (on time or late). That rule is one function,
  `SalahStats.countsForStreak`, so it can be changed in a single edit.
- A missed prayer becomes a debt in the qada list (`SalahStats.qada`); clearing it (`QADA`) settles that day's record but
  never restores the streak, which keeps the streak honest.
- A day still in progress never breaks the streak: until today is complete the count starts at yesterday.
- The log lives in its own prefs file (`salah_log`) and is excluded from Android cloud backup
  (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`), so prayer history never leaves the phone through
  the cloud backup. Device-to-device transfer stays as it was. Nothing about the log is sent anywhere.
- The feature is opt-in: off means no drawer entry, no card on the times page and no logging at all. Switching it off
  keeps the log; "امسح سجلي" inside صلواتي wipes it for good.
- `SalahStats` is plain Java with no Android types, so the streak, qada and month rules can be tested off the phone;
  `SalahLog` only stores and reads them.

## Sources and licenses (see NOTICE.md)
Adhan audio: 7 recordings under CC0 / CC BY plus a generated soft chime, and a picker for your own audio file. Details in NOTICE.md.
Whole Quran offline (6236 ayat) with pools: curated, whole Quran, surah, juz, favorites; long ayat are split into readable parts.
Package id stays com.elgonady.ayahwall so updates install over earlier versions.

v6: olive-green identity; remembrance card after unlock (opt-in; types: salat on the Prophet, ayah, hadith, dhikr, basmala; frequency; optional repeat; overlay with a quiet heads-up notification fallback); basmala wallpaper source.
