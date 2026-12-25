package com.elgonady.ayahwall;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * الدراور الجانبي الموحّد — نفس تصميم وسلوك نسخة الويب (shell.css): أقسام، أيقونات،
 * فهرس المصحف جوّه الدراور، ومبدّل ثيم تحت. مستخدم في الشاشة الرئيسية وفي شاشة المصحف
 * عشان الشكل يبقى واحد في التطبيق كله.
 */
public class NavDrawer {

    /** اللي بيستخدم الدراور: كل شاشة بتحدد سلوكها هي. */
    public interface Host {
        boolean dark();
        int txt();
        int sub();
        int card();
        int accent();
        void nav(int tab);        // الانتقال لتبويب في التطبيق
        void page(int page);      // فتح صفحة في المصحف
        void theme(int t);        // 0 زي الجهاز، 1 فاتح، 2 غامق
        void readerTool(int tool); // 0 تكبير، 1 تصغير، 2 إبقاء الشاشة، 3 الذهاب (للقارئ بس)
        boolean reader();
        int tab();                // التبويب الحالي (القارئ بيرجّع 100)
    }

    static final int GOLD_D = 0xFFE9C46A, GOLD_L = 0xFFA9761D;

    final Activity a;
    final FrameLayout root;
    final Host h;
    View scrim, panel;
    FrameLayout body;
    ScrollView scroll;
    LinearLayout list;
    DrawerIndex index;
    boolean open, idxShown;
    int panelW;

    public NavDrawer(Activity a, FrameLayout root, Host h) {
        this.a = a;
        this.root = root;
        this.h = h;
        build();
    }

