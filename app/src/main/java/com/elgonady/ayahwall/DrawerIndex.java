package com.elgonady.ayahwall;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * فهرس المصحف جوّه الدراور: سور / أجزاء / صفحات / علامات — نفس ترتيب وسلوك نسخة الويب،
 * والأرقام عربي-هندي. الصفوف مبنية بالكود (مفيش RecyclerView ولا أي مكتبة جديدة).
 */
public class DrawerIndex {
    static final String[] TABS = {"سور", "أجزاء", "صفحات", "علامات"};

    final Activity a;
    final NavDrawer.Host h;
    final NavDrawer drawer;
    final LinearLayout root, tabRow, list;
    final EditText search;
    int tab = 0;

    DrawerIndex(Activity a, NavDrawer.Host h, NavDrawer drawer) {
        this.a = a;
        this.h = h;
        this.drawer = drawer;

        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setVisibility(View.GONE);

        // ---------- العنوان وزر الرجوع ----------
        LinearLayout hd = new LinearLayout(a);
        hd.setOrientation(LinearLayout.HORIZONTAL);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.setPadding(dp(14), dp(14), dp(14), dp(4));

        LinearLayout backBox = new LinearLayout(a);
        backBox.setGravity(Gravity.CENTER);
        backBox.setBackground(round(0, 999, 1, stroke()));
        backBox.addView(new NavIcon(a, NavIcon.BACK, h.sub(), 16));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(30), dp(30));
        blp.setMarginEnd(dp(9));
        hd.addView(backBox, blp);
        backBox.setOnClickListener(v -> drawer.hideIndex());

        TextView title = text("المصحف وفهارسه", 15, h.txt(), true);
        hd.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(hd);

