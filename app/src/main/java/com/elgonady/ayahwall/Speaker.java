package com.elgonady.ayahwall;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import java.io.File;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;

import java.util.Locale;

/** Optional spoken remembrance using the phone's own Arabic text-to-speech voice. */
public class Speaker {
    public interface Cb { void done(String friendlyProblem); } // "" = started fine
    static final Handler H = new Handler(Looper.getMainLooper());
    static final String[] ENGINES = {null, "com.google.android.tts"}; // phone default first, then Google if installed
    static long last; static boolean busy;
    static TextToSpeech cur; static AudioFocusRequest focusReq;

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("speaker", Context.MODE_PRIVATE); }
    public static boolean voiceMissing(Context c) { return sp(c).getBoolean("missing", false); }
    public static boolean promptedOnce(Context c) { return sp(c).getBoolean("prompted", false); }
    public static void setPrompted(Context c) { sp(c).edit().putBoolean("prompted", true).apply(); }

    public static File customFile(Context c) { return new File(c.getFilesDir(), "voice_custom_" + Prefs.rVoice(c)); }
    public static void removeCustom(Context c) { customFile(c).delete(); }

    static SharedPreferences st(Context c) { return sp(c); }
    /** Last unlock attempt, shown in settings so a silent unlock always has a visible reason. */
    public static String lastLog(Context c) { return sp(c).getString("log", ""); }
    static void log(Context c, String m) {
        String t = new java.text.SimpleDateFormat("d/M HH:mm:ss", Locale.US).format(new java.util.Date());
        sp(c).edit().putString("log", t + "  " + m).apply();
    }
    static long busySince;
    /** Why the last unlock stayed silent (friendly Arabic), or "". */
    public static String lastSkip(Context c) { return sp(c).getString("skip", ""); }
    static void skip(Context c, String why) { sp(c).edit().putString("skip", why).apply(); }

    /** After every unlock: the salawat voice. Quiet only when the phone is on silent/vibrate, in a call or Do Not Disturb. */
    public static void speak(Context ctx) {
        final Context c = ctx.getApplicationContext();
        try {
            if (Prefs.rVoice(c) == 0) { log(c, "الصوت مقفول من الإعدادات"); return; }
            if (AdhanService.busy()) { skip(c, "الأذان كان شغّال، والتذكرة ظهرت من غير صوت"); log(c, "اتخطّى: الأذان شغّال"); return; }
            String why = blocked(c);
            if (why != null) { skip(c, why); log(c, "اتخطّى: " + why); return; }
            skip(c, "");
            playSalawat(c, new Cb() { public void done(String m) { log(c, m.isEmpty() ? "اشتغل" : "مشتغلش: " + m); } });
        } catch (Throwable t) { String why = "حصل خطأ (" + t.getClass().getSimpleName() + ")"; skip(c, why); log(c, why); }
    }

    /** Settings button: plays now and says clearly why not if it cannot. */
    public static void test(Context ctx, Cb cb) {
        Context c = ctx.getApplicationContext();
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { cb.done("صوت الميديا في الموبايل مقفول. ارفعه وحاول تاني"); return; }
        playSalawat(c, cb);
    }

    /** Settings: play one clip right now, whatever is saved. */
    public static void preview(Context ctx, final int rawId, final Cb cb) {
        final Context c = ctx.getApplicationContext();
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { if (cb != null) cb.done("صوت الميديا في الموبايل مقفول. ارفعه وحاول تاني"); return; }
        H.post(() -> {
            if (busy && System.currentTimeMillis() - busySince > 70_000L) busy = false;
            if (busy) { if (cb != null) cb.done("استنى لحظة، فيه صوت شغّال"); return; }
            if (!playClip(c, rawId, null, cb) && cb != null) cb.done("الصوت مشتغلش. جرّب تاني");
        });
    }

    /** A recorded clip when we have one (your own file first, then the bundled ones); the phone's voice only as a last resort. */
    static void playSalawat(final Context c, final Cb cb) {
        H.post(() -> {
            if (busy && System.currentTimeMillis() - busySince > 70_000L) busy = false; // stale flag
            if (busy) { if (cb != null) cb.done("استنى لحظة، فيه صوت شغّال"); return; }
            try {
                File cu = customFile(c);
                if (cu.exists() && cu.length() > 0) { if (playClip(c, null, cu, cb)) return; }
                java.util.List<Voices.V> vs = Voices.list(c, Prefs.rVoice(c));
                if (!vs.isEmpty()) {
                    Voices.V v = Voices.byIndex(c, Prefs.rVoice(c), Prefs.rVar(c));
                    if (v == null) v = vs.get(new java.util.Random().nextInt(vs.size()));
                    if (playClip(c, v.id, null, cb)) return;
                }
            } catch (Throwable e) { log(c, "تشغيل التسجيل فشل (" + e.getClass().getSimpleName() + ")، هنجرّب صوت الموبايل"); }
            Remembrance.Item it = Prefs.rVoice(c) == 1 ? null : Remembrance.pickType(c, 0);
            String t = Prefs.rVoice(c) == 1 ? Remembrance.BASMALA : (it != null ? it.text : "اللهم صل وسلم على نبينا محمد");
            start(c, t, cb);
        });
    }

    static boolean playClip(final Context c, Integer rawId, File file, final Cb cb) {
        try {
            final AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            final MediaPlayer mp = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= 21) mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            else mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if (rawId != null) { android.content.res.AssetFileDescriptor f = c.getResources().openRawResourceFd(rawId); mp.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); f.close(); }
            else mp.setDataSource(file.getAbsolutePath());
            mp.prepare();
            busy = true; busySince = System.currentTimeMillis();
            if (Build.VERSION.SDK_INT >= 26) {
                focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).build();
                am.requestAudioFocus(focusReq);
            } else am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            final Runnable done = () -> {
                try { if (Build.VERSION.SDK_INT >= 26 && focusReq != null) am.abandonAudioFocusRequest(focusReq); else am.abandonAudioFocus(null); } catch (Throwable ignored) { }
                focusReq = null; busy = false;
                try { mp.release(); } catch (Throwable ignored) { }
            };
            mp.setOnCompletionListener(m -> done.run());
            mp.setOnErrorListener((m, w, e) -> { done.run(); if (cb != null) cb.done("الصوت مشتغلش. جرّب تاني"); return true; });
            mp.start();
            last = System.currentTimeMillis();
            if (cb != null) cb.done("");
            H.postDelayed(() -> { if (busy) done.run(); }, 60_000L);
            return true;
        } catch (Throwable e) { busy = false; log(c, "تشغيل التسجيل فشل (" + e.getClass().getSimpleName() + ")"); return false; }
    }

    /** null = fine to speak now; otherwise a friendly reason. */
    static String blocked(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            boolean loud = Prefs.rLoud(c);
            if (!loud && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return "الموبايل كان على الصامت أو الاهتزاز";
            if (am.getMode() != AudioManager.MODE_NORMAL) return "كان فيه مكالمة";
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) return "صوت الميديا كان مقفول";
            if (!loud && Build.VERSION.SDK_INT >= 23) {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) return "كان وضع عدم الإزعاج شغّال";
            }
            return null;
        } catch (Throwable t) { return null; }
    }

    static boolean allowedNow(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return false;
            if (am.getMode() != AudioManager.MODE_NORMAL) return false;
            if (am.isMusicActive()) return false;
            if (Build.VERSION.SDK_INT >= 23) {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) return false;
            }
            return true;
        } catch (Throwable t) { return false; }
    }

    /** Quranic annotation marks and tatweel confuse most Arabic voices. Letters and harakat stay. */
    static String clean(String s) { return s.replaceAll("[\\u0640\\u06D6-\\u06ED\\u08D3-\\u08FF]", "").replace("\u0671", "\u0627").trim(); }

    static void start(final Context c, final String text, final Cb cb) {
        H.post(() -> {
            if (busy) { if (cb != null) cb.done("استنى لحظة، فيه قراءة شغّالة"); return; }
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { if (cb != null) cb.done("صوت الميديا في الموبايل مقفول. ارفعه وحاول تاني"); return; }
            busy = true;
            tryEngine(c, clean(text), 0, cb);
        });
    }

    static void fail(Context c, boolean missing, Cb cb, String msg) {
        busy = false;
        if (missing) sp(c).edit().putBoolean("missing", true).apply();
        if (cb != null) cb.done(msg);
    }

    static void tryEngine(final Context c, final String text, final int idx, final Cb cb) {
        if (idx >= ENGINES.length) { fail(c, true, cb, "الموبايل مفيهوش صوت عربي للقراءة. نزّل الصوت العربي وحاول تاني"); return; }
        final boolean[] fired = {false};
        final TextToSpeech[] holder = new TextToSpeech[1];
        final Runnable timeout = () -> { if (!fired[0]) { fired[0] = true; kill(holder[0]); tryEngine(c, text, idx + 1, cb); } };
        H.postDelayed(timeout, 6000);
        try {
            TextToSpeech.OnInitListener l = st -> H.post(() -> {
                if (fired[0]) return; fired[0] = true; H.removeCallbacks(timeout);
                TextToSpeech t = holder[0];
                if (st != TextToSpeech.SUCCESS || t == null || !pickArabic(t)) { kill(t); tryEngine(c, text, idx + 1, cb); return; }
                speakNow(c, t, text, cb);
            });
            holder[0] = ENGINES[idx] == null ? new TextToSpeech(c, l) : new TextToSpeech(c, l, ENGINES[idx]);
        } catch (Throwable e) { if (!fired[0]) { fired[0] = true; H.removeCallbacks(timeout); tryEngine(c, text, idx + 1, cb); } }
    }

    /** ar-EG, ar-SA, ar, ar-XA, then any installed Arabic voice. */
    static boolean pickArabic(TextToSpeech t) {
        Locale[] ls = {new Locale("ar", "EG"), new Locale("ar", "SA"), new Locale("ar"), new Locale("ar", "XA")};
        for (Locale l : ls) {
            try {
                int a = t.isLanguageAvailable(l);
                if (a >= TextToSpeech.LANG_AVAILABLE) { int r = t.setLanguage(l); if (r >= TextToSpeech.LANG_AVAILABLE) return true; }
            } catch (Throwable ignored) { }
        }
        try {
            if (Build.VERSION.SDK_INT >= 21 && t.getVoices() != null) for (Voice v : t.getVoices()) {
                String lg = v.getLocale().getLanguage();
                if ((lg.equals("ar") || lg.equals("ara")) && !v.getFeatures().contains("notInstalled")) { if (t.setVoice(v) == TextToSpeech.SUCCESS) return true; }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    static void speakNow(final Context c, final TextToSpeech t, String text, final Cb cb) {
        cur = t;
        final AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes aa = null;
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
                t.setAudioAttributes(aa);
            }
            if (Build.VERSION.SDK_INT >= 26) {
                focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(aa).build();
                am.requestAudioFocus(focusReq);
            } else am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            t.setSpeechRate(0.85f);
            t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                public void onStart(String id) { last = System.currentTimeMillis(); if (cb != null) H.post(() -> cb.done("")); }
                public void onDone(String id) { H.post(() -> finish(c, t)); }
                public void onError(String id) { H.post(() -> { finish(c, t); if (cb != null) cb.done("القراءة مجتش. جرّب تغيّر محرك القراءة من إعدادات الموبايل"); }); }
            });
            Bundle b = new Bundle(); b.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
            int r = t.speak(text.length() > 3500 ? text.substring(0, 3500) : text, TextToSpeech.QUEUE_FLUSH, b, "nur");
            if (r != TextToSpeech.SUCCESS) { finish(c, t); if (cb != null) cb.done("القراءة مجتش. جرّب تغيّر محرك القراءة من إعدادات الموبايل"); return; }
            sp(c).edit().putBoolean("missing", false).apply();
            H.postDelayed(() -> { if (cur == t) finish(c, t); }, 90_000L); // safety
        } catch (Throwable e) { finish(c, t); if (cb != null) cb.done("القراءة مجتش. جرّب تاني"); }
    }

    static void finish(Context c, TextToSpeech t) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && focusReq != null) am.abandonAudioFocusRequest(focusReq); else am.abandonAudioFocus(null);
        } catch (Throwable ignored) { }
        focusReq = null; if (cur == t) cur = null; kill(t); busy = false;
    }
    static void kill(TextToSpeech t) { try { if (t != null) { t.stop(); t.shutdown(); } } catch (Throwable ignored) { } }

    /** Opens the system voice-data installer (or TTS settings). */
    public static boolean openInstall(Context c) {
        try { c.startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (Throwable t) {
            try { c.startActivity(new Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Throwable t2) { return false; }
        }
    }
}
