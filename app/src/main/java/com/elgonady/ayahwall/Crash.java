package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Keeps the last crash so it can be read inside the app: long-press the version line in عن التطبيق. */
public class Crash {
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("crash", Context.MODE_PRIVATE); }
    public static String last(Context c) { return sp(c).getString("last", ""); }
    public static void clear(Context c) { sp(c).edit().remove("last").apply(); }

    public static void save(Context c, Throwable t) {
        try {
            StringWriter w = new StringWriter();
            w.write(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()) + "   android " + Build.VERSION.RELEASE + "\n");
            PrintWriter pw = new PrintWriter(w);
            t.printStackTrace(pw);
            pw.flush();
            String s = w.toString();
            if (s.length() > 8000) s = s.substring(0, 8000);
            sp(c).edit().putString("last", s).apply();
        } catch (Throwable ignored) { }
    }

    public static void install(final Context c) {
        try {
            final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((th, t) -> {
                save(c, t);
                if (prev != null) prev.uncaughtException(th, t);
            });
        } catch (Throwable ignored) { }
    }
}
