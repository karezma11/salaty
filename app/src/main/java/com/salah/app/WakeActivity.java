package com.salah.app;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * شاشة منبّه الفجر فوق القفل: السما والشاشة بينوّروا بالراحة في دقيقتين، وحلقة بتدوس عليها وتستنى
 * عشان تقف، وزرار «إيقاف» عادي موجود دايمًا. ونفس الشاشة بفوانيس لمنبّه السحور.
 */
public class WakeActivity extends LockScreen {

    static final String ALARM = "com.salah.app.WAKE_SCREEN", SUHOOR = "com.salah.app.SUHOOR_SCREEN";

    private static final long DAWN_MS = 120000L, HOLD_MS = 1200L, BYE_MS = 4000L;

    private boolean suhoor, done;
    /** شفنا المنبّه بيرن من الخدمة، أو من الإشعار: لما يختفي من هناك الشاشة تقفل. */
    private boolean seenService, seenNotification;
    private long startedAt, closeAt;
    private float brightness, d;

    private FrameLayout root;
    private Scene scene;
    private Ring ring;
    private LinearLayout header, buttons;
    private TextView title, clock, line, sub;
    private View snooze;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            update();
            if (!isFinishing()) handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // زراير الصوت تعلّي وتوطّي المنبّه نفسه
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        d = getResources().getDisplayMetrics().density;
        build();
        start(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        start(intent);
    }

    private void start(Intent intent) {
        suhoor = SUHOOR.equals(intent.getAction());
        done = seenService = seenNotification = false;
        long since = WakeService.since();
        startedAt = since > 0 ? since : SystemClock.elapsedRealtime();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        boolean trial = WakeAlarm.ringing(this) == WakeAlarm.TRIAL;
        heading(suhoor ? "وقت السحور" : "تجربة المنبّه", 26, WakeArt.GOLD_LIGHT);
        title.setVisibility(suhoor || trial ? View.VISIBLE : View.GONE);
        clock.setVisibility(View.VISIBLE);
        ring.setVisibility(suhoor ? View.INVISIBLE : View.VISIBLE);
        ring.held = 0;
        ring.holding = false;
        scene.start(suhoor);
        root.setOnClickListener(null);
        root.setClickable(false);

        buttons.removeAllViews();
        buttons.setVisibility(View.VISIBLE);
        button("إيقاف", suhoor, v -> stopAlarm());
        snooze = suhoor ? null : button("خمس دقايق كمان", false, v -> snooze());
        brightness = 0;
        update();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        tick.run();
        scene.animate(!Prefs.lessMotion(this));
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        scene.animate(false);
        ring.holding = false;
        super.onPause();
    }

    // ---------- كل ثانية ----------

    private void update() {
        if (isFinishing()) return;
        long passed = SystemClock.elapsedRealtime() - startedAt;
        if (done) {
            if (SystemClock.elapsedRealtime() >= closeAt) finish();
            return;
        }
        if (stoppedElsewhere()) return;

        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR) == 0 ? 12 : cal.get(Calendar.HOUR), m = cal.get(Calendar.MINUTE);
        set(clock, Ui.arabicDigits(h) + ":" + (m < 10 ? "٠" : "") + Ui.arabicDigits(m));
        long[] w = WakeAlarm.window(this);
        long fajr = w[0], imsak = fajr - Ramadan.IMSAK_MINUTES * 60000L;
        if (suhoor) {
            set(line, WakeAlarm.suhoorLine(now, imsak, fajr));
            set(sub, "الإمساك " + time(imsak) + "  ·  الفجر " + time(fajr));
        } else {
            String s = WakeAlarm.fajrLine(now, fajr);
            set(line, s.isEmpty() ? "الفجر " + time(fajr) : s);
            set(sub, s.isEmpty() ? "" : now < fajr ? "الفجر " + time(fajr) : "الشروق " + time(w[1]));
            snooze.setVisibility(WakeAlarm.canSnooze(this) ? View.VISIBLE : View.GONE);
        }

