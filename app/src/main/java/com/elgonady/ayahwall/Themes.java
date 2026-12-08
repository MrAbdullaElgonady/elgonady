package com.elgonady.ayahwall;

import java.util.Calendar;

public class Themes {
    public static final int STARS = 0, LATTICE = 1, DUNES = 2, ARCHES = 3, BOKEH = 4, WAVES = 5, MOSQUE = 6, FRAME = 7,
        MOUNTAINS = 8, AURORA = 9, HEX = 10, RAYS = 11, PETALS = 12, MOONGLOW = 13, PHOTO = 99;

    public static class T {
        public final String name; public final int top, bottom, accent, text, ref, style; public final boolean light;
        T(String name, int top, int bottom, int accent, int text, int ref, int style, boolean light) {
            this.name = name; this.top = top; this.bottom = bottom; this.accent = accent;
            this.text = text; this.ref = ref; this.style = style; this.light = light;
        }
    }

    public static final T PHOTO_THEME = new T("صورتي", 0, 0, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF2E3B3, PHOTO, false);

    public static final T[] ALL = {
        new T("ليل هادئ",     0xFF0A1330, 0xFF1C2D5A, 0xFFE8D9A8, 0xFFFFFFFF, 0xFFE8D9A8, STARS,    false), // 0
        new T("أخضر الحرم",   0xFF0B3D2E, 0xFF1B6B4F, 0xFFBFE3CF, 0xFFFFFFFF, 0xFFE8D9A8, LATTICE,  false), // 1
        new T("رمال الصحراء", 0xFFF6E7C8, 0xFFE2BE85, 0xFF9A6B2F, 0xFF3A2A14, 0xFF7A5324, DUNES,    true),  // 2
        new T("محراب",        0xFF0E4B52, 0xFF2A8A8F, 0xFFD7F2EE, 0xFFFFFFFF, 0xFFF2E3B3, ARCHES,   false), // 3
        new T("فجر",          0xFF3B2A5C, 0xFFD98BA4, 0xFFFFE3EC, 0xFFFFFFFF, 0xFFFFE9B8, BOKEH,    false), // 4
        new T("بحر",          0xFF0F3B63, 0xFF3C8DBC, 0xFFCDE9F8, 0xFFFFFFFF, 0xFFFFE9B8, WAVES,    false), // 5
        new T("غروب",         0xFF2A1638, 0xFFE4793B, 0xFFFFD9A8, 0xFFFFFFFF, 0xFFFFE2B0, MOSQUE,   false), // 6
        new T("أسود بسيط",    0xFF0B0B0C, 0xFF1D1F21, 0xFFC9A961, 0xFFF3F0E8, 0xFFC9A961, FRAME,    false), // 7
        new T("لؤلؤ",         0xFFF7F4EE, 0xFFE3EAE4, 0xFF2F6B57, 0xFF1F2E27, 0xFF2F6B57, FRAME,    true),  // 8
        new T("جبال الفجر",   0xFF1B2447, 0xFFF2A36B, 0xFF0E1530, 0xFFFFFFFF, 0xFFFFE9B8, MOUNTAINS, false), // 9
        new T("شفق",          0xFF0C2C3A, 0xFF1E7F6F, 0xFF7CF0C9, 0xFFFFFFFF, 0xFFD8FFF0, AURORA,   false), // 10
        new T("خلية ذهبية",   0xFF121212, 0xFF2A2415, 0xFFC9A961, 0xFFF5EFD9, 0xFFC9A961, HEX,      false), // 11
        new T("إشراقة",       0xFFFFB85C, 0xFFFFE9B0, 0xFFFFFFFF, 0xFF4A2C0A, 0xFF6B3F10, RAYS,     true),  // 12
        new T("بتلات",        0xFFFBE7EC, 0xFFF3C6D2, 0xFFB5546F, 0xFF4A1F2D, 0xFF8A3550, PETALS,   true),  // 13
        new T("ضوء القمر",    0xFF0B1020, 0xFF263A66, 0xFFFFF3C4, 0xFFFFFFFF, 0xFFFFF3C4, MOONGLOW, false), // 14
        new T("ليل الجبال",   0xFF0B1226, 0xFF3B2F63, 0xFF070B18, 0xFFFFFFFF, 0xFFE8D9A8, MOUNTAINS, false), // 15
        new T("نعناع",        0xFFEAF6EF, 0xFFBFE3CF, 0xFF1F6B4D, 0xFF123325, 0xFF1F6B4D, LATTICE,  true),  // 16
        new T("غابة",         0xFF0F2A1C, 0xFF2F7A52, 0xFF08150E, 0xFFFFFFFF, 0xFFD7F2E0, MOUNTAINS, false), // 17
        new T("سماء الظهر",   0xFFCFE9FA, 0xFF8EC5EC, 0xFF2D6A94, 0xFF0F2F47, 0xFF1F5D86, WAVES,    true),  // 18
        new T("زهر الليل",    0xFF1F1030, 0xFF4B2A6B, 0xFFE3B8FF, 0xFFFFFFFF, 0xFFFFE3F0, PETALS,   false), // 19
        new T("نور",          0xFF14213D, 0xFF2D4A8A, 0xFFFFE08A, 0xFFFFFFFF, 0xFFFFE08A, RAYS,     false), // 20
        new T("زمردي",        0xFF06352A, 0xFF0F6B55, 0xFF9FF0D0, 0xFFFFFFFF, 0xFFE8D9A8, HEX,      false), // 21
        new T("زيتوني",        0xFF2B3F1E, 0xFF5E7C3E, 0xFFDDE8C8, 0xFFFFFFFF, 0xFFE8D9A8, LATTICE,  false), // olive default
        new T("تيل ونعناع", 0xFFF5FBF8, 0xFFFFFFFF, 0xFF16A98F, 0xFF0B3F3A, 0xFF0A6E5E, LATTICE,  true),  // light: bg #F5FBF8, card #FFFFFF, accent #16A98F, deep #0A6E5E, ink #0B3F3A
        new T("ليل ونحاس",  0xFF05090F, 0xFF081214, 0xFFC98B5E, 0xFFEDE6DA, 0xFF146E5C, HEX,      false), // dark: bg #05090F, card #081214, accent #C98B5E, deep #146E5C, ink #EDE6DA
    };

    /** Theme for the current hour: fajr, morning, noon, sunset, night. */
    public static int byHour() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h >= 4 && h < 7) return 9;
        if (h >= 7 && h < 11) return 12;
        if (h >= 11 && h < 15) return 18;
        if (h >= 15 && h < 19) return 6;
        if (h >= 19 && h < 23) return 14;
        return 0;
    }
}
