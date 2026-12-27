package com.elgonady.ayahwall;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * "ادعم التطبيق": an optional way to support the app.
 * Nothing is locked behind it, nothing changes if you skip it.
 * The number is shown once and copies with a single tap so it cannot be mistyped.
 */
public class Support {
    /** The support number, exactly as it should be sent. */
    public static final String NUMBER = "01507952002";
    /** Same number in international form, for WhatsApp. */
    public static final String WA_NUMBER = "201507952002";
    static final String WA_TEXT = "السلام عليكم أستاذ عبدالله، أنا بستخدم تطبيق نور الجنيدي وحبيت أشكرك عليه.";

    static String waUrl() {
        try {
            return "https://wa.me/" + WA_NUMBER + "?text=" + java.net.URLEncoder.encode(WA_TEXT, "UTF-8");
        } catch (Exception e) {
            return "https://wa.me/" + WA_NUMBER;
        }
    }

    /** One tap: the number lands in the clipboard. */
    static void copy(MainActivity a) {
        try {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("رقم الدعم", NUMBER));
            Toast.makeText(a, "الرقم اتنسخ", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(a, "الرقم: " + NUMBER, Toast.LENGTH_LONG).show();
        }
    }

    static void whatsapp(MainActivity a) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(waUrl())));
        } catch (Exception e) {
            Toast.makeText(a, "واتساب مش متثبت على الموبايل", Toast.LENGTH_SHORT).show();
        }
    }

    /** The support card, used inside the About tab and inside the dialog. */
    static LinearLayout card(final MainActivity a) {
        LinearLayout c = a.card();

        TextView h = a.text("لو حابب تدعم التطبيق", 16, a.TXT, true);
        c.addView(h);

        TextView d = a.text("التطبيق مجاني بالكامل وكل حاجة فيه مفتوحة. الدعم اختياري تماماً، ومش بيقفل أي ميزة ولا بيغيّر أي حاجة في التطبيق.", 13, a.SUB, false);
        d.setLineSpacing(0, 1.3f);
        d.setPadding(0, a.dp(8), 0, 0);
        c.addView(d);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(a.dp(18), a.dp(16), a.dp(18), a.dp(14));
        box.setBackground(a.round(a.dark ? 0xFF123024 : 0xFFE4F4EC, 20, 1, a.ACC));
        TextView num = a.text(NUMBER, 24, a.ACC, true);
        num.setGravity(Gravity.CENTER);
        num.setLetterSpacing(0.06f);
        box.addView(num);
        TextView hint = a.text("اضغط على الرقم يتنسخ", 12, a.SUB, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, a.dp(6), 0, 0);
        box.addView(hint);
        box.setOnClickListener(v -> copy(a));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = a.dp(14);
        c.addView(box, blp);

        TextView ways = a.text("فودافون كاش أو إنستاباي على نفس الرقم.", 12, a.SUB, false);
        ways.setPadding(0, a.dp(10), 0, 0);
        c.addView(ways);

        Button wa = a.button("كلّم الأستاذ على واتساب", false);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, a.dp(46));
        wl.topMargin = a.dp(12);
        c.addView(wa, wl);
        wa.setOnClickListener(v -> whatsapp(a));

        return c;
    }

    /** Same content as a dialog, opened from the settings page. */
    static void show(final MainActivity a) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(a.dp(4), a.dp(4), a.dp(4), a.dp(4));
        wrap.addView(card(a));
        // أقصى ارتفاع ٧٠٪ من الشاشة، وإلا المحتوى الطويل بيطلع بره الديالوج
        final int cap = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.70f);
        ScrollView sv = new ScrollView(a) {
            @Override protected void onMeasure(int wSpec, int hSpec) {
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        };
        sv.addView(wrap);
        Dlg.custom(a, "ادعم التطبيق", sv, new String[]{"تمام"}, new Runnable[]{null});
    }
}
