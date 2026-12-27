package com.elgonady.ayahwall;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * التعليمات داخل التطبيق — شيت من تحت لكل قسم، بنفس الشكل في كل الشاشات.
 *
 * القاعدة: الشرح بيوصف اللي التطبيق بيعمله فعلاً (متطابق مع الكود)، سطرين لكل خطوة،
 * وكل النصوص محلية — يشتغل أوفلاين بالكامل.
 */
public class Help {

    /** الأقسام: العنوان ← خطوات قصيرة. الترتيب هو ترتيب الظهور. */
    static final Map<String, String[]> SECTIONS = new LinkedHashMap<>();

    static {
        SECTIONS.put("العلامات", new String[]{
            "علّم صفحة: في شريط القارئ فوق، دوس النجمة ☆ — بتتحوّل ★ والصفحة اتعلّمت.",
            "علّم آية: اضغط على الآية نفسها، وفي النافذة اللي بتطلع دوس «علّم هنا».",
            "شوف علاماتك: من الدراور ← «المصحف وفهارسه» ← تبويب «علامات»، أو من قائمة القارئ ← «العلامات».",
            "شيل علامة: دوس ✕ اللي جنبها، أو اضغط على العلامة مطوّلاً — وتحتها «رجّعها» ٥ ثواني لو غلطت.",
            "الليستة بتعرض «صفحة ٢٣» الأول وتحتها اسم السورة والآية، عشان تعرف مكانها بسرعة.",
        });
        SECTIONS.put("الفرق بين العلامات والمفضلة", new String[]{
            "العلامات: علامة سريعة على صفحة أو آية ترجع لها وانت بتقرا. بتتخزن جوّه المصحف.",
            "المفضلة: آيات بتحبها وتقراها وتفتح تفسيرها من تبويب «الآيات والمفضلة».",
            "الاتنين منفصلين: اللي في المفضلة مش علامة، واللي عليه علامة مش في المفضلة.",
            "الحذف موجود في الاتنين: العلامة بـ✕ أو ضغط مطوّل، والمفضلة بزرار ♥ — وكله بيرجع بـ«رجّعها».",
        });
        SECTIONS.put("الأذكار", new String[]{
            "دوس «عدّ +» تحت كل ذكر بيزيد العدّاد، والعدد بيتحفظ لليوم.",
            "النصوص من «حصن المسلم» زي ما هي، وكل ذكر بعدّاده.",
            "أذكار الصباح والمساء في قسم لوحدهم فوق.",
        });
        SECTIONS.put("المصحف", new String[]{
            "التنقّل: اسحب بإيدك يمين وشمال، أو دوس على جنب الشاشة.",
            "الفهرس: من الدراور ← «المصحف وفهارسه»، وتختار سور / أجزاء / صفحات / علامات.",
            "الانتقال المباشر: من الدراور ← «الذهاب لصفحة أو آية»، أو من قائمة القارئ نفسها.",
            "حجم الخط: من زرار «أ» في شريط الصفحة تحت — دوس عليه واختار أ− أو أ+، والحجم بيتحفظ.",
            "الأرباع: من الدراور ← «أدوات القارئ» ← «الأحزاب والأرباع».",
            "مظهر الورق: نهاري أو ليلي أو سيبيا من «أدوات القارئ» — واختيارك بيتحفظ.",
            "إبقاء الشاشة: «إبقاء الشاشة شغّالة» في الدراور — الشاشة ما تطفيش وانت بتقرا.",
        });
        SECTIONS.put("الختمة", new String[]{
            "اختار عدد الأيام، والتطبيق يقسّملك المصحف على الأيام ويطلعلك «ورد النهارده».",
            "لما تخلص وردك دوس «خلصت ورد النهارده» — التقدم بيتحفظ وبيوصل لليوم اللي بعده.",
            "تذكير يومي اختياري بيوصلك في نفس الوقت كل يوم.",
            "تقدر تلغي الخطة وتصفّر التقدم من نفس الشاشة.",
        });
        SECTIONS.put("المسبحة", new String[]{
            "دوس على الدايرة تعدّ. العدد بيتحفظ لو قفلت التطبيق ورجعت.",
            "«تصفير العدّاد» بترجّع العدد صفر — الضغط المطوّل على الدايرة بيصفّر كمان.",
            "العدد الكلي بيتجمع لوحده جنب عدّاد الذكر الحالي.",
        });
        SECTIONS.put("المواقيت", new String[]{
            "المواقيت بتتحسب على موبايلك من غير إنترنت، والموقع بيتحدث لما تفتح التطبيق.",
            "الافتراضي: الهيئة المصرية العامة للمساحة — وتقدر تغيّر طريقة الحساب من الشاشة.",
            "٧ أصوات أذان، وتقدر تجرّب الصوت كتنبيه حقيقي بعد دقيقة.",
            "القبلة: بوصلة لو الموبايل فيه حساس، وإلا بتشوف الزاوية بالدرجات من الشمال.",
        });
    }

