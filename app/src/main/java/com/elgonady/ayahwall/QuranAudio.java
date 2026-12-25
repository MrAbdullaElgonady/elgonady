package com.elgonady.ayahwall;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * صوت التلاوة: عناوين الملفات، التنزيل للأوفلاين، وإدارة المساحة.
 *
 * كل آية ملف لوحدها — عشان التزامن مع الآية المعروضة، والتنزيل لكل سورة على حدة.
 * التنزيل لكل قارئ ولكل جودة لوحدهم، ومفيش أي تنزيل من غير ما المستخدم يطلبه.
 */
public class QuranAudio {

    public static final String[] RECITERS = {"ar.alafasy", "ar.abdulbasitmurattal", "ar.abdurrahmaansudais"};
    public static final String[] RECITER_NAMES = {"مشاري العفاسي", "عبد الباسط عبد الصمد", "عبد الرحمن السديس"};
    /** الحد الأقصى للمساحة (ميجا) — بنوقف التنزيل لو وصلنا. */
    public static final int MAX_MB = 400;

    public interface Cb { void progress(int done, int total); void done(String error); }

    static File dir(Context c) {
        File d = new File(c.getExternalFilesDir(null), "quran");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File file(Context c, int idx) {
        return new File(dir(c), Prefs.qReciter(c) + "-" + Prefs.qQuality(c) + "-" + idx + ".mp3");
    }

    public static String url(Context c, int idx) {
        return "https://cdn.islamic.network/quran/audio/" + Prefs.qQuality(c) + "/"
                + Prefs.qReciter(c) + "/" + (idx + 1) + ".mp3";
    }

    public static boolean has(Context c, int idx) {
        File f = file(c, idx);
        return f.exists() && f.length() > 2048;
    }

    public static int reciterName(String id) {
        for (int i = 0; i < RECITERS.length; i++) if (RECITERS[i].equals(id)) return i;
        return 0;
    }

    /** أول وآخر آية في السورة (آخر واحد غير شامل). */
    public static int[] surahRange(int surah) {
        int s = MushafData.surahFirst[Math.max(1, Math.min(114, surah))];
        int e = surah < 114 ? MushafData.surahFirst[surah + 1] : MushafData.all.size();
        if (e <= s) e = Math.min(MushafData.all.size(), s + 1);
        return new int[]{s, e};
    }

    public static long surahBytes(Context c, int surah) {
        int[] r = surahRange(surah);
        long n = 0;
        for (int i = r[0]; i < r[1]; i++) { File f = file(c, i); if (f.exists()) n += f.length(); }
        return n;
    }

    public static int surahDownloaded(Context c, int surah) {
        int[] r = surahRange(surah);
        int n = 0;
        for (int i = r[0]; i < r[1]; i++) if (has(c, i)) n++;
        return n;
    }

    public static int surahCount(int surah) {
        int[] r = surahRange(surah);
        return Math.max(1, r[1] - r[0]);
    }

    public static long totalBytes(Context c) {
        long n = 0;
        File[] fs = dir(c).listFiles();
        if (fs != null) for (File f : fs) n += f.length();
        return n;
    }

    public static void clearSurah(Context c, int surah) {
        int[] r = surahRange(surah);
        for (int i = r[0]; i < r[1]; i++) file(c, i).delete();
    }

    public static void clearAll(Context c) {
        File[] fs = dir(c).listFiles();
        if (fs != null) for (File f : fs) f.delete();
    }

    public static String mb(long bytes) {
        return MushafData.ar(Math.round(bytes / 1048576f)) + " ميجا";
    }

    /** تنزيل سورة كاملة في الخلفية (ثريد عادي — مفيش مكتبات). */
    public static void downloadSurah(final Context c, final int surah, final Cb cb) {
        final int[] r = surahRange(surah);
        final int total = Math.max(1, r[1] - r[0]);
        new Thread(() -> {
            int done = 0;
            for (int i = r[0]; i < r[1]; i++) {
                if (has(c, i)) { done++; post(cb, done, total); continue; }
                if (totalBytes(c) > MAX_MB * 1048576L) { post(cb, done, total, "المساحة وصلت الحد الأقصى"); return; }
                String err = fetch(c, i);
                if (err != null) { post(cb, done, total, err); return; }
                done++;
                post(cb, done, total);
            }
            post(cb, total, total, null);
        }).start();
    }

    static void post(final Cb cb, final int done, final int total) { post(cb, done, total, "\u0000"); }

    static void post(final Cb cb, final int done, final int total, final String err) {
        if (cb == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            cb.progress(done, total);
            if (err != null) cb.done("\u0000".equals(err) ? null : err);
        });
    }

    /** بينزّل آية واحدة. بيرجّع رسالة خطأ أو null. */
    static String fetch(Context c, int idx) {
        HttpURLConnection h = null;
        File tmp = new File(file(c, idx).getAbsolutePath() + ".part");
        try {
            h = (HttpURLConnection) new URL(url(c, idx)).openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            h.setInstanceFollowRedirects(true);
            int code = h.getResponseCode();
            if (code != 200) return "السيرفر رجّع " + code;
            try (InputStream in = h.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] b = new byte[32768];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
            }
            if (tmp.length() < 2048) { tmp.delete(); return "الملف ناقص"; }
            return tmp.renameTo(file(c, idx)) ? null : "مش قادر أحفظ الملف";
        } catch (Throwable t) {
            tmp.delete();
            return "مفيش اتصال بالإنترنت";
        } finally {
            if (h != null) h.disconnect();
        }
    }
}