    int dp(float v) { return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f); }

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Fonts.get(a, 0), bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    GradientDrawable round(int color, float r, int stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }

    int gold() { return h.dark() ? GOLD_D : GOLD_L; }
    int lineGold() { return h.dark() ? 0x57E9C46A : 0x4DA9761D; }
    int stroke() { return h.dark() ? 0xFF1C3A2C : 0xFFD3E9DF; }
    int pill() { return h.dark() ? 0xFF0E2E23 : 0xFFE4F4EC; }

    // ------------------------------------------------------------------ build

    void build() {
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        scrim = new View(a);
        scrim.setBackgroundColor(h.dark() ? 0x85020A07 : 0x4D0C281E);
        scrim.setAlpha(0f);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> close());
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout p = new LinearLayout(a);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            h.dark() ? new int[]{0xFF07231A, 0xFF08211A, 0xFF04120E} : new int[]{0xFFFFFFFF, 0xFFF3FBF7, 0xFFEAF6F0});
        bg.setCornerRadii(new float[]{dp(26), dp(26), 0, 0, 0, 0, dp(26), dp(26)}); // الأركان اليسرى بس، زي الويب
        p.setBackground(bg);
        p.setElevation(dp(16));

        // ---------- الهيدر ----------
        LinearLayout hd = new LinearLayout(a);
        hd.setOrientation(LinearLayout.HORIZONTAL);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.setPadding(dp(16), dp(18), dp(16), dp(12));

        LinearLayout logo = new LinearLayout(a);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable lg = round(h.dark() ? 0x14E9C46A : 0x14A9761D, 14, 1, lineGold());
        logo.setBackground(lg);
        logo.addView(new NavIcon(a, NavIcon.SALAWAT, gold(), 22));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(42), dp(42));
        llp.setMarginEnd(dp(11));
        hd.addView(logo, llp);

        LinearLayout tcol = new LinearLayout(a);
        tcol.setOrientation(LinearLayout.VERTICAL);
        tcol.addView(text("نور الجنيدي", 16.5f, h.txt(), true));
        TextView st = text("آيات وأذكار ومواقيت", 10.5f, h.sub(), false);
        st.setPadding(0, dp(3), 0, 0);
        tcol.addView(st);
        hd.addView(tcol, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout xBox = new LinearLayout(a);
        xBox.setGravity(Gravity.CENTER);
        xBox.setBackground(round(pill(), 10, 1, stroke()));
        xBox.addView(new NavIcon(a, NavIcon.CLOSE, h.sub(), 15));
        hd.addView(xBox, new LinearLayout.LayoutParams(dp(30), dp(30)));
        xBox.setOnClickListener(v -> close());

        p.addView(hd, new LinearLayout.LayoutParams(-1, -2));

        View sep = new View(a);
        sep.setBackgroundColor(lineGold());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(1));
        slp.setMargins(dp(16), dp(2), dp(16), dp(4));
        p.addView(sep, slp);

        // ---------- الجسم: قائمة الأقسام أو فهرس المصحف ----------
        body = new FrameLayout(a);
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(10), dp(2), dp(10), dp(30)); // 30dp سفلي: الفوتر ما يغطيش آخر عنصر
        scroll.addView(list, new LinearLayout.LayoutParams(-1, -2));
        body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        index = new DrawerIndex(a, h, this);
        body.addView(index.view(), new FrameLayout.LayoutParams(-1, -1));
        p.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ---------- الفوتر: مبدّل الثيم ----------
        LinearLayout foot = new LinearLayout(a);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setPadding(dp(14), dp(10), dp(14), dp(14));
        View fsep = new View(a);
        fsep.setBackgroundColor(stroke());
        foot.addView(fsep, new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout thm = new LinearLayout(a);
        thm.setOrientation(LinearLayout.HORIZONTAL);
        thm.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        thm.setPadding(dp(4), dp(4), dp(4), dp(4));
        thm.setBackground(round(pill(), 14, 1, stroke()));
        String[] labels = {"زي الجهاز", "فاتح", "غامق"};
        for (int i = 0; i < 3; i++) {
            final int t = i;
            TextView b = text(labels[i], 11, h.sub(), true);
            b.setGravity(Gravity.CENTER);
            b.setTag("thm" + i);
            thm.addView(b, new LinearLayout.LayoutParams(0, dp(30), 1f));
            b.setOnClickListener(v -> h.theme(t));
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(10);
        foot.addView(thm, tlp);

        TextView ver = text("نور الجنيدي · بياناتك على جهازك", 9.5f, h.sub(), false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(10), 0, 0);
        foot.addView(ver, new LinearLayout.LayoutParams(-1, -2));
        p.addView(foot, new LinearLayout.LayoutParams(-1, -2));

        // مساحة تنفس تحت + احترام شريط النظام: على شاشات قصيرة أو ملاحة إيماءة
        // الفوتر مايتقصش ولا يلزق في آخر الشاشة.
        final LinearLayout footRef = foot;
        final LinearLayout panelRef = p;
        p.setOnApplyWindowInsetsListener((v, ins) -> {
            int top = 0, bottom = 0;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = ins.getInsets(android.view.WindowInsets.Type.systemBars());
                top = bars.top; bottom = bars.bottom;
            } else {
                top = ins.getSystemWindowInsetTop(); bottom = ins.getSystemWindowInsetBottom();
            }
            panelRef.setPadding(0, top, 0, 0);
            footRef.setPadding(dp(14), dp(10), dp(14), dp(18) + bottom);
            return ins;
        });
        p.requestApplyInsets();

        panel = p;
        panelW = Math.min(dp(320), (int) (a.getResources().getDisplayMetrics().widthPixels * 0.86f));
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(panelW, -1);
        plp.gravity = Gravity.RIGHT | Gravity.TOP;
        root.addView(panel, plp);
        panel.setTranslationX(panelW);

        refresh();
    }

    // ------------------------------------------------------------------ الحالة

    public boolean isOpen() { return open; }
    public boolean isIndexShown() { return idxShown; }

    public void open() {
        if (open) return;
        open = true;
        refresh();
        scrim.setVisibility(View.VISIBLE);
        panel.animate().translationX(0f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
        scrim.animate().alpha(1f).setDuration(220).start();
    }

    public void close() {
        if (!open) return;
        open = false;
        idxShown = false;
        index.view().setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        panel.animate().translationX(panelW).setDuration(200).start();
        scrim.animate().alpha(0f).setDuration(200).withEndAction(() -> scrim.setVisibility(View.GONE)).start();
    }

    public void showIndex() {
        idxShown = true;
        index.refresh();
        scroll.setVisibility(View.GONE);
        index.view().setVisibility(View.VISIBLE);
    }

    public void hideIndex() {
        idxShown = false;
        index.view().setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
    }

    public void refresh() {
        if (list == null) return;
        list.removeAllViews();
        int sel = h.tab();

        secLabel("القرآن");
        item("الرئيسية", NavIcon.HOME, 8, sel == 8, false);
        item("المصحف وفهارسه", NavIcon.QURAN, 100, sel == 100, true);
        item("الآيات والمفضلة", NavIcon.AYAT, 1, sel == 1, false);
        item("الختمة", NavIcon.KHATMA, 5, sel == 5, false);

        secLabel("الذكر");
        item("الأذكار", NavIcon.ADHKAR, 2, sel == 2, false);
        item("المسبحة", NavIcon.TASBEEH, 6, sel == 6, false);
        item("الصلاة على النبي", NavIcon.SALAWAT, 9, sel == 9, false);

        secLabel("الصلاة");
        item("الصلاة والأذان والقبلة", NavIcon.PRAYER, 3, sel == 3, false);
        if (SalahLog.on(a)) item("صلواتي", NavIcon.SALAHI, 10, sel == 10, false);

        secLabel("التطبيق");
        item("الخلفيات والإعدادات", NavIcon.WALL, 0, sel == 0, false);
        item("عن التطبيق", NavIcon.ABOUT, 4, sel == 4, false);
        item("ادعم التطبيق", NavIcon.SUPPORT, 7, sel == 7, false);

        if (h.reader()) {
            secLabel("أدوات القارئ");
            tool("تكبير الخط", 0);
            tool("تصغير الخط", 1);
            tool("إبقاء الشاشة شغّالة", 2);
            tool("الذهاب لصفحة أو آية", 3);
        }

        secLabel("قريبًا");
        soon("كلام رسولك", NavIcon.HADITH);
        soon("أسماء الله الحسنى", NavIcon.SALAWAT);
        soon("المهام", NavIcon.TASKS);

        paintTheme();
    }

    void paintTheme() {
        int t = Prefs.uiTheme(a);
        for (int i = 0; i < 3; i++) {
            TextView b = findThemeBtn(i);
            if (b == null) continue;
            boolean on = i == t;
            b.setTextColor(on ? (h.dark() ? 0xFF12210B : 0xFFFFFFFF) : h.sub());
            b.setBackground(round(on ? (h.dark() ? gold() : h.accent()) : 0, 10, 0, 0));
        }
    }

    TextView findThemeBtn(int i) {
        return panel == null ? null : panel.findViewWithTag("thm" + i);
    }

    // ------------------------------------------------------------------ عناصر

    void secLabel(String s) {
        TextView t = text(s, 9.5f, h.sub(), false);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(12), dp(12), dp(12), dp(5));
        list.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    void item(String label, int icon, final int tab, boolean on, boolean opensIndex) {
        LinearLayout r = row(label, icon, on);
        if (opensIndex) {
            // سهم الفهرس: أيقونة مرسومة (مش حرف) عشان تطلع سليمة في RTL
            r.addView(new NavIcon(a, NavIcon.BACK, h.sub(), 15));
        }
        r.setOnClickListener(v -> {
            if (opensIndex) { showIndex(); return; }
            close();
            h.nav(tab);
        });
        add(r);
    }

    void tool(String label, final int which) {
        LinearLayout r = row(label, which == 0 ? NavIcon.CHECK : (which == 1 ? NavIcon.TASKS : NavIcon.ABOUT), false);
        r.setOnClickListener(v -> { close(); h.readerTool(which); });
        add(r);
    }

    void soon(String label, int icon) {
        LinearLayout r = row(label, icon, false);
        r.setAlpha(0.55f);
        TextView tag = text("قريبًا", 9, gold(), false);
        tag.setBackground(round(0, 999, 1, lineGold()));
        tag.setPadding(dp(7), dp(1), dp(7), dp(1));
        r.addView(tag);
        add(r);
    }

    LinearLayout row(String label, int icon, boolean on) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(dp(12), 0, dp(12), 0);
        int onFg = h.dark() ? 0xFF12210B : 0xFFFFFFFF;
        r.setBackground(round(on ? (h.dark() ? gold() : h.accent()) : 0, 14, 0, 0));

        r.addView(new NavIcon(a, icon, on ? onFg : h.txt(), 19),
            new LinearLayout.LayoutParams(dp(19), dp(19)));
        TextView t = text(label, 14, on ? onFg : h.txt(), true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.setMarginStart(dp(11));
        r.addView(t, tlp);
        return r;
    }

    void add(View r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46));
        lp.bottomMargin = dp(2);
        list.addView(r, lp);
    }
}
