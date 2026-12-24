package com.salah.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * كروت الرئيسية اللي بتظهر وقت الحاجة بس: سؤال «ليلة الرؤية»، وأذان ضاع («حارس الأذان»)،
 * وأذكار بعد الصلاة لما يسجّلها.
 */
final class HomeCards {

    private static final int GOLD = 0xFFE2B04A;

    private final Activity a;
    private final LinearLayout box;
    private final float d;
    /** آخر حاجة اترسمت، عشان الرئيسية بتنادي refresh كل ثانية. */
    private String shown = "";
    private long lastCheck;

    HomeCards(Activity a, ViewGroup parent, int index) {
        this.a = a;
        d = a.getResources().getDisplayMetrics().density;
        box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        parent.addView(box, index, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** بيتنادى كل ثانية؛ الفحص نفسه كل ٥ ثواني كفاية. */
    void refresh() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (lastCheck != 0 && now - lastCheck < 5000) return;
        update();
    }

    private void update() {
        lastCheck = android.os.SystemClock.elapsedRealtime();
        try {
            Ruya.State moon = Prefs.ruyaAsk(a) ? Ruya.now(a) : null;
            if (moon != null && moon.kind == Ruya.NONE) moon = null;
            GuardLog.Entry lost = AdhanGuard.problem(a);
            boolean still = lost != null && AdhanGuard.stillTime(a, lost);
            int prayed = PrayerLog.justLogged(a);
            if (prayed >= 0 && AdhkarSessionActivity.afterPrayerDone(a, prayed)) prayed = -1;
            String key = prayed + "|" + (moon == null ? "" : moon.kind + "/" + moon.monthKey + "/" + moon.answer)
                    + "|" + (lost == null ? "" : lost.due + "/" + still + AdhanGuard.likelyFix(a));
            if (key.equals(shown)) return;
            shown = key;
            box.removeAllViews();
            if (moon != null) addMoon(moon);
            if (lost != null) addGuard(lost);
            if (prayed >= 0) addAdhkar(prayed);
        } catch (Exception ignored) {
            // الكروت زيادة: لو حصل خطأ الرئيسية تكمّل عادي
        }
    }

    private void addMoon(Ruya.State s) {
        LinearLayout card = card(new int[]{0xFF0B2D3B, RamadanArt.NAVY});
        boolean done = s.answer != 0;
        text(card, "☾  ليلة الرؤية", 13, GOLD, false);
        if (done) {
            // «اتسجّل: بكرة رمضان» وزرار تغيير
            text(card, "اتسجّل: " + (s.answer == s.first ? Ruya.firstLabel(s) : Ruya.secondLabel(s)),
                    19, 0xFFFFFFFF, true);
            LinearLayout row = row(card);
            button(row, "غيّر", false, v -> answer(s, 0));
            return;
        }
        text(card, Ruya.question(s), 19, 0xFFFFFFFF, true);
        text(card, "اختار اللي اتعلن، والعدّ والسحور والإمساكية هيتظبطوا عليه.", 13,
                0xFFCFEBDD, false);
        LinearLayout row = row(card);
        button(row, Ruya.firstLabel(s), true, v -> answer(s, s.first));
        button(row, Ruya.secondLabel(s), true, v -> answer(s, s.first + 1));
    }

    private void answer(Ruya.State s, long jd) {
        Ruya.answer(a, s.monthKey, jd);
        update();
    }

    /** لسه مسجّل صلاة: أذكار بعدها بضغطة، وبيختفي لوحده بعد نص ساعة. */
    private void addAdhkar(int prayer) {
        LinearLayout card = card(new int[]{0xFF0B5A3C, 0xFF073D28});
        text(card, "تقبّل الله", 13, 0xFFF3D27A, false);
        text(card, "أذكار بعد صلاة " + PrayerTimes.NAMES[prayer], 18, 0xFFFFFFFF, true);
        LinearLayout row = row(card);
        button(row, "ابدأ", true, v -> a.startActivity(
                AdhkarSessionActivity.open(a, AdhkarSession.AFTER_PRAYER, prayer)));
        button(row, "مش دلوقتي", false, v -> {
            PrayerLog.forgetLogged(a);
            update();
        });
    }

    private void addGuard(GuardLog.Entry e) {
        LinearLayout card = card(new int[]{0xFF5A3A0C, 0xFF3E2A0A});
        text(card, "حارس الأذان", 13, 0xFFF3D27A, false);
        text(card, AdhanGuard.title(e), 18, 0xFFFFFFFF, true);
        text(card, AdhanGuard.reason(a, e), 13, 0xFFF6E7C4, false);
        LinearLayout row = row(card);
        int fix = AdhanGuard.likelyFix(a);
        button(row, AdhanGuard.fixLabel(fix), true, v -> AdhanGuard.fix(a, fix));
        LinearLayout second = row(card);
        button(second, "التفاصيل", false,
                v -> a.startActivity(new Intent(a, GuardActivity.class)));
        button(second, "تمام", false, v -> {
            AdhanGuard.seen(a, e);
            update();
        });
    }

    // ---------- عناصر ----------

    private LinearLayout card(int[] colors) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        bg.setCornerRadius(20 * d);
        card.setBackground(bg);
        int p = Math.round(16 * d);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(p, p, p, 0);
        box.addView(card, lp);
        return card;
    }

    private void text(LinearLayout card, String s, int sp, int color, boolean title) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (title) Ui.applyNaskh(t, true);
        card.addView(t);
    }

    private LinearLayout row(LinearLayout card) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(12 * d);
        card.addView(row, lp);
        return row;
    }

    private void button(LinearLayout row, String label, boolean gold, View.OnClickListener click) {
        TextView b = new TextView(a);
        b.setText(label);
        b.setTextSize(14);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(gold ? 0xFF20180A : 0xFFFFFFFF);
        b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(14 * d);
        bg.setColor(gold ? GOLD : 0x26FFFFFF);
        b.setBackground(bg);
        int px = Math.round(10 * d);
        b.setPadding(px, px, px, px);
        b.setMinHeight(Math.round(48 * d));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, gold ? 1.4f : 1f);
        if (row.getChildCount() > 0) lp.setMarginStart(Math.round(8 * d));
        row.addView(b, lp);
    }
}
