package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Page, hizb-quarter and tafsir data for the mushaf reader. Page and quarter starts come from api.quran.com and api.alquran.cloud (identical for pages). */
public class MushafData {
    public static List<Ayat.A> all; public static int[] pageFirst, quarterFirst, surahFirst = new int[116];
    static boolean[] sajda; static String[] tafsir, norm;

    public static synchronized void load(Context c) {
        if (all != null) return;
        List<Ayat.A> w = Ayat.whole(c);
        pageFirst = ints(c, "pages.txt"); quarterFirst = ints(c, "quarters.txt");
        sajda = new boolean[w.size()];
        try { String s = text(c, "sajda.txt").trim(); for (String x : s.split(",")) if (!x.isEmpty()) sajda[Integer.parseInt(x.trim())] = true; } catch (Exception ignored) { }
        for (int i = w.size() - 1; i >= 0; i--) surahFirst[w.get(i).n] = i;
        all = w;
    }

    static String text(Context c, String n) throws Exception {
        try (InputStream in = c.getAssets().open(n)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[16384]; int k;
            while ((k = in.read(b)) > 0) o.write(b, 0, k); return o.toString("UTF-8");
        }
    }
    static int[] ints(Context c, String n) {
        try { String[] p = text(c, n).trim().split("\n"); int[] r = new int[p.length]; for (int i = 0; i < p.length; i++) r[i] = Integer.parseInt(p[i].trim()); return r; }
        catch (Exception e) { return new int[0]; }
    }

    /** هل المصحف محمّل؟ (وبتحمّله لو لسه) — الخدمة والمشغل بيحتاجوها. */
    public static boolean ready(Context c) { load(c); return all != null && !all.isEmpty(); }

    public static int pages() { return pageFirst == null ? 604 : pageFirst.length; }
    public static int pageEnd(int p) { return p >= pageFirst.length ? all.size() : pageFirst[p]; } // exclusive end for 1-based page p
    public static int pageOf(int idx) {
        int lo = 0, hi = pageFirst.length - 1;
        while (lo < hi) { int mid = (lo + hi + 1) >>> 1; if (pageFirst[mid] <= idx) lo = mid; else hi = mid - 1; }
        return lo + 1;
    }
    public static int quarterOf(int idx) {
        int lo = 0, hi = quarterFirst.length - 1;
        while (lo < hi) { int mid = (lo + hi + 1) >>> 1; if (quarterFirst[mid] <= idx) lo = mid; else hi = mid - 1; }
        return lo + 1;
    }
    /** Quarter number (1..240) if this ayah starts one, else 0. */
    public static int quarterStartingAt(int idx) {
        int q = quarterOf(idx); return quarterFirst[q - 1] == idx ? q : 0;
    }
    public static boolean isSajda(int idx) { return sajda != null && idx >= 0 && idx < sajda.length && sajda[idx]; }
    public static int firstOfJuz(int j) { for (int i = 0; i < all.size(); i++) if (all.get(i).juz == j) return i; return 0; }
    public static int indexOf(int surah, int ayah) { int i = surahFirst[surah] + ayah - 1; return Math.max(0, Math.min(all.size() - 1, i)); }

    public static String ar(int n) {
        StringBuilder b = new StringBuilder();
        for (char ch : String.valueOf(n).toCharArray()) b.append((char) ('\u0660' + (ch - '0')));
        return b.toString();
    }
    public static String quarterLabel(int q) {
        int hizb = (q - 1) / 4 + 1, r = (q - 1) % 4;
        String[] n = {"بداية الحزب ", "ربع الحزب ", "نصف الحزب ", "ثلاثة أرباع الحزب "};
        return n[r] + ar(hizb);
    }

    public static synchronized String tafsir(Context c, int idx) {
        if (tafsir == null) {
            try { tafsir = text(c, "tafsir.txt").split("\n"); } catch (Exception e) { tafsir = new String[0]; }
        }
        return idx < tafsir.length ? tafsir[idx].trim() : "";
    }

    /** Search text without marks: letters unified so أ إ آ ٱ -> ا, ى -> ي, ة -> ه. */
    public static String normalize(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= '\u064B' && ch <= '\u065F') || ch == '\u0670' || (ch >= '\u06D6' && ch <= '\u06ED') || ch == '\u0640') continue;
            if (ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ') ch = 'ا';
            else if (ch == 'ى') ch = 'ي'; else if (ch == 'ة') ch = 'ه';
            b.append(ch);
        }
        return b.toString();
    }
    public static synchronized String[] norm() {
        if (norm == null) { norm = new String[all.size()]; for (int i = 0; i < norm.length; i++) norm[i] = normalize(all.get(i).t); }
        return norm;
    }

    // ---- reader state
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("mushaf", Context.MODE_PRIVATE); }
    public static int lastPage(Context c) { return sp(c).getInt("page", 0); }
    public static void setLastPage(Context c, int p) { sp(c).edit().putInt("page", p).apply(); }
    public static List<Integer> bookmarks(Context c) {
        List<Integer> l = new ArrayList<>();
        for (String s : sp(c).getString("bm", "").split(",")) if (!s.isEmpty()) try { l.add(Integer.parseInt(s)); } catch (Exception ignored) { }
        return l;
    }
    static void saveBm(Context c, List<Integer> l) { StringBuilder b = new StringBuilder(); for (int x : l) b.append(x).append(','); sp(c).edit().putString("bm", b.toString()).apply(); }
    public static boolean toggleBookmark(Context c, int idx) {
        List<Integer> l = bookmarks(c);
        boolean had = l.remove((Integer) idx);
        if (!had) l.add(0, idx);
        saveBm(c, l); return !had;
    }
    public static void removeBookmark(Context c, int idx) { List<Integer> l = bookmarks(c); l.remove((Integer) idx); saveBm(c, l); }
    /** تراجع عن الحذف: بيرجّع العلامة في نفس ترتيبها القديم. */
    public static void addBookmarkAt(Context c, int idx, int pos) {
        List<Integer> l = bookmarks(c);
        if (l.contains(idx)) return;
        if (pos < 0 || pos > l.size()) pos = 0;
        l.add(pos, idx); saveBm(c, l);
    }
}
