package com.salah.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** قسم «رمضان والعيد» (الشكل «ب»): أربع فوانيس متعلّقة، كل فانوس قسم. */
public class RamadanActivity extends BaseActivity implements Audio.Listener {

    private SleepStrip sleepStrip;
    private PlayerBar player;
    private TextView fasting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float d = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(RamadanArt.NAVY);

        TextView title = new TextView(this);
        title.setText("رمضان والعيد");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        title.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        title.setGravity(android.view.Gravity.RIGHT);
        Ui.applyNaskh(title, true);
        title.setBackgroundColor(0xFF07402A);
        int p = Math.round(18 * d);
        title.setPadding(p, p, p, p);
        root.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // فوانيس الصيام: شريط دهبي فوق الفوانيس الأربعة
        fasting = new TextView(this);
        fasting.setTextColor(RamadanArt.GOLD_LIGHT);
        fasting.setTextSize(15);
        fasting.setGravity(android.view.Gravity.CENTER);
        fasting.setMinHeight(Math.round(52 * d));
        fasting.setPadding(p, p / 2, p, p / 2);
        android.graphics.drawable.GradientDrawable box =
                new android.graphics.drawable.GradientDrawable();
        box.setColor(0xFF07402A);
        box.setStroke(Math.round(1.5f * d), RamadanArt.GOLD);
        box.setCornerRadius(16 * d);
        fasting.setBackground(box);
        fasting.setOnClickListener(v -> startActivity(new Intent(this, FastingActivity.class)));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.setMargins(p, p, p, p / 2);
        root.addView(fasting, flp);

        root.addView(new Lanterns(this), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        sleepStrip = SleepStrip.insert(this, root, 1);
        player = PlayerBar.attach(this, root);
    }

    private void open(int kind) {
        Class<?> target = kind == RamadanArt.TAKBEER ? TakbeerActivity.class
                : kind == RamadanArt.SONGS ? SongsActivity.class
                : kind == RamadanArt.DUAS ? DuasActivity.class : ImsakiyaActivity.class;
        startActivity(new Intent(this, target));
    }

    @Override
    public void onAudioChanged() {
        runOnUiThread(player::refresh);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Audio.attach(this);
        String fasts = FastingLog.summary(this);
        fasting.setText(fasts.isEmpty() ? "فوانيس الصيام" : "فوانيس الصيام  ·  " + fasts);
        player.refresh();
        sleepStrip.resume();
    }

    @Override
    protected void onPause() {
        Audio.detach(this);
        sleepStrip.pause();
        super.onPause();
    }

    /** الرسمة كلها على لوحة ٣٢٠×٣٧٤ بتتكبّر على قد الشاشة. */
    private final class Lanterns extends View {

        private static final float W = 320, H = 374;

        /** {x، طول الحبل، القسم} */
        private final float[][] at = {
                {236, 14, RamadanArt.TAKBEER}, {84, 44, RamadanArt.SONGS},
                {236, 188, RamadanArt.DUAS}, {84, 212, RamadanArt.IMSAKIYA}};
        private final int[] colors = {0xFF8A5A12, 0xFF7B2D5E, RamadanArt.GREEN, 0xFF123A6B};
        private final String[] labels = {"التكبيرات", "الأغاني", "الأدعية", "الإمساكية"};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface font;
        private final String caption;
        private int pressed = -1;

        Lanterns(Context c) {
            super(c);
            font = Ui.naskhTypeface(c);
            int left = Hijri.daysToRamadan(c);
            caption = left > 0 ? "اضغط على الفانوس · باقي " + Ui.arabicDigits(left) + " يوم على رمضان"
                    : "اضغط على الفانوس";
            setContentDescription("التكبيرات، الأغاني، الأدعية، الإمساكية");
        }

        private float scale() {
            return Math.min(getWidth() / W, getHeight() / H);
        }

        @Override
        protected void onDraw(Canvas cv) {
            paint.setShader(RamadanArt.night(getHeight()));
            paint.setStyle(Paint.Style.FILL);
            cv.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setShader(null);
            float s = scale();
            cv.save();
            cv.translate((getWidth() - W * s) / 2f, 0);
            cv.scale(s, s);
            RamadanArt.star(cv, paint, 30, 190, 5, 200);
            RamadanArt.star(cv, paint, 292, 170, 6, 200);
            RamadanArt.star(cv, paint, 160, 346, 5, 180);
            RamadanArt.star(cv, paint, 40, 344, 4, 130);
            RamadanArt.star(cv, paint, 284, 330, 4, 130);
            // اللي تحت الأول، عشان حبالها ماتعدّيش فوق الفوانيس اللي فوق
            for (int i = at.length - 1; i >= 0; i--) {
                RamadanArt.lantern(cv, paint, at[i][0], at[i][1], (int) at[i][2],
                        colors[i], labels[i], font, pressed == i);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFCFEBDD);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(13);
            paint.setTypeface(font);
            cv.drawText(caption, W / 2f, 368, paint);
            paint.setTypeface(null);
            cv.restore();
        }

        private int hit(float px, float py) {
            float s = scale();
            float x = (px - (getWidth() - W * s) / 2f) / s, y = py / s;
            for (int i = 0; i < at.length; i++) {
                if (Math.abs(x - at[i][0]) <= 52 && y >= at[i][1] && y <= at[i][1] + 132) return i;
            }
            return -1;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = hit(e.getX(), e.getY());
                    invalidate();
                    return pressed >= 0;
                case MotionEvent.ACTION_UP:
                    int up = hit(e.getX(), e.getY());
                    boolean same = up >= 0 && up == pressed;
                    pressed = -1;
                    invalidate();
                    if (same) {
                        playSoundEffect(android.view.SoundEffectConstants.CLICK);
                        open((int) at[up][2]);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pressed = -1;
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }
    }
}
