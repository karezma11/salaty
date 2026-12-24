package com.salah.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «فوانيس الصيام»: ٣٠ فانوس متعلّقين، كل يوم صمته بينوّر فانوسه. وتحتهم ركعات التراويح وأيام القضا
 * اللي بتفضل موجودة بعد رمضان لحد ما تتشطب. مفيش لوم ولا سؤال عن السبب.
 */
public class FastingActivity extends BaseActivity {

    private static final int SOFT = 0xFFCFEBDD;
    private static final int CARD = 0xFF12334A;

    private float d;
    private FastingLog.Month month;
    private String marks;
    /** الليلة اللي عدّاد التراويح بيعدّها: الليلة، أو اللي اختارها من فانوسها. صفر = مفيش. */
    private int night;
    /** اللي اتشطب من القضا وهو فاتح الشاشة، بيفضل باين عشان لو غلطة يرجّعها. */
    private final List<int[]> justRepaid = new ArrayList<>();

    private TextView yearLine, sumLine, note, nightLabel, nightTotal, nightCount, owedTitle;
    private Grid grid;
    private View nightCard, nightStepper;
    private LinearLayout owedList;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;
        AdhkarSessionActivity.scene(this, LanternsArt.TOP, LanternsArt.BOTTOM);

        LinearLayout page = column();
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        page.setPadding(0, 0, 0, dp(20));
        page.addView(new Head(this));
        grid = new Grid(this);
        page.addView(grid, match());
        note = text(15, LanternsArt.GOLD_LIGHT, false);
        note.setGravity(Gravity.CENTER);
        note.setMinHeight(dp(48));
        note.setPadding(dp(20), dp(6), dp(20), dp(6));
        page.addView(note, match());
        page.addView(nightCard = nightCard(), cardPlace());
        page.addView(owedCard(), cardPlace());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // اليوم أو أول الشهر («ليلة الرؤية») ممكن يكونوا اتغيّروا والشاشة مقفولة
        FastingLog.Month fresh = FastingLog.month(this);
        boolean changed = month == null || month.year != fresh.year || month.length != fresh.length
                || month.today != fresh.today;
        month = fresh;
        marks = FastingLog.marks(this, month.year);
        if (changed) grid.build();
        Calendar now = Calendar.getInstance();
        double hours = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
        night = month.night(hours >= Scheduler.timesFor(this, 0)[PrayerTimes.MAGHRIB]);
        // ليلة العيد: آخر ليلة كان فيها تراويح
        if (night == 0 && month.now()) night = month.length;
        refresh();
    }

    private void refresh() {
        yearLine.setText("رمضان " + Ui.arabicDigits(month.year));
        showCounts();
        showNote();
        showNight();
        showOwed();
    }

    private void showCounts() {
        sumLine.setText(FastingLog.summary(this));
        sumLine.setVisibility(sumLine.length() == 0 ? View.GONE : View.VISIBLE);
        int owed = FastingLog.owed(this);
        owedTitle.setText(owed == 0 ? "أيام القضا" : "عليك قضا " + FastingLog.days(owed));
    }

    // ---------- الفوانيس ----------

    private void tap(Lantern v) {
        if (month.today == 0) {
            toast("باقي " + FastingLog.days(month.left) + " على رمضان");
            return;
        }
        if (v.day > month.today) {
            toast("اليوم ده لسه ماجاش");
            return;
        }
        if (v.state == FastingLog.NONE) {
            Haptics.tick(this);
            set(v, FastingLog.FASTED);
        } else {
            choose(v);
        }
    }

    private void choose(Lantern v) {
        char[] states = {FastingLog.FASTED, FastingLog.OWED, FastingLog.NONE};
        // اللي اتقضى يفضل يتشاف في الاختيارات
        String owed = v.state == FastingLog.REPAID ? "عليّ قضا (رجّعه للقايمة)" : "عليّ قضا";
        String[] names = {"صمت", owed, "شيل العلامة", "عدّل تراويح ليلته"};
        for (int i = 0; i < 2; i++) if (states[i] == v.state) names[i] = "✓  " + names[i];
        new AlertDialog.Builder(this)
                .setTitle(Ui.arabicDigits(v.day) + " رمضان")
                .setItems(names, (x, w) -> {
                    if (w < states.length) set(v, states[w]);
                    else openNight(v.day);
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void set(Lantern v, char state) {
        FastingLog.mark(this, month.year, v.day, state);
        marks = FastingLog.marks(this, month.year);
        v.setState(state, true);
        forget(month.year, v.day);
        refresh();
        v.announceForAccessibility(v.getContentDescription());
    }

    private void forget(int year, int day) {
        justRepaid.removeIf(x -> x[0] == year && x[1] == day);
    }

    /** سطر واحد تحت الفوانيس: الأيام اللي من غير علامة، أو كلمة بسيطة. */
    private void showNote() {
        List<Integer> open = FastingLog.unmarked(marks, month.today, month.length);
        note.setOnClickListener(null);
        note.setClickable(false);
        note.setBackground(null);
        note.setVisibility(View.VISIBLE);
        if (month.today == 0) {
            note.setText("هتنوّر معاك يوم بيوم في رمضان");
        } else if (!open.isEmpty()) {
            note.setText(FastingLog.ask(open.size()));
            note.setBackground(pressable(0x00000000, 0, 14));
            note.setOnClickListener(v -> askOpen(open));
        } else if (month.over()) {
            note.setText("تقبّل الله صيامكم");
        } else if (marks.charAt(month.today - 1) == FastingLog.NONE) {
            note.setText("دوس على فانوس النهارده ينوّر");
        } else {
            note.setVisibility(View.GONE);
        }
    }

    private void askOpen(List<Integer> open) {
        StringBuilder list = new StringBuilder();
        for (int day : open) list.append(list.length() == 0 ? "" : "، ").append(Ui.arabicDigits(day));
        new AlertDialog.Builder(this)
                .setTitle(FastingLog.ask(open.size()))
                .setMessage("الأيام: " + list)
                .setPositiveButton(open.size() == 1 ? "صمته" : "صمتهم كلهم", (x, w) -> {
                    for (int day : open) {
                        FastingLog.mark(this, month.year, day, FastingLog.FASTED);
                        grid.at(day).setState(FastingLog.FASTED, true);
                    }
                    marks = FastingLog.marks(this, month.year);
                    refresh();
                })
                .setNegativeButton("هعلّمهم بنفسي", null)
                .show();
    }

    // ---------- التراويح ----------

    private View nightCard() {
        LinearLayout card = card();
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = column();
        nightLabel = text(18, 0xFFFFFFFF, true);
        nightTotal = text(14, SOFT, false);
        words.addView(nightLabel);
        words.addView(nightTotal);
        card.addView(words, rest());
        nightCount = text(24, 0xFFFFFFFF, true);
        nightStepper = stepper(nightCount, "زوّد ركعتين", "نقّص ركعتين", by -> {
            int now = FastingLog.rakahs(FastingLog.nights(this, month.year), night);
            FastingLog.setRakahs(this, month.year, night, now + 2 * by);
            showNight();
        });
        card.addView(nightStepper);
        return card;
    }

    private void openNight(int day) {
        night = day;
        showNight();
        // بعد ما الكارت ياخد مكانه، الشاشة تنزل له
        nightCard.post(() -> nightCard.requestRectangleOnScreen(
                new Rect(0, 0, nightCard.getWidth(), nightCard.getHeight())));
    }

    private void showNight() {
        String nights = FastingLog.nights(this, month.year);
        int total = FastingLog.totalRakahs(nights);
        // قبل أول ليلة تراويح مفيش حاجة تتعدّ
        nightCard.setVisibility(night == 0 && total == 0 ? View.GONE : View.VISIBLE);
        nightStepper.setVisibility(night == 0 ? View.GONE : View.VISIBLE);
        nightLabel.setText(night == 0 ? "التراويح" : "تراويح ليلة " + Ui.arabicDigits(night));
        nightTotal.setText(total == 0 ? "كام ركعة؟" : "الشهر كله " + FastingLog.rakahText(total));
        int count = FastingLog.rakahs(nights, night);
        nightCount.setText(Ui.arabicDigits(count));
        nightCount.setContentDescription(FastingLog.rakahText(count));
    }

    // ---------- القضا ----------

    private View owedCard() {
        LinearLayout card = card();
        owedTitle = text(18, 0xFFFFFFFF, true);
        card.addView(owedTitle);
        owedList = column();
        card.addView(owedList, match());
        return card;
    }

    private void showOwed() {
        owedList.removeAllViews();
        List<int[]> rows = FastingLog.owedDays(this);
        rows.addAll(justRepaid);
        rows.sort((a, b) -> a[0] != b[0] ? a[0] - b[0] : a[1] - b[1]);
        for (int[] day : rows) owedList.addView(owedRow(day), match());

        // الأيام القديمة بالعدد بس
        LinearLayout row = row();
        LinearLayout words = column();
        words.addView(text("أيام من قبل كده", 16, 0xFFFFFFFF));
        words.addView(text("نقّص كل ما تقضي يوم", 13, SOFT));
        row.addView(words, rest());
        TextView count = text(22, 0xFFFFFFFF, true);
        count.setText(Ui.arabicDigits(FastingLog.owedBefore(this)));
        row.addView(stepper(count, "زوّد يوم", "نقّص يوم", by -> {
            FastingLog.setOwedBefore(this, FastingLog.owedBefore(this) + by);
            // من غير إعادة بناء الصف، عشان الزرار يفضل تحت الصباع وقارئ الشاشة عليه
            count.setText(Ui.arabicDigits(FastingLog.owedBefore(this)));
            showCounts();
        }));
        owedList.addView(row, match());
    }

    private View owedRow(int[] day) {
        boolean done = justRepaid.contains(day);
        String name = Ui.arabicDigits(day[1]) + " رمضان " + Ui.arabicDigits(day[0]);
        LinearLayout row = row();
        TextView label = text(done ? "✓  " + name : name, 16, done ? LanternsArt.REPAID : 0xFFFFFFFF);
        row.addView(label, rest());
        TextView button = text(done ? "رجّع" : "قضيته", 15, done ? 0xFFFFFFFF : 0xFF0B5D3B);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setMinWidth(dp(84));
        button.setPadding(dp(14), 0, dp(14), 0);
        button.setBackground(done ? pressable(0x26FFFFFF, 0x4DFFFFFF, 14)
                : pressable(0xFFDCEFE5, 0, 14));
        button.setContentDescription((done ? "رجّع " : "قضيت ") + name);
        button.setOnClickListener(v -> {
            char state = done ? FastingLog.OWED : FastingLog.REPAID;
            Haptics.tick(this);
            FastingLog.mark(this, day[0], day[1], state);
            forget(day[0], day[1]);
            if (!done) justRepaid.add(day);
            if (day[0] == month.year) {
                marks = FastingLog.marks(this, month.year);
                Lantern lantern = grid.at(day[1]);
                if (lantern != null) lantern.setState(state, true);
            }
            refresh();
        });
        row.addView(button);
        return row;
    }

    // ---------- أدوات ----------

    private interface Step {
        void by(int n);
    }

    /** «+ العدد −» بزراير ٤٨. */
    private LinearLayout stepper(TextView count, String more, String less, Step step) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        count.setGravity(Gravity.CENTER);
        count.setMinWidth(dp(48));
        box.addView(stepButton("+", more, () -> step.by(1)), new LinearLayout.LayoutParams(dp(48), dp(48)));
        box.addView(count);
        box.addView(stepButton("−", less, () -> step.by(-1)), new LinearLayout.LayoutParams(dp(48), dp(48)));
        return box;
    }

    private TextView stepButton(String sign, String description, Runnable click) {
        TextView b = new TextView(this);
        b.setText(sign);
        // الزرار ثابت ٤٨، فالعلامة ماتكبرش مع الخط
        b.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setIncludeFontPadding(false);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(0xFF0B5D3B);
        b.setBackground(pressable(0xFFDCEFE5, 0, 14));
        b.setContentDescription(description);
        b.setOnClickListener(v -> {
            Haptics.tick(this);
            click.run();
        });
        return b;
    }

    private RippleDrawable pressable(int color, int stroke, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(radius * d);
        if (stroke != 0) bg.setStroke(dp(1), stroke);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radius * d);
        // رمادي نص شفاف: بيبان على الفاتح والغامق
        return new RippleDrawable(ColorStateList.valueOf(0x55808080), bg, mask);
    }

    private LinearLayout card() {
        LinearLayout card = column();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(18 * d);
        bg.setStroke(dp(1), 0x33FFFFFF);
        card.setBackground(bg);
        card.setPadding(dp(16), dp(12), dp(14), dp(12));
        return card;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, 0);
        return row;
    }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private TextView text(String s, int size, int color) {
        TextView t = text(size, color, false);
        t.setText(s);
        return t;
    }

    private TextView text(int size, int color, boolean naskh) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        if (naskh) Ui.applyNaskh(t, true);
        return t;
    }

    /** رقم اليوم تحت الفانوس، بيكبر مع حجم الخط. */
    private float numberSize() {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14,
                getResources().getDisplayMetrics());
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    private static LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** باقي عرض الصف، وبعده مسافة صغيرة قبل الزراير. */
    private LinearLayout.LayoutParams rest() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMarginEnd(dp(8));
        return lp;
    }

    private LinearLayout.LayoutParams cardPlace() {
        LinearLayout.LayoutParams lp = match();
        lp.setMargins(dp(12), dp(10), dp(12), 0);
        return lp;
    }

    // ---------- الرسم ----------

    /** العنوان على اليمين، والهلال مرسوم على الشمال. */
    private final class Head extends LinearLayout {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Head(Context c) {
            super(c);
            setWillNotDraw(false);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(112));
            // مكان الهلال فاضي على الشمال، فالكلام بينزل سطر بدل ما يعدّي عليه
            setPaddingRelative(dp(20), dp(8), dp(106), dp(8));
            TextView title = text(28, 0xFFFFFFFF, true);
            title.setText("فوانيس الصيام");
            title.setIncludeFontPadding(false);
            if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
            yearLine = text(15, SOFT, false);
            sumLine = text(16, LanternsArt.GOLD_LIGHT, false);
            addView(title);
            addView(yearLine);
            addView(sumLine);
        }

        @Override
        protected void onDraw(Canvas cv) {
            LanternsArt.sky(cv, paint, getWidth(), getHeight(), d);
        }
    }

    /** حبال الزينة، وكل فانوس View لوحده عشان قارئ الشاشة يلاقيه. يوم ١ فوق على اليمين. */
    private final class Grid extends ViewGroup {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float depth = 11 * d, ropeTop = 4 * d, side = 8 * d;
        private int cols, cellW, cellH;
        private float scale;

        Grid(Context c) {
            super(c);
            setWillNotDraw(false);
            // نور الفانوس بيعدّي برّه خانته شوية
            setClipChildren(false);
        }

        void build() {
            removeAllViews();
            for (int day = 1; day <= month.length; day++) {
                Lantern v = new Lantern(getContext(), day);
                v.setState(marks.charAt(day - 1), false);
                addView(v);
            }
        }

        Lantern at(int day) {
            return (Lantern) getChildAt(day - 1);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            cols = w >= 560 * d ? 10 : 6;
            cellW = (int) ((w - 2 * side) / cols);
            scale = Math.min(1.12f * d, (cellW - 6 * d) / 30f);
            cellH = Math.round(ropeTop + 2 * d + depth + LanternsArt.HEIGHT * scale
                    + 1.5f * numberSize());
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cellW, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(cellH, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(w, cellH * ((getChildCount() + cols - 1) / cols));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            for (int i = 0; i < getChildCount(); i++) {
                int right = Math.round(getWidth() - side) - i % cols * cellW, top = i / cols * cellH;
                Lantern v = (Lantern) getChildAt(i);
                v.layout(right - cellW, top, right, top + cellH);
                v.hang = ropeTop + LanternsArt.sag((right - cellW / 2f) / getWidth(), depth);
            }
        }

        @Override
        protected void onDraw(Canvas cv) {
            for (int row = 0; row * cols < getChildCount(); row++) {
                LanternsArt.rope(cv, paint, path, getWidth(), row * cellH + ropeTop, depth, cols,
                        row, d);
            }
        }
    }

    private final class Lantern extends View {

        final int day;
        char state = FastingLog.NONE;
        float hang;
        private float glow;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String number;

        Lantern(Context c, int day) {
            super(c);
            this.day = day;
            number = Ui.arabicDigits(day);
            setFocusable(true);
            setOnClickListener(v -> tap(this));
        }

        void setState(char next, boolean show) {
            state = next;
            boolean lit = next == FastingLog.FASTED || next == FastingLog.REPAID;
            if (lit && glow < 1 && show && !Prefs.lessMotion(getContext())) {
                ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(480);
                a.addUpdateListener(x -> {
                    // لو شال العلامة والفانوس لسه بيولّع
                    if (state != next) return;
                    glow = (float) x.getAnimatedValue();
                    invalidate();
                });
                a.start();
            } else {
                glow = lit ? 1 : 0;
            }
            String mark = next == FastingLog.FASTED ? "صمته" : next == FastingLog.OWED ? "عليك قضا"
                    : next == FastingLog.REPAID ? "قضيته" : day > month.today ? "لسه ماجاش"
                    : "من غير علامة";
            setContentDescription(number + " رمضان، " + (day == month.today ? "النهارده، " : "") + mark);
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            LanternsArt.day(cv, paint, getWidth(), getHeight(), hang, grid.scale, day, state, glow,
                    day == month.today, day > month.today, isPressed() || isFocused(), number,
                    numberSize(), Typeface.DEFAULT_BOLD);
        }
    }
}
