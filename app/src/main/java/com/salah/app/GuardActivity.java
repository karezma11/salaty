package com.salah.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.util.Calendar;
import java.util.List;

/** شاشة «حارس الأذان»: آخر أذانات طلعت ولا لأ، وإعدادات الموبايل اللي بتوقفه، وزرار لكل واحد. */
public class GuardActivity extends BaseActivity {

    private LinearLayout list;
    private TextView sub;
    private float d;
    /** لون «ماطلعش»: برتقاني غامق على الفاتح، وفاتح على الغامق. */
    private int bad;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_simple_list);
        d = getResources().getDisplayMetrics().density;
        bad = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES ? 0xFFF2A06A : 0xFFB3541E;
        TextView title = findViewById(R.id.screenTitle);
        title.setText("حارس الأذان");
        Ui.applyNaskh(title, true);
        sub = findViewById(R.id.screenSub);
        sub.setText("بيراجع إن كل أذان طلع في وقته");
        list = findViewById(R.id.list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // كل رجعة من الإعدادات بتعيد الفحص
        render();
    }

    private void render() {
        list.removeAllViews();
        List<GuardLog.Entry> last = AdhanGuard.history(this);
        GuardLog.Entry lost = null;
        int known = 0;
        for (GuardLog.Entry e : last) {
            int s = AdhanGuard.status(this, e);
            if (s != GuardLog.UNKNOWN) known++;
            if (lost == null && (s == GuardLog.MISSED || s == GuardLog.BROKEN)) lost = e;
        }
        List<AdhanGuard.Check> checks = AdhanGuard.checks(this);
        summary(last, known, lost);

        header("إعدادات الموبايل");
        LinearLayout box = card();
        for (AdhanGuard.Check k : checks) check(box, k);
        if (AdhanCheck.knownMaker()) {
            // مفيش طريقة نعرف بيها من الكود هي مفعّلة ولا لأ، فمن غير علامة صح أو غلط
            line(box, "التشغيل التلقائي", AdhanCheck.makerName()
                    + " بيحتاج تفعّله لصلاتي مرة واحدة", 0, "افتح",
                    v -> AdhanGuard.fix(this, AdhanGuard.FIX_AUTOSTART));
        }

        header("جرّب بنفسك");
        LinearLayout tryBox = card();
        text(tryBox, "أذان حقيقي بعد دقيقة: دوس، واقفل الشاشة، وسيب الموبايل.", 14, R.color.ink_soft, false);
        LinearLayout row = row(tryBox);
        button(row, "جرّب الأذان بعد دقيقة", true, v -> {
            AdhanCheck.testInOneMinute(this);
            Toast.makeText(this, "اقفل الشاشة واستنى دقيقة", Toast.LENGTH_LONG).show();
        });
        button(row, "انسخ التقرير", false, v -> copy());

        if (!last.isEmpty()) {
            header("آخر الأذانات");
            LinearLayout log = card();
            for (GuardLog.Entry e : last) entry(log, e);
        }
    }

    // ---------- الأجزاء ----------

    private void summary(List<GuardLog.Entry> last, int known, GuardLog.Entry lost) {
        LinearLayout box = card();
        if (known == 0) {
            text(box, "الحارس لسه بادئ", 19, R.color.green_700, true);
            text(box, "من دلوقتي هيراجع كل أذان، والنتيجة هتبان هنا.", 14, R.color.ink_soft, false);
        } else if (lost == null) {
            text(box, "الأذان شغّال كويس", 19, R.color.green_700, true);
            text(box, known == 1 ? "آخر أذان طلع."
                    : "آخر " + Ui.arabicDigits(known) + " أذانات طلعوا.", 14, R.color.ink_soft, false);
        } else {
            TextView t = text(box, AdhanGuard.title(lost), 19, R.color.ink, true);
            t.setTextColor(bad);
            text(box, AdhanGuard.reason(this, lost), 14, R.color.ink_soft, false);
        }
        dots(box, last);
        if (lost != null) {
            int fix = AdhanGuard.likelyFix(this);
            button(row(box), AdhanGuard.fixLabel(fix), true, v -> AdhanGuard.fix(this, fix));
            AdhanGuard.seen(this, lost);
        }
        text(box, "الجاي: " + upcoming(), 14, R.color.ink, false).setPadding(0, px(10), 0, 0);
    }

    /** نقطة لكل أذان، الأقدم من اليمين: خضرا طلع، برتقاني ماطلعش، رمادي مش معروف. */
    private void dots(LinearLayout box, List<GuardLog.Entry> last) {
        if (last.isEmpty()) return;
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, px(12), 0, 0);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        for (int i = last.size() - 1; i >= 0; i--) {
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(color(AdhanGuard.status(this, last.get(i))));
            dot.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(14), px(14));
            lp.setMarginEnd(px(8));
            row.addView(dot, lp);
        }
        box.addView(row);
    }

    private int color(int status) {
        switch (status) {
            case GuardLog.ON_TIME:
                return ContextCompat.getColor(this, R.color.green_500);
            case GuardLog.LATE:
                return ContextCompat.getColor(this, R.color.gold);
            case GuardLog.MISSED:
            case GuardLog.BROKEN:
                return bad;
            default:
                return ContextCompat.getColor(this, R.color.divider);
        }
    }

    private String upcoming() {
        long[] next = Scheduler.nextPrayer(this);
        int mode = Prefs.adhanMode(this, (int) next[0]);
        return PrayerTimes.NAMES[(int) next[0]] + " " + AdhanGuard.clock(next[1])
                + (mode == Prefs.MODE_ADHAN ? "" : mode == Prefs.MODE_NOTIFY
                ? " (إشعار من غير صوت)" : " (أذانها مقفول من الإعدادات)");
    }

    private void entry(LinearLayout box, GuardLog.Entry e) {
        int s = AdhanGuard.status(this, e);
        String what;
        switch (s) {
            case GuardLog.ON_TIME:
                what = e.result == GuardLog.NOTIFIED ? "الإشعار وصل في وقته" : "طلع في وقته";
                break;
            case GuardLog.LATE:
                long m = Math.max(1, (e.fired - e.due) / 60000L);
                what = "اتأخر " + (m >= 60 ? "أكتر من ساعة" : Ui.arabicDigits(m) + " دقيقة");
                break;
            case GuardLog.MISSED:
                what = "ماطلعش: النظام ماصحّاش التطبيق";
                break;
            case GuardLog.BROKEN:
                what = e.result == GuardLog.BLOCKED ? "التنبيه وصل والنظام منع الصوت"
                        : "التنبيه وصل والصوت فشل";
                break;
            default:
                what = "الموبايل كان مقفول أو الساعة اتغيّرت";
        }
        line(box, PrayerTimes.NAMES[e.prayer] + " " + AdhanGuard.clock(e.due) + "  ·  " + day(e.due),
                what, color(s), null, null);
    }

    private static String day(long at) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(at);
        if (same(a, b)) return "النهارده";
        b.add(Calendar.DAY_OF_MONTH, -1);
        return same(a, b) ? "امبارح" : new java.text.SimpleDateFormat("EEEE",
                new java.util.Locale("ar")).format(new java.util.Date(at));
    }

    private static boolean same(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private void check(LinearLayout box, AdhanGuard.Check k) {
        line(box, k.label, k.value, k.ok ? ContextCompat.getColor(this, R.color.green_500) : bad,
                k.ok ? null : k.fix == AdhanGuard.FIX_VOLUME ? "علّيه" : "اسمح",
                k.ok ? null : v -> AdhanGuard.fix(this, k.fix));
    }

    private void copy() {
        StringBuilder b = new StringBuilder(AdhanCheck.report(this)).append("\n\nحارس الأذان:");
        for (GuardLog.Entry e : AdhanGuard.history(this)) {
            b.append('\n').append(PrayerTimes.NAMES[e.prayer]).append(' ')
                    .append(day(e.due)).append(' ').append(AdhanGuard.clock(e.due))
                    .append(e.fired == 0 ? " ماطلعش" : " وصل بعد "
                            + (e.fired - e.due) / 1000 + " ث، نتيجة " + e.result);
        }
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText("حارس الأذان", b.toString()));
        Toast.makeText(this, "التقرير اتنسخ، ابعته لو الأذان مابيشتغلش", Toast.LENGTH_LONG).show();
    }

    // ---------- عناصر ----------

    private int px(float dp) {
        return Math.round(dp * d);
    }

    private void header(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15);
        t.setTextColor(ContextCompat.getColor(this, R.color.green_700));
        Ui.applyNaskh(t, true);
        t.setPadding(px(24), px(8), px(24), px(8));
        list.addView(t);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(18));
        bg.setColor(ContextCompat.getColor(this, R.color.surface));
        box.setBackground(bg);
        box.setPadding(px(16), px(14), px(16), px(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(px(16), 0, px(16), px(14));
        list.addView(box, lp);
        return box;
    }

    private TextView text(LinearLayout box, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(ContextCompat.getColor(this, color));
        if (bold) Ui.applyNaskh(t, true);
        box.addView(t);
        return t;
    }

    /** سطر: نقطة بلون الحالة، والكلام، وزرار تصليح لو فيه. */
    private void line(LinearLayout box, String label, String value, int dotColor, String action,
                      View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(52));
        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(dotColor == 0 ? ContextCompat.getColor(this, R.color.divider) : dotColor);
        dot.setBackground(g);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(px(11), px(11));
        dlp.setMarginEnd(px(12));
        row.addView(dot, dlp);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        text(words, label, 15, R.color.ink, false);
        text(words, value, 13, R.color.ink_soft, false);
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) row.addView(pill(action, true, click));
        box.addView(row);
    }

    private LinearLayout row(LinearLayout box) {
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(12);
        box.addView(row, lp);
        return row;
    }

    private void button(LinearLayout row, String s, boolean main, View.OnClickListener click) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, main ? 1.4f : 1f);
        if (row.getChildCount() > 0) lp.setMarginStart(px(8));
        row.addView(pill(s, main, click), lp);
    }

    private TextView pill(String s, boolean main, View.OnClickListener click) {
        TextView b = new TextView(this);
        b.setText(s);
        b.setTextSize(14);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
        b.setTextColor(main ? 0xFFFFFFFF : ContextCompat.getColor(this, R.color.green_700));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(14));
        // أخضر ثابت: أخضر الوضع الليلي فاتح على كلام أبيض
        bg.setColor(main ? 0xFF0B5D3B : ContextCompat.getColor(this, R.color.green_100));
        b.setBackground(bg);
        b.setPadding(px(14), px(10), px(14), px(10));
        b.setMinHeight(px(48));
        b.setMinWidth(px(64));
        b.setOnClickListener(click);
        return b;
    }
}
