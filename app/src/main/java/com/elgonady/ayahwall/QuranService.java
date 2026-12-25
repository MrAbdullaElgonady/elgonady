package com.elgonady.ayahwall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * مشغل القرآن في الخلفية — المرحلة الأولى.
 *
 * خدمة تشغيل حقيقية (مش جوّه Activity) عشان الصوت يفضل شغال والتليفون مقفول،
 * مع MediaSession فبيبان في شاشة القفل وفي شريط الإشعارات بتحكم كامل (السابق/تشغيل-إيقاف/التالي).
 *
 * التلاوة آية-آية من Islamic Network CDN — كل آية ملف لوحدها، فالتزامن مع الآية المعروضة
 * مضمون بطبيعته، والتنزيل للأوفلاين هيتبني فوق ده في مرحلة تانية.
 *
 * الأذان: بنطلب تركيز صوت GAIN، فلما الأذان يطلبه بنوقف، ولما يرجع لنا التركيز بنكمّل لوحدنا.
 */
public class QuranService extends Service {

    public static final String CH = "quran";
    static final String A_TOGGLE = "toggle", A_PLAY = "play", A_PAUSE = "pause",
            A_NEXT = "next", A_PREV = "prev", A_STOP = "stop", A_SLEEP = "sleep";
    /** قارئ المرحلة الأولى. */
    static final String RECITER = "ar.alafasy";
    static final String BASE = "https://cdn.islamic.network/quran/audio/128/" + RECITER + "/";

    // الحالة مشتركة عشان الشاشات تقرا منها من غير ما تربط بالخدمة
    static int idx = -1;          // فهرس الآية الحالية في MushafData.all
    static boolean playing;
    static boolean wantPlay;      // المستخدم طالب تشغيل (مش مجرد تركيز صوت)
    static String lastError;      // رسالة آخر فشل — الشريط بيعرضها
    static boolean pausedByAdhan; // اتوقف مؤقتاً عشان الأذان
    static long sleepUntil;       // مؤقت النوم — وقت الوقوف (٠ = مقفول)
    static int repDone;           // كام مرة اتكررت الوحدة الحالية (آية أو سورة)

    MediaPlayer mp;
    static MediaPlayer live;   // للقراءة بس (الموضع والمدة للشريط)
    MediaSession session;
    AudioManager am;
    AudioFocusRequest fr;
    boolean resumeOnGain;
    final Handler H = new Handler(Looper.getMainLooper());
    final Runnable sleepR = new Runnable() {
        @Override public void run() {
            if (sleepUntil == 0) return;
            sleepUntil = 0;
            Prefs.setQSleep(QuranService.this, 0);
            wantPlay = false;
            lastError = null;
            halt();
            stopSelf();
        }
    };

    // ------------------------------------------------------------------ واجهة للشاشات

