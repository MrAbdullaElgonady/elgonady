# Sources and licenses

## Text
- Quran text (Uthmani, Tanzil): api.alquran.cloud edition quran-uthmani; cross-checked against api.quran.com text_uthmani.
- Tafsir: التفسير الميسر (ar.muyassar), King Fahd Complex, via api.alquran.cloud.
- Adhkar (category "أذكار الصباح والمساء", Hisn al-Muslim): https://github.com/rn0x/Adhkar-json

## Fonts (SIL Open Font License 1.1), from github.com/google/fonts
Noto Naskh Arabic, Amiri, Aref Ruqaa, Reem Kufi.

## Whole Quran (assets/quran.txt)
All 6236 ayat, Uthmani text (Tanzil) from https://api.alquran.cloud/v1/quran/quran-uthmani, with juz numbers. Count verified (114 surahs, 6236 ayat). Compared against api.quran.com text_uthmani: 6234 identical after removing diacritic/orthography variants; 12:39 and 12:41 differ only in how the dagger alef/yaa is spelled (same words). The bismillah that this API prepends to ayah 1 of each surah (except 1 and 9) was removed.

## Adhan audio (all re-encoded to mono Ogg Vorbis, loudness-normalised; licenses read from the host's metadata)
- adhan1.ogg "Adhan.ogg", Aishatu98, Wikimedia Commons, CC0: https://commons.wikimedia.org/wiki/File:Adhan.ogg
- adhan2.ogg "Beautiful adhan.ogg", Adam-synagda, Wikimedia Commons, CC0: https://commons.wikimedia.org/wiki/File:Beautiful_adhan.ogg
- adhan3.ogg "ICR Friday Prayer 1st Adhan 17 May 2024", called by Asim Javed, Internet Archive, CC0: https://archive.org/details/icr-friday-prayer-1st-adhan-17th-may-2024-9th-dhul-qadah-1445-by-asim-javed
- adhan4.ogg "ICR Friday Prayer 2nd Adhan 17 May 2024", Asim Javed, Internet Archive, CC0: https://archive.org/details/icr-friday-prayer-2nd-adhan-17th-may-2024-9th-dhul-qadah-1445-by-asim-javed
- adhan5.ogg "Azaan Muhammad Babar Rashidi", babar khan, Internet Archive, CC0: https://archive.org/details/AzaanMuhammadBabarRashidi
- adhan6.ogg "Azan Zhur Masjid KLCC" (field recording, Kuala Lumpur), Internet Archive, CC0: https://archive.org/details/AzanZhurMasjidKlcc
- adhan7.ogg "call to prayer from the prophet's mosque" by ejaz215 (Freesound upload 33937, mirrored on Wikimedia Commons), CC BY 3.0, attribution: ejaz215. https://commons.wikimedia.org/wiki/File:33937_ejaz215_call-to-prayer-from-the-prophet-s-mo.ogg
- soft_alert.ogg: soft two-note chime synthesised for this project (no third-party audio).
Note: the Internet Archive license fields are set by the uploaders and not independently verified. Remove a file from app/src/main/res/raw (and its entry in PPrefs.java) if you doubt it.

