package com.salah.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.res.ResourcesCompat;

/**
 * جلسة الأذكار: ذكر واحد كبير، والضغط في أي حتة بيعدّ، ولما يخلص بينقل لوحده. لو اتقفلت في
 * النص بتكمّل من مكانها في نفس اليوم.
 */
public class AdhkarSessionActivity extends BaseActivity implements Audio.Listener {

    private static final String CHAPTER = "chapter";
    private static final String PRAYER = "prayer";
    private static final int GOLD = 0xFFF3D27A;
    private static final int SOFT = 0xFFD9E9E0;
    /** وقفة قصيرة على علامة الصح قبل ما ينقل. */
    private static final int PAUSE = 350;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable advance = this::skip;

    private int chapter;
    private int prayer;
    private String day;
    private String openedOn;
    private AdhkarSession session;
    private float d;
    /** الصوت اللي الجلسة نفسها شغّلته؛ تشغيل الباب كله من شاشة الأذكار مالناش دعوة بيه. */
    private String myAudio;

    private TextView title, place, source, listen, text, note;
    private ScrollView scroll;
    private LinearLayout content, middle;
    private RingView ring;
    private ProgressView progress;
    private View buttons, endButtons;

    /** يفتح جلسة باب من AdhkarSession؛ وبعد الصلاة بتبقى للصلاة اللي وقتها دلوقتي. */
    static Intent open(Context c, int chapter) {
        return new Intent(c, AdhkarSessionActivity.class).putExtra(CHAPTER, chapter);
    }

    /** أذكار بعد صلاة معيّنة (رقمها من PrayerTimes). */
    static Intent open(Context c, int chapter, int prayer) {
        return open(c, chapter).putExtra(PRAYER, prayer);
    }

    /** أذكار بعد الصلاة دي اتقالت خلاص؟ */
    static boolean afterPrayerDone(Context c, int prayer) {
        String saved = c.getSharedPreferences("salah", MODE_PRIVATE)
                .getString("session_" + AdhkarSession.AFTER_PRAYER + "_" + prayer, null);
        // العشاء بعد نص الليل بتاعة امبارح
        return AdhkarSession.done(saved, Progress.dayKey(0))
                || prayer == PrayerTimes.ISHA && AdhkarSession.done(saved, Progress.dayKey(1))
                && java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 12;
    }

