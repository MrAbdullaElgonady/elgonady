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
