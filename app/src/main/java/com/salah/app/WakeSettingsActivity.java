package com.salah.app;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

/** إعدادات «منبّه الفجر»: قبل الفجر بكام، وأنهي أيام، و«صحيت؟»، وتجربة، واللي ناقص في الموبايل. */
public class WakeSettingsActivity extends BaseActivity {

    private LinearLayout list;
    private float d;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_simple_list);
        d = getResources().getDisplayMetrics().density;
        TextView title = findViewById(R.id.screenTitle);
        title.setText("منبّه الفجر");
        Ui.applyNaskh(title, true);
        ((TextView) findViewById(R.id.screenSub)).setText("بيمشي مع وقت الفجر كل يوم لوحده");
        list = findViewById(R.id.list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        WakeAlarm.openIfRinging(this);
        // كل رجعة من إعدادات الموبايل بتعيد الفحص
        render();
    }

    private void render() {
        list.removeAllViews();
        boolean on = WakeAlarm.on(this);
        next(on);
        if (on) problems();
        row("المنبّه", on ? "مفعّل" : "متوقف", v -> save("wake_on", !on));
        if (on) {
            row("يرن إمتى؟", WakeAlarm.offsetText(WakeAlarm.minutes(this)), v -> pickMinutes());
            days();
            boolean asks = WakeAlarm.asks(this);
            row("سؤال «صحيت؟»", asks ? "مفعّل · بعد ٥ دقايق من الإيقاف، ولو مارديتش يرن مرة كمان"
                    : "متوقف", v -> save("wake_check", !asks));
            boolean ramps = WakeAlarm.ramps(this);
            row("الصوت يعلى بالراحة", ramps ? "مفعّل · من واطي لعالي في ٤٠ ثانية" : "متوقف",
                    v -> save("wake_ramp", !ramps));
            boolean vibrates = WakeAlarm.vibrates(this);
            row("الاهتزاز", vibrates ? "مفعّل" : "متوقف", v -> save("wake_vibrate", !vibrates));
        }
        row("جرّب دلوقتي", "هيرن بعد ٥ ثواني. اقفل الشاشة وشوف", v -> {
            WakeAlarm.trial(this);
            Toast.makeText(this, "اقفل الشاشة، هيرن بعد ٥ ثواني", Toast.LENGTH_LONG).show();
        });
    }

    private void save(String key, boolean value) {
        apply(WakeAlarm.sp(this).edit().putBoolean(key, value));
    }

    private void apply(SharedPreferences.Editor e) {
        e.apply();
        WakeAlarm.schedule(this);
        render();
    }

    private void pickMinutes() {
        String[] names = new String[WakeAlarm.CHOICES.length];
        int now = -1;
        for (int i = 0; i < names.length; i++) {
            names[i] = WakeAlarm.offsetText(WakeAlarm.CHOICES[i]);
            if (WakeAlarm.CHOICES[i] == WakeAlarm.minutes(this)) now = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("يرن إمتى؟")
                .setSingleChoiceItems(names, now, (dialog, w) -> {
                    dialog.dismiss();
                    apply(WakeAlarm.sp(this).edit().putInt("wake_minutes", WakeAlarm.CHOICES[w]));
                })
                .show();
    }

    // ---------- كارت المنبّه الجاي ----------

    private void next(boolean on) {
        long at = on ? WakeAlarm.nextAt(this) : 0;
        LinearLayout box = box(new DawnCard(on ? 0.45f : 0f), 16);
        // مكان الجامع تحت الكلام
        box.setPadding(dp(18), dp(16), dp(18), dp(116));
        box.setClipToOutline(true);
        if (at > 0) text(box, "المنبّه الجاي", 14, WakeArt.GOLD_LIGHT, false);
        text(box, !on ? "المنبّه متوقف" : at > 0 ? WakeAlarm.when(at) : "مفيش أيام متختارة", 28,
                0xFFFFFFFF, true).setIncludeFontPadding(false);
        text(box, !on ? "شغّله ويصحّيك مع وقت الفجر، وبيتغيّر معاه كل يوم"
                : at > 0 ? WakeAlarm.offsetText(WakeAlarm.minutes(this)) : "اختار يوم من تحت", 14,
                0xFFE3E7F5, false);
    }

    /** سما الفجر ورا الكلام: نفس رسمة شاشة المنبّه، ومقصوص منها اللي تحت. */
    private final class DawnCard extends Drawable {
        private final Paint p = new Paint();
        private final float dawn;

        DawnCard(float dawn) {
            this.dawn = dawn;
        }

        @Override
        public void draw(Canvas c) {
            float w = getBounds().width() / d, h = getBounds().height() / d;
            c.save();
            c.scale(d, d);
            WakeArt.card(c, p, w, h, dawn);
            c.restore();
        }

        @Override
        public void getOutline(Outline o) {
            o.setRoundRect(getBounds(), 20 * d);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter f) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ---------- اللي ناقص ----------

    private void problems() {
        if (!AdhanGuard.notificationsOn(this)) {
            problem("إشعارات صلاتي مقفولة، فمش هتلاقي زرار الإيقاف وانت برّه التطبيق.",
                    AdhanGuard.FIX_NOTIFICATIONS);
        }
        if (!Scheduler.canExact(this)) {
            problem("التنبيهات الدقيقة ممنوعة، فالمنبّه ممكن يتأخر كام دقيقة.",
                    AdhanGuard.FIX_EXACT);
        }
        if (AdhanCheck.alarmVolume(this) == 0) {
            problem("صوت المنبّه في الموبايل على صفر.", AdhanGuard.FIX_VOLUME);
        }
        if (!AdhanCheck.batteryFree(this) || AdhanCheck.backgroundRestricted(this)) {
            problem("توفير البطارية ممكن يقفل التطبيق بالليل، والمنبّه مايرنّش.",
                    AdhanGuard.FIX_BATTERY);
        }
        if (!AdhanGuard.fullScreenAllowed(this)) {
            problem("المنبّه هيرن عادي، بس شاشته مش هتفتح لوحدها فوق القفل: توقفه من الإشعار.",
                    AdhanGuard.FIX_FULL_SCREEN);
        }
    }

    private void problem(String what, int fix) {
        LinearLayout box = box(round(R.color.sleep_bg, 18, R.color.sleep_line), 12);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        text(box, what, 14, ContextCompat.getColor(this, R.color.sleep_ink), false);
        TextView b = text(box, AdhanGuard.fixLabel(fix), 14, 0xFFFFFFFF, false);
        b.setTypeface(b.getTypeface(), Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(48));
        b.setPadding(dp(18), dp(8), dp(18), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        // أخضر ثابت: أخضر الوضع الليلي فاتح على كلام أبيض
        bg.setColor(RamadanArt.GREEN);
        b.setBackground(bg);
        ((LinearLayout.LayoutParams) b.getLayoutParams()).topMargin = dp(10);
        b.setOnClickListener(v -> AdhanGuard.fix(this, fix));
    }

    // ---------- الأيام ----------

    private void days() {
        LinearLayout box = box(round(R.color.surface, 18, R.color.divider), 12);
        box.setPadding(dp(12), dp(14), dp(12), dp(12));
        TextView label = text(box, "الأيام", 16, ContextCompat.getColor(this, R.color.ink), true);
        label.setPadding(dp(4), 0, dp(4), dp(6));
        int chosen = WakeAlarm.days(this);
        LinearLayout line = null;
        for (int i = 0; i < 8; i++) {
            if (i % 4 == 0) {
                line = new LinearLayout(this);
                box.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            // الأسبوع من السبت، والخانة التامنة «كل يوم»
            int bit = i == 7 ? WakeAlarm.ALL_DAYS : 1 << (i + 6) % 7;
            boolean on = (chosen & bit) == bit;
            chip(line, i == 7 ? "كل يوم" : WakeAlarm.DAY_NAMES[(i + 6) % 7], on, v ->
                    apply(WakeAlarm.sp(this).edit().putInt("wake_days",
                            bit == WakeAlarm.ALL_DAYS ? bit : chosen ^ bit)));
        }
    }

    private void chip(LinearLayout line, String name, boolean on, View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(14);
        t.setMaxLines(1);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        t.setTextColor(on ? 0xFFFFFFFF : ContextCompat.getColor(this, R.color.ink_soft));
        if (on) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        GradientDrawable bg = round(R.color.green_100, 14, 0);
        if (on) bg.setColor(RamadanArt.GREEN);
        t.setBackground(bg);
        t.setContentDescription(name + (on ? "، متختار" : "، مش متختار"));
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        line.addView(t, lp);
    }

    // ---------- عناصر ----------

    private int dp(float v) {
        return Math.round(v * d);
    }

    private GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(radius));
        g.setColor(ContextCompat.getColor(this, color));
        if (stroke != 0) g.setStroke(dp(1), ContextCompat.getColor(this, stroke));
        return g;
    }

    private LinearLayout box(Drawable bg, int bottom) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), 0, dp(16), dp(bottom));
        list.addView(box, lp);
        return box;
    }

    private TextView text(LinearLayout box, String s, int sp, int color, boolean title) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (title) Ui.applyNaskh(t, true);
        box.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private void row(String label, String value, View.OnClickListener click) {
        View v = LayoutInflater.from(this).inflate(R.layout.item_setting, list, false);
        TextView l = v.findViewById(R.id.label);
        l.setText(label);
        Ui.applyNaskh(l, true);
        ((TextView) v.findViewById(R.id.value)).setText(value);
        v.setOnClickListener(click);
        list.addView(v);
    }
}
