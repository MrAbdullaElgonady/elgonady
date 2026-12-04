package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.Typeface;

public class Fonts {
    public static final String[] NAMES = {"نسخ", "أميري", "رقعة", "كوفي"};
    static final String[] FILES = {"naskh.ttf", "amiri.ttf", "ruqaa.ttf", "kufi.ttf"};
    static final Typeface[] CACHE = new Typeface[4];

    public static synchronized Typeface get(Context c, int i) {
        if (i < 0 || i >= FILES.length) i = 0;
        if (CACHE[i] == null) CACHE[i] = Typeface.createFromAsset(c.getAssets(), "fonts/" + FILES[i]);
        return CACHE[i];
    }
}
