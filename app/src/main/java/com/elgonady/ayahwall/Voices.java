package com.elgonady.ayahwall;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The recorded clips bundled in res/raw. Titles and credits come from assets/voices.json, so a new clip only needs a file. */
public class Voices {
    public static class V { public String raw; public String title; public String credit; public int id; }

    /** type: 1 = basmala (bas_N), 2 = salawat (sal_N) */
    public static List<V> list(Context c, int type) {
        List<V> out = new ArrayList<>();
        if (type <= 0) return out;
        String p = type == 1 ? "bas_" : "sal_";
        Map<String, JSONObject> byName = new HashMap<>();
        try {
            JSONObject m = manifest(c);
            JSONArray arr = m == null ? null : m.optJSONArray(type == 1 ? "basmala" : "salawat");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) byName.put(o.optString("raw"), o);
            }
        } catch (Throwable ignored) { }
        for (int i = 1; i <= 60; i++) {
            int id = c.getResources().getIdentifier(p + i, "raw", c.getPackageName());
            if (id == 0) continue;
            V v = new V(); v.raw = p + i; v.id = id;
            JSONObject o = byName.get(v.raw);
            String title = o != null ? o.optString("title", "") : "";
            v.title = title.isEmpty() ? "تسجيل " + (out.size() + 1) : title;
            v.credit = o != null ? o.optString("credit", "") : "";
            out.add(v);
        }
        return out;
    }

    public static V byIndex(Context c, int type, int idx) {
        List<V> l = list(c, type);
        return (idx >= 0 && idx < l.size()) ? l.get(idx) : null;
    }

    static JSONObject manifest(Context c) {
        try {
            InputStream in = c.getAssets().open("voices.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            in.close();
            return new JSONObject(new String(bo.toByteArray(), "UTF-8"));
        } catch (Throwable e) { return null; }
    }
}
