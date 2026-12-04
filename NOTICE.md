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
