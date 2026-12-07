package com.elgonady.ayahwall;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The home surface: everything the app does, one tap away, in plain Arabic.
 * Ayah of the day and search at the top, then the six sections, then the way to
 * the widgets. Nothing here is a setting.
 */
public class HomePage {
    final MainActivity a;

    HomePage(MainActivity a) { this.a = a; }

    View build() {
        LinearLayout root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);

        TextView title = a.text("نور الجنيدي", 26, a.TXT, true);
        root.addView(title);
        TextView sub = a.text("القرآن والأذكار والصلاة، في مكان واحد", 13, a.SUB, false);
        sub.setPadding(0, a.dp(4), 0, a.dp(16));
        root.addView(sub);

        // ---- search
        LinearLayout search = a.card();
        search.setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(14));
        LinearLayout srow = new LinearLayout(a);
        srow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sh = a.text("دوّر على آية أو كلمة", 14, a.SUB, false);
        srow.addView(sh, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView go = a.text("بحث", 13, android.graphics.Color.WHITE, true);
        go.setGravity(Gravity.CENTER);
        go.setPadding(a.dp(18), a.dp(8), a.dp(18), a.dp(8));
        go.setBackground(a.round(a.ACC, 18, 0, 0));
        srow.addView(go);
        search.addView(srow);
        search.setOnClickListener(v -> openSearch());
        go.setOnClickListener(v -> openSearch());
        root.addView(search);

        // ---- ayah of the day
        Ayat.A day = Ayat.ofDay(a);
        if (day != null) {
            root.addView(a.section("آية اليوم"));
            LinearLayout c = a.card();
            TextView t = a.text(day.t, 18, a.TXT, false);
            t.setLineSpacing(0, 1.45f);
            // A long ayah should not push the sections off the screen: show the first lines, tap opens the whole ayah.
            if (day.t != null && day.t.length() > 200) {
                t.setMaxLines(6);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            c.addView(t);
            TextView ref = a.text(day.ref(), 12, a.ACC, true);
            ref.setPadding(0, a.dp(10), 0, 0);
            c.addView(ref);
            c.setOnClickListener(v -> openReader(MushafData.pageOf(MushafData.indexOf(day.n, day.a))));
            root.addView(c);
        }

        // ---- keep reading
        final int lp = MushafData.lastPage(a);
        if (lp > 0) {
            LinearLayout c = a.card();
            c.setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(14));
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(a.text("كمّل من حيث وقفت", 14, a.TXT, true));
            col.addView(a.text("صفحة " + MushafData.ar(lp), 12, a.SUB, false));
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView b = a.text("افتح", 13, android.graphics.Color.WHITE, true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(a.dp(20), a.dp(8), a.dp(20), a.dp(8));
            b.setBackground(a.round(a.ACC, 18, 0, 0));
            row.addView(b);
            c.addView(row);
            c.setOnClickListener(v -> openReader(lp));
            b.setOnClickListener(v -> openReader(lp));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
            clp.topMargin = a.dp(12);
            root.addView(c, clp);
        }

        // ---- the six sections
        root.addView(a.section("الأقسام"));
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        addRow(grid,
            tile("المصحف", "٦٠٤ صفحات وتفسير", () -> openReader(lp > 0 ? lp : 1)),
            tile("الأذكار", "صباح ومساء بعدّاد", () -> a.showTab(2)));
        addRow(grid,
            tile("السبحة", "عدّاد التسبيح", () -> a.showTab(6)),
            tile("الصلاة والقبلة", "المواقيت والأذان", () -> a.showTab(3)));
        addRow(grid,
            tile("الصلاة على النبي", "صيغ وعدّاد لكل صيغة", () -> a.showTab(9)),
            tile("بعد الصلاة", "أذكار بعد كل صلاة", () -> a.showTab(3)));
        addRow(grid,
            tile("الختمة", "وردك اليومي", () -> a.showTab(5)),
            tile("الخلفيات", "آية على شاشتك", () -> a.showTab(0)));
        root.addView(grid);

        // ---- widgets
        TextView wid = a.text("عايز آية على شاشتك؟ ضيف ويدجت «نور» من شاشة الويدجتس في الموبايل.", 12, a.SUB, false);
        wid.setLineSpacing(0, 1.3f);
        wid.setPadding(a.dp(4), a.dp(18), 0, 0);
        root.addView(wid);

        return sv;
    }

    interface Act { void run(); }

    View tile(String label, String hint, final Act act) {
        LinearLayout c = a.card();
        c.setPadding(a.dp(16), a.dp(16), a.dp(16), a.dp(16));
        c.addView(a.text(label, 17, a.TXT, true));
        TextView h = a.text(hint, 11, a.SUB, false);
        h.setPadding(0, a.dp(6), 0, 0);
        c.addView(h);
        c.setOnClickListener(v -> act.run());
        return c;
    }

    void addRow(LinearLayout grid, View left, View right) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp1.bottomMargin = a.dp(10);
        lp1.leftMargin = a.dp(5);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp2.bottomMargin = a.dp(10);
        lp2.rightMargin = a.dp(5);
        row.addView(left, lp1);
        row.addView(right, lp2);
        grid.addView(row);
    }

    void openReader(int page) {
        Intent i = new Intent(a, MushafActivity.class);
        i.putExtra("page", page);
        a.startActivity(i);
    }

    void openSearch() {
        Intent i = new Intent(a, MushafActivity.class);
        i.putExtra("search", true);
        a.startActivity(i);
    }
}