## Prayer time calculation
Own code. Method angles from the public PrayTimes.org method table (https://praytimes.org/docs/calculation).

## Remembrance on unlock (assets/remember.json)
- Hadith: Forty Hadith of an-Nawawi. Text from fawazahmed0/hadith-api (edition ara-nawawi, https://github.com/fawazahmed0/hadith-api) and checked against AhmedBaset/hadith-json (db/by_book/forties/nawawi40.json, https://github.com/AhmedBaset/hadith-json). Only hadith whose text matches in both datasets (after removing diacritics) and are short enough for a card are included: Nawawi hadith numbers 7, 12, 13, 16, 20, 21, 34, 39, 41. Each card cites "الأربعون النووية، حديث رقم N". The takhrij line (Bukhari/Muslim etc.) is not shown; the datasets are not an independent scholarly edition, so check against a printed copy if you need it.
- Salawat: from Hisn al-Muslim (rn0x/Adhkar-json): the Ibrahimic salat after tashahhud (Bukhari and Muslim), the form for the Prophet's wives and descendants, and the hadith on the reward of sending salat (Muslim).
- Dhikr: the same 24 morning/evening adhkar. Ayah: the curated ayat. Basmala: Quran 1:1 from the Tanzil text.

## Colors and identity
Olive/zaytoun green palette with a light gold accent. Icon is vector artwork made for this project.

## About page and update check
Teacher intro uses only facts from the platform's public/llms.txt (owner and supervisor of Elgonady platform, Arabic teacher, https://elgonady.com). In-app update reads the public GitHub Releases API of MrAbdullaElgonady/elgonady (no token). Policy text: docs/privacy.md (same file as assets/privacy.md).

## Widgets (v7)
Three home-screen widget sizes (small, medium, large). Content from the same cited sources as the app. Theme and content type are chosen per widget.

## Unlock voice (v8)
- res/raw/sal_1.ogg: "الصلاة الإبراهيمية.mp3" by أحمد ناجي (User:أحمد ناجي), Wikimedia Commons, CC BY-SA 4.0, https://commons.wikimedia.org/wiki/File:الصلاة_الإبراهيمية.mp3 . Re-encoded to mono Ogg Vorbis. Not verified whether it is a human or synthetic voice.
- Naming for more clips: res/raw/sal_N.ogg (salawat) and res/raw/bas_N.ogg (basmala), N = 1..30, picked at random.
- Fallback when no clip exists: the phone's own text-to-speech.

## Mushaf reader (v10)
- Page division: 604 pages, one first-global-ayah index per page (assets/pages.txt). Cross-checked between api.alquran.cloud (edition quran-uthmani) and api.quran.com (verses/by_chapter): 0 differences across all 6,236 ayat, and the ayah order matches the bundled Tanzil text.
- Rub' al-hizb quarters: 240 entries, first global ayah index per quarter (assets/quarters.txt), from api.quran.com. api.alquran.cloud disagreed at one point only (15:49); quran.com was used (quarter 105 starts at 15:1, quarter 106 at 15:49). Hizb and juz are derived from the quarters and the standard 20-page juz table.
- Sajda markers: 15 ayah indices (assets/sajda.txt).
- Tafsir: full King Fahd "التفسير الميسر" for all 6,236 ayat (assets/tafsir.txt), api.alquran.cloud edition ar.muyassar.
- Font: Amiri Quran (app/src/main/assets/fonts/amiriquran.ttf), SIL Open Font License 1.1.
- Rendering: each fixed page shows exactly the ayat that belong to that page, laid out by our own code with justified lines. The line breaks are NOT the printed Madinah line breaks, and the app says so nowhere that it is identical. The KFGQPC printed page artwork and the QPC per-page font are not bundled (their machine-readable page layout is not licence-confirmed).
- Khatma tracker and reminder: local prefs only, one optional quiet notification a day, off by default.
- Not bundled, planned only: tajweed annotations and recitation audio. Any future audio is streamed or downloaded to the device from Quran Foundation hosts under their terms (credit, no rehosting); no audio is packaged in the APK.

## Navigation and khatma page (v11)
- The bottom tab bar is replaced by a right-side drawer (RTL) opened from the header hamburger: المصحف، الآيات، الأذكار، الصلاة والأذان، الختمة، الإعدادات، عن التطبيق. Back closes the drawer first, then returns to the home screen.
- Reader chrome: toolbar with hamburger, page title, بحث and the bookmark star; compact bottom row with السابقة / page label / التالية; font size moved into the menu. All chrome uses the app UI font (Noto Naskh), not the mushaf font, and grows with the system font scale.
- Page decoration drawn by our own code: double page frame, surah name and juz inside the frame, page number in a footer strip, red bookmark ribbon at the page corner when the page holds a bookmark. Line spacing is compressed (0.85) with font padding off and the text block centred; font size is chosen per page to fill the page without overflowing.
- Khatma page reads and writes the same local prefs as the reader (Khatma.java); reminder stays off by default.

## Icons (v12)
The hamburger and the bookmark star are drawn in code (Glyph.java) as vector paths, not font characters, so they render the same on every device and never depend on a fallback glyph.

## v13 fixes
- Khatma page crashed the main app: MushafData.pages() read the page table before it was loaded (NullPointerException). pages() is now null-safe and the main app warms the mushaf data in the background. Every drawer page is built inside a try/catch that shows a small "something went wrong" card instead of closing the app.
- Crash log: the last uncaught exception is stored on the device and can be read by long-pressing the version line in عن التطبيق.
- Hamburger and bookmark star: drawn as vector paths (Glyph.java) with a fixed 44dp measure and fixed dp layout size, so they can never expand to fill a parent.
- Qibla compass: rotation-vector sensor with accelerometer + magnetometer fallback, low-pass smoothing, magnetic declination from the device location, dial rotating so N tracks true north, green needle plus one short vibration within 3 degrees (re-armed after leaving 8 degrees), calibration hint when the sensor accuracy is low. Vibration switch in the qibla card (on by default) and the VIBRATE permission.

## v14 fixes
- Floating reminder card was clipped on the right: the overlay window asked for MATCH_PARENT width with FLAG_LAYOUT_NO_LIMITS, so the window was allowed to lay out wider than the visible screen and the card's right rounded corner and margin fell outside the display. The window no longer uses FLAG_LAYOUT_NO_LIMITS; the card now sits inside a wrapper with 16dp side margins, so its width is always screen width minus 32dp, with all four corners rounded and an 8dp shadow.
- The card now starts below the status bar using the system status-bar height, and asks not to draw under a display cutout (API 28+).

## v15 (reading mode)
- The reader has a reading mode: tap the blank part of the page, or the corner-brackets button in the top bar, and the top bar, the bottom bar and the system bars all hide, so only the page is left with a faint page number at the foot.
- Tap the blank page again, or press back, to bring the bars back. Back leaves reading mode before it leaves the reader.
- Swiping between pages and tapping an ayah still work while the bars are hidden.
- The choice is remembered on the device, so the reader opens the same way next time.

## v16 (voice choices)
- The unlock voice now has a kind (basmala / salawat) and then a list of clips, each with a play button, plus a random option. Titles and credits live in assets/voices.json; the list is built from res/raw names (bas_N, sal_N), so a new clip only needs the file and, optionally, a manifest line.
- res/raw/bas_1.ogg: "Bismillah Al-Rahman Al-Rahim-ar.wav" by باسم, Wikimedia Commons, CC BY 4.0. Re-encoded to mono Ogg Vorbis, loudness-normalised. Verified by listening-transcription to be the full basmala.
- res/raw/bas_2.ogg: "LL-Q13955 (ara)-Fenakhay-بسم الله الرحمن الرحيم.wav" by Fenakhay, Lingua Libre via Wikimedia Commons, CC BY-SA 4.0. Re-encoded, normalised, verified by transcription.
- res/raw/bas_3.ogg: first 8.65 s of "Chapter 1, Al-Fatiha (Mujawwad) - Recitation of the Holy Qur'an.mp3" by Atcovi, Wikimedia Commons, CC BY-SA 4.0 — a trim of the basmala only (verified: the clip ends before "الحمد لله"). Derivative under the same licence.
- res/raw/sal_2.ogg: "Muhammad Peace be Upon Him-ar.wav" by باسم, Wikimedia Commons, CC BY 4.0. Re-encoded, normalised, verified by transcription.
- res/raw/sal_1.ogg (already bundled): "الصلاة الإبراهيمية.mp3" by أحمد ناجي, CC BY-SA 4.0, verified by transcription to recite the full Ibrahimiya.
- Not bundled, offered to the user as wordings to record himself: see docs/salawat-wordings.md (text from Sahih al-Bukhari, Sahih Muslim and Jami' at-Tirmidhi).

## v17
- Qibla compass redrawn: the dial no longer rotates. The ring, its ticks and the marker at the top are fixed (the top marker is the way the phone's top edge points); only the needle turns, showing the qibla relative to the phone, with a small Kaaba at its tip. Within 3 degrees the needle and Kaaba turn green, the line reads "أنت على القبلة" and one short vibration fires (the vibration switch still applies).
- Two more basmala clips:
  - res/raw/bas_4.ogg: first 3.5 s of "Al Fatiha in Hamzah al-Kufi qiraat style or harf.ogg" by PeaceSeekers (own recording), Wikimedia Commons, CC0 1.0. Verified by transcription to be the basmala.
  - res/raw/bas_5.ogg: 9.3-15.6 s of "سورة الفاتحة الكتاب.ogg" by Anasskoko (own recording), Wikimedia Commons, CC BY-SA 4.0. Verified by transcription to be the basmala.
- Rejected after checking: Maher al-Muaiqly Fatiha (uploaded from YouTube, uploader is not the rights holder), Sultan al-Eid Fatiha (same problem, SoundCloud), 001Fatiha.ogg (CC0 claim points to an Internet Archive item with no metadata), Surah Al fatiha104.ogg (a sung chant, not a recitation), Atcovi Murattal (could not be verified by transcription), Dalail al-Khayrat full recitation (PD mark, but the chant has no gaps, so no single salawat could be cut and verified), Freesound (one CC0 bismillah sound exists but downloads need an account), Internet Archive salawat items (all lectures or naats, or NC/ND).

## v18 (keeps working after the app is swiped away)
- The adhan is played by AdhanService, started from the prayer alarm broadcast, never from the UI. Every bundled adhan and the user's own file now go through it, so the sound no longer depends on the notification channel or on the app being in memory. It takes a partial wake lock while playing and stops itself at the end of the clip or after six minutes.
- The prayer alarm is armed with setAlarmClock when exact alarms are allowed, otherwise with setAndAllowWhileIdle; the next prayer is armed again as soon as the current one fires. The alarm carries the prayer index, with a time-based fallback if it is missing.
- BootReceiver now also listens for LOCKED_BOOT_COMPLETED and is directBootAware. Before the first unlock after a reboot it re-arms the prayer alarm from a small copy of the schedule kept in device-protected storage (BootPrefs), so a phone that restarts at night still rings Fajr. Only built-in adhan sounds can play in that state; the user's own file lives in encrypted storage.
- A quiet six-hourly refresh alarm re-arms the prayer alarm, the reminders, the widgets and the background service. It never shows anything.
- UnlockService returns START_STICKY, is marked stopWithTask="false", and on task removal or on destroy it asks ReviveReceiver (a short alarm, allowed to start a foreground service from the background) to bring itself back.
- Settings gained a "keep it running" checklist: notifications, exact alarms, unrestricted battery, service state, plus one-tap buttons for the OEM autostart and background-activity screens (ColorOS/Oppo/Realme, MIUI, Funtouch, EMUI, One UI) with a fallback to the app info page.
- The prayer page gained "اختبر الأذان بعد دقيقة": a real alarm sixty seconds ahead, so the user can swipe the app away and hear exactly what Fajr will do.

## v19 (khatma reminder time, quiet during the adhan)
- The khatma reminder time is now chosen by the user: a time button sits next to the "remind me every day" switch, defaults to 8 pm, opens the system time picker, and is saved. Changing it re-arms the reminder immediately.
- The reminder is one exact alarm at the chosen time (exact-and-allow-while-idle when exact alarms are permitted, otherwise allow-while-idle), re-armed for tomorrow as soon as it fires, restored after a reboot, an app update and a timezone or clock change, and re-armed by the six-hourly refresh.
- The unlock voice stays silent while the adhan is playing and for ten seconds after it ends; the unlock card still shows, and the settings log records why the voice was skipped. The adhan now takes audio focus and stops cleanly when a call or another app takes the sound.

## v20 (about page)
- The about card now says he owns and supervises both the app and the platform: "مالك ومشرف تطبيق «نور الجنيدي» ومنصة الجنيدي التعليمية..." The list of subjects uses a colon and commas instead of parentheses, which also keeps every glyph in the app's own font.

## v21 (short salawat clip kept as a normal option)
- res/raw/sal_2.ogg ("محمد ﷺ" by باسم, Wikimedia Commons, CC BY 4.0) stays in the unlock-voice list as an ordinary choice, alongside the full Ibrahimiya and the random option. Its title now reads "صلاة قصيرة على النبي ﷺ" instead of the note-like "صيغة قصيرة: محمد ﷺ".

## v22 (one calm notification in the shade)
- Every notification channel the app uses is now created at app start (الأذكار، تغيير الخلفية مع القفل، إشعار المواقيت في الشريط، تنبيه الصلاة، تشغيل الأذان، تذكرة عند فتح الموبايل، الختمة). Android only lists an app in the system notification settings once a channel exists, which is why نور الجنيدي did not appear there before: the channels were only created when a notification was first posted.
- New opt-in setting "خلّي نور الجنيدي في الشريط" (off by default). When it is on, the background service's one notification becomes the quick-actions notification: next prayer and the time left, the same low-priority silent channel, with three buttons (المصحف، الأذكار، المواقيت) and the wallpaper/remembrance line as subtext when those are on. The countdown refreshes every thirty seconds while the screen is on.
- The old silent wallpaper notification and the new one are the same notification (same id, same service), so there is never more than one.
- Settings gained "إعدادات إشعارات التطبيق", which opens the system screen for the app's notification categories.

