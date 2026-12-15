package com.elgonady.ayahwall;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class Adhkar {
    public static class D { public String t; public int n; public String s; }
    static List<D> cache;

    public static synchronized List<D> all(Context c) {
        if (cache == null) {
            List<D> l = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(Ayat.read(c, "adhkar.json"));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    D d = new D(); d.t = o.getString("t"); d.n = o.getInt("n"); d.s = o.optString("s", ""); l.add(d);
                }
            } catch (Exception ignored) { }
            cache = l;
        }
        return cache;
    }

    /** Short dhikr suitable for a notification or widget. */
    public static D shortOne(Context c) {
        List<D> s = new ArrayList<>();
        for (D d : all(c)) if (d.t.length() < 170) s.add(d);
        if (s.isEmpty()) return all(c).get(0);
        return s.get((int) (Math.random() * s.size()));
    }
}
