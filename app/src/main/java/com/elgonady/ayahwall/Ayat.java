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
        public String s, t, m; public int n, a, juz; public List<String> cats = new ArrayList<>();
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

    // ---- whole Quran (assets/quran.txt: 114 surah names, then s|a|juz|text per ayah)
    static List<A> whole; static String[] surahNames;

    public static synchronized List<A> whole(Context c) {
        if (whole == null) {
            List<A> l = new ArrayList<>(6300);
            try {
                String[] lines = read(c, "quran.txt").split("\n");
                surahNames = new String[114];
                for (int i = 0; i < 114; i++) surahNames[i] = lines[i].trim();
                for (int i = 114; i < lines.length; i++) {
                    if (lines[i].isEmpty()) continue;
                    String[] p = lines[i].split("\\|", 4);
                    A a = new A(); a.n = Integer.parseInt(p[0]); a.a = Integer.parseInt(p[1]); a.juz = Integer.parseInt(p[2]);
                    a.t = p[3].trim(); a.s = surahNames[a.n - 1]; a.m = "";
                    l.add(a);
                }
            } catch (Exception ignored) { }
            whole = l;
        }
        return whole;
    }

    public static String[] surahNames(Context c) { whole(c); return surahNames; }

    /** Pool for random picks. mode 0 curated (by category), 1 whole Quran, 2 one surah, 3 one juz. */
    public static List<A> pool(Context c) {
        int mode = Prefs.poolMode(c);
        if (mode == 0) return byCategory(c, Prefs.category(c));
        List<A> w = whole(c);
        if (w.isEmpty()) return byCategory(c, Prefs.category(c));
        if (mode == 1) return w;
        List<A> r = new ArrayList<>();
        int v = Prefs.poolValue(c);
        for (A a : w) if (mode == 2 ? a.n == v : a.juz == v) r.add(a);
        return r.isEmpty() ? w : r;
    }

    public static A find(Context c, String key) {
        for (A a : all(c)) if (a.key().equals(key)) return a;
        for (A a : whole(c)) if (a.key().equals(key)) return a;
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
