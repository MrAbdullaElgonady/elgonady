package com.elgonady.ayahwall;

import android.content.Context;
import android.content.Intent;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** Optional spoken remembrance using the phone's own Arabic text-to-speech voice (offline if voice data is installed). */
public class Speaker {
    static TextToSpeech tts; static boolean ready, arabicOk; static String pending;
    static long last;

    /** True when speaking is allowed right now: normal ringer, no DND, no call, no media playing. */
    static boolean allowedNow(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return false;
            if (am.getMode() != AudioManager.MODE_NORMAL) return false; // call / ringing
            if (am.isMusicActive()) return false;
            if (Build.VERSION.SDK_INT >= 23) {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) return false;
            }
            return true;
        } catch (Throwable t) { return false; }
    }

    public static synchronized void speak(Context ctx, String text) {
        final Context c = ctx.getApplicationContext();
        if (!Prefs.rSpeak(c) || text == null || text.trim().isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - last < 60_000L) return; // cooldown
        if (!allowedNow(c)) return;
        last = now;
        pending = text;
        if (tts != null && ready) { go(c); return; }
        if (tts != null) return;
        tts = new TextToSpeech(c, st -> {
            synchronized (Speaker.class) {
                if (st != TextToSpeech.SUCCESS) { shutdown(); return; }
                int r = tts.setLanguage(new Locale("ar"));
                arabicOk = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
                ready = true;
                if (arabicOk) go(c); else shutdown();
            }
        });
    }

    static void go(final Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 21) tts.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            tts.setSpeechRate(0.85f);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                public void onStart(String id) { }
                public void onDone(String id) { synchronized (Speaker.class) { shutdown(); } }
                public void onError(String id) { synchronized (Speaker.class) { shutdown(); } }
            });
            Bundle b = new Bundle(); b.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
            tts.speak(pending, TextToSpeech.QUEUE_FLUSH, b, "nur");
        } catch (Throwable t) { shutdown(); }
    }

    static void shutdown() {
        try { if (tts != null) tts.shutdown(); } catch (Throwable ignored) { }
        tts = null; ready = false;
    }

    /** For the settings screen: opens the system voice-data installer. */
    public static boolean openInstall(Context c) {
        try { c.startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (Throwable t) {
            try { c.startActivity(new Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Throwable t2) { return false; }
        }
    }

    /** Settings test: ignores cooldown and silent mode but reports whether Arabic is available. */
    public static void test(final Context ctx, final java.util.function.Consumer<String> msg) {
        final Context c = ctx.getApplicationContext();
        final TextToSpeech[] t = new TextToSpeech[1];
        t[0] = new TextToSpeech(c, st -> {
            if (st != TextToSpeech.SUCCESS) { msg.accept("مفيش محرك نطق على الموبايل"); return; }
            int r = t[0].setLanguage(new Locale("ar"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { msg.accept("الصوت العربي مش متسطّب"); t[0].shutdown(); return; }
            t[0].setSpeechRate(0.85f);
            t[0].speak("اللهم صلِّ وسلِّم على نبينا محمد", TextToSpeech.QUEUE_FLUSH, null, "t");
            msg.accept("");
        });
    }
}
