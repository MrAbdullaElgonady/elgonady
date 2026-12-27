package com.elgonady.ayahwall;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * الدراور الجانبي الموحّد — نفس تصميم وسلوك نسخة الويب (shell.css): بانل أخضر عليه اللوجو،
 * أقسام، أيقونات، فهرس المصحف جوّه الدراور، ومبدّل ثيم تحت. مستخدم في الشاشة الرئيسية وفي
 * شاشة المصحف عشان الشكل يبقى واحد في التطبيق كله.
 *
 * قواعد التصميم (٢٥ ديسمبر): عنصر مختار واحد بس، والحالة المختارة أخضر نور (فاتح/غامق) —
 * مفيش دهبي في الحالة المختارة، ومفيش أخضر نعناعي. الدهبي للأورنامنت والفاصل الرفيع بس.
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
        void theme(int t);        // 0 حسب الجهاز، 1 فاتح، 2 غامق
        void readerTool(int tool); // 0 تكبير، 1 تصغير، 2 إبقاء الشاشة، 3 الذهاب، 7 الأرباع، 8 مظهر الورق، 9 الختمة
        /** وضع ورق القارئ: ٠ نهاري، ١ ليلي، ٢ سيبيا — للعرض في الدراور. */
        int readerMode();
        boolean reader();
        int tab();                // التبويب الحالي (القارئ بيرجّع 100)
    }

    static final int GOLD_D = 0xFFE9C46A, GOLD_L = 0xFFA9761D;

    /** نصوص مبدّل المظهر — مكان واحد، وأي تعديل يبقى هنا. */
    static final String[] THEME_LABELS = {"حسب الجهاز", "فاتح", "غامق"};
    /** أوضاع ورق القارئ — نفس ترتيب MushafActivity.MODES. */
    static final String[] MODE_LABELS = {"نهاري", "ليلي", "سيبيا"};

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

    // مقاسات الهيدر — على الشاشات الضيقة (٣٦٠) بنصغّر اللوجو والسطر تحته
    final boolean compact;
    final int heroH, logoSz;

    public NavDrawer(Activity a, FrameLayout root, Host h) {
        this.a = a;
        this.root = root;
        this.h = h;
        float wDp = a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density;
        compact = wDp < 380f;
        heroH = compact ? 84 : 92;
        logoSz = compact ? 52 : 60;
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

    // ------------------------------------------------------------------ ألوان

    int gold() { return h.dark() ? GOLD_D : GOLD_L; }
    int lineGold() { return h.dark() ? 0x57E9C46A : 0x4DA9761D; }
    int stroke() { return h.dark() ? 0xFF1C3A2C : 0xFFD3E9DF; }
    int pill() { return h.dark() ? 0xFF0E2E23 : 0xFFE4F4EC; }

    /** لون جسم الدراور — اللوجو بيلزمه إطار بنفس اللون عشان يبان على البانل الأخضر. */
    int panel() { return h.dark() ? 0xFF0A1B15 : 0xFFFFFFFF; }
    /** لون ليبلات الأقسام: أغمق من اللون الثانوي بدرجة. */
    int sub2() { return h.dark() ? 0xFF7FA898 : 0xFF3F6355; }
    /** خلفية/حد/نص العنصر المختار — أخضر بس، مفيش دهبي. */
    int selBg() { return h.dark() ? 0x331FA97A : 0x1C0B7A48; }
    int selBd() { return h.dark() ? 0x4D1FA97A : 0x330B7A48; }
    int selFg() { return h.dark() ? 0xFF8FE7C0 : 0xFF06553A; }
    /** الأخضر التفاعلي (مبدّل المظهر واختيارات الفهرس). */
    int accGreen() { return h.dark() ? 0xFF1FA97A : 0xFF0B7A48; }
    int onAcc() { return h.dark() ? 0xFF04120E : 0xFFFFFFFF; }

    /**
     * البانل الأخضر فوق: في الغامق أفتح من جسم الدراور بدرجة واضحة عشان اللوجو يطلع من الخلفية.
     */
    int[] heroColors() {
        return h.dark()
                ? new int[]{0xFF072E1F, 0xFF0B5738, 0xFF0F7A4C}
                : new int[]{0xFF06553A, 0xFF0B7A48, 0xFF12905A};
    }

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
        GradientDrawable bg = round(panel(), 0, 0, 0);
        bg.setCornerRadii(new float[]{dp(26), dp(26), 0, 0, 0, 0, dp(26), dp(26)}); // الأركان اليسرى بس، زي الويب
        p.setBackground(bg);
        p.setElevation(dp(16));

        // ---------- البانل الأخضر: نقش خفيف + زر الإغلاق ----------
        FrameLayout hero = new FrameLayout(a);
        hero.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, heroColors()));
        hero.addView(new Pat(a, h.dark() ? 0x17FFFFFF : 0x1FFFFFFF),
                new FrameLayout.LayoutParams(-1, -1));

        // فاصل دهبي رفيع في آخر البانل (الغامق بس) — بيفصل البانل عن الجسم
        if (h.dark()) {
            View gl = new View(a);
            gl.setBackgroundColor(0x3DE9C46A);
            FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(-1, Math.max(1, dp(0.7f)));
            glp.gravity = Gravity.BOTTOM;
            hero.addView(gl, glp);
        }

        // زر الإغلاق: دايرة شفافة بحد خفيف، مش بلوك رمادي
        LinearLayout xBox = new LinearLayout(a);
        xBox.setGravity(Gravity.CENTER);
        xBox.setBackground(round(0x1FFFFFFF, 999, 1, 0x47FFFFFF));
        xBox.addView(new NavIcon(a, NavIcon.CLOSE, 0xFFFFFFFF, 15));
        FrameLayout.LayoutParams xlp = new FrameLayout.LayoutParams(dp(32), dp(32));
        xlp.gravity = Gravity.TOP | Gravity.LEFT;
        xlp.setMargins(dp(14), dp(14), 0, 0);
        hero.addView(xBox, xlp);
        xBox.setOnClickListener(v -> close());

        p.addView(hero, new LinearLayout.LayoutParams(-1, dp(heroH)));

        // ---------- اللوجو: نصه على البانل ونصه على الجسم ----------
        LinearLayout logoRow = new LinearLayout(a);
        logoRow.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = new ImageView(a);
        // اللوجو الأخضر بإطار بلون جسم الدراور (مخبوز في الصورة، نسختين للفاتح والغامق)
        logo.setImageResource(h.dark() ? R.drawable.nur_logo_dark : R.drawable.nur_logo_light);
        logo.setScaleType(ImageView.ScaleType.FIT_XY);
        logo.setElevation(dp(10));
        final float logoR = dp(logoSz * 0.333f);
        logo.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), logoR);
            }
        });
        logoRow.addView(logo, new LinearLayout.LayoutParams(dp(logoSz), dp(logoSz)));
        LinearLayout.LayoutParams lrlp = new LinearLayout.LayoutParams(-1, -2);
        lrlp.topMargin = -dp(logoSz / 2f);
        p.addView(logoRow, lrlp);

        // ---------- الاسم والسطر ----------
        LinearLayout brand = new LinearLayout(a);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_HORIZONTAL);
        brand.setPadding(dp(16), dp(8), dp(16), 0);
        TextView nm = text("نور الجنيدي", compact ? 16.5f : 17.5f, h.txt(), true);
        nm.setGravity(Gravity.CENTER);
        brand.addView(nm, new LinearLayout.LayoutParams(-1, -2));
        TextView st = text("آيات وأذكار ومواقيت", compact ? 10f : 10.5f, h.sub(), false);
        st.setGravity(Gravity.CENTER);
        st.setPadding(0, dp(3), 0, 0);
        brand.addView(st, new LinearLayout.LayoutParams(-1, -2));
        p.addView(brand, new LinearLayout.LayoutParams(-1, -2));

        // ---------- الجسم: قائمة الأقسام أو فهرس المصحف ----------
        body = new FrameLayout(a);
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(12), 0, dp(12), dp(28)); // سفلي: الفوتر ما يغطيش آخر عنصر
        scroll.addView(list, new LinearLayout.LayoutParams(-1, -2));
        body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        index = new DrawerIndex(a, h, this);
        body.addView(index.view(), new FrameLayout.LayoutParams(-1, -1));
        p.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ---------- الفوتر: مبدّل الثيم ----------
        LinearLayout foot = new LinearLayout(a);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setPadding(dp(16), dp(12), dp(16), dp(20));
        View fsep = new View(a);
        fsep.setBackgroundColor(stroke());
        foot.addView(fsep, new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout thm = new LinearLayout(a);
        thm.setOrientation(LinearLayout.HORIZONTAL);
        thm.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        thm.setPadding(dp(4), dp(4), dp(4), dp(4));
        thm.setBackground(round(pill(), 14, 1, stroke()));
        for (int i = 0; i < THEME_LABELS.length; i++) {
            final int t = i;
            TextView b = text(THEME_LABELS[i], 12, h.sub(), true);
            b.setGravity(Gravity.CENTER);
            b.setTag("thm" + i);
            thm.addView(b, new LinearLayout.LayoutParams(0, dp(34), 1f));
            b.setOnClickListener(v -> h.theme(t));
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(12);
        foot.addView(thm, tlp);

        TextView ver = text("نور الجنيدي · بياناتك على جهازك", 9.5f, h.sub(), false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(12), 0, 0);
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
            footRef.setPadding(dp(16), dp(12), dp(16), dp(20) + bottom);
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

    /** شريط التراجع — بيظهر في نفس الجذر اللي فيه الدراور. */
    public void undo(String msg, Runnable restore) {
        Undo.show(a, root, msg, restore);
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

        if (h.reader()) {
            // أدوات القارئ — كل حاجة ليها وظيفة حقيقية ومكانها هنا، مفيش قائمة مخفية تانية
            secLabel("أدوات القارئ");
            tool("الأحزاب والأرباع", NavIcon.QUARTERS, 7);
            tool("مظهر الورق: " + MODE_LABELS[Math.max(0, Math.min(2, h.readerMode()))], NavIcon.THEME, 8);
            tool("تكبير الخط", NavIcon.FONT_BIG, 0);
            tool("تصغير الخط", NavIcon.FONT_SMALL, 1);
            tool("إبقاء الشاشة شغّالة", NavIcon.CHECK, 2);
            tool("الذهاب لصفحة أو آية", NavIcon.SEARCH, 3);
            tool("الختمة", NavIcon.KHATMA, 9);
            tool("تشغيل السورة", NavIcon.QURAN, 4);
            tool("إيقاف التشغيل", NavIcon.CLOSE, 5);
            tool("الاستماع للقرآن", NavIcon.SALAHI, 6);
        }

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
        // تعليمات: كل الشروح في مكان واحد
        LinearLayout helpRow = row("كيف تستخدم نور", NavIcon.ABOUT, false);
        helpRow.setOnClickListener(v -> { close(); Help.index(a); });
        add(helpRow);


        secLabel("قريبًا");
        soon("كلام رسولك", NavIcon.HADITH);
        soon("أسماء الله الحسنى", NavIcon.SALAWAT);
        soon("المهام", NavIcon.TASKS);

        paintTheme();
    }

    void paintTheme() {
        int t = Prefs.uiTheme(a);
        for (int i = 0; i < THEME_LABELS.length; i++) {
            TextView b = findThemeBtn(i);
            if (b == null) continue;
            boolean on = i == t;
            // في الغامق: نفس معالجة العنصر المختار (خفيف) — مش أخضر فاقع
            b.setTextColor(on ? (h.dark() ? selFg() : 0xFFFFFFFF) : h.sub());
            b.setBackground(round(on ? (h.dark() ? selBg() : accGreen()) : 0, 11, 0, 0));
        }
    }

    TextView findThemeBtn(int i) {
        return panel == null ? null : panel.findViewWithTag("thm" + i);
    }

    // ------------------------------------------------------------------ عناصر

    void secLabel(String s) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(dp(12), dp(16), dp(12), dp(8));
        TextView t = text(s, 10.5f, sub2(), true);
        t.setLetterSpacing(0.06f);
        r.addView(t);
        View rule = new View(a);
        rule.setBackgroundColor(lineGold());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(10), Math.max(1, dp(0.8f)));
        rlp.setMarginStart(dp(8));
        r.addView(rule, rlp);
        list.addView(r, new LinearLayout.LayoutParams(-1, -2));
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

    void tool(String label, int icon, final int which) {
        LinearLayout r = row(label, icon, false);
        r.setOnClickListener(v -> { close(); h.readerTool(which); });
        add(r);
    }

    void soon(String label, int icon) {
        LinearLayout r = row(label, icon, false);
        r.setAlpha(0.5f);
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
        // عنصر مختار واحد بس في القائمة، وده هو شكله: خلفية خضرا شفافة + حد خفيف
        r.setBackground(on ? round(selBg(), 999, 1, selBd()) : round(0, 999, 0, 0));

        r.addView(new NavIcon(a, icon, on ? selFg() : h.txt(), 20),
                new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView t = text(label, 14.5f, on ? selFg() : h.txt(), true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.setMarginStart(dp(12));
        r.addView(t, tlp);
        return r;
    }

    void add(View r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46));
        lp.bottomMargin = dp(4);
        list.addView(r, lp);
    }

    // ------------------------------------------------------------------ نقش البانل

    /** شبكة معينات خفيفة على البانل الأخضر — بالكود، من غير صور. */
    static final class Pat extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Pat(Context c, int color) {
            super(c);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1f);
            setWillNotDraw(false);
        }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), hh = getHeight();
            if (w <= 0 || hh <= 0) return;
            int step = Math.max(16, Math.round(w / 13f));
            for (int x = -hh; x < w + hh; x += step) cv.drawLine(x, 0, x + hh, hh, p);
            for (int x = 0; x < w + hh * 2; x += step) cv.drawLine(x, 0, x - hh, hh, p);
        }
    }
}
