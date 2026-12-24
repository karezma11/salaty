package com.salah.app;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** «القراءة من غير إيد»: الصفحة بتنزل لوحدها. لمسة توقّفها، والشريط الصغير يكمّلها ويغيّر السرعة. */
final class ReadGlide {

    private static final int[] SPEEDS = {40, 60, 85, 115, 150}; // كلمات في الدقيقة
    private static final float WORD_CHARS = 9f; // متوسط الكلمة في المصحف بالتشكيل والمسافة

    private final BaseActivity screen;
    private final ScrollView scroll;
    private final TextView body, label;
    private final SharedPreferences prefs;
    private final LinearLayout bar;
    private final ImageView toggle;
    private final Runnable frame = this::step;
    private boolean running;
    private int speed;
    private long lastFrame;
    private float rest; // كسور البكسل: السرعات الهادية أقل من بكسل في كل رسمة

    ReadGlide(BaseActivity screen, ScrollView scroll, TextView body) {
        this.screen = screen;
        this.scroll = scroll;
        this.body = body;
        prefs = screen.getSharedPreferences(Prefs.FILE, 0);
        speed = Math.max(0, Math.min(SPEEDS.length - 1, prefs.getInt("glide_speed", 1)));

        bar = new LinearLayout(screen);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0xF2073D28);
        pill.setCornerRadius(dp(26));
        bar.setBackground(pill);
        bar.setElevation(dp(6));
        bar.setPadding(dp(6), dp(2), dp(6), dp(2));
        bar.setClickable(true); // اللمسة على رقم السرعة ماتعدّيش للنص اللي تحته

        toggle = new ImageView(screen);
        toggle.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        toggle.setColorFilter(0xFFE2B04A);
        toggle.setOnClickListener(v -> run(!running));
        bar.addView(toggle, dp(48), dp(48));
        button("−", "أبطأ", () -> setSpeed(speed - 1));
        label = new TextView(screen);
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(13);
        bar.addView(label);
        button("+", "أسرع", () -> setSpeed(speed + 1));
        button("×", "قفل القراءة من غير إيد", this::stop);

        bar.setVisibility(View.GONE);
        screen.addContentView(bar, new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        // فوق شريط التشغيل على طول، حتى لو شريط مؤقت النوم ظهر أو اختفى
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> bar.setTranslationY(
                b - ((View) scroll.getParent()).getHeight() - dp(12)));
    }

    boolean isOn() {
        return bar.getVisibility() == View.VISIBLE;
    }

    void start() {
        boolean more = scroll.canScrollVertically(1);
        if (!more) Toast.makeText(screen, "إنت في آخر السورة", Toast.LENGTH_SHORT).show();
        bar.setVisibility(more ? View.VISIBLE : View.GONE);
        run(more);
    }

    void pause() {
        if (running) run(false);
    }

    void stop() {
        pause();
        bar.setVisibility(View.GONE);
    }

    /** لمسة على الصفحة وهي ماشية بتوقّفها. يرجع true لو وقّفها، عشان اللمسة ماتفتحش التفسير كمان. */
    boolean touched(MotionEvent down) {
        if (!running || !inside(scroll, down) || inside(bar, down)) return false;
        pause();
        return true;
    }

    private void run(boolean on) {
        running = on;
        scroll.removeCallbacks(frame);
        lastFrame = SystemClock.uptimeMillis();
        if (on) scroll.postOnAnimation(frame);
        screen.keepScreenOn(on || Prefs.keepScreenOn(screen));
        toggle.setImageResource(on ? R.drawable.ic_pause : R.drawable.ic_play);
        toggle.setContentDescription(on ? "وقّف" : "كمّل");
        label.setText("السرعة " + Ui.arabicDigits(speed + 1));
    }

    private void step() {
        long now = SystemClock.uptimeMillis();
        int height = body.getLayout() == null ? 0 : body.getLayout().getHeight();
        // السرعة بالكلام مش بالبكسل، فبتفضل زي ما هي مع أي حجم خط أو شاشة
        float perMs = SPEEDS[speed] * WORD_CHARS / 60000f * height / Math.max(1, body.length());
        rest += Math.min(100, now - lastFrame) * perMs;
        lastFrame = now;
        scroll.scrollBy(0, (int) rest);
        rest -= (int) rest;
        if (scroll.canScrollVertically(1)) scroll.postOnAnimation(frame);
        else stop();
    }

    private void setSpeed(int s) {
        speed = Math.max(0, Math.min(SPEEDS.length - 1, s));
        prefs.edit().putInt("glide_speed", speed).apply();
        run(running);
    }

    private void button(String sign, String description, Runnable action) {
        TextView b = new TextView(screen);
        b.setText(sign);
        b.setTextSize(22);
        b.setTextColor(0xFFFFFFFF);
        b.setGravity(Gravity.CENTER);
        b.setContentDescription(description);
        b.setOnClickListener(v -> action.run());
        bar.addView(b, dp(48), dp(48));
    }

    private static boolean inside(View v, MotionEvent e) {
        android.graphics.Rect r = new android.graphics.Rect();
        return v.isShown() && v.getGlobalVisibleRect(r) && r.contains((int) e.getX(), (int) e.getY());
    }

    private int dp(float v) {
        return Math.round(v * screen.getResources().getDisplayMetrics().density);
    }
}
