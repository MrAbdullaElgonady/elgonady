package com.elgonady.ayahwall;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class MainActivity extends Activity {
    interface Pick { void on(int i); }

    boolean dark; int BG, CARD, TXT, SUB, ACC;
    PrayerPage prayerPage; HomePage homePage; TextView banner; android.os.Handler hnd = new android.os.Handler(); Runnable tick;
    FrameLayout rootFrame, onboard; FrameLayout content; LinearLayout tabBar; ScrollView page0; int curTab = 0;
    PlayerBar pbar;
    View drawerPanel, drawerScrim, pageKhatma, pageTasbeeh, pageHome, pageSalawat; LinearLayout drawerList; boolean drawerOpen; int navSel = 0;
    final String[] NAV_LABELS = {"الرئيسية", "المصحف", "الآيات", "الأذكار", "المسبحة", "الصلاة والأذان", "صلواتي", "الصلاة على النبي", "الختمة", "الخلفيات والإعدادات", "عن التطبيق", "ادعم التطبيق"};
    final int[] NAV_TABS = {8, 100, 1, 2, 6, 3, 10, 9, 5, 0, 4, 7};
    ImageView preview; TextView favBtn, batteryStatus;
    LinearLayout themeRow, targetRow, intervalRow, srcRow, srcArea, fontRow, unlockEvRow, unlockGapRow;
    Switch photoSw;
    Bitmap[] thumbs;
    Renderer.Content curContent;
    String browseCat = "";

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** The installed version name, so the about text never goes stale. */
    String verName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Throwable t) { return ""; }
    }

    /** Puts a single control row inside a card, so the settings page reads as one surface. */
    LinearLayout cardWrap(android.view.View inner) {
        LinearLayout c = card();
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        c.addView(inner, new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    GradientDrawable round(int color, float r, int stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(r));
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }

    void clip(View v, final float r) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(r)); }
        });
        v.setClipToOutline(true);
    }

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Fonts.get(this, 0), bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    TextView section(String s) { TextView t = text(s, 16, dark ? 0xFF34D399 : 0xFF06553A, true); t.setLetterSpacing(0.02f); t.setPadding(dp(4), dp(26), 0, dp(10)); return t; }

    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(20), dp(18), dp(20), dp(20));
        l.setBackground(round(CARD, 26, 1, dark ? 0xFF123024 : 0xFFD3E9DF)); l.setElevation(dp(2));
        return l;
    }

    Button button(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false); b.setTextSize(14);
        b.setTypeface(Fonts.get(this, 0), primary ? Typeface.BOLD : Typeface.NORMAL);
        b.setTextColor(primary ? (dark ? 0xFF052E20 : Color.WHITE) : TXT);
        b.setBackground(round(primary ? ACC : (dark ? 0xFF123024 : 0xFFE4F4EC), 24, 0, 0)); b.setStateListAnimator(null); b.setElevation(0); b.setMinHeight(dp(48));
        return b;
    }

    ScrollView scroll(LinearLayout root) {
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFillViewport(true);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(20), dp(28), dp(20), dp(32));
        sv.addView(root);
        return sv;
    }

    void chips(LinearLayout row, String[] labels, int sel, final Pick cb) {
        row.removeAllViews();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i; boolean on = i == sel;
            TextView t = text(labels[i], 12, on ? Color.WHITE : TXT, on);
            t.setGravity(Gravity.CENTER); t.setPadding(dp(2), 0, dp(2), 0);
            t.setSingleLine(true); t.setEllipsize(null);
            if (android.os.Build.VERSION.SDK_INT >= 26) t.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            else if (labels[i].length() > 8) t.setTextSize(10);
            t.setBackground(round(on ? ACC : CARD, 24, on ? 0 : 1, dark ? 0xFF123024 : 0xFFD3E9DF));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
            lp.setMarginEnd(dp(i == labels.length - 1 ? 0 : 8));
            row.addView(t, lp);
            t.setOnClickListener(v -> cb.on(idx));
        }
    }

    /** صف أزرار بيتزحلق بالعرض، للأقسام الكتير. */
    void chipsScroll(LinearLayout parent, String[] labels, int sel, final Pick cb) {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i; boolean on = i == sel;
            TextView t = text(labels[i], 13, on ? Color.WHITE : TXT, on);
            t.setGravity(Gravity.CENTER); t.setPadding(dp(14), 0, dp(14), 0);
            t.setSingleLine(true); t.setEllipsize(null);
            t.setBackground(round(on ? ACC : CARD, 24, on ? 0 : 1, dark ? 0xFF123024 : 0xFFD3E9DF));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(44));
            lp.setMarginEnd(dp(8));
            row.addView(t, lp);
            t.setOnClickListener(v -> cb.on(idx));
        }
        hs.addView(row);
        parent.addView(hs);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        Crash.install(getApplicationContext());
        try { Prefs.bumpOpens(this); } catch (Throwable ignored) { }
        try { Notifier.allChannels(this); } catch (Throwable ignored) { }
        dark = Prefs.dark(this); // مبدّل المظهر في الدراور بيحكم: حسب الجهاز / فاتح / غامق
        BG = dark ? 0xFF061410 : 0xFFF4FBF7; CARD = dark ? 0xFF0C1F18 : 0xFFFFFFFF;
        TXT = dark ? 0xFFE9F5EF : 0xFF0F2A20; SUB = dark ? 0xFF9CBBAE : 0xFF4B6B5E;
        ACC = accent();
        getWindow().setStatusBarColor(dark ? 0xFF07201A : 0xFF06553A); getWindow().setNavigationBarColor(dark ? 0xFF05120E : 0xFFE4F4EC);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL); shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Header hd = new Header(this, dark ? 0xFF07201A : 0xFF06553A, dark ? 0xFF0E3A2A : 0xFF0B7A48, 0xFFE9C46A, Fonts.get(this, 0));
        hd.helpBtn.setOnClickListener(v -> {
            String sec = helpFor(curTab);
            if (sec == null) Help.index(this); else Help.show(this, sec, Help.steps(sec));
        });
        shell.addView(hd, new LinearLayout.LayoutParams(-1, dp(76)));
        banner = text("", 13, Color.WHITE, true); banner.setGravity(Gravity.CENTER); banner.setVisibility(View.GONE);
        banner.setPadding(dp(12), dp(8), dp(12), dp(8));
        banner.setOnClickListener(v -> showTab(3));
        shell.addView(banner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content = new FrameLayout(this);
        shell.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // شريط المشغل — بيبان في كل التبويبات (الرئيسية والأذكار وغيرهما)
        pbar = new PlayerBar(this, new PlayerBar.Cb() {
            @Override public void onTick() { if (pbar != null) pbar.refresh(true); }
            @Override public void onOpenSheet() { ListenSheet.show(MainActivity.this, currentSurah()); }
            @Override public void onClose() { QuranService.stop(MainActivity.this); if (pbar != null) pbar.refresh(true); }
            @Override public void onFollow() {
                int at = QuranService.currentIndex();
                Intent i = new Intent(MainActivity.this, MushafActivity.class);
                if (at >= 0) i.putExtra("ayah", at);
                startActivity(i);
            }
        });
        shell.addView(pbar.view(), new LinearLayout.LayoutParams(-1, -2));
        tabBar = new LinearLayout(this);
        rootFrame = new FrameLayout(this); rootFrame.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        setContentView(rootFrame);
        buildDrawer();
        hd.menuBtn.setOnClickListener(v -> openDrawer());

        new Thread(() -> { try { Ayat.whole(getApplicationContext()); MushafData.load(getApplicationContext()); } catch (Throwable ignored) { } }).start(); // warm the Quran index off the UI thread
        page0 = buildWallpaperPage();
        showTab(getIntent().getIntExtra("tab", 8));
        autoCheckUpdate();
        if (Prefs.auto(this)) Scheduler.schedule(this);
        Notifier.schedule(this);
        PrayerManager.channels(this);
        if (PPrefs.on(this)) { PrayerManager.refreshLocation(this); PrayerManager.schedule(this); }
        SalahReminder.schedule(this);
        if (Prefs.needService(this)) UnlockService.start(this);
        renderThumbs();
        if (!PPrefs.onboarded(this)) showOnboarding();
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); showTab(i.getIntExtra("tab", 8)); }

    @Override protected void onResume() {
        super.onResume(); updateBattery(); refreshPerms(); updateOverlayStatus(); buildVoiceCheck(); buildKeepCheck();
        if (prayerPage != null) prayerPage.onResume();
        tick = () -> { updateBanner(); hnd.postDelayed(tick, 1000); };
        hnd.post(tick);
        if (pbar != null) { pbar.start(); pbar.refresh(true); }
    }
    @Override protected void onPause() {
        super.onPause(); hnd.removeCallbacks(tick);
        if (prayerPage != null) prayerPage.stop();
        if (pbar != null) pbar.stop();
    }

    void updateBanner() {
        if (banner == null) return;
        PrayerManager.Next n = PrayerManager.next(this, false);
        long s = n == null ? 0 : Math.max(0, (n.at - System.currentTimeMillis()) / 1000);
        String left = String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        // the home hero carries the same countdown from the same source, so the strip stays out of its way
        if (homePage != null && curTab == 8 && n != null) homePage.tick(n, s, left);
        if (n == null || !PPrefs.on(this)) { banner.setVisibility(View.GONE); return; }
        banner.setText("الصلاة الجاية: " + PPrefs.PRAYERS[n.prayer] + "  " + PrayerManager.fmt(n.at) + "  •  باقي " + left);
        banner.setBackgroundColor(ACC);
        banner.setVisibility(curTab == 3 || !PPrefs.on(this) ? View.GONE : View.VISIBLE);
        if (prayerPage != null && curTab == 3) prayerPage.tick(n, s, left);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 8) { refreshPerms(); return; }
        if (code == 7) {
            boolean ok = false; for (int r : res) if (r == PackageManager.PERMISSION_GRANTED) ok = true;
            if (ok && prayerPage != null) prayerPage.fix();
            else { PPrefs.setCity(this, 0); Toast.makeText(this, "من غير إذن الموقع، اختار مدينة يدوي", Toast.LENGTH_LONG).show(); if (prayerPage != null) prayerPage.rebuild(); }
        }
    }

    void tintAll(View v) {
        if (v instanceof Switch) {
            Switch sw = (Switch) v;
            int[][] st = {{android.R.attr.state_checked}, {}};
            sw.setThumbTintList(new android.content.res.ColorStateList(st, new int[]{ACC, dark ? 0xFF9CBBAE : 0xFFFFFFFF}));
            sw.setTrackTintList(new android.content.res.ColorStateList(st, new int[]{(ACC & 0xFFFFFF) | 0x66000000, dark ? 0x559CBBAE : 0xFFA9C4B7}));
        }
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int k = 0; k < g.getChildCount(); k++) tintAll(g.getChildAt(k)); }
    }

    /** القسم اللي شرحه بيتفتح من «؟» حسب التبويب الحالي. */
    String helpFor(int tab) {
        if (tab == 1) return "الفرق بين العلامات والمفضلة";
        if (tab == 2) return "الأذكار";
        if (tab == 3) return "المواقيت";
        if (tab == 5) return "الختمة";
        if (tab == 6) return "المسبحة";
        return null;
    }

    /** السورة اللي في آخر صفحة قارئ — للشيت من غير ما نفتح المصحف. */
    int currentSurah() {
        try {
            MushafData.load(this);
            int at = QuranService.currentIndex();
            if (at >= 0 && MushafData.all != null && at < MushafData.all.size()) return MushafData.all.get(at).n;
            int p = MushafData.pageFirst[Math.max(0, Math.min(MushafData.pages() - 1, MushafData.lastPage(this) - 1))];
            return MushafData.all.get(p).n;
        } catch (Throwable t) { return 1; }
    }

    int accent() {
        int t = Prefs.theme(this);
        if (t == -2) t = Themes.byHour();
        return dark ? 0xFF34D399 : 0xFF0B7A48;
    }
    int darken(int c) { return Color.rgb((int) (Color.red(c) * 0.72f), (int) (Color.green(c) * 0.72f), (int) (Color.blue(c) * 0.72f)); }

    View pageAyah, pageAdhkar, pageAbout;
    void detach(View v) { if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }

    void showTab(int i) {
        // The support entry is a dialog, not a section: it never moves the user away.
        if (i == 7) { Support.show(this); navHighlight(curTab); return; }
        curTab = i;
        content.removeAllViews();
        try {
            if (i != 8) homePage = null;
            if (i == 8) { homePage = new HomePage(this); pageHome = homePage.build(); content.addView(pageHome); }
            else if (i == 0) content.addView(page0);
            else if (i == 1) { if (pageAyah == null) pageAyah = buildAyahPage(); detach(pageAyah); content.addView(pageAyah); }
            else if (i == 2) { if (pageAdhkar == null) pageAdhkar = buildAdhkarPage(); detach(pageAdhkar); content.addView(pageAdhkar); }
            else if (i == 6) { if (pageTasbeeh == null) pageTasbeeh = new Tasbeeh(this).build(); detach(pageTasbeeh); content.addView(pageTasbeeh); }
            else if (i == 9) { if (pageSalawat == null) pageSalawat = new SalawatPage(this).build(); detach(pageSalawat); content.addView(pageSalawat); }
            else if (i == 4) { if (pageAbout == null) pageAbout = new AboutPage(this).build(); detach(pageAbout); content.addView(pageAbout); }
            else if (i == 5) { pageKhatma = buildKhatmaPage(); content.addView(pageKhatma); }
            else if (i == 10) { if (prayerPage != null) prayerPage.stop(); content.addView(new SalahPage(this).build()); }
            else { if (prayerPage != null) prayerPage.stop(); prayerPage = new PrayerPage(this); content.addView(prayerPage.build()); }
        } catch (Throwable t) {
            Crash.save(this, t);
            content.removeAllViews();
            content.addView(errorPage());
        }
        try { tintAll(content); } catch (Throwable ignored) { }
        content.setAlpha(0f); content.setTranslationY(dp(14));
        content.animate().alpha(1f).translationY(0).setDuration(240).start();
        if (banner != null && banner.getVisibility() == View.VISIBLE && i == 3) banner.setVisibility(View.GONE);
        navHighlight(i);
    }

    /** Shown instead of a page that failed to build, so a bug never closes the app. */
    View errorPage() {
        LinearLayout root = new LinearLayout(this);
        ScrollView sv = scroll(root);
        root.addView(text("حصلت مشكلة في الصفحة دي", 20, TXT, true));
        TextView d = text("جرّب تفتحها تاني، أو ابعت التفاصيل من صفحة «عن التطبيق».", 13, SUB, false);
        d.setPadding(0, dp(6), 0, dp(16)); d.setLineSpacing(0, 1.3f); root.addView(d);
        Button b = button("رجّعني للرئيسية", true);
        b.setOnClickListener(v -> showTab(0));
        root.addView(b, new LinearLayout.LayoutParams(-1, dp(46)));
        return sv;
    }

    // ---------------------------------------------------------------- page 0: wallpaper

    LinearLayout updSlot; boolean updPermAsked;

    /** Calm update card: shown only when a newer release exists. */
    void showUpdate(final Updater.Info in) {
        if (updSlot == null) return;
        updSlot.removeAllViews();
        if (in == null) return;
        LinearLayout c = card(); c.setBackground(round(dark ? 0xFF0E3A2A : 0xFFE4F4EC, 26, 1, dark ? 0xFF06553A : 0xFFA7F3D0));
        c.addView(text("تحديث جديد  " + in.tag, 16, dark ? 0xFFA7F3D0 : 0xFF06553A, true));
        String n = in.notes == null ? "" : in.notes.trim(); if (n.length() > 400) n = n.substring(0, 400) + "...";
        if (!n.isEmpty()) { TextView t = text(n, 12, SUB, false); t.setPadding(0, dp(6), 0, 0); t.setLineSpacing(0, 1.2f); c.addView(t); }
        final TextView st = text(in.size > 0 ? "الحجم حوالي " + (in.size / 1048576) + " ميجا" : "", 12, SUB, false); st.setPadding(0, dp(6), 0, 0); c.addView(st);
        final Button go = button("نزّل وسطّب", true);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, dp(46)); gl.topMargin = dp(10); c.addView(go, gl);
        go.setOnClickListener(v -> {
            go.setEnabled(false); st.setText("بينزّل… ٠٪");
            Updater.download(this, in, (pct, file, err) -> {
                if (err != null) { st.setText(err); go.setEnabled(true); return; }
                if (file == null) { st.setText("بينزّل… " + MushafData.ar(pct) + "٪"); return; }
                st.setText("خلص التنزيل");
                go.setEnabled(true); go.setText("سطّب دلوقتي");
                go.setOnClickListener(v2 -> installOrAsk(file));
                installOrAsk(file);
            });
        });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2); cl.bottomMargin = dp(14);
        updSlot.addView(c, cl); tintAll(c);
    }

    void installOrAsk(final java.io.File f) {
        if (Updater.canInstall(this)) { Updater.install(this, f); return; }
        new AlertDialog.Builder(this).setTitle("إذن التثبيت")
            .setMessage("عشان التحديث يتسطّب محتاج تسمح لـ «نور الجنيدي» بتثبيت التطبيقات من الإعدادات. الإذن ده بيستخدم للتحديث بس، ومرة واحدة. بعد ما تسمح ارجع واضغط «سطّب دلوقتي».")
            .setPositiveButton("افتح الإعدادات", (d, w) -> { try { startActivity(Updater.permissionIntent(this)); } catch (Exception e) { openAppDetails(); } })
            .setNegativeButton("مش دلوقتي", null).show();
    }

    void autoCheckUpdate() {
        Updater.check(this, false, (info, err) -> { if (info != null) showUpdate(info); });
    }

    ScrollView buildWallpaperPage() {
        LinearLayout root = new LinearLayout(this);
        ScrollView sv = scroll(root);
        updSlot = new LinearLayout(this); updSlot.setOrientation(LinearLayout.VERTICAL); root.addView(updSlot);
        TextView sub = text("خلفيات هادئة بآيات من القرآن الكريم", 14, SUB, false);
        sub.setPadding(0, dp(4), 0, dp(18)); root.addView(sub);

        // One gentle mention, once in the app's life. Answering it removes it for good.
        if (!Prefs.supportSeen(this) && Prefs.opens(this) >= 8) {
            LinearLayout g = card();
            g.addView(text("التطبيق فادك؟", 15, TXT, true));
            TextView gd = text("لو حابب تدعمه، ده اختياري تماماً ومش بيأثر على أي حاجة في التطبيق.", 12, SUB, false);
            gd.setPadding(0, dp(6), 0, dp(12)); gd.setLineSpacing(0, 1.3f); g.addView(gd);
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            Button gb1 = button("اعرف إزاي", true);
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(44), 1f);
            Button gb2 = button("مش دلوقتي", false);
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(44), 1f); l2.leftMargin = dp(8);
            row.addView(gb1, l1); row.addView(gb2, l2); g.addView(row);
            gb1.setOnClickListener(v -> { Prefs.setSupportSeen(this, true); Support.show(this); detach(g); });
            gb2.setOnClickListener(v -> { Prefs.setSupportSeen(this, true); detach(g); });
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2); glp.bottomMargin = dp(6);
            root.addView(g, glp);
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int pw = (int) (dm.widthPixels * 0.5f), ph = (int) (pw * 16f / 9f);
        FrameLayout pcard = new FrameLayout(this);
        pcard.setBackground(round(CARD, 24, 0, 0)); pcard.setPadding(dp(14), dp(14), dp(14), dp(14));
        preview = new ImageView(this); preview.setScaleType(ImageView.ScaleType.CENTER_CROP); clip(preview, 18);
        pcard.addView(preview, new FrameLayout.LayoutParams(pw, ph, Gravity.CENTER));
        root.addView(pcard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        preview.setOnClickListener(v -> refreshPreview(null));
        TextView hint = text("اضغط على المعاينة لآية تانية", 12, SUB, false);
        hint.setGravity(Gravity.CENTER); hint.setPadding(0, dp(8), 0, dp(4)); root.addView(hint);
        favBtn = text("", 14, ACC, true); favBtn.setGravity(Gravity.CENTER); favBtn.setPadding(0, dp(6), 0, dp(10));
        favBtn.setOnClickListener(v -> {
            if (curContent != null && curContent.ayah != null) {
                final String k = curContent.ayah.key();
                boolean had = Prefs.isFav(this, k);
                Prefs.setFav(this, k, !had);
                updateFavBtn();
                if (had) Undo.show(this, rootFrame, "اتشالت من المفضلة", () -> { Prefs.setFav(this, k, true); updateFavBtn(); });
            }
        });
        root.addView(favBtn);

        root.addView(section("المظهر"));
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        themeRow = new LinearLayout(this); hs.addView(themeRow); root.addView(cardWrap(hs));

        root.addView(section("المحتوى"));
        srcRow = new LinearLayout(this);
        srcArea = new LinearLayout(this); srcArea.setOrientation(LinearLayout.VERTICAL); srcArea.setPadding(0, dp(10), 0, 0);
        LinearLayout srcCard = card();
        srcCard.setPadding(dp(14), dp(12), dp(14), dp(14));
        srcCard.addView(srcRow);
        srcCard.addView(srcArea);
        root.addView(srcCard);
        root.addView(section("الخط"));
        fontRow = new LinearLayout(this); root.addView(cardWrap(fontRow));

        root.addView(section("صورتك كخلفية"));
        LinearLayout pc = card();
        photoSw = new Switch(this); photoSw.setText("استخدم صورتي كخلفية"); photoSw.setTextColor(TXT); photoSw.setTextSize(15);
        photoSw.setTypeface(Fonts.get(this, 0));
        photoSw.setChecked(Prefs.photoOn(this) && Renderer.photoFile(this).exists());
        photoSw.setOnCheckedChangeListener((b, on) -> {
            if (on && !Renderer.photoFile(this).exists()) { b.setChecked(false); pickPhoto(); return; }
            Prefs.setPhotoOn(this, on); refreshPreview(null);
        });
        pc.addView(photoSw);
        Button pick = button("اختار صورة من المعرض", false);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)); plp.topMargin = dp(10);
        pc.addView(pick, plp); pick.setOnClickListener(v -> pickPhoto());
        TextView pn = text("الآية بتتكتب فوق الصورة مع تعتيم خفيف. الصورة بتتحفظ جوه التطبيق بس.", 12, SUB, false); pn.setPadding(0, dp(8), 0, 0);
        pc.addView(pn); root.addView(pc);

        root.addView(section("مكان الخلفية"));
        targetRow = new LinearLayout(this); root.addView(cardWrap(targetRow));

        root.addView(section("التغيير التلقائي"));
        final Switch sw = new Switch(this);
        sw.setText("شغّل التغيير بالمدة"); sw.setTextColor(TXT); sw.setTextSize(15); sw.setTypeface(Fonts.get(this, 0));
        sw.setChecked(Prefs.auto(this));
        intervalRow = new LinearLayout(this); intervalRow.setPadding(0, dp(10), 0, 0);
        LinearLayout autoCard = card();
        autoCard.setPadding(dp(14), dp(12), dp(14), dp(14));
        autoCard.addView(sw);
        autoCard.addView(intervalRow);
        root.addView(autoCard);
        sw.setOnCheckedChangeListener((b, on) -> { Prefs.setAuto(this, on); schedule(); if (on && !ignoring()) explainBattery(); });

        root.addView(section("تغيير مع كل قفل / فتح"));
        LinearLayout uc = card();
        Switch usw = new Switch(this);
        usw.setText("غيّر الخلفية مع كل قفل أو فتح"); usw.setTextColor(TXT); usw.setTextSize(15); usw.setTypeface(Fonts.get(this, 0));
        usw.setChecked(Prefs.unlockOn(this)); uc.addView(usw);
        unlockEvRow = new LinearLayout(this); unlockEvRow.setPadding(0, dp(10), 0, 0); uc.addView(unlockEvRow);
        TextView gl = text("أقل فاصل بين تغييرين", 12, SUB, false); gl.setPadding(0, dp(10), 0, dp(6)); uc.addView(gl);
        unlockGapRow = new LinearLayout(this); uc.addView(unlockGapRow);
        TextView un = text("بيشتغل بهدوء مع إشعار صغير. بيستهلك بطارية أكتر شوية، وكل ما كبّرت الفاصل بين التغييرين بتوفر أكتر. بيرجع يشتغل لوحده بعد إعادة تشغيل الموبايل.", 12, SUB, false);
        un.setPadding(0, dp(10), 0, 0); uc.addView(un);
        usw.setOnCheckedChangeListener((b, on) -> {
            Prefs.setUnlockOn(this, on);
            if (on) { askNotif(); UnlockService.start(this); } else if (!Prefs.needService(this)) UnlockService.stop(this); else UnlockService.start(this);
        });
        root.addView(uc);

        root.addView(section("خلّي التطبيق شغّال"));
        LinearLayout bc = card();
        batteryStatus = text("", 14, TXT, true); bc.addView(batteryStatus);
        TextView bw = text("عشان الأذان والتذكرة يفضلوا شغّالين بعد ما تسحب التطبيق من قائمة التطبيقات المفتوحة، الحاجات اللي تحت لازم تكون متظبطة. مرة واحدة بس.", 12, SUB, false);
        bw.setPadding(0, dp(6), 0, dp(8)); bw.setLineSpacing(0, 1.3f); bc.addView(bw);
        keepCheck = new LinearLayout(this); keepCheck.setOrientation(LinearLayout.VERTICAL); bc.addView(keepCheck);
        TextView hb = text(brandHint(), 12, TXT, false); hb.setPadding(0, dp(12), 0, dp(6)); hb.setLineSpacing(0, 1.3f); bc.addView(hb);
        Button b2 = button("افتح إعدادات التطبيق", false); b2.setOnClickListener(v -> openAppDetails()); bc.addView(b2);
        root.addView(bc);
        buildKeepCheck();

        root.addView(section("إشعار في شريط الإشعارات"));
        LinearLayout shc = card();
        Switch ssw = new Switch(this);
        ssw.setText("خلّي نور الجنيدي في الشريط"); ssw.setTextColor(TXT); ssw.setTextSize(15); ssw.setTypeface(Fonts.get(this, 0));
        ssw.setChecked(Prefs.shadeOn(this)); shc.addView(ssw);
        TextView shd = text("إشعار واحد هادي من غير صوت: الصلاة الجاية وفاضل قد إيه، ومعاه زراير سريعة للمصحف والأذكار والمواقيت. مغلق افتراضياً، ولو قفلته بيختفي خالص.", 12, SUB, false);
        shd.setPadding(0, dp(6), 0, dp(10)); shd.setLineSpacing(0, 1.3f); shc.addView(shd);
        Button nst = button("إشعارات التطبيق", false); shc.addView(nst);
        nst.setOnClickListener(v -> openNotifSettings());
        ssw.setOnCheckedChangeListener((b, on) -> {
            Prefs.setShadeOn(this, on);
            if (on) { askNotif(); UnlockService.start(this); }
            else if (!Prefs.needService(this)) UnlockService.stop(this);
            else UnlockService.start(this);
        });
        root.addView(shc);

        Button now = button("طبّق الآن", true); now.setTextSize(16);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)); bl.topMargin = dp(22);
        root.addView(now, bl);
        now.setOnClickListener(v -> applyNow(curContent));

        TextView note = text("نص القرآن الكريم برسم المصحف العثماني، والتفسير الميسر من مجمع الملك فهد، والأذكار من حصن المسلم. التفاصيل في تبويب «عن».", 11, SUB, false);
        note.setPadding(0, dp(18), 0, 0); root.addView(note);

        buildThemes(); buildSources(); buildFonts(); buildTargets(); buildIntervals(); buildUnlock();
        refreshPreview(null);

        // متابعة الصلوات: اختيارية بالكامل، ومفيش أي أثر لها قبل ما المستخدم يفعّلها من هنا
        root.addView(section("متابعة الصلوات"));
        LinearLayout slc = card();
        Switch slSw = new Switch(this); slSw.setText("فعّل متابعة الصلوات"); slSw.setTextColor(TXT); slSw.setTextSize(15);
        slSw.setTypeface(Fonts.get(this, 0)); slSw.setChecked(SalahLog.on(this));
        slc.addView(slSw);
        TextView slD = text("تسجيل الخمس صلوات والسلسلة والقضاء، على موبايلك بس من غير إنترنت. اختيارية: وهي مقفولة مفيش تسجيل ولا إشعارات ولا صلاحيات، ونور بيفضل زي ما هو. لو قفلتها بعدين بياناتك بتفضل محفوظة.", 12, SUB, false);
        slD.setLineSpacing(0, 1.3f); slD.setPadding(0, dp(8), 0, dp(10)); slc.addView(slD);
        Button slOpen = button("افتح صلواتي", false); slc.addView(slOpen);
        slOpen.setOnClickListener(v -> { if (!SalahLog.on(this)) SalahLog.setOn(this, true); goNav(10); });
        slSw.setOnCheckedChangeListener((b, on) -> {
            SalahLog.setOn(this, on);
            if (on) askNotif();
            SalahReminder.schedule(this);
            fillDrawer();
        });
        root.addView(slc);

        // تعلّم الصلاة: النصوص جاهزة للمراجعة، والشاشة مش منشورة للمستخدمين
        root.addView(section("تعلّم الصلاة"));
        LinearLayout lc2 = card();
        lc2.addView(text("نصوص الصلاة والوضوء", 15, TXT, true));
        TextView lcd = text("٢٢ نص بمصادرهم، بانتظار مراجعة شرعية قبل النشر. الشاشة مش ظاهرة للمستخدمين لحد ما المراجعة تخلص.", 12, SUB, false);
        lcd.setLineSpacing(0, 1.3f); lcd.setPadding(0, dp(6), 0, 0); lc2.addView(lcd);
        root.addView(lc2);

        root.addView(section("عن التطبيق"));
        LinearLayout ab = card();
        ab.addView(text("نور الجنيدي  •  الإصدار " + verName(), 15, TXT, true));
        TextView abd = text("تطبيق مجاني بالكامل، من غير حسابات، وبيشتغل من غير إنترنت.", 12, SUB, false);
        abd.setPadding(0, dp(6), 0, dp(12)); ab.addView(abd);
        Button abOpen = button("عن التطبيق والسياسات", false); ab.addView(abOpen);
        abOpen.setOnClickListener(v -> goNav(4));
        Button abSup = button("ادعم التطبيق", false);
        LinearLayout.LayoutParams aslp = new LinearLayout.LayoutParams(-1, dp(46)); aslp.topMargin = dp(8);
        ab.addView(abSup, aslp);
        abSup.setOnClickListener(v -> Support.show(this));
        root.addView(ab);
        return sv;
    }

    void applyNow(final Renderer.Content ct) {
        Toast.makeText(this, "جاري التطبيق...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String msg;
            try { Applier.apply(this, ct); msg = "تم تغيير الخلفية"; }
            catch (Exception e) { msg = "حصل خطأ: " + e.getMessage(); }
            final String m = msg;
            runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
        }).start();
    }

    void updateFavBtn() {
        if (favBtn == null) return;
        if (curContent == null || curContent.ayah == null) { favBtn.setText(""); return; }
        favBtn.setText(Prefs.isFav(this, curContent.ayah.key()) ? "♥ في المفضلة (اضغط للإزالة)" : "♡ أضف الآية للمفضلة");
    }

    void refreshPreview(Renderer.Content fixed) {
        final Renderer.Content ct = fixed != null ? fixed : Applier.content(this);
        curContent = ct; updateFavBtn();
        final Themes.T th = Applier.theme(this);
        new Thread(() -> {
            try {
                Bitmap b = Renderer.render(this, 360, 640, th, ct, System.nanoTime());
                runOnUiThread(() -> preview.setImageBitmap(b));
            } catch (Exception ignored) { }
        }).start();
    }

    void renderThumbs() {
        new Thread(() -> {
            try {
                Bitmap[] th = new Bitmap[Themes.ALL.length];
                Ayat.A a = Ayat.find(this, "112:1"); if (a == null) a = Ayat.all(this).get(0);
                Renderer.Content ct = Applier.of(a);
                for (int i = 0; i < th.length; i++) th[i] = Renderer.render(this, 180, 320, Themes.ALL[i], ct, 7);
                thumbs = th;
                runOnUiThread(this::buildThemes);
            } catch (Exception ignored) { }
        }).start();
    }

    void buildThemes() {
        themeRow.removeAllViews();
        int sel = Prefs.theme(this);
        for (int i = -2; i < Themes.ALL.length; i++) {
            final int idx = i; boolean on = i == sel;
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(6), dp(6), dp(6), dp(6));
            cell.setBackground(round(on ? CARD : 0x00000000, 16, on ? 2 : 0, ACC));
            ImageView iv = new ImageView(this); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); clip(iv, 12);
            if (i < 0) {
                iv.setBackground(round(dark ? 0xFF123024 : 0xFFE4F4EC, 12, 0, 0));
                TextView ic = text(i == -2 ? "🕒" : "🎲", 26, TXT, false); ic.setGravity(Gravity.CENTER);
                FrameLayout fl = new FrameLayout(this); fl.addView(iv); fl.addView(ic, new FrameLayout.LayoutParams(-1, -1));
                cell.addView(fl, new LinearLayout.LayoutParams(dp(72), dp(128)));
            } else {
                if (thumbs != null && thumbs[i] != null) iv.setImageBitmap(thumbs[i]); else iv.setBackgroundColor(Themes.ALL[i].top);
                cell.addView(iv, new LinearLayout.LayoutParams(dp(72), dp(128)));
            }
            String name = i == -2 ? "حسب الوقت" : i == -1 ? "عشوائي" : Themes.ALL[i].name;
            TextView lbl = text(name, 12, TXT, on); lbl.setGravity(Gravity.CENTER); lbl.setPadding(0, dp(4), 0, 0);
            cell.addView(lbl);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(86), ViewGroup.LayoutParams.WRAP_CONTENT); lp.setMarginEnd(dp(6));
            themeRow.addView(cell, lp);
            cell.setOnClickListener(v -> {
                Prefs.setTheme(this, idx);
                if (Prefs.photoOn(this)) { Prefs.setPhotoOn(this, false); photoSw.setChecked(false); }
                pageAyah = pageAdhkar = pageAbout = null; ACC = accent(); buildThemes(); buildSources(); buildFonts(); buildTargets(); buildIntervals(); buildUnlock(); refreshPreview(curContent);
                showTabBarOnly();
            });
        }
    }

    void showTabBarOnly() { navHighlight(curTab); }

    void buildSources() {
        chips(srcRow, Prefs.SOURCES, Prefs.source(this), i -> { Prefs.setSource(this, i); buildSources(); refreshPreview(null); });
        srcArea.removeAllViews();
        int src = Prefs.source(this);
        if (src == 0) {
            LinearLayout pr = new LinearLayout(this);
            chips(pr, Prefs.POOLS, Prefs.poolMode(this), i -> { Prefs.setPoolMode(this, i); buildSources(); refreshPreview(null); });
            srcArea.addView(pr);
            int pm = Prefs.poolMode(this);
            if (pm == 0) {
                HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
                LinearLayout row = new LinearLayout(this); hs.addView(row);
                String cur = Prefs.category(this);
                addCatChip(row, "الكل", "", cur.isEmpty());
                for (String c : Ayat.CATS) addCatChip(row, c, c, c.equals(cur));
                LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2); hl.topMargin = dp(12);
                srcArea.addView(hs, hl);
            } else if (pm == 1) {
                TextView t1 = text("كل آيات المصحف (٦٢٣٦ آية، رواية حفص). الآيات الطويلة بتتقسم لأجزاء بتظهر كل مرة جزء (مثلاً ٢/٥) عشان تفضل واضحة.", 12, SUB, false);
                t1.setPadding(0, dp(10), 0, 0); srcArea.addView(t1);
            } else {
                String[] opts; int sel = Prefs.poolValue(this);
                if (pm == 2) opts = Ayat.surahNames(this); else { opts = new String[30]; for (int k = 0; k < 30; k++) opts[k] = "الجزء " + (k + 1); }
                int cur2 = Math.max(1, Math.min(opts.length, sel));
                Button pb = button((pm == 2 ? "سورة " : "") + opts[cur2 - 1] + "  ▾", false);
                final String[] fo = opts; final int pmf = pm;
                pb.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(pmf == 2 ? "اختار السورة" : "اختار الجزء").setItems(fo, (d, w) -> {
                    Prefs.setPoolValue(this, w + 1); buildSources(); refreshPreview(null);
                }).show());
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(48)); bl.topMargin = dp(12);
                srcArea.addView(pb, bl);
            }
        } else if (src == 1) {
            int n = Prefs.favorites(this).size();
            srcArea.addView(text(n == 0 ? "ما فيش مفضلة لسه. اضغط ♡ تحت المعاينة أو من تبويب الآيات." : "بيختار من مفضلتك (" + n + " آية).", 12, SUB, false));
        } else {
            final EditText et = new EditText(this);
            et.setText(Prefs.customText(this)); et.setHint("اكتب دعاءك أو نصك هنا");
            et.setHintTextColor(SUB); et.setTextColor(TXT); et.setTextSize(15); et.setTypeface(Fonts.get(this, 0));
            et.setMinLines(3); et.setGravity(Gravity.TOP | Gravity.RIGHT); et.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            et.setPadding(dp(14), dp(12), dp(14), dp(12)); et.setBackground(round(CARD, 14, 0, 0));
            et.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable e) { Prefs.setCustomText(MainActivity.this, e.toString()); }
            });
            srcArea.addView(et);
            Button pv = button("معاينة", false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)); lp.topMargin = dp(8);
            srcArea.addView(pv, lp);
            pv.setOnClickListener(v -> {
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                imm.hideSoftInputFromWindow(et.getWindowToken(), 0);
                refreshPreview(null);
            });
        }
    }

    void addCatChip(LinearLayout row, String label, final String val, boolean on) {
        TextView t = text(label, 13, on ? Color.WHITE : TXT, on);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(16), 0, dp(16), 0);
        t.setBackground(round(on ? ACC : CARD, 14, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)); lp.setMarginEnd(dp(8));
        row.addView(t, lp);
        t.setOnClickListener(v -> { Prefs.setCategory(this, val); buildSources(); refreshPreview(null); });
    }

    void buildFonts() { chips(fontRow, Fonts.NAMES, Prefs.font(this), i -> { Prefs.setFont(this, i); buildFonts(); refreshPreview(curContent); }); }
    void buildTargets() { chips(targetRow, Prefs.TARGETS, Prefs.target(this), i -> { Prefs.setTarget(this, i); buildTargets(); }); }
    void buildIntervals() {
        chips(intervalRow, Prefs.INTERVALS, Prefs.interval(this), i -> { Prefs.setInterval(this, i); buildIntervals(); if (Prefs.auto(this)) schedule(); });
    }
    void buildUnlock() {
        chips(unlockEvRow, Prefs.UNLOCK_EVENTS, Prefs.unlockEvent(this), i -> { Prefs.setUnlockEvent(this, i); buildUnlock(); });
        chips(unlockGapRow, Prefs.GAPS, Prefs.unlockGap(this), i -> { Prefs.setUnlockGap(this, i); buildUnlock(); });
    }

    void schedule() {
        if (!Prefs.auto(this)) { Scheduler.cancel(this); return; }
        Scheduler.schedule(this);
        Toast.makeText(this, "التغيير التلقائي: كل " + Prefs.INTERVALS[Prefs.interval(this)], Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- photo

    void pickPhoto() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
        try { startActivityForResult(Intent.createChooser(i, "اختار صورة"), 11); }
        catch (Exception e) { Toast.makeText(this, "مفيش تطبيق معرض متاح", Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 13 && res == RESULT_OK && data != null && data.getData() != null) {
            final Uri au = data.getData();
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(au); FileOutputStream out = new FileOutputStream(Speaker.customFile(this))) {
                    byte[] buf = new byte[16384]; int n; long tot = 0;
                    while ((n = in.read(buf)) > 0 && tot < 10_000_000) { out.write(buf, 0, n); tot += n; }
                    runOnUiThread(() -> Toast.makeText(this, "تمام، هيتسمع تسجيلك مع كل فتح", Toast.LENGTH_LONG).show());
                } catch (Exception e) { runOnUiThread(() -> Toast.makeText(this, "تعذّر حفظ الملف", Toast.LENGTH_LONG).show()); }
            }).start();
            return;
        }
        if (req == 12 && res == RESULT_OK && data != null && data.getData() != null) {
            final Uri au = data.getData();
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(au); FileOutputStream out = new FileOutputStream(PPrefs.customFile(this))) {
                    byte[] buf = new byte[16384]; int n; long tot = 0;
                    while ((n = in.read(buf)) > 0 && tot < 30_000_000) { out.write(buf, 0, n); tot += n; }
                    String nm = "ملفي"; android.database.Cursor cu = getContentResolver().query(au, null, null, null, null);
                    if (cu != null) { int ix = cu.getColumnIndex("_display_name"); if (cu.moveToFirst() && ix >= 0) nm = cu.getString(ix); cu.close(); }
                    PPrefs.setCustomName(this, nm);
                    runOnUiThread(() -> { Toast.makeText(this, "تم حفظ الملف. اختاره من «تغيير» (ملف صوت من عندي)", Toast.LENGTH_LONG).show(); if (prayerPage != null) prayerPage.rebuild(); });
                } catch (Exception e) { runOnUiThread(() -> Toast.makeText(this, "تعذّر نسخ الملف", Toast.LENGTH_LONG).show()); }
            }).start();
            return;
        }
        if (req != 11 || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri u = data.getData();
        new Thread(() -> {
            boolean ok = false;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
                int sample = 1; while (Math.max(o.outWidth, o.outHeight) / sample > 2000) sample *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = sample;
                Bitmap b;
                try (InputStream in = getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o2); }
                if (b != null) {
                    try (FileOutputStream fo = new FileOutputStream(Renderer.photoFile(this))) { b.compress(Bitmap.CompressFormat.JPEG, 90, fo); }
                    b.recycle(); ok = true;
                }
            } catch (Exception ignored) { }
            final boolean fin = ok;
            runOnUiThread(() -> {
                if (fin) { Prefs.setPhotoOn(this, true); photoSw.setChecked(true); refreshPreview(curContent); }
                else Toast.makeText(this, "ما قدرتش أقرأ الصورة", Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    // ---------------------------------------------------------------- page 1: ayat

    View buildAyahPage() {
        LinearLayout root = new LinearLayout(this);
        ScrollView sv = scroll(root);
        root.addView(text("آية اليوم", 24, TXT, true));
        TextView sub = text("آية جديدة كل يوم مع تفسيرها الميسر", 13, SUB, false); sub.setPadding(0, dp(4), 0, dp(14)); root.addView(sub);
        root.addView(ayahCard(Ayat.ofDay(this), true));
        TextView w = text("ضيف ويدجت «آية اليوم» من شاشة الويدجتس في الموبايل.", 12, SUB, false); w.setPadding(0, dp(8), 0, 0); root.addView(w);

        LinearLayout mush = card();
        final int lp0 = MushafData.lastPage(this);
        mush.addView(text("المصحف", 18, TXT, true));
        TextView msub = text(lp0 > 0 ? "كمّل من صفحة " + MushafData.ar(lp0) : "٦٠٤ صفحات، تفسير، علامات، وختمة", 13, SUB, false);
        msub.setPadding(0, dp(4), 0, dp(10)); mush.addView(msub);
        TextView mbtn = text(lp0 > 0 ? "كمّل القراءة" : "افتح المصحف", 14, Color.WHITE, true);
        mbtn.setGravity(Gravity.CENTER); mbtn.setBackground(round(ACC, 14, 0, 0));
        mush.addView(mbtn, new LinearLayout.LayoutParams(-1, dp(42)));
        mush.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, MushafActivity.class)));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2); mlp.bottomMargin = dp(12); root.addView(mush, mlp);

        List<String> favs = new ArrayList<>(Prefs.favorites(this));
        if (!favs.isEmpty()) {
            root.addView(section("مفضلتي (" + favs.size() + ")"));
            for (String k : favs) { Ayat.A a = Ayat.find(this, k); if (a != null) { View v = ayahCard(a, false); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10); root.addView(v, lp); } }
        }

        if (favs.isEmpty()) {
            root.addView(section("مفضلتي"));
            LinearLayout fe = card();
            fe.addView(text("لسه مفيش آيات محفوظة", 14, TXT, true));
            TextView fd = text("اضغط على النجمة في أي آية تحت، وهتلاقيها هنا في أي وقت.", 12, SUB, false);
            fd.setPadding(0, dp(6), 0, 0); fd.setLineSpacing(0, 1.3f);
            fe.addView(fd);
            root.addView(fe);
        }

        root.addView(section("تصفّح حسب الموضوع"));
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this); hs.addView(row); root.addView(hs);
        addBrowseChip(row, "الكل", "");
        for (String c : Ayat.CATS) addBrowseChip(row, c, c);
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(0, dp(12), 0, 0);
        for (Ayat.A a : Ayat.byCategory(this, browseCat)) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10); list.addView(ayahCard(a, false), lp); }
        root.addView(list);
        TextView src = text("نص القرآن الكريم برسم المصحف العثماني، والتفسير الميسر من مجمع الملك فهد لطباعة المصحف الشريف. الآيات متقسّمة حسب المواضيع.", 11, SUB, false);
        src.setPadding(0, dp(14), 0, 0); root.addView(src);
        return sv;
    }

    void addBrowseChip(LinearLayout row, String label, final String val) {
        boolean on = val.equals(browseCat);
        TextView t = text(label, 13, on ? Color.WHITE : TXT, on);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(16), 0, dp(16), 0); t.setBackground(round(on ? ACC : CARD, 14, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)); lp.setMarginEnd(dp(8));
        row.addView(t, lp);
        t.setOnClickListener(v -> { browseCat = val; showTab(1); });
    }

    View ayahCard(final Ayat.A a, boolean expanded) {
        LinearLayout c = card();
        TextView t = text(a.t, 19, TXT, false); t.setLineSpacing(0, 1.4f); t.setGravity(Gravity.CENTER); c.addView(t);
        TextView r = text(a.ref(), 12, ACC, true); r.setGravity(Gravity.CENTER); r.setPadding(0, dp(8), 0, dp(4)); c.addView(r);
        final LinearLayout tafsir = new LinearLayout(this); tafsir.setOrientation(LinearLayout.VERTICAL);
        tafsir.setVisibility(expanded ? View.VISIBLE : View.GONE);
        TextView th = text("التفسير الميسر", 12, SUB, true); th.setPadding(0, dp(6), 0, dp(4)); tafsir.addView(th);
        TextView tt = text(a.m, 14, TXT, false); tt.setLineSpacing(0, 1.3f); tafsir.addView(tt);
        c.addView(tafsir);
        LinearLayout acts = new LinearLayout(this); acts.setPadding(0, dp(10), 0, 0);
        final TextView fav = text(Prefs.isFav(this, a.key()) ? "♥ مفضلة" : "♡ مفضلة", 13, ACC, true);
        fav.setGravity(Gravity.CENTER);
        fav.setOnClickListener(v -> {
            boolean had = Prefs.isFav(this, a.key());
            Prefs.setFav(this, a.key(), !had);
            showTab(1);
            if (had) Undo.show(this, rootFrame, "اتشالت من المفضلة",
                    () -> { Prefs.setFav(this, a.key(), true); showTab(1); });
        });
        TextView tf = text("التفسير", 13, ACC, true); tf.setGravity(Gravity.CENTER);
        tf.setOnClickListener(v -> tafsir.setVisibility(tafsir.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        TextView wp = text("خلفية", 13, ACC, true); wp.setGravity(Gravity.CENTER);
        wp.setOnClickListener(v -> applyNow(Applier.of(a)));
        acts.addView(fav, new LinearLayout.LayoutParams(0, dp(36), 1f));
        acts.addView(tf, new LinearLayout.LayoutParams(0, dp(36), 1f));
        acts.addView(wp, new LinearLayout.LayoutParams(0, dp(36), 1f));
        c.addView(acts);
        return c;
    }

    // ---------------------------------------------------------------- drawer
    NavDrawer navDrawer;

    final NavDrawer.Host navHost = new NavDrawer.Host() {
        @Override public boolean dark() { return dark; }
        @Override public int txt() { return TXT; }
        @Override public int sub() { return SUB; }
        @Override public int card() { return CARD; }
        @Override public int accent() { return ACC; }
        @Override public void nav(int tab) { goNav(tab); }
        @Override public void page(int p) { openMushafPage(p); }
        @Override public void theme(int t) { setUiTheme(t); }
        @Override public void readerTool(int tool) { }
        @Override public boolean reader() { return false; }
        @Override public int tab() { return navSel; }
    };

    void buildDrawer() {
        try {
            navDrawer = new NavDrawer(this, rootFrame, navHost);
        } catch (Throwable t) {
            Crash.save(this, t); // لو الدراور وقع، التطبيق يفتح عادي
        }
    }

    void fillDrawer() { if (navDrawer != null) navDrawer.refresh(); }
    void openDrawer() { if (navDrawer != null) navDrawer.open(); }
    void closeDrawer() { if (navDrawer != null) navDrawer.close(); }

    void openMushafPage(int page) {
        closeDrawer();
        navSel = 100;
        fillDrawer();
        Intent i = new Intent(this, MushafActivity.class);
        i.putExtra("page", Math.max(1, page));
        startActivity(i);
    }

    /** مبدّل المظهر: بيحكم التطبيق كله والقارئ كمان. «سيبيا» اللي المستخدم مختارها بنفسه بتفضل زي ما هي. */
    void setUiTheme(int t) {
        try {
            Prefs.setUiTheme(this, t);
            int m = MushafData.sp(this).getInt("mode", -1);
            if (t == Prefs.UI_LIGHT) MushafData.sp(this).edit().putInt("mode", 0).apply();
            else if (t == Prefs.UI_DARK) MushafData.sp(this).edit().putInt("mode", 1).apply();
            else if (m == 0 || m == 1) MushafData.sp(this).edit().putInt("mode", -1).apply();
        } catch (Throwable ignored) { }
        recreate();
    }

    void goNav(int tab) {
        if (tab == 7) { Support.show(this); fillDrawer(); return; }
        if (tab == 100) { navSel = 100; startActivity(new Intent(MainActivity.this, MushafActivity.class)); fillDrawer(); }
        else { navSel = tab; showTab(tab); }
    }
    void navHighlight(int tab) { navSel = tab; fillDrawer(); }

    @Override public void onBackPressed() {
        if (navDrawer != null && navDrawer.isOpen()) {
            if (navDrawer.isIndexShown()) navDrawer.hideIndex(); else navDrawer.close();
            return;
        }
        if (curTab != 0) { goNav(0); return; }
        super.onBackPressed();
    }

    // ---------------------------------------------------------------- khatma page
    View buildKhatmaPage() {
        LinearLayout root = new LinearLayout(this);
        ScrollView sv = scroll(root);
        root.addView(text("الختمة", 24, TXT, true));
        final int total = MushafData.pages();
        final int done = Khatma.done(this);
        if (Khatma.end(this) == 0) {
            TextView sub = text("اختار مدة، والتطبيق هيقسّم لك الورد على الأيام. مفيش سلاسل ولا لوم لو فاتك يوم.", 13, SUB, false);
            sub.setLineSpacing(0, 1.3f); sub.setPadding(0, dp(4), 0, dp(4)); root.addView(sub);
            root.addView(section("اختار المدة"));
            LinearLayout row = new LinearLayout(this);
            for (final int d : new int[]{30, 60, 90}) {
                TextView c = text(MushafData.ar(d) + " يوم", 14, ACC, true);
                c.setGravity(Gravity.CENTER); c.setBackground(round(CARD, 18, 1, dark ? 0xFF123024 : 0xFFD3E9DF));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f); lp.setMarginEnd(dp(8));
                row.addView(c, lp);
                c.setOnClickListener(v -> { Khatma.start(this, d); showTab(5); });
            }
            root.addView(row);
            TextView byDate = text("أو حدّد يوم تخلّص فيه", 13, ACC, true);
            byDate.setGravity(Gravity.CENTER); byDate.setPadding(0, dp(18), 0, dp(4));
            byDate.setOnClickListener(v -> {
                Calendar k = Calendar.getInstance(); k.add(Calendar.DAY_OF_YEAR, 30);
                new DatePickerDialog(this, (dp1, y, mo, da) -> {
                    Calendar e = Calendar.getInstance(); e.set(y, mo, da, 23, 59);
                    long days = Math.max(1, (e.getTimeInMillis() - System.currentTimeMillis()) / 86400000L);
                    Khatma.start(this, (int) days); showTab(5);
                }, k.get(Calendar.YEAR), k.get(Calendar.MONTH), k.get(Calendar.DAY_OF_MONTH)).show();
            });
            root.addView(byDate);
        } else {
            boolean fin = done >= total;
            int days = Khatma.daysLeft(this), portion = Khatma.portion(this);
            TextView sub = text(fin ? "ربنا يتقبّل." : "خطة هادية، من غير ضغط.", 13, SUB, false);
            sub.setPadding(0, dp(4), 0, dp(10)); root.addView(sub);

            LinearLayout c = card();
            c.addView(text(fin ? "خلّصت الختمة" : "باقي " + MushafData.ar(total - done) + " صفحة في " + MushafData.ar(days) + " يوم", 16, TXT, true));
            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(total); pb.setProgress(done); pb.setProgressTintList(ColorStateList.valueOf(ACC));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, dp(12)); plp.topMargin = dp(14); c.addView(pb, plp);
            TextView pc = text("خلصت " + MushafData.ar(done) + " من " + MushafData.ar(total) + " صفحة", 12, SUB, false);
            pc.setPadding(0, dp(8), 0, 0); c.addView(pc);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2); clp.bottomMargin = dp(12); root.addView(c, clp);

            if (!fin) {
                LinearLayout t = card();
                t.addView(text("ورد النهاردة", 15, TXT, true));
                TextView q = text(MushafData.ar(portion) + " صفحة، من صفحة " + MushafData.ar(done + 1) + " لصفحة " + MushafData.ar(Math.min(total, done + portion)), 14, SUB, false);
                q.setPadding(0, dp(6), 0, dp(12)); t.addView(q);
                boolean marked = Khatma.markedToday(this);
                Button b = button(marked ? "خلصت ورد النهاردة ✔" : "خلصت ورد النهاردة", true);
                b.setEnabled(!marked);
                t.addView(b, new LinearLayout.LayoutParams(-1, dp(46)));
                b.setOnClickListener(v -> { Khatma.markDone(this, Khatma.portion(this)); showTab(5); });
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2); tlp.bottomMargin = dp(12); root.addView(t, tlp);
                Button open = button("افتح المصحف واقرأ", false);
                root.addView(open, new LinearLayout.LayoutParams(-1, dp(46)));
                open.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, MushafActivity.class)));
            }

            root.addView(section("تنبيه هادي"));
            LinearLayout rc = card();
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            final Switch sw = new Switch(this); sw.setText("فكّرني كل يوم"); sw.setTextColor(TXT); sw.setTextSize(14); sw.setTypeface(Fonts.get(this, 0));
            sw.setChecked(Khatma.remind(this));
            row.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final Button tb = button(fmt(Khatma.remindMin(this)), false); tb.setMinWidth(dp(86));
            row.addView(tb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));
            sw.setOnCheckedChangeListener((b, on) -> { Khatma.setRemind(this, on); if (on) askNotif(); });
            tb.setOnClickListener(v -> {
                int m = Khatma.remindMin(this);
                new TimePickerDialog(this, (tp, h, mi) -> {
                    Khatma.setRemindMin(this, h * 60 + mi);
                    tb.setText(fmt(h * 60 + mi));
                }, m / 60, m % 60, false).show();
            });
            rc.addView(row);
            TextView note = text("تنبيه واحد بس في الوقت اللي تختاره، وبيقف لوحده أول ما تعلّم ورد النهاردة.", 11, SUB, false);
            note.setPadding(0, dp(8), 0, 0); note.setLineSpacing(0, 1.25f); rc.addView(note);
            root.addView(rc);

            TextView re = text("ابدأ ختمة جديدة", 13, SUB, true);
            re.setGravity(Gravity.CENTER); re.setPadding(0, dp(18), 0, 0);
            re.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("نبدأ ختمة جديدة من الأول؟")
                .setPositiveButton("أيوة", (d2, w2) -> { Khatma.clear(this); showTab(5); }).setNegativeButton("لأ", null).show());
            root.addView(re);
        }
        return sv;
    }

    // ---------------------------------------------------------------- page 2: adhkar

    View buildAdhkarPage() {
        return new AdhkarPage(this).build();
    }

    View reminderRow(String label, final boolean morning) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, dp(10), 0, 0);
        final Switch sw = new Switch(this); sw.setText(label); sw.setTextColor(TXT); sw.setTextSize(14); sw.setTypeface(Fonts.get(this, 0));
        sw.setChecked(morning ? Prefs.morningOn(this) : Prefs.eveningOn(this));
        row.addView(sw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int mins = morning ? Prefs.morningTime(this) : Prefs.eveningTime(this);
        final Button tb = button(fmt(mins), false); tb.setMinWidth(dp(86));
        row.addView(tb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));
        sw.setOnCheckedChangeListener((b, on) -> {
            if (morning) Prefs.setMorningOn(this, on); else Prefs.setEveningOn(this, on);
            if (on) askNotif();
            Notifier.schedule(this);
        });
        tb.setOnClickListener(v -> {
            int m = morning ? Prefs.morningTime(this) : Prefs.eveningTime(this);
            new TimePickerDialog(this, (tp, h, mi) -> {
                if (morning) Prefs.setMorningTime(this, h * 60 + mi); else Prefs.setEveningTime(this, h * 60 + mi);
                tb.setText(fmt(h * 60 + mi)); Notifier.schedule(this);
            }, m / 60, m % 60, false).show();
        });
        return row;
    }

    String fmt(int m) {
        int h = m / 60, mi = m % 60; String ap = h >= 12 ? "م" : "ص"; int h12 = h % 12 == 0 ? 12 : h % 12;
        return h12 + ":" + (mi < 10 ? "0" : "") + mi + " " + ap;
    }

    void askNotif() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
    }

    // ---------------------------------------------------------------- keep it running

    LinearLayout keepCheck;

    /** The one-time checklist for background reliability, with a one-tap button per line. */
    void buildKeepCheck() {
        if (keepCheck == null) return;
        keepCheck.removeAllViews();
        keepCheck.addView(text("لازم يكون:", 13, TXT, true));
        checkRowIn(keepCheck, "الإشعارات مسموحة", notifOk(), "اسمح", () -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 8);
            else openAppDetails();
        });
        checkRowIn(keepCheck, "تنبيه الصلاة في وقته بالظبط", PrayerManager.canExact(this), "اسمح", this::askExactAlarm);
        checkRowIn(keepCheck, "البطارية: بدون قيود", ignoring(), "اسمح", this::requestExemption);
        if (Prefs.needService(this)) {
            boolean alive = UnlockService.running;
            checkRowIn(keepCheck, alive ? "الخدمة شغّالة" : "الخدمة واقفة", alive, "شغّلها", () -> UnlockService.start(this));
        }
        infoRow(keepCheck, "التشغيل التلقائي", "التطبيق مش هيشتغل لوحده بعد إعادة التشغيل لو ده مقفول.", "افتح", this::openAutostart);
        infoRow(keepCheck, "النشاط في الخلفية", "عشان الموبايل ما يقفلش التطبيق وهو شغّال.", "افتح", this::openBatteryActivity);
    }

    void checkRowIn(LinearLayout parent, String label, boolean ok, String btn, Runnable act) {
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(4), 0, dp(4));
        r.addView(text((ok ? "✓  " : "⚠  ") + label, 13, ok ? SUB : 0xFFC77A1E, false), new LinearLayout.LayoutParams(0, -2, 1f));
        if (!ok && act != null) {
            Button b = button(btn, true); b.setTextSize(12); b.setMinHeight(dp(36)); b.setOnClickListener(v -> act.run());
            r.addView(b, new LinearLayout.LayoutParams(-2, dp(38)));
        }
        parent.addView(r);
    }

    /** A line we cannot check from inside the app: it only offers the way in. */
    void infoRow(LinearLayout parent, String label, String desc, String btn, Runnable act) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.VERTICAL); r.setPadding(0, dp(10), 0, dp(2));
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("•  " + label, 13, TXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        Button b = button(btn, false); b.setTextSize(12); b.setMinHeight(dp(36)); b.setOnClickListener(v -> act.run());
        top.addView(b, new LinearLayout.LayoutParams(-2, dp(38)));
        r.addView(top);
        TextView d = text(desc, 11, SUB, false); d.setLineSpacing(0, 1.25f); r.addView(d);
        parent.addView(r);
    }

    void askExactAlarm() {
        if (Build.VERSION.SDK_INT >= 31) {
            try { startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))); return; }
            catch (Exception ignored) { }
        }
        openAppDetails();
    }

    boolean tryComponents(String[][] list) {
        for (String[] p : list) {
            try {
                Intent i = new Intent().setComponent(new ComponentName(p[0], p[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return true;
            } catch (Throwable ignored) { }
        }
        return false;
    }

    /** Best effort: the autostart screen of the phone maker. Falls back to the app info page. */
    void openAutostart() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase();
        String[][] oplus = {
            {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
            {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
            {"com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"},
            {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"},
            {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
        };
        String[][] xiaomi = {{"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"}};
        String[][] vivo = {
            {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
            {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
        };
        String[][] huawei = {
            {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
        };
        String[][] samsung = {{"com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"}};
        String[][] list;
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus") || m.contains("oplus")) list = oplus;
        else if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) list = xiaomi;
        else if (m.contains("vivo") || m.contains("iqoo")) list = vivo;
        else if (m.contains("huawei") || m.contains("honor")) list = huawei;
        else if (m.contains("samsung")) list = samsung;
        else list = new String[0][];
        if (!tryComponents(list)) openAppDetails();
    }

    /** Best effort: the battery / background-activity screen for this app. Falls back to app info. */
    void openBatteryActivity() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase();
        String[][] oplus = {
            {"com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"},
            {"com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"},
            {"com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerConsumptionActivity"},
        };
        String[][] xiaomi = {{"com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"}};
        String[][] other = {{"com.android.settings", "com.android.settings.Settings$AppBatteryUsageActivity"}};
        String[][] list;
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus") || m.contains("oplus")) list = oplus;
        else if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) list = xiaomi;
        else list = other;
        if (tryComponents(list)) return;
        openAppDetails();
    }

    // ---------------------------------------------------------------- battery

    boolean ignoring() { return ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName()); }

    void updateBattery() {
        if (batteryStatus == null) return;
        boolean ok = ignoring();
        batteryStatus.setText(ok ? "✓ التطبيق مسموح له يشتغل في الخلفية" : "⚠ الموبايل ممكن يقفل التطبيق في الخلفية");
        batteryStatus.setTextColor(ok ? 0xFF0B7A48 : 0xFFC77A1E);
    }

    String brandHint() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase();
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco"))
            return "شاومي: فعّل «التشغيل التلقائي» للتطبيق، وبعدها من «توفير البطارية» اختار للتطبيق «بدون قيود».";
        if (m.contains("samsung")) return "سامسونج: الإعدادات > البطارية > حدود استخدام الخلفية > «التطبيقات التي لا تنام أبداً» وضيف التطبيق.";
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus") || m.contains("oplus"))
            return "أوبو وريلمي: من «إعدادات التطبيق» ادخل «استهلاك الطاقة» واختار «اسمح بالنشاط في الخلفية»، وبعدها من «إدارة التشغيل التلقائي» فعّل التطبيق. ده اللي بيخلي الأذان يشتغل والتطبيق مسحوب من المفتوحة.";
        if (m.contains("vivo") || m.contains("iqoo")) return "فيفو: فعّل «التشغيل التلقائي» و«استهلاك عالي للطاقة في الخلفية» للتطبيق.";
        if (m.contains("huawei") || m.contains("honor")) return "هواوي/هونر: إدارة التشغيل > التطبيق > إدارة يدوية، وفعّل التشغيل التلقائي والخلفية.";
        return "لو الخلفية بتتوقف: من إعدادات الموبايل خلّي بطارية التطبيق «بدون قيود» وفعّل التشغيل التلقائي لو موجود.";
    }

    void explainBattery() {
        new AlertDialog.Builder(this).setTitle("عشان الخلفية تتغير فعلاً")
            .setMessage("الموبايل بيقفل التطبيقات في الخلفية فالتغيير التلقائي ممكن يقف. اسمح للتطبيق يشتغل في الخلفية.\n\n" + brandHint())
            .setPositiveButton("افتح الإعدادات", (d, w) -> requestExemption()).setNegativeButton("بعدين", null).show();
    }

    void requestExemption() {
        try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
        catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e2) { openAppDetails(); }
        }
    }

    void openBrandSettings() { openAutostart(); }

    void openAppDetails() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) { }
    }

    /** The system screen where he can see the app's notification categories and let them through. */
    void openNotifSettings() {
        try { startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); }
        catch (Exception e) { openAppDetails(); }
    }

    // ---------------------------------------------------------------- onboarding

    LinearLayout permRows;

    void showOnboarding() {
        onboard = new FrameLayout(this); onboard.setBackgroundColor(BG); onboard.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true); sv.addView(col);
        col.setOrientation(LinearLayout.VERTICAL); col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(24), dp(56), dp(24), dp(28));
        col.addView(text("أهلاً بيك", 34, TXT, true));
        TextView sub = text("كل ده اختياري ومش لازم تسمح بحاجة دلوقتي. التطبيق بيطلب كل إذن لما تفعّل الميزة اللي محتاجاه بس.", 15, SUB, false);
        sub.setLineSpacing(0, 1.3f); sub.setPadding(0, dp(8), 0, dp(20)); col.addView(sub);
        permRows = new LinearLayout(this); permRows.setOrientation(LinearLayout.VERTICAL); col.addView(permRows);
        View sp = new View(this); col.addView(sp, new LinearLayout.LayoutParams(1, 0, 1f));
        Button go = button("تمام", true);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, dp(56)); gl.topMargin = dp(24);
        col.addView(go, gl);
        go.setOnClickListener(v -> {
            PPrefs.setOnboarded(this, true);
            onboard.animate().alpha(0f).setDuration(220).withEndAction(() -> { rootFrame.removeView(onboard); onboard = null; }).start();
        });
        onboard.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        rootFrame.addView(onboard, new FrameLayout.LayoutParams(-1, -1));
        onboard.setAlpha(0f); onboard.animate().alpha(1f).setDuration(260).start();
        refreshPerms();
    }

    boolean notifOk() { return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED; }
    boolean locOk() { return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }

    void refreshPerms() {
        if (permRows == null || onboard == null) return;
        permRows.removeAllViews();
        permRow("🔔", "الإشعارات", "للأذكار وتنبيهات الصلاة", notifOk(), () -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 8);
        });
        permRow("⏰", "تنبيه الصلاة في وقته", "عشان تنبيه الصلاة يجي في وقته بالظبط", PrayerManager.canExact(this), () -> {
            if (Build.VERSION.SDK_INT >= 31) try { startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { openAppDetails(); }
        });
        permRow("📍", "الموقع", "لحساب مواقيت الصلاة والقبلة (أو اختار مدينة يدوي)", locOk(), () -> requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 8));
        permRow("🔋", "العمل في الخلفية", "عشان التنبيهات والتغيير التلقائي ما يقفوش", ignoring(), this::explainBattery);
    }

    LinearLayout voiceCheck;

    void checkRow(String label, boolean ok, String btn, Runnable act) {
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(4), 0, dp(4));
        r.addView(text((ok ? "✓  " : "⚠  ") + label, 13, ok ? SUB : 0xFFC77A1E, false), new LinearLayout.LayoutParams(0, -2, 1f));
        if (!ok && act != null) { Button b = button(btn, true); b.setTextSize(12); b.setMinHeight(dp(36)); b.setOnClickListener(v -> act.run()); r.addView(b, new LinearLayout.LayoutParams(-2, dp(38))); }
        voiceCheck.addView(r);
    }

    /** What is needed for the unlock voice, with one-tap fixes. Refreshed on resume. */
    void buildVoiceCheck() {
        if (voiceCheck == null) return;
        voiceCheck.removeAllViews();
        voiceCheck.addView(text("لازم يكون:", 13, TXT, true));
        android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        boolean loud = Prefs.rLoud(this);
        checkRow("الموبايل مش على الصامت أو الاهتزاز", loud || am.getRingerMode() == android.media.AudioManager.RINGER_MODE_NORMAL, "الصوت", () -> { try { startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS)); } catch (Exception e) { openAppDetails(); } });
        boolean dnd = true;
        if (Build.VERSION.SDK_INT >= 23) dnd = ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).getCurrentInterruptionFilter() == android.app.NotificationManager.INTERRUPTION_FILTER_ALL;
        checkRow("وضع عدم الإزعاج مقفول", loud || dnd, "الإعدادات", () -> { try { startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS)); } catch (Exception e) { openAppDetails(); } });
        checkRow("صوت الميديا مرفوع", am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) > 0, "ارفعه", () -> am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI));
        checkRow("الإشعارات مسموحة", notifOk(), "اسمح", this::askNotif);
        checkRow("العرض فوق التطبيقات مسموح", Remembrance.canOverlay(this), "اسمح", this::askOverlay);
        checkRow("التطبيق مسموح له يشتغل في الخلفية", ignoring(), "اسمح", this::explainBattery);
        String lg = Speaker.lastLog(this);
        TextView t = text(lg.isEmpty() ? "لسه مفيش محاولة بعد الفتح." : "آخر محاولة بعد الفتح: " + lg, 12, SUB, false); t.setPadding(0, dp(8), 0, 0); voiceCheck.addView(t);
        tintAll(voiceCheck);
    }

    void permRow(String icon, String title, String desc, boolean ok, Runnable act) {
        LinearLayout c = card(); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL);
        c.addView(text(icon, 26, TXT, false));
        LinearLayout mid = new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setPadding(dp(14), 0, dp(10), 0);
        mid.addView(text(title, 16, TXT, true));
        TextView d = text(desc, 12, SUB, false); d.setPadding(0, dp(2), 0, 0); mid.addView(d);
        c.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
        if (ok) c.addView(text("✓", 22, 0xFF0B7A48, true));
        else { Button b = button("اسمح", true); b.setOnClickListener(v -> act.run()); c.addView(b, new LinearLayout.LayoutParams(dp(84), dp(44))); }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10);
        permRows.addView(c, lp);
    }

    // ---------------------------------------------------------------- remembrance on unlock

    TextView overlayStatus;
    LinearLayout voiceList;

    void buildRemember(LinearLayout root) {
        root.addView(section("تذكرة عند فتح الموبايل"));
        LinearLayout c = card();
        final Switch on = new Switch(this); on.setText("اعرض كارت صغير بعد الفتح"); on.setTextColor(TXT); on.setTextSize(15);
        on.setTypeface(Fonts.get(this, 0)); on.setChecked(Prefs.rOn(this)); c.addView(on);
        TextView d = text("مغلق افتراضياً. كارت هادي بيختفي لوحده، واضغط عليه عشان يتقفل.", 12, SUB, false); d.setPadding(0, dp(4), 0, dp(8)); c.addView(d);
        for (int i = 0; i < Remembrance.TYPES.length; i++) {
            final int bit = 1 << i;
            Switch s = new Switch(this); s.setText(Remembrance.TYPES[i]); s.setTextColor(TXT); s.setTextSize(14); s.setTypeface(Fonts.get(this, 0));
            s.setPadding(dp(14), dp(6), 0, dp(2)); s.setChecked((Prefs.rTypes(this) & bit) != 0);
            s.setOnCheckedChangeListener((b, v) -> {
                int m = Prefs.rTypes(this);
                if (!v && (m & ~bit) == 0) { b.setChecked(true); Toast.makeText(this, "اختار نوع واحد على الأقل", Toast.LENGTH_SHORT).show(); return; }
                Prefs.setRTypes(this, v ? (m | bit) : (m & ~bit));
            });
            c.addView(s);
        }
        c.addView(pickRow("صوت الفتح", Prefs.R_VOICES, Prefs.rVoice(this), i -> { Prefs.setRVoice(this, i); Prefs.setRVar(this, -1); buildVoiceList(); }));
        voiceList = new LinearLayout(this); voiceList.setOrientation(LinearLayout.VERTICAL); voiceList.setPadding(0, dp(2), 0, dp(2));
        c.addView(voiceList); buildVoiceList();
        TextView spd = text("تسجيل قصير بيتسمع مع كل فتح. مبيشتغلش لو الموبايل صامت أو في مكالمة. الكارت بيظهر لوحده بآية أو ذكر.", 12, SUB, false); spd.setPadding(0, dp(6), 0, dp(6)); c.addView(spd);
        final Switch loud = new Switch(this); loud.setText("شغّل الصوت حتى لو الموبايل على الصامت"); loud.setTextColor(TXT); loud.setTextSize(14); loud.setTypeface(Fonts.get(this, 0));
        loud.setPadding(dp(14), dp(10), 0, dp(2)); loud.setChecked(Prefs.rLoud(this)); loud.setOnCheckedChangeListener((b, v) -> { Prefs.setRLoud(this, v); buildVoiceCheck(); }); c.addView(loud);
        voiceCheck = new LinearLayout(this); voiceCheck.setOrientation(LinearLayout.VERTICAL); voiceCheck.setPadding(0, dp(10), 0, 0); c.addView(voiceCheck); buildVoiceCheck();
        Button sb = button("اسمع الصوت دلوقتي", false);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, dp(44)); sl.topMargin = dp(4); c.addView(sb, sl);
        sb.setOnClickListener(v -> Speaker.test(this, m -> {
            if (m.isEmpty()) return;
            new AlertDialog.Builder(this).setTitle("الصوت").setMessage(m)
                .setPositiveButton(Speaker.voiceMissing(this) ? "نزّل الصوت العربي" : "تمام", (dd0, ww0) -> { if (Speaker.voiceMissing(this)) Speaker.openInstall(this); })
                .setNegativeButton("إلغاء", null).show();
        }));
        Button sc = button("تسجيل من عندي", false);
        LinearLayout.LayoutParams scl = new LinearLayout.LayoutParams(-1, dp(44)); scl.topMargin = dp(6); c.addView(sc, scl);
        sc.setOnClickListener(v -> { Intent pi = new Intent(Intent.ACTION_GET_CONTENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(Intent.createChooser(pi, "اختار تسجيل"), 13); } catch (Exception e) { Toast.makeText(this, "مفيش تطبيق ملفات متاح", Toast.LENGTH_SHORT).show(); } });
        if (Speaker.customFile(this).exists()) {
            Button sr = button("التسجيلات الأصلية", false);
            LinearLayout.LayoutParams srl = new LinearLayout.LayoutParams(-1, dp(44)); srl.topMargin = dp(6); c.addView(sr, srl);
            sr.setOnClickListener(v -> { Speaker.removeCustom(this); Toast.makeText(this, "رجعنا للتسجيلات الأصلية", Toast.LENGTH_SHORT).show(); sr.setVisibility(View.GONE); });
        }
        if (Speaker.voiceMissing(this) && !Speaker.promptedOnce(this)) {
            Speaker.setPrompted(this);
            new AlertDialog.Builder(this).setTitle("الصوت العربي")
                .setMessage("عشان الذكر يتقرا بصوت، الموبايل محتاج صوت عربي. تحب تنزّله دلوقتي؟")
                .setPositiveButton("نزّل الصوت", (dd1, ww1) -> Speaker.openInstall(this)).setNegativeButton("بعدين", null).show();
        }
        c.addView(pickRow("كل قد إيه", Prefs.R_GAPS, Prefs.rGap(this), i -> Prefs.setRGap(this, i)));
        c.addView(pickRow("تكرار وانت شغّال على الموبايل", Prefs.R_REPS, Prefs.rRepeat(this), i -> { Prefs.setRRepeat(this, i); if (Prefs.rOn(this)) UnlockService.start(this); }));
        c.addView(pickRow("مدة الظهور", Prefs.R_SECS_L, Prefs.rSecs(this), i -> Prefs.setRSecs(this, i)));
        overlayStatus = text("", 12, SUB, false); overlayStatus.setPadding(0, dp(12), 0, 0); overlayStatus.setLineSpacing(0, 1.25f);
        c.addView(overlayStatus); updateOverlayStatus();
        Button test = button("اعرض كارت دلوقتي", false);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, dp(46)); tl.topMargin = dp(10);
        c.addView(test, tl);
        test.setOnClickListener(v -> { Remembrance.Item it = Remembrance.pick(this); if (it != null && !Remembrance.showOverlay(this, it)) { askNotif(); Remembrance.notifyQuiet(this, it); } });
        on.setOnCheckedChangeListener((b, v) -> {
            Prefs.setROn(this, v);
            if (v) {
                askNotif(); UnlockService.start(this);
                if (!Remembrance.canOverlay(this)) askOverlay();
            } else if (!Prefs.needService(this)) UnlockService.stop(this);
            updateOverlayStatus();
        });
        root.addView(c);
        TextView src = text("المصادر: الأحاديث من الأربعين النووية (رقم الحديث مذكور)، والأذكار والصلاة على النبي من حصن المسلم، والآيات من المصحف الشريف.", 11, SUB, false);
        src.setPadding(dp(4), dp(8), dp(4), 0); src.setLineSpacing(0, 1.25f); root.addView(src);
    }

    void buildVoiceList() {
        if (voiceList == null) return;
        voiceList.removeAllViews();
        int type = Prefs.rVoice(this);
        if (type == 0) return;
        java.util.List<Voices.V> vs = Voices.list(this, type);
        if (vs.isEmpty()) return;
        voiceList.addView(text("اختار التسجيل", 13, SUB, true));
        voiceList.addView(voiceRow("عشوائي: يتغيّر كل مرة", -1, null));
        for (int i = 0; i < vs.size(); i++) voiceList.addView(voiceRow(vs.get(i).title, i, vs.get(i)));
    }

    View voiceRow(final String label, final int idx, final Voices.V v) {
        final boolean on = Prefs.rVar(this) == idx;
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(8), dp(6), dp(8), dp(6));
        row.setBackground(round(on ? (dark ? 0xFF123024 : 0xFFE4F4EC) : 0x00000000, 18, 0, 0));
        if (on) {
            Glyph ck = new Glyph(this, Glyph.CHECK, ACC);
            ck.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(18), dp(18)); cl.setMarginEnd(dp(8));
            row.addView(ck, cl);
        }
        TextView t = text(label, 14, on ? ACC : TXT, on);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (v != null) {
            Glyph play = new Glyph(this, Glyph.PLAY, on ? ACC : SUB);
            play.setOnClickListener(x -> Speaker.preview(this, v.id, m -> { if (m != null && !m.isEmpty()) Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }));
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(40), dp(40)); pl.setMarginStart(dp(8));
            row.addView(play, pl);
        }
        row.setOnClickListener(x -> { Prefs.setRVar(this, idx); buildVoiceList(); });
        return row;
    }

    View pickRow(final String label, final String[] opts, final int cur, final Pick cb) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, dp(10), 0, 0);
        row.addView(text(label, 14, TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        final Button b = button(opts[cur] + " ▾", false); b.setMinWidth(dp(120));
        row.addView(b, new LinearLayout.LayoutParams(-2, dp(42)));
        b.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(label).setItems(opts, (dd, w) -> { cb.on(w); b.setText(opts[w] + " ▾"); }).show());
        return row;
    }

    void updateOverlayStatus() {
        if (overlayStatus == null) return;
        boolean ok = Remembrance.canOverlay(this);
        overlayStatus.setText(ok ? "✓ العرض فوق الشاشة مسموح" : "العرض فوق الشاشة غير مسموح. هيجيلك إشعار هادي بدل الكارت. اضغط هنا لو عايز تسمح.");
        overlayStatus.setTextColor(ok ? 0xFF0B7A48 : SUB);
        overlayStatus.setOnClickListener(ok ? null : v -> askOverlay());
    }

    void askOverlay() {
        new AlertDialog.Builder(this).setTitle("العرض فوق التطبيقات")
            .setMessage("عشان الكارت يظهر فوق الشاشة بعد الفتح محتاج إذن «العرض فوق التطبيقات الأخرى». الإذن بيستخدم للكارت ده بس. لو مش عايز تسمح هيظهر إشعار هادي بدل الكارت.")
            .setPositiveButton("افتح الإعدادات", (dd, w) -> {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { openAppDetails(); }
            }).setNegativeButton("لا، شكراً", null).show();
    }
}
