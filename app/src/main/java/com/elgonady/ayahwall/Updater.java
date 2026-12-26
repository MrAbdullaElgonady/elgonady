package com.elgonady.ayahwall;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Optional, quiet in-app update from the latest GitHub Release of the public repo. No token, no accounts. */
public class Updater {
    static final String API = "https://api.github.com/repos/MrAbdullaElgonady/elgonady/releases/latest";
    /** الأحدث مش دايمًا نسخة الأندرويد (الويندوز والآيفون بينزلوا كمان)، فبندوّر على آخر إصدار فيه APK. */
    static final String LIST = "https://api.github.com/repos/MrAbdullaElgonady/elgonady/releases?per_page=20";
    /** ملف إصدارات الموقع — بيتقرا الأول، والتحديث منه بس لو فيه بصمة sha256. */
    static final String SITE = "https://elgonady.com/downloads/nur-version.json";
    static final Handler H = new Handler(Looper.getMainLooper());

    public static class Info { public String tag, notes, apkUrl, sha256; public long size; }
    public interface Result { void on(Info info, String error); } // info == null && error == null -> up to date
    public interface Progress { void on(int pct, File done, String error); }

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("upd", Context.MODE_PRIVATE); }

    /** الدومينات المسموح التنزيل منها بس. أي دومين تاني = مرفوض. */
    static final String[] OK_HOSTS = {"github.com", "objects.githubusercontent.com", "elgonady.com", "www.elgonady.com"};

    static String safeUrl(String u) {
        try {
            URL x = new URL(u);
            if (!"https".equalsIgnoreCase(x.getProtocol())) return null;
            String h = x.getHost() == null ? "" : x.getHost().toLowerCase(Locale.US);
            for (String ok : OK_HOSTS) if (h.equals(ok)) return u;
        } catch (Exception ignored) { }
        return null;
    }

    /** بياخد "sha256:abc…" أو "abc…" وبيرجع ٦٤ حرف hex صغيرة، أو null لو مش صالحة. */
    static String normSha(String v) {
        if (v == null) return null;
        String t = v.trim().toLowerCase(Locale.US);
        if (t.startsWith("sha256:")) t = t.substring(7);
        return t.matches("[0-9a-f]{64}") ? t : null;
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(Locale.US, "%02x", x));
        return sb.toString();
    }
    public static Info cached(Context c) {
        SharedPreferences p = sp(c);
        String t = p.getString("tag", null); if (t == null) return null;
        Info i = new Info(); i.tag = t; i.notes = p.getString("notes", ""); i.apkUrl = p.getString("url", ""); i.size = p.getLong("size", 0);
        i.sha256 = p.getString("sha", null);
        return (i.sha256 != null && safeUrl(i.apkUrl) != null && isNewer(c, i.tag, p.getLong("pub", 0))) ? i : null;
    }

    static long installTime(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).lastUpdateTime; } catch (Exception e) { return 0; }
    }
    static int myCode(Context c) {
        try { PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode; } catch (Exception e) { return 0; }
    }
    /** Tag looks like v1.N where N is the CI run number. Builds made with -PbuildNum have versionCode 1000+N: compare exactly.
     *  Otherwise fall back to: release was published after this APK was installed. */
    static boolean isNewer(Context c, String tag, long publishedMs) {
        int code = myCode(c);
        try {
            int n = Integer.parseInt(tag.substring(tag.lastIndexOf('.') + 1));
            if (code >= 1000) return 1000 + n > code;
        } catch (Exception ignored) { }
        return publishedMs > installTime(c) + 60_000L;
    }

    /** Checks at most once a day unless force. Runs on a background thread; callback on the main thread. Offline just skips. */
    public static void check(final Context ctx, final boolean force, final Result cb) {
        final Context c = ctx.getApplicationContext();
        if (!force && System.currentTimeMillis() - sp(c).getLong("last", 0) < 24L * 3600_000L) { H.post(() -> cb.on(cached(c), null)); return; }
        new Thread(() -> {
            Info found = null; String err = null;
            try { found = fromSite(c); } catch (Exception ignored) { }
            if (found != null) {
                sp(c).edit().putLong("last", System.currentTimeMillis()).apply();
                final Info site = found;
                H.post(() -> cb.on(site, null));
                return;
            }
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(LIST).openConnection();
                h.setConnectTimeout(8000); h.setReadTimeout(10000);
                h.setRequestProperty("Accept", "application/vnd.github+json"); h.setRequestProperty("User-Agent", "NurAljunaidi");
                if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
                JSONArray rels = new JSONArray(readAll(h.getInputStream()));
                String tag = null, notes = "", url = null, sha = null; long size = 0, pub = 0;
                for (int r = 0; r < rels.length(); r++) {
                    JSONObject rel = rels.getJSONObject(r);
                    JSONArray as = rel.optJSONArray("assets");
                    String u = null, sh = null; long sz = 0;
                    for (int i = 0; as != null && i < as.length(); i++) {
                        JSONObject a = as.getJSONObject(i);
                        if (a.optString("name").endsWith(".apk")) { u = a.getString("browser_download_url"); sz = a.optLong("size"); sh = normSha(a.optString("digest", "")); break; }
                    }
                    if (u == null) continue;
                    u = safeUrl(u);
                    if (u == null) continue;   // دومين مش مسموح
                    if (sh == null) continue;  // مفيش بصمة = منقبلوش
                    tag = rel.getString("tag_name"); notes = rel.optString("body", ""); url = u; size = sz; sha = sh;
                    pub = parseDate(rel.optString("published_at"));
                    break;
                }
                if (tag == null) throw new Exception("no apk");
                sp(c).edit().putLong("last", System.currentTimeMillis()).putString("tag", tag).putString("notes", notes)
                    .putString("url", url).putLong("size", size).putLong("pub", pub).putString("sha", sha).apply();
                if (isNewer(c, tag, pub)) { found = new Info(); found.tag = tag; found.notes = notes; found.apkUrl = url; found.size = size; found.sha256 = sha; }
            } catch (Exception e) { err = "مفيش إنترنت أو مفيش رد دلوقتي"; }
            final Info f = found; final String e2 = err;
            H.post(() -> cb.on(f, e2));
        }).start();
    }

    /** اسم النسخة المتثبتة، زي "1.41". */
    static String myName(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return null; }
    }

    static int num(String v) {
        try { return Integer.parseInt(v.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }

    /** مقارنة نسخ بالنقط: 1.10 أكبر من 1.9. */
    static int cmpVer(String a, String b) {
        String[] x = (a == null ? "0" : a.trim()).split("\\.");
        String[] y = (b == null ? "0" : b.trim()).split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int p = num(x.length > i ? x[i] : "0"), q = num(y.length > i ? y[i] : "0");
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    /** ملف إصدارات الموقع الأول: بنقبله بس لو فيه بصمة sha256 ولينك من elgonady.com ونسخة أحدث من المتثبتة. */
    static Info fromSite(Context c) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(SITE + "?t=" + System.currentTimeMillis()).openConnection();
            h.setConnectTimeout(8000); h.setReadTimeout(10000);
            h.setRequestProperty("Cache-Control", "no-cache");
            h.setRequestProperty("User-Agent", "NurAljunaidi");
            if (h.getResponseCode() != 200) return null;
            JSONObject root = new JSONObject(readAll(h.getInputStream()));
            JSONObject a = root.optJSONObject("android");
            if (a == null) return null;
            String url = safeUrl(a.optString("url", ""));
            String sha = normSha(a.optString("sha256", ""));
            String ver = a.optString("version", "").trim();
            if (url == null || sha == null || ver.isEmpty()) return null;
            String host = new URL(url).getHost();
            if (host == null || !host.toLowerCase(Locale.US).endsWith("elgonady.com")) return null;
            if (cmpVer(ver, myName(c)) <= 0) return null;
            Info i = new Info();
            i.tag = "v" + ver; i.notes = ""; i.apkUrl = url; i.size = a.optLong("size", 0); i.sha256 = sha;
            return i;
        } catch (Exception e) {
            return null;
        } finally {
            if (h != null) h.disconnect();
        }
    }

    static long parseDate(String s) {
        try { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US); f.setTimeZone(TimeZone.getTimeZone("UTC")); Date d = f.parse(s); return d == null ? 0 : d.getTime(); }
        catch (Exception e) { return 0; }
    }
    static String readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n); in.close(); return o.toString("UTF-8");
    }

    /** Downloads the APK into the app's cache folder with progress. */
    public static void download(final Context ctx, final Info info, final Progress cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            File dir = new File(c.getCacheDir(), "updates"); dir.mkdirs();
            for (File f : dir.listFiles()) f.delete();
            File out = new File(dir, "nur-update.apk");
            try {
                String safe = safeUrl(info.apkUrl);
                if (safe == null) throw new Exception("دومين غير مسموح");
                if (info.sha256 == null) throw new Exception("مفيش بصمة");
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                HttpURLConnection h = (HttpURLConnection) new URL(safe).openConnection();
                h.setConnectTimeout(10000); h.setReadTimeout(20000); h.setInstanceFollowRedirects(true);
                h.setRequestProperty("User-Agent", "NurAljunaidi");
                if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
                long total = h.getContentLengthLong() > 0 ? h.getContentLengthLong() : info.size, got = 0; int last = -1;
                try (InputStream in = h.getInputStream(); FileOutputStream fo = new FileOutputStream(out)) {
                    byte[] b = new byte[32768]; int n;
                    while ((n = in.read(b)) > 0) {
                        fo.write(b, 0, n); got += n; md.update(b, 0, n);
                        int pct = total > 0 ? (int) (got * 100 / total) : 0;
                        if (pct != last) { last = pct; final int pp = pct; H.post(() -> cb.on(pp, null, null)); }
                    }
                }
                if (total > 0 && got < total) throw new Exception("short");
                if (!hex(md.digest()).equalsIgnoreCase(info.sha256)) throw new Exception("hash");
                H.post(() -> cb.on(100, out, null));
            } catch (Exception e) { out.delete(); H.post(() -> cb.on(0, null, "التنزيل وقف. حاول تاني بعد شوية")); }
        }).start();
    }

    public static boolean canInstall(Context c) { return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls(); }

    public static Intent permissionIntent(Context c) {
        return new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
    }

    public static void install(Context c, File apk) {
        Uri u = FileProvider.getUriForFile(c, c.getPackageName() + ".files", apk);
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }
}