        float t = Math.min(1f, passed / (float) DAWN_MS);
        // من غير حركة: السما منوّرة نص نص وثابتة، ونور الشاشة بس اللي بيزيد
        scene.setDawn(suhoor ? 0 : Prefs.lessMotion(this) ? 0.6f : t);
        bright(0.2f + 0.8f * t);
        // السحور بيرن لحد ما حد يوقفه: مانسيبش الشاشة منوّرة ساعة
        if (passed > WakeService.MAX_MS) letScreenSleep();
    }

    /** اتوقف من الإشعار أو لوحده، أو الأذان بدأ: الشاشة تقفل وتسيب مكانها لشاشة الأذان. */
    private boolean stoppedElsewhere() {
        boolean service = !suhoor && WakeService.isOn();
        boolean notification = !service
                && WakeAlarm.showing(this, suhoor ? ExtraReceiver.ID_SUHOOR : WakeAlarm.ID);
        boolean adhan = AdhanService.isOn();
        if ((service || notification) && !adhan) {
            seenService |= service;
            seenNotification |= notification;
            return false;
        }
        if (!seenService && !seenNotification && !adhan) return false;
        if (adhan) {
            stopSound();
            try {
                // تجربة بالنهار مع أذان تاني: إشعاره هو اللي يفتح شاشته، احنا نعرف الفجر بس
                PendingIntent screen = Prefs.adhanScreen(this)
                        && System.currentTimeMillis() >= WakeAlarm.window(this)[0]
                        ? AdhanActivity.open(this, PrayerTimes.FAJR, false) : null;
                if (screen != null) startIntentSender(screen.getIntentSender(), null, 0, 0, 0);
            } catch (Exception ignored) {
                // إشعار الأذان موجود في كل الأحوال
            }
        }
        finish();
        return true;
    }

    private boolean stopSound() {
        if (!suhoor) return WakeAlarm.stop(this);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ExtraReceiver.ID_SUHOOR);
        return false;
    }

    private void stopAlarm() {
        if (done) return;
        boolean trial = !suhoor && WakeAlarm.ringing(this) == WakeAlarm.TRIAL;
        boolean ask = stopSound();
        if (suhoor) {
            finish();
        } else if (trial) {
            bye("تمام ✓", "الصوت والشاشة شغّالين", true);
        } else {
            bye("صباح الخير", ask ? "هنسألك بعد ٥ دقايق: صحيت؟"
                    : WakeAlarm.fajrLine(System.currentTimeMillis(), WakeAlarm.window(this)[0]), true);
        }
    }

    private void snooze() {
        if (done) return;
        long at = WakeAlarm.snooze(this);
        if (at == 0) bye("صباح الخير", "الشروق قرّب", true);
        else bye("خمس دقايق كمان", "هيرن تاني " + time(at), false);
    }

    /** آخر كلمة قبل ما الشاشة تقفل لوحدها بعد ٤ ثواني، أو بلمسة. */
    private void bye(String big, String small, boolean morning) {
        done = true;
        closeAt = SystemClock.elapsedRealtime() + BYE_MS;
        ring.setVisibility(View.INVISIBLE);
        buttons.setVisibility(View.INVISIBLE);
        clock.setVisibility(View.GONE);
        heading(big, 42, 0xFFFFFFFF);
        title.setVisibility(View.VISIBLE);
        set(line, small);
        set(sub, "");
        scene.bye(morning);
        // TalkBack يقول إن المنبّه وقف
        title.announceForAccessibility(big + "، " + small);
        root.setOnClickListener(v -> finish());
        letScreenSleep();
        bright(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
    }

    private void bright(float b) {
        if (Math.abs(b - brightness) < 0.02f) return;
        brightness = b;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = b;
        getWindow().setAttributes(lp);
    }

    /** «٤:٥٥ ص» من غير ما «ص» تنزل سطر لوحدها. */
    private static String time(long at) {
        return AdhanGuard.clock(at).replace(' ', '\u00A0');
    }

    private static void set(TextView t, String s) {
        t.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
        if (!s.contentEquals(t.getText())) t.setText(s);
    }

    // ---------- الشكل ----------

    private void build() {
        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scene = new Scene(this);
        root.addView(scene, match(ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        // نور الحلقة بيطلع برّه حدودها
        column.setClipChildren(false);
        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(dp(20), dp(12), dp(20), dp(6));
        title = text(26, WakeArt.GOLD_LIGHT);
        title.setIncludeFontPadding(false);
        Ui.applyNaskh(title, true);
        clock = text(0, 0xFFFFFFFF);
        // كبيرة كفاية لوحدها، فمابتكبرش مع حجم الخط
        clock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 76);
        clock.setIncludeFontPadding(false);
        Ui.applyNaskh(clock, true);
        tighten(clock, 0.78f, 0.24f);
        line = text(18, 0xFFFFFFFF);
        line.setTypeface(line.getTypeface(), Typeface.BOLD);
        sub = text(15, 0xFFE3E7F5);
        column.addView(header, match(ViewGroup.LayoutParams.WRAP_CONTENT));

        ring = new Ring(this);
        column.addView(ring, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buttons = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(11), dp(10), dp(11), dp(22));
        column.addView(buttons, lp);

        root.addView(column, match(ViewGroup.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            column.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            return in;
        });
        header.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b != ob) scene.invalidate();
        });
        setContentView(root);
    }

    private void heading(String s, int sp, int color) {
        title.setText(s);
        title.setTextSize(sp);
        title.setTextColor(color);
        tighten(title, 0.95f, sp > 30 ? 0.5f : 0.25f);
    }

    /** خط أميري سايب فراغ كبير فوق وتحت، وده بيشيله. up وdown = اللي محتاجينه فعلًا من حجم الخط. */
    private static void tighten(TextView t, float up, float down) {
        Paint.FontMetrics fm = t.getPaint().getFontMetrics();
        float size = t.getTextSize();
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) t.getLayoutParams();
        lp.topMargin = Math.round(Math.min(0, up * size + fm.ascent));
        lp.bottomMargin = Math.round(Math.min(0, down * size - fm.descent));
        t.setLayoutParams(lp);
    }

    private TextView text(int sp, int color) {
        TextView t = new TextView(this);
        if (sp > 0) t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        header.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private View button(String label, boolean gold, View.OnClickListener click) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(17);
        b.setTypeface(b.getTypeface(), Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(gold ? 0xFF2A1D00 : 0xFFFFFFFF);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(28));
        bg.setColor(gold ? WakeArt.GOLD : 0xC2061420);
        if (!gold) bg.setStroke(dp(1.5f), 0x80FFFFFF);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), bg, null));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setMinHeight(dp(56));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(dp(5), 0, dp(5), 0);
        buttons.addView(b, lp);
        return b;
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    private static FrameLayout.LayoutParams match(int height) {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height);
    }

    /** السما والجامع، والفوانيس في السحور. */
    private final class Scene extends View {
        private final Paint p = new Paint();
        private boolean night, moving, sun;
        private float dawn;
        private Bitmap still;
        private float stillEnd;

        Scene(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void start(boolean night) {
            this.night = night;
            sun = false;
            dawn = 0;
            still = null;
            invalidate();
        }

        void setDawn(float v) {
            if (Math.abs(v - dawn) < 0.004f) return;
            dawn = v;
            invalidate();
        }

        void bye(boolean morning) {
            sun = morning;
            dawn = morning ? WakeArt.MORNING : 0;
            invalidate();
        }

        void animate(boolean on) {
            moving = on;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth() / d, h = getHeight() / d, end = header.getBottom() / d;
            if (w <= 0 || h <= 0) return;
            if (night) {
                // المنظر ثابت والفوانيس بس بتتمرجح، فبيترسم مرة واحدة في صورة
                if (still == null || still.getWidth() != getWidth() || still.getHeight() != getHeight()
                        || stillEnd != end) {
                    try {
                        still = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
                        Canvas b = new Canvas(still);
                        b.scale(d, d);
                        WakeArt.night(b, p, w, h, end);
                        stillEnd = end;
                    } catch (OutOfMemoryError e) {
                        still = null;
                    }
                }
                if (still != null) c.drawBitmap(still, 0, 0, null);
                c.scale(d, d);
                if (still == null) WakeArt.night(c, p, w, h, end);
                double t = SystemClock.uptimeMillis() % 3600 / 3600.0;
                WakeArt.lanterns(c, p, w, h, end,
                        moving ? 2.4f * (float) Math.sin(2 * Math.PI * t) : 0);
                if (moving) postInvalidateDelayed(33);
                return;
            }
            c.scale(d, d);
            WakeArt.dawn(c, p, w, h, sun ? dawn : dawn + 0.25f * ring.held, end);
            if (sun) {
                float[] at = ring.place();
                WakeArt.sun(c, p, at[0], ring.getTop() / d + at[1], at[2]);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            moving = false;
            still = null;
            super.onDetachedFromWindow();
        }
    }

    /** «دوس واستنى»: الشمس بتطلع جوه الحلقة وانت دايس، ولو سيبت بترجع. */
    private final class Ring extends View {
        private final Paint p = new Paint();
        private final Typeface font;
        private boolean holding;
        private float held;
        private long last;

        Ring(Context c) {
            super(c);
            font = Typeface.create(Ui.naskhTypeface(c), Typeface.BOLD);
            setContentDescription("إيقاف المنبّه: دوس واستنى");
            // اللي بيستخدم TalkBack أو كيبورد: ضغطة واحدة كفاية
            setOnClickListener(v -> stopAlarm());
            setSoundEffectsEnabled(false);
        }

        float[] place() {
            float w = getWidth() / d, h = getHeight() / d, top = getTop() / d;
            float screen = scene.getHeight() / d;
            return WakeArt.place(w, h, WakeArt.domeHeight(w, screen) - (screen - top - h));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    float[] at = place();
                    // ٢٠ زيادة حواليها: اللي لسه صاحي مش هينشّن
                    if (Math.hypot(e.getX() / d - at[0], e.getY() / d - at[1]) > at[2] + 20) {
                        return false;
                    }
                    holding = true;
                    last = SystemClock.uptimeMillis();
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    holding = false;
                    invalidate();
                    return true;
                default:
                    return holding;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            if (holding || held > 0) {
                float step = Math.min(100, now - last) / (float) HOLD_MS;
                held = Math.max(0f, Math.min(1f, held + (holding ? step : -3 * step)));
                last = now;
                postInvalidateOnAnimation();
                scene.invalidate();
                if (held >= 1f && holding) {
                    holding = false;
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    post(WakeActivity.this::stopAlarm);
                }
            }
            float[] at = place();
            c.scale(d, d);
            WakeArt.ring(c, p, at[0], at[1], at[2], held, scene.dawn,
                    holding ? "كمّل…" : "دوس واستنى", font,
                    23 * getResources().getConfiguration().fontScale);
        }
    }
}
