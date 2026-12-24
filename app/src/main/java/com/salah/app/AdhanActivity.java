package com.salah.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * شاشة الأذان (الشكل «ب»: المحراب). بتفتح من إشعار الأذان: وقت الأذان اسم الصلاة و«إيقاف»، ولما
 * الأذان يخلص لوحده الدعاء والعدّ للإقامة وزراير «صلّيت»، وبعدها بتقفل لوحدها.
 * الصوت مش هنا: الخدمة (AdhanService) شغّالة سواء الشاشة دي ظهرت أو النظام منعها.
 */
public class AdhanActivity extends LockScreen {

    private static final String EXTRA_PRAYER = "prayer";
    private static final int REQ = 64;

    /** الشاشة بتقفل بعد الدعاء بكده، ولو المستخدم لمسها بتستنى أكتر. */
    private static final long CLOSE_AFTER = 25000L, CLOSE_AFTER_TOUCH = 60000L;

    private static final String REPEAT = "قول زي ما المؤذن بيقول، وفي «حيّ على الصلاة» و«حيّ على الفلاح»"
            + " قول: لا حول ولا قوة إلا بالله";
    /** نص الدعاء زي ما هو في الأذكار (رقم ٢٥)، واللي بين القوسين زيادة البيهقي. */
    private static final String DUA = "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلاَةِ الْقَائِمَةِ، "
            + "آتِ مُحَمَّداً الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَامَاً مَحمُوداً الَّذِي وَعَدْتَهُ، "
            + "[إِنَّكَ لَا تُخْلِفُ الْمِيعَادَ]";