    /** الباب ده ليه جلسة. */
    static boolean has(int chapter) {
        return chapter == AdhkarSession.AFTER_PRAYER || chapter == AdhkarSession.MORNING
                || chapter == AdhkarSession.EVENING;
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;
        chapter = getIntent().getIntExtra(CHAPTER, AdhkarSession.AFTER_PRAYER);
        // الشاشة لو اتعملت من جديد بعد ساعات بتفضل على نفس الصلاة
        if (saved != null) getIntent().putExtra(PRAYER, saved.getInt(PRAYER));
        load();
        if (!has(chapter) || session.steps.isEmpty()) {
            Toast.makeText(this, "تعذّر فتح الأذكار", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        scene(this, RingArt.TOP, RingArt.BOTTOM);
        keepScreenOn(true);
        setContentView(build());
        show(false);
    }

    private void load() {
        long[] next = Scheduler.nextPrayer(this);
        int[] now = PrayerLog.current((int) next[0], PrayerLog.isToday(next[1]));
        prayer = getIntent().getIntExtra(PRAYER, now[0]);
        if (prayer < 0 || prayer > PrayerTimes.ISHA || prayer == PrayerTimes.SUNRISE) prayer = now[0];
        openedOn = Progress.dayKey(0);
        // العشاء بعد نص الليل لسه بتاعة امبارح
        boolean after = chapter == AdhkarSession.AFTER_PRAYER;
        day = after && prayer == now[0] ? Progress.dayKey(now[1]) : openedOn;
        session = new AdhkarSession(AdhkarSession.steps(Dhikr.items(this, chapter), prayer));
        session.restore(prefs().getString(key(), null), day);
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("salah", MODE_PRIVATE);
    }

    private String key() {
        return "session_" + chapter + (chapter == AdhkarSession.AFTER_PRAYER ? "_" + prayer : "");
    }

    private void save() {
        prefs().edit().putString(key(), session.save(day)).apply();
    }

    // ---------- الشاشة ----------

    private View build() {
        LinearLayout root = column();
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(0, px(14), 0, px(18));
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tapZone(root);

        title = label(23, Color.WHITE);
        title.setTypeface(bold(this));
        title.setIncludeFontPadding(false);
        root.addView(title);
        progress = new ProgressView(this);
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(5));
        bar.setMargins(px(20), px(8), px(20), 0);
        root.addView(progress, bar);

        // المصدر والاستماع فوق، بعيد عن الصباع اللي بيعدّ
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        source = link("المصدر", v -> {
            if (!session.finished()) AdhkarActivity.showReference(this, session.step().item);
        });
        place = label(14, SOFT);
        listen = link("استمع", v -> toggleAudio());
        row.addView(source, third());
        row.addView(place, third());
        row.addView(listen, third());
        root.addView(row);

        text = label(30, Color.WHITE);
        // خط المصحف سطوره واسعة أوي من الأصل
        text.setLineSpacing(0, 0.8f);
        text.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        note = label(16, GOLD);
        Ui.applyNaskh(note, false);
        note.setPadding(0, px(8), 0, 0);
        content = column();
        content.setGravity(Gravity.CENTER);
        content.setPadding(px(22), px(8), px(22), px(8));
        content.addView(text);
        content.addView(note);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(28));
        scroll.addView(content);
        countTaps(scroll);

        ring = new RingView(this);
        tapZone(ring);
        middle = column();
        middle.setGravity(Gravity.CENTER_HORIZONTAL);
        middle.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        middle.addView(ring, new LinearLayout.LayoutParams(0, 0));
        middle.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot || r - l != or - ol) v.post(this::fit);
        });
        root.addView(middle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        buttons = row(button("اللي قبله", false, v -> {
            if (session.previous()) moved();
        }), button("رجّع واحدة", false, v -> {
            if (session.undo()) moved();
        }), button("اللي بعده", false, v -> skip()));
        endButtons = row(button("ابدأ من الأول", false, v -> {
            session = new AdhkarSession(session.steps);
            moved();
        }), button("قفل", true, v -> finish()));
        root.addView(buttons);
        root.addView(endButtons);
        return root;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams third() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private TextView label(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView link(String s, View.OnClickListener click) {
        TextView t = label(14, GOLD);
        t.setText(s);
        t.setMinHeight(px(48));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null,
                new ColorDrawable(Color.WHITE)));
        t.setOnClickListener(click);
        return t;
    }

    private TextView button(String label, boolean gold, View.OnClickListener click) {
        TextView b = pill(this, label, gold);
        b.setOnClickListener(click);
        b.setPadding(px(8), 0, px(8), 0);
        // الكلام بيصغر بدل ما يتقص على الشاشة الضيقة بخط كبير
        b.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        return b;
    }

    private View row(View... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(px(11), px(12), px(11), 0);
        for (View b : buttons) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(56), 1);
            lp.setMargins(px(5), 0, px(5), 0);
            row.addView(b, lp);
        }
        return row;
    }

    private int px(float dp) {
        return Math.round(dp * d);
    }

    // ---------- أجزاء مشتركة مع السبحة ----------

    /** خلفية غامقة ثابتة للشاشة كلها، ومعاها شريط الحالة والتنقّل. */
    static void scene(Activity a, int top, int bottom) {
        a.getWindow().setBackgroundDrawable(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom}));
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        a.getWindow().setStatusBarColor(top);
        a.getWindow().setNavigationBarColor(bottom);
        // أيقونات الشريطين فاتحة حتى لو التطبيق في الوضع الفاتح
        a.getWindow().getDecorView().setSystemUiVisibility(0);
    }

    static TextView pill(Context c, String s, boolean gold) {
        float d = c.getResources().getDisplayMetrics().density;
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(16);
        t.setMaxLines(1);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(gold ? 0xFF2A1D00 : Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Math.round(56 * d));
        t.setPadding(Math.round(18 * d), 0, Math.round(18 * d), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(28 * d);
        bg.setColor(gold ? 0xFFE2B04A : 0x26FFFFFF);
        if (!gold) bg.setStroke(Math.round(1.2f * d), 0x59FFFFFF);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), bg, null));
        return t;
    }

    static Typeface bold(Context c) {
        try {
            return ResourcesCompat.getFont(c, R.font.amiri_bold);
        } catch (Exception e) {
            return Typeface.DEFAULT_BOLD;
        }
    }

    // ---------- العدّ ----------

    private void tapZone(View v) {
        v.setSoundEffectsEnabled(false);
        v.setOnClickListener(x -> tap());
    }

    /** الضغط على النص بيعدّ، بس لفّ النص الطويل ووقف لفّته مش عدّة. */
    @SuppressLint("ClickableViewAccessibility")
    private void countTaps(ScrollView s) {
        int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        float[] at = new float[2];
        boolean[] scrolled = new boolean[1];
        long[] moved = new long[1];
        s.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            moved[0] = SystemClock.uptimeMillis();
            scrolled[0] = true;
        });
        s.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                at[0] = e.getX();
                at[1] = e.getY();
                scrolled[0] = SystemClock.uptimeMillis() - moved[0] < 80;
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                // النص اللي داخل كله في الشاشة مابيلفّش، فالصباع اللي اتزحلق شوية لسه عدّة
                boolean fits = !s.canScrollVertically(1) && !s.canScrollVertically(-1);
                boolean near = Math.hypot(e.getX() - at[0], e.getY() - at[1]) < slop;
                if (fits || (near && !scrolled[0])) tap();
            }
            return false;
        });
    }

    private void tap() {
        int left = session.tap();
        if (left < 0) return;
        ring.flash();
        ring.update();
        if (left > 0) {
            Haptics.tick(this);
            if (left % 10 == 0) save();
            return;
        }
        Haptics.strong(this);
        handler.postDelayed(advance, PAUSE);
    }

    private void skip() {
        session.next();
        moved();
    }

    /** أي حركة غير العدّ: بتلغي النقلة اللي مستنية، وبتتحفظ على طول. */
    private void moved() {
        handler.removeCallbacks(advance);
        save();
        show(true);
    }

    // ---------- العرض ----------

    private String name() {
        return chapter == AdhkarSession.MORNING ? "أذكار الصباح"
                : chapter == AdhkarSession.EVENING ? "أذكار المساء" : "أذكار بعد الصلاة";
    }

    private void show(boolean fade) {
        boolean end = session.finished();
        AdhkarSession.Step step = end ? null : session.step();
        // لو نقل لذكر تاني وصوت القديم لسه شغّال، يقف
        if (myAudio != null && (end || !myAudio.equals(audioId(step.item)))) {
            if (myAudio.equals(Audio.currentId())) Audio.stop();
            myAudio = null;
        }
        title.setText(chapter == AdhkarSession.AFTER_PRAYER
                ? "أذكار بعد صلاة " + PrayerTimes.NAMES[prayer] : name());
        place.setText(end ? "" : Ui.arabicDigits(session.index() + 1) + " من "
                + Ui.arabicDigits(session.steps.size()));
        progress.invalidate();
        source.setVisibility(end ? View.INVISIBLE : View.VISIBLE);
        listen.setVisibility(!end && Dhikr.hasAudio(this, step.item) ? View.VISIBLE : View.INVISIBLE);
        refreshListen();
        buttons.setVisibility(end ? View.GONE : View.VISIBLE);
        endButtons.setVisibility(end ? View.VISIBLE : View.GONE);

        String shown = end ? "خلّصت " + name() : step.text;
        String extra = end ? "" : step.note;
        if (!shown.contentEquals(text.getText()) || !extra.contentEquals(note.getText())) {
            if (end) text.setTypeface(bold(this));
            else Ui.applyQuranFont(text);
            text.setText(shown);
            note.setText(extra);
            note.setVisibility(extra.isEmpty() ? View.GONE : View.VISIBLE);
            scroll.scrollTo(0, 0);
            fit();
            if (fade && !Prefs.lessMotion(this)) {
                content.setAlpha(0);
                content.animate().alpha(1).setDuration(180);
            }
        }
        ring.update();
    }

    /**
     * أكبر خط يخلّي الذكر كله باين مع دايرة كبيرة؛ ولو طويل الدايرة بتصغر، ولو لسه طويل بيلفّ
     * بخط مقروء.
     */
    private void fit() {
        int h = middle.getHeight(), w = middle.getWidth();
        if (h == 0) return;
        int circle = Math.min(px(212), Math.round(h * 0.46f));
        int size = biggest(27, session.finished() ? 32 : 44, w, h - circle);
        if (!fits(size, w, h - circle)) {
            circle = Math.min(px(132), Math.round(h * 0.34f));
            size = biggest(23, 30, w, h - circle);
        }
        text.setTextSize(size);
        ViewGroup.LayoutParams lp = ring.getLayoutParams();
        lp.width = circle;
        lp.height = circle;
        ring.setLayoutParams(lp);
        // القياس كان من برّه دورة الرسم، فلازم دورة جديدة تظبط الأماكن
        content.requestLayout();
    }

    /** أكبر خط داخل في المكان، أو أصغر واحد لو مفيش (بحث بالنص: القياس غالي في النص الطويل). */
    private int biggest(int low, int high, int w, int room) {
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (fits(mid, w, room)) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    private boolean fits(int sp, int w, int room) {
        text.setTextSize(sp);
        content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return content.getMeasuredHeight() <= room;
    }

    // ---------- الصوت ----------

    private String audioId(Dhikr.Item it) {
        return "dhikr-" + it.id;
    }

    private void toggleAudio() {
        if (session.finished()) return;
        Dhikr.Item it = session.step().item;
        if (audioId(it).equals(Audio.currentId())) {
            Audio.stop();
        } else if (Audio.playAsset(this, Dhikr.asset(it), audioId(it), "ذكر", name())) {
            myAudio = audioId(it);
        } else {
            Toast.makeText(this, "تعذّر تشغيل الصوت", Toast.LENGTH_SHORT).show();
        }
        refreshListen();
    }

    private void refreshListen() {
        if (session.finished()) return;
        listen.setText(audioId(session.step().item).equals(Audio.currentId()) ? "وقّف" : "استمع");
    }

    @Override
    public void onAudioChanged() {
        runOnUiThread(this::refreshListen);
    }

    // ---------- دورة الحياة ----------

    @Override
    protected void onResume() {
        super.onResume();
        Audio.attach(this);
        if (!openedOn.equals(Progress.dayKey(0))) {
            // فضلت مفتوحة من يوم تاني
            handler.removeCallbacks(advance);
            getIntent().removeExtra(PRAYER);
            load();
            show(false);
        }
        refreshListen();
    }

    @Override
    protected void onPause() {
        Audio.detach(this);
        save();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(PRAYER, prayer);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(advance);
        super.onDestroy();
    }

    // ---------- الرسم ----------

    @SuppressLint("ViewConstructor")
    private final class ProgressView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ProgressView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas cv) {
            RingArt.progress(cv, paint, getWidth(), getHeight(), session.index(),
                    session.steps.size());
        }
    }

    /** الدايرة: القوس بيلحق العدد بنعومة، ومع كل عدّة لمعة خفيفة. */
    @SuppressLint("ViewConstructor")
    private final class RingView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface bold = bold(AdhkarSessionActivity.this);
        private final boolean still = Prefs.lessMotion(AdhkarSessionActivity.this);
        private String number;
        private String small = "";
        private float target;
        private float shown;
        private float pulse;
        private long last;

        RingView(Context c) {
            super(c);
        }

        void flash() {
            if (!still) pulse = 1;
        }

        void update() {
            int of = session.finished() ? 1 : session.step().count;
            int left = session.finished() ? 0 : session.left();
            number = left == 0 ? null : Ui.arabicDigits(left);
            small = of == 1 ? "مرة واحدة" : "من " + Ui.arabicDigits(of);
            target = (of - left) / (float) of;
            // الذكر الجديد بيبدأ فاضي على طول، مش بيرجع لورا
            if (still || target == 0) shown = target;
            setContentDescription(number == null ? "كمل"
                    : "باقي " + number + " " + small + ". اضغط للعدّ");
            last = SystemClock.uptimeMillis();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            long now = SystemClock.uptimeMillis();
            float k = 1 - (float) Math.exp((last - now) / 80.0);
            last = now;
            shown += (target - shown) * k;
            pulse -= pulse * k;
            if (Math.abs(target - shown) < 0.002f) shown = target;
            if (pulse < 0.02f) pulse = 0;
            RingArt.ring(cv, paint, getWidth(), getHeight(), shown, number, small, pulse, bold);
            if (shown != target || pulse > 0) postInvalidateOnAnimation();
        }
    }
}