    public static String[] steps(String title) {
        String[] s = SECTIONS.get(title);
        return s == null ? new String[0] : s;
    }

    /** شيت من تحت: العنوان + خطوات مرقّمة + «تمام». */
    public static void show(final Activity a, String title, String[] steps) {
        if (a == null || a.isFinishing()) return;
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(a, 18), dp(a, 10), dp(a, 18), dp(a, 16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Prefs.dark(a) ? 0xFF0A1B15 : 0xFFFFFFFF);
        bg.setCornerRadii(new float[]{dp(a, 22), dp(a, 22), dp(a, 22), dp(a, 22), 0, 0, 0, 0});
        box.setBackground(bg);

        View handle = new View(a);
        GradientDrawable hb = new GradientDrawable();
        hb.setColor(Prefs.dark(a) ? 0xFF25453A : 0xFFD3E9DF);
        hb.setCornerRadius(dp(a, 3));
        handle.setBackground(hb);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(handle, hlp);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(17);
        t.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        t.setTextColor(Prefs.dark(a) ? 0xFFEAF6F0 : 0xFF0F2A20);
        t.setPadding(0, dp(a, 14), 0, dp(a, 8));
        box.addView(t);

        ScrollView sv = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < steps.length; i++) {
            TextView s = new TextView(a);
            s.setText((i + 1) + ". " + steps[i]);
            s.setTextSize(13.5f);
            s.setLineSpacing(0, 1.35f);
            s.setTextColor(Prefs.dark(a) ? 0xFFA9C4B7 : 0xFF4B6B5E);
            s.setTypeface(Fonts.get(a, 0), Typeface.NORMAL);
            s.setPadding(0, dp(a, 7), 0, dp(a, 7));
            list.addView(s);
        }
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView ok = new TextView(a);
        ok.setText("تمام");
        ok.setTextSize(14.5f);
        ok.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        ok.setGravity(Gravity.CENTER);
        ok.setTextColor(0xFFFFFFFF);
        GradientDrawable ob = new GradientDrawable();
        ob.setColor(0xFF0B7A48);
        ob.setCornerRadius(dp(a, 13));
        ok.setBackground(ob);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, dp(a, 44));
        olp.topMargin = dp(a, 10);
        box.addView(ok, olp);
        ok.setOnClickListener(v -> d.dismiss());

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        d.show();
        if (w != null) w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.96f),
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** «كيف تستخدم نور»: كل الشروح في مكان واحد. */
    public static void index(final Activity a) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(a, 18), dp(a, 10), dp(a, 18), dp(a, 18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Prefs.dark(a) ? 0xFF0A1B15 : 0xFFFFFFFF);
        bg.setCornerRadii(new float[]{dp(a, 22), dp(a, 22), dp(a, 22), dp(a, 22), 0, 0, 0, 0});
        box.setBackground(bg);

        TextView t = new TextView(a);
        t.setText("كيف تستخدم نور");
        t.setTextSize(17);
        t.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        t.setTextColor(Prefs.dark(a) ? 0xFFEAF6F0 : 0xFF0F2A20);
        t.setPadding(0, dp(a, 16), 0, dp(a, 10));
        box.addView(t);

        for (final String sec : SECTIONS.keySet()) {
            TextView row = new TextView(a);
            row.setText(sec);
            row.setTextSize(14.5f);
            row.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
            row.setTextColor(Prefs.dark(a) ? 0xFF8FE7C0 : 0xFF06553A);
            row.setPadding(dp(a, 4), dp(a, 13), dp(a, 4), dp(a, 13));
            GradientDrawable rb = new GradientDrawable();
            rb.setColor(0);
            rb.setCornerRadius(dp(a, 12));
            row.setBackground(rb);
            row.setOnClickListener(v -> { d.dismiss(); show(a, sec, steps(sec)); });
            box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }

        TextView close = new TextView(a);
        close.setText("إغلاق");
        close.setTextSize(13.5f);
        close.setGravity(Gravity.CENTER);
        close.setTextColor(Prefs.dark(a) ? 0xFFA9C4B7 : 0xFF4B6B5E);
        close.setPadding(0, dp(a, 12), 0, dp(a, 4));
        close.setOnClickListener(v -> d.dismiss());
        box.addView(close);

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
        }
        d.show();
        if (w != null) w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.96f),
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }
}
