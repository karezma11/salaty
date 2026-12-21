package com.salah.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.Calendar;

/** «الأسبوع في دايرة»: دايرة آخر ٧ أيام، وجدول يوم × صلاة، وسطر عن أكتر صلاة ناقصة. */
final class PrayerStatsView {

    private static final int GOLD = 0xFFE2B04A;
    private static final int LOOK_BACK = 400;
    private static final String[] WEEKDAYS = {"الأحد", "الاتنين", "التلات", "الأربع",
            "الخميس", "الجمعة", "السبت"};

    private PrayerStatsView() {
    }

    static void fill(LinearLayout box) {
        Context c = box.getContext();
        box.removeAllViews();
        int[][] states = new int[LOOK_BACK][PrayerLog.FARD.length];
        for (int d = 0; d < LOOK_BACK; d++) {
            for (int i = 0; i < PrayerLog.FARD.length; i++) {
                states[d][i] = PrayerLog.state(c, d, PrayerLog.FARD[i]);
            }
        }
        box.addView(hero(c, states));
        box.addView(table(c, states));
        box.addView(tip(c, PrayerStats.tip(states)));
    }

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        Ui.applyNaskh(t, bold);
        return t;
    }

    private static LinearLayout card(Context c, int background, boolean vertical) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        l.setBackgroundResource(background);
        l.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(c, 16), 0, dp(c, 16), dp(c, 12));
        l.setLayoutParams(lp);
        return l;
    }

    private static View hero(Context c, int[][] states) {
        LinearLayout hero = card(c, R.drawable.bg_stats_hero, false);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        int prayed = PrayerStats.count(states, 7, false);
        hero.addView(new Ring(c, prayed, 35), new LinearLayout.LayoutParams(dp(c, 108), dp(c, 108)));

        LinearLayout side = new LinearLayout(c);
        side.setOrientation(LinearLayout.VERTICAL);
        side.addView(text(c, "آخر ٧ أيام", 19, 0xFFFFFFFF, true));
        String sub = Ui.arabicDigits(PrayerStats.count(states, 7, true)) + " في جماعة";
        int[] onTime = PrayerLog.onTime(c, 7);
        if (onTime[1] > 0) sub += " · " + Ui.arabicDigits(onTime[0]) + " في وقتها";
        side.addView(text(c, sub, 13, 0xFFCFEBDD, false));

        int streak = PrayerStats.streak(states);
        TextView chip = text(c, streak == 0 ? "☾ ابدأ سلسلة: يوم كامل بالخمس"
                : "☾ " + PrayerStats.days(streak) + " متتالية كاملة", 13, GOLD, true);
        chip.setBackgroundResource(R.drawable.bg_stats_chip);
        chip.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.topMargin = dp(c, 6);
        side.addView(chip, cp);

        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1);
        sp.setMarginStart(dp(c, 14));
        hero.addView(side, sp);
        return hero;
    }

    private static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(c, 3), 0, dp(c, 3));
        return r;
    }

    private static LinearLayout.LayoutParams cell() {
        return new LinearLayout.LayoutParams(0, -2, 1);
    }

    private static View table(Context c, int[][] states) {
        LinearLayout table = card(c, R.drawable.bg_stats_box, true);
        int ink = ContextCompat.getColor(c, R.color.ink);
        int soft = ContextCompat.getColor(c, R.color.ink_soft);
        int green = ContextCompat.getColor(c, R.color.green_700);
        int nameWidth = dp(c, 66);

        LinearLayout head = row(c);
        head.addView(new View(c), new LinearLayout.LayoutParams(nameWidth, 1));
        for (int p : PrayerLog.FARD) {
            LinearLayout h = new LinearLayout(c);
            h.setOrientation(LinearLayout.VERTICAL);
            h.setGravity(Gravity.CENTER_HORIZONTAL);
            h.addView(new Icon(c, p), new LinearLayout.LayoutParams(dp(c, 22), dp(c, 22)));
            h.addView(text(c, PrayerTimes.NAMES[p], 11, soft, false));
            head.addView(h, cell());
        }
        table.addView(head);

        for (int d = 6; d >= 0; d--) {
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_YEAR, -d);
            LinearLayout r = row(c);
            r.addView(text(c, WEEKDAYS[day.get(Calendar.DAY_OF_WEEK) - 1], 13,
                    d == 0 ? green : ink, d == 0),
                    new LinearLayout.LayoutParams(nameWidth, -2));
            for (int i = 0; i < PrayerLog.FARD.length; i++) {
                LinearLayout holder = new LinearLayout(c);
                holder.setGravity(Gravity.CENTER);
                Dot dot = new Dot(c, states[d][i]);
                dot.setContentDescription(PrayerTimes.NAMES[PrayerLog.FARD[i]] + " "
                        + PrayerLog.label(states[d][i]));
                holder.addView(dot, new LinearLayout.LayoutParams(dp(c, 22), dp(c, 22)));
                r.addView(holder, cell());
            }
            table.addView(r);
        }

        LinearLayout legend = row(c);
        legend.setPadding(0, dp(c, 10), 0, 0);
        int[] states3 = {PrayerLog.JAMAA, PrayerLog.ALONE, PrayerLog.NOT_PRAYED};
        String[] names = {"جماعة", "منفرد", "مش متسجّلة"};
        for (int i = 0; i < 3; i++) {
            legend.addView(new Dot(c, states3[i]),
                    new LinearLayout.LayoutParams(dp(c, 14), dp(c, 14)));
            TextView t = text(c, names[i], 11, soft, false);
            t.setPadding(dp(c, 4), 0, dp(c, 12), 0);
            legend.addView(t);
        }
        table.addView(legend);
        table.addView(text(c, "آخر ٣٠ يوم: "
                + Ui.arabicDigits(PrayerStats.count(states, 30, false)) + " صلاة · "
                + Ui.arabicDigits(PrayerStats.count(states, 30, true)) + " في جماعة",
                12, soft, false));
        return table;
    }

    private static View tip(Context c, String[] tip) {
        LinearLayout box = card(c, R.drawable.bg_stats_tip, true);
        box.addView(text(c, tip[0], 14, ContextCompat.getColor(c, R.color.ink), true));
        box.addView(text(c, tip[1], 12, ContextCompat.getColor(c, R.color.ink_soft), false));
        return box;
    }

    /** الدايرة الدهبية وفي نصها العدد. */
    private static final class Ring extends View {
        private final int value;
        private final int total;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ring(Context c, int value, int total) {
            super(c);
            this.value = value;
            this.total = total;
            setContentDescription(value + " / " + total);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float size = Math.min(getWidth(), getHeight());
            float stroke = size * 0.09f;
            RectF oval = new RectF(stroke, stroke, size - stroke, size - stroke);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0x26FFFFFF);
            cv.drawOval(oval, p);
            p.setColor(GOLD);
            if (value > 0) cv.drawArc(oval, -90, 360f * value / total, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setFakeBoldText(true);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(size * 0.25f);
            cv.drawText(Ui.arabicDigits(value), size / 2, size * 0.53f, p);
            p.setFakeBoldText(false);
            p.setColor(0xFFCFEBDD);
            p.setTextSize(size * 0.11f);
            cv.drawText("من " + Ui.arabicDigits(total), size / 2, size * 0.69f, p);
        }
    }

    /** علامة الصلاة: جماعة (مليانة)، منفرد (فاتحة)، أو دايرة منقّطة. */
    private static final class Dot extends View {
        private final int state;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Dot(Context c, int state) {
            super(c);
            this.state = state;
        }

        @Override
        protected void onDraw(Canvas cv) {
            float s = Math.min(getWidth(), getHeight());
            float mid = s / 2;
            if (state == PrayerLog.NOT_PRAYED) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.09f);
                p.setColor(ContextCompat.getColor(getContext(), R.color.ink_soft));
                p.setAlpha(90);
                p.setPathEffect(new DashPathEffect(new float[]{s * 0.18f, s * 0.12f}, 0));
                cv.drawCircle(mid, mid, mid - s * 0.06f, p);
                return;
            }
            boolean jamaa = state == PrayerLog.JAMAA;
            p.setStyle(Paint.Style.FILL);
            p.setColor(ContextCompat.getColor(getContext(),
                    jamaa ? R.color.green_700 : R.color.green_100));
            cv.drawCircle(mid, mid, mid, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.11f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(jamaa ? 0xFFFFFFFF
                    : ContextCompat.getColor(getContext(), R.color.green_700));
            Path check = new Path();
            check.moveTo(s * 0.30f, s * 0.52f);
            check.lineTo(s * 0.45f, s * 0.66f);
            check.lineTo(s * 0.72f, s * 0.36f);
            cv.drawPath(check, p);
        }
    }

    /** رمز الصلاة (نفس رموز الإشعار الدائم) مصغّر. */
    private static final class Icon extends View {
        private final int prayer;

        Icon(Context c, int prayer) {
            super(c);
            this.prayer = prayer;
        }

        @Override
        protected void onDraw(Canvas cv) {
            int color = ContextCompat.getColor(getContext(), R.color.green_700);
            float scale = Math.min(getWidth(), getHeight()) / 96f;
            cv.save();
            cv.scale(scale, scale);
            if (prayer == PrayerTimes.MAGHRIB) {
                // نص شمس وخط الأفق (رسمة الإشعار فيها أرض غامقة مش مناسبة هنا)
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(color);
                p.setStrokeWidth(5);
                p.setStrokeCap(Paint.Cap.ROUND);
                cv.drawArc(new RectF(20, 36, 76, 92), 180, 180, true, p);
                cv.drawLine(4, 68, 92, 68, p);
            } else {
                TimesCard.drawIcon(cv, prayer, 48, 48, color);
            }
            cv.restore();
        }
    }
}
