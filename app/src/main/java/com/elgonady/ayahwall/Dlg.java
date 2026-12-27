package com.elgonady.ayahwall;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * ديالوجات التطبيق بالتصميم الداخلي المعتمد — مفيش «ديالوج نظام» تاني.
 * السبب: ديالوج النظام بيطلع أبيض في الوضع الغامق، وشريط أزراره بيقص الكلمة العربية
 * (زي «إلغاء» اللي كانت بتطلع «لغاء»). هنا العنوان والحقل والأزرار كلهم بنفس ألوان
 * الشاشة اللي فتحته: نفس الكروت، نفس الـpill، نفس اللمس ٤٤–٤٨dp.
 */
public class Dlg {

    public interface Pick { void on(int i); }
    public interface OnText { void run(String s); }

    /** القارئ عنده وضعه الخاص (نهاري/ليلي/سيبيا)، فديالوجاته تتبع وضعه هو مش ثيم التطبيق. */
    static boolean dark(Context c) {
        if (c instanceof MushafActivity) return ((MushafActivity) c).dark;
        return Prefs.dark(c);
    }

    static int cardBg(Context c) { return dark(c) ? 0xFF0C1F18 : 0xFFFFFFFF; }
    static int txt(Context c) { return dark(c) ? 0xFFE9F5EF : 0xFF0F2A20; }
    static int sub(Context c) { return dark(c) ? 0xFF9CBBAE : 0xFF4B6B5E; }
    static int acc(Context c) { return dark(c) ? 0xFF34D399 : 0xFF0B7A48; }
    static int onAcc(Context c) { return dark(c) ? 0xFF052E20 : 0xFFFFFFFF; }
    static int stroke(Context c) { return dark(c) ? 0xFF123024 : 0xFFD3E9DF; }
    static int pill(Context c) { return dark(c) ? 0xFF123024 : 0xFFE4F4EC; }
    static int gold(Context c) { return dark(c) ? 0xFFE9C46A : 0xFFA9761D; }
    static int selBg(Context c) { return dark(c) ? 0x331FA97A : 0x1C0B7A48; }
    static int selBd(Context c) { return dark(c) ? 0x4D1FA97A : 0x330B7A48; }

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    static GradientDrawable round(Context c, int color, float r, int strokeW, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, r));
        if (strokeW > 0) g.setStroke(dp(c, strokeW), strokeColor);
        return g;
    }

    static TextView text(Activity a, String s, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Fonts.get(a, 0), bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    /** الغلاف: كارت بزوايا مدوّرة على خلفية شفافة، عرضه ثابت ومريح على كل المقاسات. */
    static LinearLayout card(Activity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 16));
        box.setBackground(round(a, cardBg(a), 22, 1, stroke(a)));
        return box;
    }

    static void head(Activity a, LinearLayout box, String title) {
        if (title == null || title.isEmpty()) return;
        TextView t = text(a, title, 17, txt(a), true);
        box.addView(t);
    }

    static AlertDialog last;

    static void dismissTop() {
        if (last != null && last.isShowing()) last.dismiss();
    }

    static AlertDialog show(Activity a, View content) {
        AlertDialog d = new AlertDialog.Builder(a).setView(content).create();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setDimAmount(0.55f);
        }
        d.show();
        last = d;
        int w = a.getResources().getDisplayMetrics().widthPixels - dp(a, 40);
        d.getWindow().setLayout(Math.min(w, dp(a, 400)), ViewGroup.LayoutParams.WRAP_CONTENT);
        return d;
    }

    // ---------------------------------------------------------------- أزرار

    static TextView button(Activity a, String label, boolean primary) {
        TextView b = text(a, label, 14.5f, primary ? onAcc(a) : txt(a), true);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setBackground(primary ? round(a, acc(a), 24, 0, 0) : round(a, pill(a), 24, 0, 0));
        b.setMinHeight(dp(a, 48));
        b.setClickable(true);
        b.setPadding(dp(a, 10), dp(a, 12), dp(a, 10), dp(a, 12));
        return b;
    }

    /** صف أزرار: كل زرار بياخد نفس العرض، والترتيب RTL زي باقي الشاشات. */
    static LinearLayout buttons(Activity a, LinearLayout box) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(a, 16);
        box.addView(row, lp);
        return row;
    }

    static void addButton(Activity a, LinearLayout row, String label, boolean primary, final Runnable onClick, final AlertDialog[] holder) {
        if (label == null || label.isEmpty()) return;
        TextView b = button(a, label, primary);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 48), 1f);
        lp.setMarginStart(dp(a, 8));
        row.addView(b, lp);
        b.setOnClickListener(v -> {
            if (holder != null && holder[0] != null) holder[0].dismiss();
            if (onClick != null) onClick.run();
        });
    }

    // ---------------------------------------------------------------- الأنواع

    /** ليستة اختيار — سور، أجزاء، أصوات، مدن… بتبدأ من فوق وبتscroll لو طويلة. */
    public static void pick(Activity a, String title, String[] items, int sel, final Pick cb) {
        final AlertDialog[] h = new AlertDialog[1];
        LinearLayout box = card(a);
        head(a, box, title);
        // الليستة الطويلة (١١٤ سورة، ٢٤٠ ربع) بتاخد ٦٢٪ من الشاشة بالكتير وبتscroll جواها
        final int cap = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.62f);
        ScrollView sv = new ScrollView(a) {
            @Override protected void onMeasure(int wSpec, int hSpec) {
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = dp(a, 10);
        box.addView(sv, slp);
        sv.addView(list, new LinearLayout.LayoutParams(-1, -2));
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            LinearLayout r = new LinearLayout(a);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            r.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
            r.setMinimumHeight(dp(a, 48));
            boolean on = i == sel;
            if (on) r.setBackground(round(a, selBg(a), 14, 1, selBd(a)));
            TextView t = text(a, items[i], 14.5f, on ? acc(a) : txt(a), on);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            if (on) {
                TextView c = text(a, "✓", 14, acc(a), true);
                r.addView(c);
            }
            if (i > 0) {
                View sep = new View(a);
                sep.setBackgroundColor(stroke(a));
                LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(a, 0.7f)));
                sepLp.setMarginStart(dp(a, 12));
                list.addView(sep, sepLp);
            }
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
            r.setOnClickListener(v -> { if (h[0] != null) h[0].dismiss(); if (cb != null) cb.on(idx); });
        }
        LinearLayout row = buttons(a, box);
        addButton(a, row, "إلغاء", false, null, h);
        h[0] = show(a, box);
    }

    /** رسالة + أزرار. */
    public static void msg(Activity a, String title, String body, String okLabel, final Runnable ok, String cancelLabel, final Runnable cancel) {
        LinearLayout box = card(a);
        head(a, box, title);
        if (body != null && !body.isEmpty()) {
            TextView b = text(a, body, 13.5f, sub(a), false);
            b.setLineSpacing(0, 1.35f);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
            blp.topMargin = dp(a, 10);
            box.addView(b, blp);
        }
        final AlertDialog[] h = new AlertDialog[1];
        LinearLayout row = buttons(a, box);
        if (cancelLabel != null && !cancelLabel.isEmpty()) addButton(a, row, cancelLabel, false, cancel, h);
        addButton(a, row, okLabel, true, ok, h);
        h[0] = show(a, box);
    }

    /** حقل إدخال واحد. */
    public static void form(Activity a, String title, String hint, String okLabel, int inputType, final OnText cb) {
        LinearLayout box = card(a);
        head(a, box, title);
        final EditText e = new EditText(a);
        e.setHint(hint);
        e.setTextColor(txt(a));
        e.setHintTextColor(sub(a));
        e.setInputType(inputType == 0 ? InputType.TYPE_CLASS_TEXT : inputType);
        e.setTextSize(15);
        e.setTypeface(Fonts.get(a, 0), Typeface.NORMAL);
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        e.setSingleLine(true);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = dp(a, 10);
        box.addView(e, elp);
        final AlertDialog[] h = new AlertDialog[1];
        LinearLayout row = buttons(a, box);
        addButton(a, row, "إلغاء", false, null, h);
        addButton(a, row, okLabel, true, () -> { if (cb != null) cb.run(e.getText().toString()); }, h);
        h[0] = show(a, box);
        e.requestFocus();
    }

    /** ديالوج بمحتوى جاهز (آية وتفسير، علامات…) وأزرار بتحددها. */
    public static void custom(Activity a, String title, View body, String[] labels, final Runnable[] actions) {
        LinearLayout box = card(a);
        head(a, box, title);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = dp(a, 8);
        box.addView(body, blp);
        final AlertDialog[] h = new AlertDialog[1];
        // زرارين في الصف بالكتير — الكلمة العربية ما تتقصّش
        LinearLayout row = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % 2 == 0) row = buttons(a, box);
            final Runnable r = actions != null && i < actions.length ? actions[i] : null;
            addButton(a, row, labels[i], i == 0, r, h);
        }
        h[0] = show(a, box);
    }
}