    private int prayer;
    private boolean test, after;
    private long closeAt, shownAt;
    /** يوم الأذان: «صلّيت» بعد نص الليل لسه بتاعة امبارح. */
    private String day;
    private float d;
    private MihrabView art;
    private TextView small, name, time, note, iqamaLine;
    private LinearLayout buttons;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (update()) handler.postDelayed(this, 500);
        }
    };

    /** من إشعار الأذان: للضغط عليه، ولفتح الشاشة والموبايل مقفول. */
    static PendingIntent open(Context c, int prayer, boolean test) {
        Intent i = new Intent(c, AdhanActivity.class)
                .putExtra(EXTRA_PRAYER, prayer)
                .putExtra(AdhanReceiver.EXTRA_TEST, test)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        return PendingIntent.getActivity(c, REQ, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // زراير الصوت تعلّي وتوطّي الأذان نفسه (صوت المنبّه)
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        d = getResources().getDisplayMetrics().density;
        build();
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        show(intent);
    }

    private void show(Intent i) {
        prayer = i.getIntExtra(EXTRA_PRAYER, PrayerTimes.DHUHR);
        if (prayer < 0 || prayer > PrayerTimes.ISHA) prayer = PrayerTimes.DHUHR;
        test = i.getBooleanExtra(AdhanReceiver.EXTRA_TEST, false);
        after = false;
        day = Progress.dayKey(0);
        shownAt = SystemClock.elapsedRealtime();
        art.setPrayer(prayer);
        small.setText(test ? "تجربة الأذان" : "حان الآن وقت صلاة");
        name.setVisibility(View.VISIBLE);
        time.setVisibility(View.VISIBLE);
        name.setText(PrayerTimes.NAMES[prayer]);
        time.setText(test ? "الشاشة والصوت شغّالين ✓"
                : TimesCard.digits(PrayerTimes.format(Scheduler.timesFor(this, 0)[prayer])));
        note.setTextSize(15);
        note.setText("ردّد مع المؤذن\n" + REPEAT);
        iqamaLine.setVisibility(View.GONE);
        buttons.removeAllViews();
        button("إيقاف الأذان", true, v -> stopAdhan());
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        tick.run();
        art.animate(!Prefs.lessMotion(this));
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        art.animate(false);
        super.onPause();
    }

    /** كل نص ثانية: الأذان لسه شغّال؟ خلص لوحده؟ اتوقف من الإشعار أو بقلب الموبايل؟ */
    private boolean update() {
        if (isFinishing()) return false;
        if (AdhanService.isOn()) {
            if (after) show(getIntent());
            return true;
        }
        if (!after) {
            // الشاشة اتقفلت وقت الأذان واتفتحت بعدها بكتير: مايسألش «صلّيت» متأخر
            if (!AdhanService.endedByItself()
                    || SystemClock.elapsedRealtime() - shownAt > 30 * 60000L) {
                finish();
                return false;
            }
            showAfter();
        }
        Iqama q = test ? null : Iqama.now(this);
        iqamaLine.setVisibility(q == null ? View.GONE : View.VISIBLE);
        if (q != null) {
            long left = Math.max(0, (q.iqamaAt - System.currentTimeMillis()) / 1000L);
            iqamaLine.setText("الإقامة بعد " + Ui.arabicDigits(left / 60) + ":"
                    + (left % 60 < 10 ? "٠" : "") + Ui.arabicDigits(left % 60)
                    + " تقريبًا، حسب مسجدك");
        }
        if (SystemClock.elapsedRealtime() > closeAt) {
            finish();
            return false;
        }
        return true;
    }

    private void showAfter() {
        after = true;
        closeAt = SystemClock.elapsedRealtime() + CLOSE_AFTER;
        letScreenSleep();
        // اسم الصلاة والوقت بيدّوا مكانهم للدعاء عشان يبان كله
        small.setText("الدعاء بعد الأذان");
        name.setVisibility(View.GONE);
        time.setVisibility(View.GONE);
        note.setTextSize(19);
        note.setText(DUA);
        buttons.removeAllViews();
        boolean ask = !test && PrayerLog.stateOn(this, day, prayer)
                == PrayerLog.NOT_PRAYED;
        if (ask) {
            LinearLayout row = new LinearLayout(this);
            buttons.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            half(row, "صلّيت", true, PrayerLog.ALONE);
            half(row, "في جماعة", false, PrayerLog.JAMAA);
        }
        button("تمام", !ask, v -> finish());
    }

    private void stopAdhan() {
        try {
            startService(new Intent(this, AdhanService.class).setAction(AdhanService.ACTION_STOP));
        } catch (RuntimeException ignored) {
            stopService(new Intent(this, AdhanService.class));
        }
        finish();
    }

    private void log(int state) {
        PrayerLog.set(this, day, prayer, state);
        Notifications.updateTimes(this);
        finish();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (after) {
            closeAt = Math.max(closeAt, SystemClock.elapsedRealtime() + CLOSE_AFTER_TOUCH);
        }
        return super.dispatchTouchEvent(e);
    }

    // ---------- الشكل ----------

    private void build() {
        FrameLayout root = new FrameLayout(this);
        art = new MihrabView(this);
        root.addView(art, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        // على شاشة قصيرة أو خط كبير: الكلام بيبهت من تحت عشان يبان إنه بيتسحب
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(Math.round(28 * d));
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_HORIZONTAL);
        small = label(text, 16, 0xFFEAF5EF);
        name = label(text, 48, 0xFFFFFFFF);
        name.setIncludeFontPadding(false);
        Ui.applyNaskh(name, true);
        time = label(text, 17, 0xFFF3D27A);
        note = label(text, 16, 0xFFFFFFFF);
        Ui.applyNaskh(note, false);
        ((LinearLayout.LayoutParams) note.getLayoutParams()).topMargin = Math.round(14 * d);
        iqamaLine = label(text, 15, 0xFFF3D27A);
        ((LinearLayout.LayoutParams) iqamaLine.getLayoutParams()).topMargin = Math.round(12 * d);
        scroll.addView(text);
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        column.addView(buttons, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // الكلام جوه المحراب بالظبط، تحت القنديل، وفوق شريط التنقّل
        root.setOnApplyWindowInsetsListener((v, in) -> {
            column.setTag(in.getSystemWindowInsetBottom());
            place(root, column);
            return in;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) root.post(() -> place(root, column));
        });
        setContentView(root);
    }

    private void place(View root, View column) {
        if (root.getWidth() == 0) return;
        float s = art.scale(root.getWidth(), root.getHeight());
        int side = Math.round((root.getWidth() - (MihrabArt.W - 96) * s) / 2f);
        int bottom = column.getTag() instanceof Integer ? (Integer) column.getTag() : 0;
        column.setPadding(side, Math.round(MihrabArt.TEXT_TOP * s), side,
                bottom + Math.round(22 * d));
    }

    private TextView label(LinearLayout to, int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        to.addView(t, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private void button(String s, boolean gold, View.OnClickListener click) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(10 * d);
        buttons.addView(pill(s, gold, click), lp);
    }

    private void half(LinearLayout row, String s, boolean gold, int state) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (row.getChildCount() > 0) lp.setMarginStart(Math.round(10 * d));
        row.addView(pill(s, gold, v -> log(state)), lp);
    }

    private TextView pill(String s, boolean gold, View.OnClickListener click) {
        TextView b = new TextView(this);
        b.setText(s);
        b.setTextSize(17);
        b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
        b.setTextColor(gold ? 0xFF20180A : 0xFFFFFFFF);
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(28 * d);
        bg.setColor(gold ? 0xFFE2B04A : 0x33FFFFFF);
        if (!gold) bg.setStroke(Math.round(1.2f * d), 0x80FFFFFF);
        b.setBackground(bg);
        int px = Math.round(12 * d);
        b.setPadding(px, px, px, px);
        b.setMinHeight(Math.round(56 * d));
        b.setOnClickListener(click);
        return b;
    }

    /** المحراب: المشهد الثابت صورة، والقنديل بيترسم فوقيها كل مرة. */
    private static final class MihrabView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint copy = new Paint(Paint.FILTER_BITMAP_FLAG);
        private Bitmap scene;
        private int prayer = -1;
        private boolean moving;
        private final long start = SystemClock.uptimeMillis();

        MihrabView(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setPrayer(int p) {
            if (p == prayer) return;
            prayer = p;
            scene = null;
            invalidate();
        }

        void animate(boolean on) {
            moving = on;
            invalidate();
        }

        /** عرض الشاشة = عرض الرسمة، إلا لو الشاشة واسعة وقصيرة (تابلت أو بالعرض). */
        float scale(int w, int h) {
            return Math.min(w / MihrabArt.W, h / 480f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0 || prayer < 0) return;
            float s = scale(w, h), dx = (w - MihrabArt.W * s) / 2f;
            if (scene == null || scene.getWidth() != w || scene.getHeight() != h) {
                try {
                    scene = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(scene);
                    c.drawColor(0xFF07402A);
                    c.translate(dx, 0);
                    c.scale(s, s);
                    MihrabArt.scene(c, paint, h / s, prayer);
                } catch (OutOfMemoryError e) {
                    scene = null;
                    canvas.drawColor(0xFF07402A);
                }
            }
            if (scene != null) canvas.drawBitmap(scene, 0, 0, copy);
            float t = (SystemClock.uptimeMillis() - start) / 1000f;
            canvas.save();
            canvas.translate(dx, 0);
            canvas.scale(s, s);
            MihrabArt.lamp(canvas, paint, moving ? (float) Math.sin(t * 1.5) * 3.2f : 0,
                    moving ? (t / 3.2f) % 1f : 0.35f);
            canvas.restore();
            if (moving) postInvalidateDelayed(33);
        }
    }
}