        // ---------- تابات الفهرس ----------
        tabRow = new LinearLayout(a);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tabRow.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabRow.setBackground(round(pill(), 14, 1, stroke()));
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView t = text(TABS[i], 11.5f, h.sub(), true);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> { tab = idx; refresh(); });
            tabRow.addView(t, new LinearLayout.LayoutParams(0, dp(32), 1f));
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.setMargins(dp(14), dp(8), dp(14), 0);
        root.addView(tabRow, tlp);

        // ---------- البحث ----------
        LinearLayout sBox = new LinearLayout(a);
        sBox.setOrientation(LinearLayout.HORIZONTAL);
        sBox.setGravity(Gravity.CENTER_VERTICAL);
        sBox.setPadding(dp(12), 0, dp(12), 0);
        sBox.setBackground(round(h.card(), 13, 1, stroke()));
        sBox.addView(new NavIcon(a, NavIcon.SEARCH, h.sub(), 15));
        search = new EditText(a);
        search.setHint("دوّر على سورة أو رقم صفحة");
        search.setHintTextColor(h.sub());
        search.setTextColor(h.txt());
        search.setTextSize(12.5f);
        search.setTypeface(Fonts.get(a, 0), Typeface.NORMAL);
        search.setBackground(null);
        search.setSingleLine(true);
        search.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        slp.setMarginStart(dp(8));
        sBox.addView(search, slp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { refresh(); }
        });
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(-1, -2);
        sblp.setMargins(dp(14), dp(9), dp(14), 0);
        root.addView(sBox, sblp);

        // ---------- الليستة ----------
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(false);
        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(10), dp(8), dp(10), dp(30)); // سفلي عشان آخر صف مايتغطاش
        sv.addView(list, new LinearLayout.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
    }

    View view() { return root; }

    void refresh() {
        if (list == null) return;
        list.removeAllViews();
        for (int i = 0; i < tabRow.getChildCount(); i++) {
            TextView t = (TextView) tabRow.getChildAt(i);
            boolean on = i == tab;
            // المختار أخضر نور بس — مفيش دهبي في الحالة المختارة
            t.setTextColor(on ? (h.dark() ? 0xFF04120E : 0xFFFFFFFF) : h.sub());
            t.setBackground(round(on ? (h.dark() ? 0xFF1FA97A : h.accent()) : 0, 11, 0, 0));
        }
        search.setVisibility(tab == 3 ? View.GONE : View.VISIBLE);

        if (MushafData.all == null) { try { MushafData.load(a); } catch (Throwable ignored) { } }
        if (MushafData.all == null) { list.addView(empty("المصحف بيفتح… جرّب تاني بعد لحظة")); return; }
        final String q = search.getText().toString().trim();
        final int cur = Math.max(1, MushafData.lastPage(a));

        if (tab == 0) {
            String[] names = Ayat.surahNames(a);
            if (names == null) { list.addView(empty("المصحف بيفتح… جرّب تاني بعد لحظة")); return; }
            int shown = 0;
            for (int n = 1; n <= 114; n++) {
                String nm = names[n - 1];
                if (!q.isEmpty() && !(String.valueOf(n).equals(q) || nm.contains(q))) continue;
                int page = MushafData.pageOf(MushafData.surahFirst[n]);
                row(MushafData.ar(n), "سورة " + nm, "صفحة " + MushafData.ar(page), page == cur, page);
                shown++;
            }
            if (shown == 0) list.addView(empty("مفيش سورة بالاسم ده"));
        } else if (tab == 1) {
            int shown = 0;
            for (int j = 1; j <= 30; j++) {
                if (!q.isEmpty() && !String.valueOf(j).equals(q)) continue;
                int page = MushafData.pageOf(MushafData.firstOfJuz(j));
                row(MushafData.ar(j), "الجزء " + MushafData.ar(j), "صفحة " + MushafData.ar(page), page == cur, page);
                shown++;
            }
            if (shown == 0) list.addView(empty("اكتب رقم الجزء"));
        } else if (tab == 2) {
            int from = Math.max(1, cur - 2);
            int to = Math.min(MushafData.pages(), from + 39);
            for (int p = from; p <= to; p++) row(MushafData.ar(p), "صفحة " + MushafData.ar(p), p == cur ? "إنت هنا" : "", p == cur, p);
        } else {
            row("◷", "آخر موضع قرأت", "صفحة " + MushafData.ar(cur), false, cur);
            List<Integer> bm = MushafData.bookmarks(a);
            if (bm.isEmpty()) {
                list.addView(empty("مفيش علامات لسه.\nدوس النجمة ☆ فوق على أي صفحة، أو اضغط مطوّلاً على آية."));
            } else {
                for (int i = 0; i < Math.min(40, bm.size()); i++) {
                    final int idx = bm.get(i);
                    final int pos = i;
                    if (idx < 0 || idx >= MushafData.all.size()) continue;
                    Ayat.A ay = MushafData.all.get(idx);
                    int page = MushafData.pageOf(idx);
                    // المستخدم بيفكر بـ«صفحة» — فنعرض الصفحة الأول، والآية تبقى تفصيل تحتها
                    LinearLayout r = row("★", "صفحة " + MushafData.ar(page), ay.s + " · آية " + MushafData.ar(ay.a), false, page);
                    LinearLayout del = delBtn();
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(28), dp(28));
                    dlp.setMarginStart(dp(6));
                    r.addView(del, dlp);
                    del.setOnClickListener(v -> removeMark(idx, pos));
                    // الضغط المطوّل كمان — الإيماءة اللي المستخدم متوقعها، ومعاها نفس التراجع
                    r.setOnLongClickListener(v -> { removeMark(idx, pos); return true; });
                }
            }
        }
    }

    // ------------------------------------------------------------------ صفوف

    LinearLayout row(String num, String name, String meta, boolean on, final int page) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(dp(8), dp(6), dp(8), dp(6));
        if (on) r.setBackground(round(h.dark() ? 0x331FA97A : 0x1C0B7A48, 999, 1, h.dark() ? 0x4D1FA97A : 0x330B7A48));

        TextView n = text(num, 10, h.dark() ? 0xFFE9C46A : 0xFFA9761D, true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(round(h.dark() ? 0x14E9C46A : 0x14A9761D, 9, 1, h.dark() ? 0x57E9C46A : 0x4DA9761D));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(dp(26), dp(26));
        nlp.setMarginEnd(dp(10));
        r.addView(n, nlp);

        TextView nm = text(name, 13, on ? (h.dark() ? 0xFF8FE7C0 : 0xFF06553A) : h.txt(), true);
        nm.setSingleLine(true);
        r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));

        if (meta != null && !meta.isEmpty()) {
            TextView mt = text(meta, 10, h.sub(), false);
            mt.setSingleLine(true);
            r.addView(mt);
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(2);
        list.addView(r, lp);
        r.setOnClickListener(v -> {
            drawer.close();
            h.page(page);
        });
        return r;
    }

    /** زرار حذف صريح (مش مخفي في ضغط مطوّل) + تراجع. */
    LinearLayout delBtn() {
        LinearLayout b = new LinearLayout(a);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(0, 999, 1, stroke()));
        b.addView(new NavIcon(a, NavIcon.CLOSE, h.sub(), 13));
        return b;
    }

    void removeMark(final int idx, final int pos) {
        MushafData.removeBookmark(a, idx);
        refresh();
        drawer.undo("اتشالت العلامة", () -> { MushafData.addBookmarkAt(a, idx, pos); refresh(); });
    }

    View empty(String msg) {
        TextView t = text(msg, 12, h.sub(), false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(24), dp(16), dp(24));
        return t;
    }

    // ------------------------------------------------------------------ مساعدات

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

    int stroke() { return h.dark() ? 0xFF1C3A2C : 0xFFD3E9DF; }
    int pill() { return h.dark() ? 0xFF0E2E23 : 0xFFE4F4EC; }
}
