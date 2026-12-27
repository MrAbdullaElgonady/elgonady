package com.elgonady.ayahwall;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.AlignmentSpan;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.*;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Quran reader. Fixed pages (604), each showing exactly the ayat printed on that page of the Madinah mushaf. Line breaks are NOT the printed ones. */
public class MushafActivity extends Activity {
    int page = 1, sel = -1;
    boolean dark; int BG, TXT, SUB, ACC = 0xFF0B7A48, GOLD;
    Typeface tf, ui; PageView pv; ScrollView sv; TextView title, pageLbl; Glyph star, fsBtn;
    LinearLayout topBar, botBar; TextView fsChip; boolean full;
    PlayerBar pbar; boolean follow = true;
    LinearLayout rootLl; GestureDetector gd;
    static final String[] MODES = {"نهاري", "ليلي", "سيبيا"};

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    int mode() { return MushafData.sp(this).getInt("mode", -1); }
    int fontSize() { return MushafData.sp(this).getInt("size", 24); }
    boolean keepOn() { return MushafData.sp(this).getBoolean("keep", false); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Crash.install(getApplicationContext());
        MushafData.load(this);
        tf = Typeface.createFromAsset(getAssets(), "fonts/amiriquran.ttf");
        ui = Fonts.get(this, 0);
        int m = mode();
        if (m < 0) m = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES ? 1 : 0;
        applyColors(m);
        getWindow().setStatusBarColor(dark ? 0xFF07201A : 0xFF06553A);
        getWindow().setNavigationBarColor(BG);
        int want = getIntent().getIntExtra("page", 0);
        page = want > 0 ? want : (MushafData.lastPage(this) > 0 ? MushafData.lastPage(this) : 1);
        int ayahIdx = getIntent().getIntExtra("ayah", -1);
        if (ayahIdx >= 0) { page = MushafData.pageOf(ayahIdx); sel = ayahIdx; }
        build();
        full = MushafData.sp(this).getBoolean("full", false);
        applyFull();
        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (a == null || e == null) return false;
                float dx = e.getX() - a.getX(), dy = e.getY() - a.getY();
                if (Math.abs(dx) > dp(70) && Math.abs(dx) > Math.abs(dy) * 1.6f) { go(dx > 0 ? page + 1 : page - 1); return true; }
                return false;
            }
        });
        show();
    }

    void applyColors(int m) {
        dark = m == 1;
        BG = m == 1 ? 0xFF061410 : (m == 2 ? 0xFFF1E4C8 : 0xFFF4FBF7);
        TXT = m == 1 ? 0xFFE9F5EF : (m == 2 ? 0xFF3A2A14 : 0xFF0F2A20);
        SUB = m == 1 ? 0xFF9CBBAE : (m == 2 ? 0xFF7A5324 : 0xFF4B6B5E);
        GOLD = m == 1 ? 0xFFE9C46A : 0xFF8A6A1F;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) { if (gd != null) gd.onTouchEvent(ev); return super.dispatchTouchEvent(ev); }

    TextView tv(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(tf, bold ? Typeface.BOLD : Typeface.NORMAL); return t;
    }
    TextView chip(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(ui, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setMinHeight(dp(44)); t.setMinWidth(dp(44));
        return t;
    }
    GradientDrawable pill(int color) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(22)); return g;
    }

    void build() {
        rootLl = new LinearLayout(this); rootLl.setOrientation(LinearLayout.VERTICAL); rootLl.setBackgroundColor(BG); rootLl.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout top = new LinearLayout(this); topBar = top; top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(Header.bg(this, dark ? 0xFF07201A : 0xFF06553A, dark ? 0xFF0E3A2A : 0xFF0B7A48));
        top.setPadding(dp(6), 0, dp(6), 0); top.setElevation(dp(4));
        Glyph menuB = new Glyph(this, Glyph.MENU, Color.WHITE); menuB.setOnClickListener(v -> { if (drawer != null) drawer.open(); else menu(); });
        top.addView(menuB, new LinearLayout.LayoutParams(dp(44), dp(44)));
        title = chip("", 16, Color.WHITE, true); title.setGravity(Gravity.CENTER);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView srch = chip("بحث", 14, Color.WHITE, false);
        srch.setBackground(pill(0x33FFFFFF));
        srch.setPadding(dp(14), dp(6), dp(14), dp(6));
        srch.setOnClickListener(v -> search());
        top.addView(srch, new LinearLayout.LayoutParams(-2, -2));
        TextView helpBtn = chip("؟", 15, Color.WHITE, true);
        helpBtn.setBackground(pill(0x33FFFFFF));
        helpBtn.setOnClickListener(v -> Help.show(this, "المصحف", Help.steps("المصحف")));
        top.addView(helpBtn, new LinearLayout.LayoutParams(-2, -2));
        star = new Glyph(this, Glyph.STAR, Color.WHITE);
        star.setOnClickListener(v -> { boolean on = MushafData.toggleBookmark(this, MushafData.pageFirst[page - 1]); star.setKind(on ? Glyph.STAR_ON : Glyph.STAR); toast(on ? "اتعلّمت الصفحة" : "اتشالت العلامة"); pv.invalidate(); });
        top.addView(star, new LinearLayout.LayoutParams(dp(44), dp(44)));
        fsBtn = new Glyph(this, full ? Glyph.FULL_EXIT : Glyph.FULL, Color.WHITE);
        fsBtn.setOnClickListener(v -> setFull(!full));
        top.addView(fsBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        top.setMinimumHeight(dp(52));
        rootLl.addView(top, new LinearLayout.LayoutParams(-1, -2));

        sv = new ScrollView(this); sv.setFillViewport(true); sv.setVerticalScrollBarEnabled(false);
        pv = new PageView(this); sv.addView(pv, new ViewGroup.LayoutParams(-1, -2));
        rootLl.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        // شريط المشغل: تحت الصفحة وفوق شريط التنقل، فمايغطيش النص
        pbar = new PlayerBar(this, new PlayerBar.Cb() {
            @Override public void onTick() { syncWithPlayer(); }
            @Override public void onOpenSheet() { ListenSheet.show(MushafActivity.this, surahOfPage()); }
            @Override public void onClose() { QuranService.stop(MushafActivity.this); follow = true; sel = -1; show(); pbar.refresh(true); }
            @Override public void onFollow() { follow = true; }
        });
        rootLl.addView(pbar.view(), new LinearLayout.LayoutParams(-1, -2));

        LinearLayout bot = new LinearLayout(this); botBar = bot; bot.setGravity(Gravity.CENTER_VERTICAL); bot.setBackgroundColor(dark ? 0xFF05120E : 0xFFE4F4EC); bot.setPadding(dp(8), dp(6), dp(8), dp(6));
        TextView prev = chip("السابقة", 15, TXT, false); prev.setBackground(pill(dark ? 0xFF123024 : 0xFFE4F4EC));
        prev.setOnClickListener(v -> go(page - 1));
        TextView next = chip("التالية", 15, TXT, false); next.setBackground(pill(dark ? 0xFF123024 : 0xFFE4F4EC));
        next.setOnClickListener(v -> go(page + 1));
        pageLbl = chip("", 15, TXT, true); pageLbl.setOnClickListener(v -> goTo());
        fsChip = chip("", 14, TXT, true);
        GradientDrawable fsbg = new GradientDrawable();
        fsbg.setColor(dark ? 0xFF0C1F18 : 0xFFFFFFFF);
        fsbg.setCornerRadius(dp(22));
        fsbg.setStroke(dp(1), dark ? 0xFF123024 : 0xFFD3E9DF);
        fsChip.setBackground(fsbg);
        fsChip.setOnClickListener(v -> fontSheet(fsChip));
        bot.addView(prev, new LinearLayout.LayoutParams(-2, -2));
        bot.addView(pageLbl, new LinearLayout.LayoutParams(0, -2, 1f));
        bot.addView(next, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams fslp = new LinearLayout.LayoutParams(-2, -2);
        fslp.setMarginStart(dp(6));
        bot.addView(fsChip, fslp);
        bot.setMinimumHeight(dp(58));
        rootLl.addView(bot, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout wrap = new FrameLayout(this);
        wrap.addView(rootLl, new FrameLayout.LayoutParams(-1, -1));
        setContentView(wrap);
        try { drawer = new NavDrawer(this, wrap, navHost); } catch (Throwable t) { Crash.save(this, t); } // القائمة بقت دراور زي الرئيسية
        if (keepOn()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (getIntent() != null && getIntent().getBooleanExtra("search", false)) {
            getIntent().removeExtra("search");
            pv.postDelayed(() -> search(), 250);
        }
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    /** Reading mode: the page alone, no bars. Remembered across sessions. */
    void setFull(boolean v) {
        full = v;
        MushafData.sp(this).edit().putBoolean("full", v).apply();
        applyFull();
    }

    void applyFull() {
        if (topBar != null) topBar.setVisibility(full ? View.GONE : View.VISIBLE);
        if (botBar != null) botBar.setVisibility(full ? View.GONE : View.VISIBLE);
        if (fsBtn != null) fsBtn.setKind(full ? Glyph.FULL_EXIT : Glyph.FULL);
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctl = w.getInsetsController();
            if (ctl != null) {
                if (full) {
                    ctl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    ctl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                } else {
                    ctl.show(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                }
            }
        } else {
            View dv = w.getDecorView();
            dv.setSystemUiVisibility(full
                ? (View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                   | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
                : View.SYSTEM_UI_FLAG_VISIBLE);
        }
        if (pv != null) { pv.requestLayout(); pv.invalidate(); }
    }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has && full) applyFull();
    }

    @Override public void onBackPressed() {
        if (drawer != null && drawer.isOpen()) {
            if (drawer.isIndexShown()) drawer.hideIndex(); else drawer.close();
            return;
        }
        if (full) { setFull(false); return; }
        super.onBackPressed();
    }

    // ---------------------------------------------------------------- الدراور
    NavDrawer drawer;

    final NavDrawer.Host navHost = new NavDrawer.Host() {
        @Override public boolean dark() { return dark; }
        @Override public int txt() { return TXT; }
        @Override public int sub() { return SUB; }
        @Override public int card() { return dark ? 0xFF0C1F18 : 0xFFFFFFFF; }
        @Override public int accent() { return dark ? 0xFF34D399 : 0xFF0B7A48; }
        @Override public void nav(int tab) {
            drawer.close();
            if (tab == 100) return; // إحنا في المصحف أصلاً
            Intent i = new Intent(MushafActivity.this, MainActivity.class);
            i.putExtra("tab", tab);
            i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(i);
        }
        @Override public void page(int p) { drawer.close(); go(p); }
        @Override public void theme(int t) { setUiTheme(t); }
        @Override public void readerTool(int tool) {
            if (tool == 0) size(2);
            else if (tool == 1) size(-2);
            else if (tool == 2) keepToggle();
            else if (tool == 3) goTo();
            else if (tool == 4) {
                MushafData.load(MushafActivity.this);
                int at = Math.max(0, Math.min(MushafData.all.size() - 1, MushafData.pageFirst[Math.max(0, page - 1)]));
                QuranService.play(MushafActivity.this, at);
                toast("بيتشغّل من " + MushafData.all.get(at).s);
            } else if (tool == 5) { QuranService.stop(MushafActivity.this); toast("اتوقف التشغيل"); }
            else if (tool == 6) ListenSheet.show(MushafActivity.this, surahOfPage());
        }
        @Override public boolean reader() { return true; }
        @Override public int tab() { return 100; }
    };

    /** نفس مبدّل المظهر اللي في الرئيسية: بيحكم القارئ كمان. */
    void setUiTheme(int t) {
        Prefs.setUiTheme(this, t);
        if (t == Prefs.UI_LIGHT) MushafData.sp(this).edit().putInt("mode", 0).apply();
        else if (t == Prefs.UI_DARK) MushafData.sp(this).edit().putInt("mode", 1).apply();
        recreate();
    }
    void size(int d) {
        int s = Math.max(16, Math.min(40, fontSize() + d));
        MushafData.sp(this).edit().putInt("size", s).apply();
        if (fsChip != null) fsChip.setText("أ " + MushafData.ar(s));
        show();
    }

    /** تحكّم حجم الخط على صفحة المصحف نفسها — مش مخبّي في الدراور. */
    void fontSheet(View anchor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xFF0C1F18 : 0xFFFFFFFF);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), dark ? 0xFF123024 : 0xFFD3E9DF);
        box.setBackground(bg);
        TextView t = tv("حجم خط المصحف", 12.5f, SUB, false);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = dp(8);
        box.addView(row, rlp);
        final TextView minus = chip("أ−", 18, TXT, true);
        minus.setBackground(pill(dark ? 0xFF123024 : 0xFFE4F4EC));
        final TextView val = chip(MushafData.ar(fontSize()), 17, GOLD, true);
        final TextView plus = chip("أ+", 18, TXT, true);
        plus.setBackground(pill(dark ? 0xFF123024 : 0xFFE4F4EC));
        row.addView(minus, new LinearLayout.LayoutParams(dp(60), dp(46)));
        row.addView(val, new LinearLayout.LayoutParams(0, dp(46), 1f));
        row.addView(plus, new LinearLayout.LayoutParams(dp(60), dp(46)));
        final PopupWindow pw = new PopupWindow(box, dp(230), -2, true);
        pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        pw.setElevation(dp(12));
        minus.setOnClickListener(v -> { size(-2); val.setText(MushafData.ar(fontSize())); });
        plus.setOnClickListener(v -> { size(2); val.setText(MushafData.ar(fontSize())); });
        pw.showAtLocation(anchor, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, dp(130));
    }

    /** ديالوج بالتصميم الداخلي: عنوان + حقل + زرارين pill — مش شريط أزرار النظام اللي كان بيقص «إلغاء». */
    interface OnText { void run(String s); }

    void inputDialog(String title, String hint, String okLabel, int inputType, final OnText ok) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(20), dp(18), dp(20), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xFF0C1F18 : 0xFFFFFFFF);
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), dark ? 0xFF123024 : 0xFFD3E9DF);
        box.setBackground(bg);
        box.addView(tv(title, 17, TXT, true));
        final EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(TXT);
        e.setHintTextColor(SUB);
        e.setInputType(inputType);
        e.setTextSize(15);
        e.setTypeface(ui);
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        e.setSingleLine(true);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = dp(10);
        box.addView(e, elp);
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = dp(14);
        box.addView(row, rlp);
        final TextView cancel = chip("إلغاء", 14, TXT, true);
        cancel.setBackground(pill(dark ? 0xFF123024 : 0xFFE4F4EC));
        final TextView okBtn = chip(okLabel, 14, Color.WHITE, true);
        okBtn.setBackground(pill(0xFF0B7A48));
        row.addView(cancel, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams okp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        okp.setMarginStart(dp(8));
        row.addView(okBtn, okp);
        final AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        cancel.setOnClickListener(v -> d.dismiss());
        okBtn.setOnClickListener(v -> { String q = e.getText().toString(); d.dismiss(); ok.run(q); });
        d.show();
        e.requestFocus();
    }

    void go(int p) {
        if (p < 1 || p > MushafData.pages()) return;
        follow = false; // تنقّل يدوي: مانسحبش المستخدم مع التلاوة
        page = p; sel = -1; show(); sv.scrollTo(0, 0);
    }

    @Override protected void onResume() {
        super.onResume();
        if (pbar != null) { pbar.start(); syncWithPlayer(); }
    }

    @Override protected void onPause() {
        super.onPause();
        if (pbar != null) pbar.stop();
    }

    /** التظليل والتنقل التلقائي مع التلاوة. */
    void syncWithPlayer() {
        int at = QuranService.currentIndex();
        boolean act = QuranService.active() && at >= 0 && at < (MushafData.all == null ? 0 : MushafData.all.size());
        if (act && follow) {
            int pg = MushafData.pageOf(at);
            boolean moved = pg != page;
            if (moved) { page = pg; show(); }
            if (sel != at) {
                sel = at; pv.setPage(page, sel);
                if (moved) {
                    final int y = pv.yOf(at);
                    if (y > 0) sv.post(() -> sv.scrollTo(0, Math.max(0, y - dp(28))));
                }
            }
        }
        if (pbar != null) pbar.refresh(follow);
    }

    void show() {
        MushafData.setLastPage(this, page);
        int s = MushafData.pageFirst[page - 1], e = MushafData.pageEnd(page);
        Ayat.A a = MushafData.all.get(s), z = MushafData.all.get(e - 1);
        title.setText("صفحة " + MushafData.ar(page));
        pageLbl.setText(MushafData.ar(page) + " من " + MushafData.ar(MushafData.pages()));
        if (fsChip != null) fsChip.setText("أ " + MushafData.ar(fontSize()));
        star.setKind(MushafData.bookmarks(this).contains(s) ? Glyph.STAR_ON : Glyph.STAR);
        pv.setPage(page, sel);
    }

    // ------------------------------------------------------------- page text
    class PageView extends View {
        StaticLayout lay; final List<int[]> ranges = new ArrayList<>(); // {start, end, idx}
        SpannableStringBuilder sb; int pg, selIdx; TextPaint tp = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        float downX, downY;
        PageView(Context c) { super(c); }
        void setPage(int p, int selected) { pg = p; selIdx = selected; sb = null; requestLayout(); invalidate(); }

        /** ارتفاع أول سطر في الآية دي — عشان نمرّر الصفحة للآية اللي بتتقال. */
        int yOf(int idx) {
            if (lay == null) return -1;
            for (int[] r : ranges) if (r[2] == idx) return lay.getLineTop(lay.getLineForOffset(r[0]));
            return -1;
        }

        void compose() {
            sb = new SpannableStringBuilder(); ranges.clear();
            int s = MushafData.pageFirst[pg - 1], e = MushafData.pageEnd(pg);
            for (int i = s; i < e; i++) {
                Ayat.A a = MushafData.all.get(i);
                if (a.a == 1) {
                    if (sb.length() > 0) sb.append("\n");
                    int st = sb.length(); sb.append("﴿ سورة " + a.s + " ﴾\n");
                    sb.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new RelativeSizeSpan(1.15f), st, sb.length(), 0); sb.setSpan(new ForegroundColorSpan(GOLD), st, sb.length(), 0); sb.setSpan(new StyleSpan(Typeface.BOLD), st, sb.length(), 0);
                    if (a.n != 1 && a.n != 9) {
                        int b0 = sb.length(); sb.append(Remembrance.BASMALA + "\n");
                        sb.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), b0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
                int q = MushafData.quarterStartingAt(i);
                if (q > 0 && !(i == 0)) {
                    if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append("\n");
                    int m0 = sb.length(); sb.append((q % 4 == 1 ? "۞  " : "◦  ") + MushafData.quarterLabel(q) + "\n");
                    sb.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), m0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new RelativeSizeSpan(0.72f), m0, sb.length(), 0); sb.setSpan(new ForegroundColorSpan(GOLD), m0, sb.length(), 0);
                } else if (q > 0) { /* first ayah of the Quran: no marker */ }
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n' && false) { }
                int st = sb.length();
                sb.append(a.t);
                if (i == selIdx) sb.setSpan(new BackgroundColorSpan(dark ? 0x801FA97A : 0x800B7A48), st, sb.length(), 0);
                int en = sb.length();
                int n0 = sb.length(); sb.append("\u00A0﴿" + MushafData.ar(a.a) + "﴾" + (MushafData.isSajda(i) ? "\u00A0۩" : "") + " ");
                sb.setSpan(new ForegroundColorSpan(GOLD), n0, sb.length(), 0);
                ranges.add(new int[]{st, sb.length(), i});
            }
        }

        StaticLayout make(float sp, int w) {
            tp.setTypeface(tf); tp.setColor(TXT); tp.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
            StaticLayout.Builder b = StaticLayout.Builder.obtain(sb, 0, sb.length(), tp, w).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(android.text.TextDirectionHeuristics.RTL).setLineSpacing(0, 0.85f).setIncludePad(false);
            return b.build();
        }

        final int PADX = dp(30), PADT = dp(68), PADB = dp(56);

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec), avail = ((View) getParent()).getHeight();
            if (avail <= 0) avail = getResources().getDisplayMetrics().heightPixels - dp(220);
            if (sb == null) compose();
            int tw = w - 2 * PADX, th = avail - PADT - PADB;
            float lo = 14f, hi = Math.min(40f, fontSize() + 10f), best = 14f;
            for (int it = 0; it < 7; it++) {
                float mid = (lo + hi) / 2f;
                StaticLayout cand = make(mid, tw);
                if (cand.getHeight() <= th) { best = mid; lo = mid; } else hi = mid;
            }
            lay = make(best, tw);
            setMeasuredDimension(w, Math.max(avail, lay.getHeight() + PADT + PADB));
        }

        boolean marked() {
            int s0 = MushafData.pageFirst[pg - 1], e0 = MushafData.pageEnd(pg);
            List<Integer> b = MushafData.bookmarks(MushafActivity.this);
            for (int i = s0; i < e0; i++) if (b.contains(i)) return true;
            return false;
        }

        @Override protected void onDraw(Canvas cv) {
            if (lay == null) return;
            int w = getWidth(), h = getHeight();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(dark ? 0xFF34D399 : 0xFF0B7A48);
            cv.drawRoundRect(new RectF(dp(6), dp(6), w - dp(6), h - dp(6)), dp(16), dp(16), p);
            p.setStrokeWidth(dp(1.1f)); p.setColor(GOLD);
            cv.drawRoundRect(new RectF(dp(13), dp(13), w - dp(13), h - dp(13)), dp(12), dp(12), p);
            boolean bm = marked();
            float sc = getResources().getDisplayMetrics().scaledDensity;
            Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG); tx.setTypeface(ui); tx.setTextSize(12.5f * sc); tx.setColor(GOLD);
            int s0 = MushafData.pageFirst[pg - 1], e0 = MushafData.pageEnd(pg);
            Ayat.A a0 = MushafData.all.get(s0), z0 = MushafData.all.get(e0 - 1);
            String sName = a0.n == z0.n ? "سورة " + a0.s : "سورة " + a0.s + " – " + z0.s;
            String jz = "الجزء " + MushafData.ar(a0.juz) + "  •  الحزب " + MushafData.ar((MushafData.quarterOf(s0) - 1) / 4 + 1);
            tx.setTextAlign(Paint.Align.RIGHT); cv.drawText(sName, w - dp(26) - (bm ? dp(30) : 0), dp(44), tx);
            tx.setTextAlign(Paint.Align.LEFT); cv.drawText(jz, dp(26), dp(44), tx);
            p.setStrokeWidth(dp(1)); p.setColor(dark ? 0x66E9C46A : 0x66C9A646);
            cv.drawLine(dp(26), dp(52), w - dp(26), dp(52), p);
            cv.drawLine(dp(26), h - dp(40), w - dp(26), h - dp(40), p);
            tx.setTextAlign(Paint.Align.CENTER); tx.setTextSize(13 * sc);
            tx.setAlpha(full ? 120 : 255);
            cv.drawText(MushafData.ar(pg), w / 2f, h - dp(22), tx);
            tx.setAlpha(255);
            if (bm) {
                Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG); rp.setColor(0xFFB5462F);
                Path rb = new Path(); float rx = w - dp(56), ry = dp(14), rw = dp(16), rh = dp(52);
                rb.moveTo(rx, ry); rb.lineTo(rx + rw, ry); rb.lineTo(rx + rw, ry + rh); rb.lineTo(rx + rw / 2f, ry + rh - dp(10)); rb.lineTo(rx, ry + rh); rb.close();
                cv.drawPath(rb, rp);
            }
            cv.save(); cv.translate(PADX, PADT + Math.max(0, (h - PADT - PADB - lay.getHeight()) / 2f)); lay.draw(cv); cv.restore();
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) { downX = ev.getX(); downY = ev.getY(); return true; }
            if (ev.getAction() == MotionEvent.ACTION_UP && Math.abs(ev.getX() - downX) < dp(10) && Math.abs(ev.getY() - downY) < dp(10)) {
                if (lay != null) {
                    float top = PADT + Math.max(0, (getHeight() - PADT - PADB - lay.getHeight()) / 2f);
                    float y = ev.getY() - top, x = ev.getX() - PADX;
                    if (y >= 0 && y <= lay.getHeight() && x >= 0 && x <= lay.getWidth()) {
                        int off = lay.getOffsetForHorizontal(lay.getLineForVertical((int) y), x);
                        for (int[] r : ranges) if (off >= r[0] && off < r[1]) { ayahDialog(r[2]); return true; }
                    }
                }
                setFull(!full); // tapped the blank page: show or hide the bars
            }
            return true;
        }
    }

    // ------------------------------------------------------------- tap an ayah
    void ayahDialog(final int idx) {
        final Ayat.A a = MushafData.all.get(idx);
        sel = idx; pv.setPage(page, sel);
        String tf2 = MushafData.tafsir(this, idx);
        ScrollView s = new ScrollView(this); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(20), dp(8), dp(20), 0); l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView t = tv(a.t, 20, TXT, false); t.setLineSpacing(0, 1.4f); l.addView(t);
        TextView h = tv("التفسير الميسر", 14, GOLD, true); h.setPadding(0, dp(14), 0, dp(4)); l.addView(h);
        TextView d = tv(tf2.isEmpty() ? "التفسير مش متاح لالآية دي" : tf2, 15, SUB, false); d.setLineSpacing(0, 1.3f); l.addView(d);
        TextView shareImg = chip("شارك كصورة", 14, Color.WHITE, true);
        shareImg.setGravity(Gravity.CENTER);
        shareImg.setBackground(pill(0xFF0B7A48));
        shareImg.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(-1, -2);
        shlp.topMargin = dp(18);
        l.addView(shareImg, shlp);
        shareImg.setOnClickListener(v -> ShareAyah.share(this, a));
        TextView play = chip("شغّل من هنا", 14, Color.WHITE, true);
        play.setGravity(Gravity.CENTER);
        play.setBackground(pill(0xFF0B7A48));
        play.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams plp2 = new LinearLayout.LayoutParams(-1, -2);
        plp2.topMargin = dp(8);
        l.addView(play, plp2);
        play.setOnClickListener(v -> {
            QuranService.play(MushafActivity.this, idx);
            toast("بيتشغّل من " + a.s + " · آية " + MushafData.ar(a.a));
        });
        s.addView(l);
        boolean has = MushafData.bookmarks(this).contains(idx);
        new AlertDialog.Builder(this).setTitle("سورة " + a.s + " • آية " + MushafData.ar(a.a)).setView(s)
            .setPositiveButton(has ? "شيل العلامة" : "علّم هنا", (x, y) -> { boolean on = MushafData.toggleBookmark(this, idx); toast(on ? "اتعلّمت" : "اتشالت"); show(); })
            .setNeutralButton("خليها خلفية", (x, y) -> setWallpaper(a))
            .setNegativeButton("إغلاق", null).setOnDismissListener(x -> { sel = -1; pv.setPage(page, -1); }).show();
    }

    void setWallpaper(final Ayat.A a) {
        toast("جاري التطبيق...");
        new Thread(() -> {
            String m;
            try { Applier.apply(this, new Renderer.Content(a.t, a.ref(), a)); m = "تم تغيير الخلفية"; } catch (Exception e) { m = "حصل خطأ: " + e.getMessage(); }
            final String mm = m; runOnUiThread(() -> toast(mm));
        }).start();
    }

    // ------------------------------------------------------------- menu / index / search
    void menu() {
        final String[] items = {"السور", "الأجزاء", "الأحزاب والأرباع", "الذهاب لصفحة أو آية", "بحث", "العلامات", "الختمة", "المظهر", "تكبير الخط", "تصغير الخط", keepOn() ? "إلغاء إبقاء الشاشة شغّالة" : "إبقاء الشاشة شغّالة"};
        new AlertDialog.Builder(this).setItems(items, (d, w) -> {
            if (w == 0) surahs(); else if (w == 1) juzs(); else if (w == 2) quarters(); else if (w == 3) goTo(); else if (w == 4) search();
            else if (w == 5) bookmarks(); else if (w == 6) khatma(); else if (w == 7) theme();
            else if (w == 8) size(2); else if (w == 9) size(-2); else keepToggle();
        }).show();
    }

    /** رقم السورة اللي في الصفحة الحالية. */
    int surahOfPage() {
        try {
            MushafData.load(this);
            int at = MushafData.pageFirst[Math.max(0, page - 1)];
            return MushafData.all.get(at).n;
        } catch (Throwable t) { return 1; }
    }

    void jump(int idx) { page = MushafData.pageOf(idx); sel = idx; show(); sv.scrollTo(0, 0); }

    void surahs() {
        final String[] names = Ayat.surahNames(this); String[] it = new String[114];
        for (int i = 0; i < 114; i++) it[i] = MushafData.ar(i + 1) + ".  " + names[i] + "   (ص " + MushafData.ar(MushafData.pageOf(MushafData.surahFirst[i + 1])) + ")";
        new AlertDialog.Builder(this).setTitle("السور").setItems(it, (d, w) -> go(MushafData.pageOf(MushafData.surahFirst[w + 1]))).show();
    }
    void juzs() {
        String[] it = new String[30]; final int[] st = new int[30];
        for (int j = 1; j <= 30; j++) { st[j - 1] = MushafData.firstOfJuz(j); it[j - 1] = "الجزء " + MushafData.ar(j) + "   (ص " + MushafData.ar(MushafData.pageOf(st[j - 1])) + ")"; }
        new AlertDialog.Builder(this).setTitle("الأجزاء").setItems(it, (d, w) -> go(MushafData.pageOf(st[w]))).show();
    }
    void quarters() {
        String[] it = new String[240];
        for (int q = 1; q <= 240; q++) { Ayat.A a = MushafData.all.get(MushafData.quarterFirst[q - 1]); it[q - 1] = MushafData.quarterLabel(q) + "   " + a.s + " " + MushafData.ar(a.a) + "  (ص " + MushafData.ar(MushafData.pageOf(MushafData.quarterFirst[q - 1])) + ")"; }
        new AlertDialog.Builder(this).setTitle("الأحزاب والأرباع").setItems(it, (d, w) -> jump(MushafData.quarterFirst[w])).show();
    }

    void goTo() {
        inputDialog("الذهاب", "رقم صفحة (١-٦٠٤) أو سورة:آية مثل ٢:٢٥٥", "اذهب", android.text.InputType.TYPE_CLASS_TEXT, raw -> {
            String s = raw.trim(); StringBuilder n = new StringBuilder();
            for (char c : s.toCharArray()) { if (c >= '\u0660' && c <= '\u0669') n.append((char) ('0' + c - '\u0660')); else n.append(c); }
            try {
                String x = n.toString().replace('/', ':').replace('-', ':');
                if (x.contains(":")) { String[] p = x.split(":"); int su = Integer.parseInt(p[0].trim()), ay = Integer.parseInt(p[1].trim()); if (su < 1 || su > 114) throw new Exception(); jump(MushafData.indexOf(su, ay)); }
                else { int p = Integer.parseInt(x); if (p < 1 || p > 604) throw new Exception(); go(p); }
            } catch (Exception ex) { toast("اكتب رقم صفحة أو سورة:آية"); }
        });
    }

    void search() {
        inputDialog("بحث", "اسم سورة أو كلمة من آية", "ابحث", android.text.InputType.TYPE_CLASS_TEXT, this::runSearch);
    }
    void runSearch(String q) {
        final String nq = MushafData.normalize(q.trim());
        if (nq.length() < 2) { toast("اكتب كلمتين على الأقل"); return; }
        toast("بيدوّر...");
        new Thread(() -> {
            final List<String> labels = new ArrayList<>(); final List<Integer> targets = new ArrayList<>();
            String[] names = Ayat.surahNames(this);
            for (int i = 0; i < 114; i++) if (MushafData.normalize(names[i]).contains(nq)) { labels.add("سورة " + names[i]); targets.add(MushafData.surahFirst[i + 1]); }
            String[] nm = MushafData.norm(); cnt = 0;
            for (int i = 0; i < nm.length && cnt < 80; i++) if (nm[i].contains(nq)) {
                Ayat.A a = MushafData.all.get(i); String t = a.t; if (t.length() > 70) t = t.substring(0, 70) + "...";
                labels.add(a.s + " " + MushafData.ar(a.a) + ":  " + t); targets.add(i); cnt++;
            }
            runOnUiThread(() -> {
                if (labels.isEmpty()) { toast("مفيش نتيجة"); return; }
                new AlertDialog.Builder(this).setTitle(MushafData.ar(labels.size()) + " نتيجة" + (cnt >= 80 ? " (أول ٨٠)" : "")).setItems(labels.toArray(new String[0]), (d, w) -> jump(targets.get(w))).show();
            });
        }).start();
    }
    int cnt;

    void bookmarks() {
        final List<Integer> l = MushafData.bookmarks(this);
        if (l.isEmpty()) { toast("مفيش علامات لسه. دوس ☆ فوق على أي صفحة"); return; }
        final int ink = Prefs.dark(this) ? 0xFFEAF6F0 : 0xFF0F2A20;
        final int sub = Prefs.dark(this) ? 0xFFA9C4B7 : 0xFF4B6B5E;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        // رأس: عنوان + شرح مختصر + «؟»
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setPadding(dp(14), dp(12), dp(14), dp(4));
        TextView ht = new TextView(this);
        ht.setText("العلامات");
        ht.setTextSize(16); ht.setTextColor(ink); ht.setTypeface(Fonts.get(this, 0), Typeface.BOLD);
        head.addView(ht, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView help = chip("؟", 14, 0xFF8FE7C0, true);
        help.setBackground(pill(0x1FFFFFFF));
        help.setOnClickListener(v -> Help.show(this, "العلامات", Help.steps("العلامات")));
        head.addView(help, new LinearLayout.LayoutParams(dp(36), dp(36)));
        box.addView(head);

        ScrollView sv = new ScrollView(this);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(6), dp(4), dp(6), dp(6));
        for (int i = 0; i < l.size(); i++) {
            final int idx = l.get(i);
            final int pos = i;
            Ayat.A a = MushafData.all.get(idx);
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            r.setPadding(dp(10), dp(4), dp(10), dp(4));
            TextView t = new TextView(this);
            t.setText("صفحة " + MushafData.ar(MushafData.pageOf(idx)));
            t.setTextSize(13.5f); t.setTextColor(ink); t.setTypeface(Fonts.get(this, 0), Typeface.BOLD);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView pg = new TextView(this);
            pg.setText("سورة " + a.s + " · آية " + MushafData.ar(a.a));
            pg.setTextSize(11); pg.setTextColor(sub); pg.setTypeface(Fonts.get(this, 0), Typeface.NORMAL);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
            plp.setMarginEnd(dp(8));
            r.addView(pg, plp);
            final TextView del = chip("✕", 13, sub, true);
            del.setBackground(pill(Prefs.dark(this) ? 0x1FFFFFFF : 0x11000000));
            del.setOnClickListener(v -> {
                MushafData.removeBookmark(this, idx);
                list.removeView(r);
                show();
                Undo.show(this, (ViewGroup) findViewById(android.R.id.content), "اتشالت العلامة",
                        () -> { MushafData.addBookmarkAt(this, idx, pos); show(); bookmarks(); });
                if (list.getChildCount() == 0) toast("مفيش علامات لسه");
            });
            r.addView(del, new LinearLayout.LayoutParams(dp(34), dp(34)));
            r.setOnClickListener(v -> { dlgHolder[0].dismiss(); jump(idx); });
            r.setOnLongClickListener(v -> { del.performClick(); return true; });
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        AlertDialog d = new AlertDialog.Builder(this).setView(box).setNegativeButton("إغلاق", null).create();
        dlgHolder[0] = d;
        d.show();
    }
    final AlertDialog[] dlgHolder = new AlertDialog[1];

    void theme() {
        new AlertDialog.Builder(this).setTitle("المظهر").setItems(MODES, (d, w) -> { MushafData.sp(this).edit().putInt("mode", w).apply(); recreate(); }).show();
    }
    void keepToggle() {
        boolean on = !keepOn(); MushafData.sp(this).edit().putBoolean("keep", on).apply();
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        toast(on ? "الشاشة هتفضل شغّالة" : "رجعت لوضعها العادي");
    }

    // ------------------------------------------------------------- khatma (gentle: no streaks, always recalculates)
    void khatma() {
        long end = Khatma.end(this);
        if (end == 0) { khatmaSetup(); return; }
        int done = Khatma.done(this); int total = MushafData.pages();
        if (done >= total) {
            new AlertDialog.Builder(this).setTitle("الختمة").setMessage("ختمت المصحف. تقبّل الله منك وبارك فيك.").setPositiveButton("ختمة جديدة", (d, w) -> khatmaSetup()).setNegativeButton("إغلاق", null).show(); return;
        }
        final int portion = Khatma.portion(this); boolean today = Khatma.markedToday(this);
        int pct = done * 100 / total;
        String msg = "التقدّم: " + MushafData.ar(done) + " صفحة من " + MushafData.ar(total) + " (" + MushafData.ar(pct) + "٪)\n"
            + (today ? "خلّصت ورد النهارده، جزاك الله خيراً. براحتك لو عايز تكمّل." : "ورد النهارده: " + MushafData.ar(portion) + " صفحة، من صفحة " + MushafData.ar(done + 1) + " إلى " + MushafData.ar(Math.min(total, done + portion)))
            + "\nالموعد المستهدف: " + new java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale.US).format(new java.util.Date(end));
        new AlertDialog.Builder(this).setTitle("الختمة").setMessage(msg)
            .setPositiveButton(today ? "افتح مكاني" : "تمّ ورد النهارده", (d, w) -> { if (!today) { Khatma.markDone(this, portion); toast("بارك الله فيك"); } go(Math.min(total, Khatma.done(this) + 1)); })
            .setNeutralButton("الإعدادات", (d, w) -> khatmaSettings())
            .setNegativeButton("افتح الورد", (d, w) -> go(Math.min(total, done + 1))).show();
    }
    void khatmaSettings() {
        final String[] it = {"غيّر الهدف", Khatma.remind(this) ? "قفل التذكير الهادي" : "شغّل تذكير هادي مرة في اليوم", "ابدأ من الأول", "إلغاء الختمة"};
        new AlertDialog.Builder(this).setTitle("الختمة").setItems(it, (d, w) -> {
            if (w == 0) khatmaSetup(); else if (w == 1) { Khatma.setRemind(this, !Khatma.remind(this)); toast(Khatma.remind(this) ? "هيجيلك تذكير هادي الساعة ٨ مساءً لو لسه ما خلّصتش ورد اليوم" : "اتقفل التذكير"); }
            else if (w == 2) { Khatma.setDone(this, 0); toast("بدأنا من الأول"); } else { Khatma.clear(this); toast("اتلغت الختمة"); }
        }).show();
    }
    void khatmaSetup() {
        final String[] it = {"٣٠ يوم", "٦٠ يوم", "٩٠ يوم", "تاريخ معيّن"};
        new AlertDialog.Builder(this).setTitle("عايز تختم في قد إيه؟").setItems(it, (d, w) -> {
            if (w < 3) { Khatma.start(this, new int[]{30, 60, 90}[w]); khatma(); }
            else {
                Calendar c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, 30);
                new DatePickerDialog(this, (v, y, m, dd) -> { Calendar t = Calendar.getInstance(); t.set(y, m, dd, 23, 59, 0); long days = (t.getTimeInMillis() - System.currentTimeMillis()) / 86400000L + 1; if (days < 1) { toast("اختار تاريخ جاي"); return; } Khatma.start(this, (int) days); khatma(); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
            }
        }).setNegativeButton("إلغاء", null).show();
    }
}