    /** تشغيل من آية معيّنة (فهرسها في MushafData.all). */
    public static void play(Context c, int at) {
        idx = Math.max(0, at);
        repDone = 0;
        wantPlay = true;
        Intent i = new Intent(c, QuranService.class).setAction(A_PLAY);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    public static void toggle(Context c) {
        Intent i = new Intent(c, QuranService.class).setAction(A_TOGGLE);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    public static void stop(Context c) {
        wantPlay = false;
        c.startService(new Intent(c, QuranService.class).setAction(A_STOP));
    }

    public static boolean isPlaying() { return playing; }
    /** هل فيه جلسة مشغل مفتوحة (حتى لو متوقفة مؤقتاً)؟ */
    public static boolean active() { return idx >= 0 && live != null; }
    public static int position() { try { return live == null ? 0 : live.getCurrentPosition(); } catch (Throwable t) { return 0; } }
    public static int duration() { try { return live == null ? 0 : live.getDuration(); } catch (Throwable t) { return 0; } }

    /** مؤقت النوم: ٠ يقفله، أو دقايق. */
    public static void setSleep(Context c, int minutes) {
        Prefs.setQSleep(c, Math.max(0, minutes));
        if (Prefs.qSleep(c) == 0) sleepUntil = 0;
        c.startService(new Intent(c, QuranService.class).setAction(A_SLEEP));
    }

    /** يوقف في آخر السورة الحالية. */
    public static void setStopAtSurahEnd(Context c, boolean v) {
        Prefs.setQStopSurah(c, v);
        c.startService(new Intent(c, QuranService.class).setAction(A_SLEEP));
    }

    /** فاضل كام دقيقة في مؤقت النوم (٠ لو مقفول). */
    public static int sleepLeftMin() {
        if (sleepUntil == 0) return 0;
        long d = sleepUntil - System.currentTimeMillis();
        return d <= 0 ? 0 : (int) Math.ceil(d / 60000.0);
    }

    public static void prev(Context c) { c.startService(new Intent(c, QuranService.class).setAction(A_PREV)); }
    public static void next(Context c) { c.startService(new Intent(c, QuranService.class).setAction(A_NEXT)); }
    public static int currentIndex() { return idx; }

    /** فهرس آخر آية سمعها المستخدم (مقصوص على حدود البيانات)، أو -١ لو مفيش. */
    public static int resumeIndex(Context c) {
        int v = Prefs.qLast(c);
        if (v < 0 || MushafData.all == null || MushafData.all.isEmpty()) return -1;
        return Math.max(0, Math.min(MushafData.all.size() - 1, v));
    }

    // ------------------------------------------------------------------ دورة الحياة

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        channel();
        session = new MediaSession(this, "nur-quran");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { wantPlay = true; start(); }
            @Override public void onPause() { wantPlay = false; pause(); }
            @Override public void onStop() { wantPlay = false; halt(); stopSelf(); }
            @Override public void onSkipToNext() { step(1); }
            @Override public void onSkipToPrevious() { step(-1); }
        });
        session.setActive(true);
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        String a = in == null ? null : in.getAction();
        if (A_SLEEP.equals(a)) {
            armSleep();
            if (idx < 0) { stopSelf(); return START_NOT_STICKY; } // مفيش جلسة: الإعداد محفوظ وهيتطبّق أول تشغيل
            return START_STICKY;
        }
        if (A_STOP.equals(a)) { wantPlay = false; lastError = null; pausedByAdhan = false; halt(); stopSelf(); return START_NOT_STICKY; }
        if (A_PAUSE.equals(a)) { wantPlay = false; pause(); return START_STICKY; }
        if (A_NEXT.equals(a)) { step(1); return START_STICKY; }
        if (A_PREV.equals(a)) { step(-1); return START_STICKY; }
        if (A_TOGGLE.equals(a)) { if (playing) { wantPlay = false; pause(); } else { wantPlay = true; start(); } return START_STICKY; }
        wantPlay = true;
        armSleep();
        start();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        H.removeCallbacks(sleepR);
        halt();
        if (session != null) { session.setActive(false); session.release(); session = null; }
        super.onDestroy();
    }

    @Override public void onTaskRemoved(Intent root) {
        // لو المستخدم قفل التطبيق من قائمة التطبيقات: نكمل زي أي مشغل موسيقى
        super.onTaskRemoved(root);
    }

    // ------------------------------------------------------------------ التشغيل

    void start() {
        if (!MushafData.ready(this) || idx < 0) return;
        if (mp != null && !playing) { // كمّل من نفس المكان لو الملف محمّل
            if (focus()) { mp.start(); playing = true; publish(); }
            return;
        }
        load();
    }

    void load() {
        lastError = null;
        halt();
        if (!MushafData.ready(this) || idx < 0 || idx >= MushafData.all.size()) return;
        if (!focus()) return;
        final int at = idx;
        // نسجّل مكان التوقف مع كل آية — «كمّل من حيث وقفت»
        Prefs.setQLast(this, at);
        Prefs.setQLastAt(this, System.currentTimeMillis());
        try {
            mp = new MediaPlayer();
            live = mp;
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            // لو السورة منزّلة بنشغّل من الملف، وإلا بنجيب من النت
            if (QuranAudio.has(this, at)) mp.setDataSource(QuranAudio.file(this, at).getAbsolutePath());
            else mp.setDataSource(QuranAudio.url(this, at));
            mp.setOnPreparedListener(m -> {
                if (idx != at) return; // اتغيّرت الآية وهو بيحمّل
                m.start(); playing = true; publish();
            });
            mp.setOnCompletionListener(m -> {
                if (!wantPlay) { playing = false; publish(); return; }
                nextAyah();
            });
            mp.setOnErrorListener((m, what, extra) -> {
                playing = false;
                publish();
                lastError = QuranAudio.has(this, at) ? "مش قادر يشغّل الملف" : "مش منزّلة ومفيش اتصال بالإنترنت";
                android.widget.Toast.makeText(this, lastError, android.widget.Toast.LENGTH_LONG).show();
                return true;
            });
            mp.prepareAsync();
            publish(); // حالة «بيحمّل» في الإشعار
        } catch (Throwable t) {
            playing = false;
            publish();
        }
    }

    /** يقرا إعداد مؤقت النوم ويضبط المنبّه. */
    void armSleep() {
        H.removeCallbacks(sleepR);
        int m = Prefs.qSleep(this);
        if (m <= 0) { sleepUntil = 0; return; }
        sleepUntil = System.currentTimeMillis() + m * 60_000L;
        H.postDelayed(sleepR, m * 60_000L);
    }

    void nextAyah() {
        int next = idx + 1;
        if (next >= MushafData.all.size()) { wantPlay = false; halt(); stopSelf(); return; }

        // ---- التكرار
        final int mode = Prefs.qRepeatMode(this), count = Prefs.qRepeatCount(this);
        final int curS = MushafData.all.get(idx).n, nxS = MushafData.all.get(next).n;
        if (mode == 1) { // نفس الآية
            if (count == 0 || repDone + 1 < count) { repDone++; load(); return; }
            repDone = 0; // خلصنا العدد، نكمّل عادي
        } else if (mode == 2 && nxS != curS && !Prefs.qStopSurah(this)) { // آخر آية في السورة (إلا لو «آخر السورة» مختار — الوقوف أهم)
            if (count == 0 || repDone + 1 < count) {
                repDone++;
                idx = QuranAudio.surahRange(curS)[0]; // نرجع لأول السورة
                load();
                return;
            }
            repDone = 0;
        }
        // إعداد «سورة واحدة بس»: نقف عند آخر آية في السورة
        if (Prefs.qSingle(this) && MushafData.all.get(next).n != MushafData.all.get(idx).n) {
            wantPlay = false; halt(); publish(); stopSelf(); return;
        }
        // مؤقت «آخر السورة»: يقف عند نهاية السورة الحالية مرة واحدة
        if (Prefs.qStopSurah(this) && MushafData.all.get(next).n != MushafData.all.get(idx).n) {
            Prefs.setQStopSurah(this, false);
            wantPlay = false; halt(); publish(); stopSelf(); return;
        }
        idx = next;
        load();
    }

    void step(int dir) {
        int next = idx + dir;
        if (next < 0 || next >= MushafData.all.size()) return;
        idx = next;
        repDone = 0;
        load();
    }

    void pause() {
        playing = false;
        try { if (mp != null && mp.isPlaying()) mp.pause(); } catch (Throwable ignored) { }
        publish();
    }

    void halt() {
        playing = false;
        try { if (mp != null) { mp.reset(); mp.release(); } } catch (Throwable ignored) { }
        mp = null;
        live = null;
        abandon();
    }

    // ------------------------------------------------------------------ الصوت والإشعار

    boolean focus() {
        try {
            if (fr != null) return true;
            AudioAttributes aa = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            fr = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(aa)
                    .setOnAudioFocusChangeListener(this::onFocus)
                    .build();
            return am.requestAudioFocus(fr) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable t) { return true; }
    }

    void abandon() {
        try { if (fr != null) { am.abandonAudioFocusRequest(fr); fr = null; } } catch (Throwable ignored) { }
    }

    /** الأذان بياخد التركيز: بنوقف. ولما يرجع لنا بنكمّل لو المستخدم لسه عايز يسمع. */
    void onFocus(int change) {
        if (change == AudioManager.AUDIOFOCUS_LOSS) {
            resumeOnGain = false;
            wantPlay = false;
            pause();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            resumeOnGain = playing || wantPlay;
            pausedByAdhan = resumeOnGain;
            pause();
        } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
            pausedByAdhan = false;
            if (resumeOnGain && wantPlay) { resumeOnGain = false; start(); }
        }
    }

    void channel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CH, "تشغيل القرآن", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    String title() {
        if (!MushafData.ready(this) || idx < 0 || idx >= MushafData.all.size()) return "القرآن الكريم";
        Ayat.A a = MushafData.all.get(idx);
        return "سورة " + a.s + " · آية " + MushafData.ar(a.a);
    }

    void publish() {
        if (!MushafData.ready(this)) return;
        if (session != null) {
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title())
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "نور الجنيدي")
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "المصحف")
                    .putLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER, idx + 1)
                    .putLong(MediaMetadata.METADATA_KEY_NUM_TRACKS, MushafData.all == null ? 0 : MushafData.all.size())
                    .build());
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                            | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                            | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP)
                    .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                            idx, playing ? 1f : 0f)
                    .build());
        }
        Notification n = build();
        try {
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(70, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(70, n);
        } catch (Throwable ignored) { }
    }

    PendingIntent pi(String action, int code) {
        Intent i = new Intent(this, QuranService.class).setAction(action);
        int f = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        return PendingIntent.getService(this, code, i, f | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    Notification build() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_nur_notify)
                .setContentTitle(title())
                .setContentText("نور الجنيدي · تلاوة " + (playing ? "شغّالة" : "متوقفة"))
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(null, "السابق", pi(A_PREV, 71)).build())
                .addAction(new Notification.Action.Builder(null, playing ? "إيقاف" : "تشغيل", pi(A_TOGGLE, 72)).build())
                .addAction(new Notification.Action.Builder(null, "التالي", pi(A_NEXT, 73)).build())
                .addAction(new Notification.Action.Builder(null, "إغلاق", pi(A_STOP, 74)).build());
        if (session != null) b.setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        try {
            Intent open = new Intent(this, MushafActivity.class);
            open.putExtra("page", MushafData.pageOf(Math.max(0, idx)));
            int f = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
            b.setContentIntent(PendingIntent.getActivity(this, 75, open, f | PendingIntent.FLAG_UPDATE_CURRENT));
        } catch (Throwable ignored) { }
        return b.build();
    }
}
