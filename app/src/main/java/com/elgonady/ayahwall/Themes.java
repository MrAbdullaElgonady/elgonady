package com.elgonady.ayahwall;

public class Themes {
    public static final int STARS = 0, LATTICE = 1, DUNES = 2, ARCHES = 3, BOKEH = 4, WAVES = 5, MOSQUE = 6, FRAME = 7;

    public static class T {
        public final String name; public final int top, bottom, accent, text, ref, style; public final boolean light;
        T(String name, int top, int bottom, int accent, int text, int ref, int style, boolean light) {
            this.name = name; this.top = top; this.bottom = bottom; this.accent = accent;
            this.text = text; this.ref = ref; this.style = style; this.light = light;
        }
    }

    public static final T[] ALL = {
        new T("ليل هادئ",    0xFF0A1330, 0xFF1C2D5A, 0xFFE8D9A8, 0xFFFFFFFF, 0xFFE8D9A8, STARS,   false),
        new T("أخضر الحرم",  0xFF0B3D2E, 0xFF1B6B4F, 0xFFBFE3CF, 0xFFFFFFFF, 0xFFE8D9A8, LATTICE, false),
        new T("رمال الصحراء",0xFFF6E7C8, 0xFFE2BE85, 0xFF9A6B2F, 0xFF3A2A14, 0xFF7A5324, DUNES,   true),
        new T("محراب",       0xFF0E4B52, 0xFF2A8A8F, 0xFFD7F2EE, 0xFFFFFFFF, 0xFFF2E3B3, ARCHES,  false),
        new T("فجر",         0xFF3B2A5C, 0xFFD98BA4, 0xFFFFE3EC, 0xFFFFFFFF, 0xFFFFE9B8, BOKEH,   false),
        new T("بحر",         0xFF0F3B63, 0xFF3C8DBC, 0xFFCDE9F8, 0xFFFFFFFF, 0xFFFFE9B8, WAVES,   false),
        new T("غروب",        0xFF2A1638, 0xFFE4793B, 0xFFFFD9A8, 0xFFFFFFFF, 0xFFFFE2B0, MOSQUE,  false),
        new T("أسود بسيط",   0xFF0B0B0C, 0xFF1D1F21, 0xFFC9A961, 0xFFF3F0E8, 0xFFC9A961, FRAME,   false),
        new T("لؤلؤ",        0xFFF7F4EE, 0xFFE3EAE4, 0xFF2F6B57, 0xFF1F2E27, 0xFF2F6B57, FRAME,   true),
    };
}
