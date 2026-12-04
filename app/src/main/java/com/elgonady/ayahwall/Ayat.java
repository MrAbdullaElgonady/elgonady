package com.elgonady.ayahwall;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class Ayat {
    public static class A {
        public String s, t, m; public int n, a; public List<String> cats = new ArrayList<>();
        public String key() { return n + ":" + a; }
        public String ref() { return "سورة " + s + " • آية " + a; }
    }

    public static final String[] CATS = {"سكينة", "رزق", "صبر", "توكل", "استغفار", "شكر", "دعاء", "فرج", "نور وهداية", "رحمة"};
    static List<A> cache;

    static String read(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    public static synchronized List<A> all(Context c) {
        if (cache == null) {
            List<A> l = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(read(c, "ayat.json"));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    A a = new A();
                    a.s = o.getString("s"); a.t = o.getString("t"); a.m = o.optString("m", "");
                    a.n = o.getInt("n"); a.a = o.getInt("a");
                    JSONArray cs = o.optJSONArray("c");
                    if (cs != null) for (int k = 0; k < cs.length(); k++) a.cats.add(cs.getString(k));
                    l.add(a);
                }
            } catch (Exception ignored) { }
            cache = l;
        }
        return cache;
    }

    public static List<A> byCategory(Context c, String cat) {
        if (cat == null || cat.isEmpty()) return all(c);
        List<A> r = new ArrayList<>();
        for (A a : all(c)) if (a.cats.contains(cat)) r.add(a);
        return r.isEmpty() ? all(c) : r;
    }

    public static A find(Context c, String key) {
        for (A a : all(c)) if (a.key().equals(key)) return a;
        return null;
    }

    /** Same ayah for the whole local day. */
    public static A ofDay(Context c) {
        List<A> l = all(c);
        Calendar cal = Calendar.getInstance();
        long day = (cal.getTimeInMillis() + cal.getTimeZone().getOffset(cal.getTimeInMillis())) / 86_400_000L;
        return l.get((int) (day % l.size()));
    }
}
