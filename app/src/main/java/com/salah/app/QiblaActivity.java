package com.salah.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

/**
 * القبلة: بتقول «لفّ يمين ٣٢ درجة» وبتهزّ لما تظبط، ولو البوصلة نفسها مش مظبوطة (معدن أو جراب
 * مغناطيس) بتقول ماتصدّقهاش بدل ما تغلّط المستخدم.
 */
public class QiblaActivity extends BaseActivity implements SensorEventListener {

    /** لسه مفيش قراية، ومفيش حساس خالص، والموبايل واقف مش نايم؛ والباقي حالات الرسم. */
    private static final int WAITING = 10;
    private static final int NONE = 11;
    private static final int TILTED = 12;
    private static final int UNKNOWN = -9;

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** الحساس موجود بس مابيبعتش (زرار «قفل الحساسات» مثلًا). */
    private final Runnable silent = () -> render(NONE, 0);

    private SensorManager sensors;
    private Sensor rotation, magnetic, gravity;

    private double qibla;
    private float declination;
    private float azimuth;
    private boolean hasReading;
    private int accuracy = UNKNOWN;
    private float field;
    private int compass = Qibla.GOOD;
    private boolean aligned;
    private boolean tilted;

    // قرايات الحساسات: محجوزة مرة واحدة عشان مايتعملش حاجة جديدة في كل قراية
    private final float[] matrix = new float[9];
    private final float[] turned = new float[9];
    private final float[] angles = new float[3];
    private final float[] down = new float[3];
    private final float[] north = new float[3];
    private boolean hasDown, hasNorth;

    private float d;
    private DialView dial;
    private TextView big, small, status;
    private int state = -1;
    private int shownDegrees;
    private int shownCompass = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        double lat = Prefs.lat(this), lng = Prefs.lng(this);
        qibla = Qibla.bearing(lat, lng);
        // البوصلة بتشاور على الشمال المغناطيسي، والقبلة محسوبة من الشمال الحقيقي
        declination = new GeomagneticField((float) lat, (float) lng, 0f,
                System.currentTimeMillis()).getDeclination();

        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensors != null) {
            rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            magnetic = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            gravity = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        keepScreenOn(true);
        setContentView(build());
    }

    // ---------- الشاشة ----------

    private View build() {
        LinearLayout root = column();
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(color(R.color.bg));

        LinearLayout head = column();
        head.setBackgroundResource(R.drawable.bg_hero);
        head.setPadding(px(20), px(14), px(20), px(18));
        TextView title = text(24, 0xFFFFFFFF);
        title.setText("القبلة");
        title.setTypeface(AdhkarSessionActivity.bold(this));
        title.setIncludeFontPadding(false);
        TextView from = text(14, 0xFFCFEBDD);
        from.setText("من " + Prefs.city(this) + " · " + Ui.arabicDigits(Math.round(qibla))
                + "° من الشمال" + (Prefs.hasLocation(this) ? ""
                : "\nلو انت في مدينة تانية، اختارها من الإعدادات"));
        head.addView(title);
        head.addView(from);
        root.addView(head);

        dial = new DialView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        lp.setMargins(px(14), px(10), px(14), px(10));
        root.addView(dial, lp);

        LinearLayout card = column();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color(R.color.surface));
        bg.setCornerRadius(18 * d);
        bg.setStroke(Math.max(1, Math.round(d)), color(R.color.divider));
        card.setBackground(bg);
        card.setPadding(px(14), px(8), px(14), px(14));
        big = text(27, color(R.color.ink));
        big.setTypeface(AdhkarSessionActivity.bold(this));
        big.setIncludeFontPadding(false);
        small = text(15, color(R.color.ink_soft));
        // سطرين دايمًا، عشان البوصلة ماتتحركش من مكانها لما الكلام يطول
        small.setMinLines(2);
        card.addView(big);
        card.addView(small);
        lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(px(16), 0, px(16), 0);
        root.addView(card, lp);

        status = text(15, color(R.color.ink_soft));
        status.setPadding(px(20), px(12), px(20), px(16));
        root.addView(status);
        return root;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private int px(float dp) {
        return Math.round(dp * d);
    }

    private int color(int id) {
        return ContextCompat.getColor(this, id);
    }

    // ---------- الحساسات ----------

    @Override
    protected void onResume() {
        super.onResume();
        hasReading = false;
        aligned = false;
        hasDown = false;
        hasNorth = false;
        boolean on = rotation != null ? listen(rotation) : listen(gravity) & listen(magnetic);
        if (!on) {
            render(NONE, 0);
            return;
        }
        // قوة المجال هي اللي بتكشف المعدن والجراب المغناطيس
        if (rotation != null) listen(magnetic);
        render(WAITING, 0);
        handler.postDelayed(silent, 4000);
    }

    private boolean listen(Sensor s) {
        try {
            return s != null && sensors.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(silent);
        try {
            if (sensors != null) sensors.unregisterListener(this);
        } catch (Exception ignored) {
        }
        super.onPause();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int value) {
        if (sensor.getType() == trusted()) accuracy = value;
    }

    /** الدقة بناخدها من المغناطيسية نفسها؛ حساس الدوران في موبايلات كتير بيقول رقم ثابت. */
    private int trusted() {
        return magnetic != null ? Sensor.TYPE_MAGNETIC_FIELD : Sensor.TYPE_ROTATION_VECTOR;
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        int type = e.sensor.getType();
        if (type == trusted()) accuracy = e.accuracy;
        if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            float f = (float) Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1]
                    + e.values[2] * e.values[2]);
            field = field == 0 ? f : field + (f - field) * 0.06f;
        }
        if (rotation != null) {
            if (type != Sensor.TYPE_ROTATION_VECTOR) return;
            try {
                SensorManager.getRotationMatrixFromVector(matrix, e.values);
            } catch (IllegalArgumentException tooLong) {
                // موبايلات قديمة بتبعت أرقام زيادة عن اللي النظام بيقبله
                SensorManager.getRotationMatrixFromVector(matrix,
                        java.util.Arrays.copyOf(e.values, 4));
            }
        } else {
            if (type == Sensor.TYPE_ACCELEROMETER) {
                hasDown = blend(down, e.values, hasDown);
            } else {
                hasNorth = blend(north, e.values, hasNorth);
            }
            if (!hasDown || !hasNorth
                    || !SensorManager.getRotationMatrix(matrix, null, down, north)) return;
        }
        reading();
    }

    /** من غير حساس دوران القرايات بتترعش، فبتتنعّم قبل الحساب. */
    private static boolean blend(float[] to, float[] from, boolean started) {
        for (int i = 0; i < 3; i++) to[i] += (from[i] - to[i]) * (started ? 0.12f : 1f);
        return true;
    }

    /** قراية جديدة في matrix: الاتجاه بالنسبة لأعلى الشاشة، والميل، وبعدهم الحكم. */
    private void reading() {
        float[] m = matrix;
        int x = SensorManager.AXIS_X, y = SensorManager.AXIS_Y;
        // التابلت اللي وضعه الأصلي بالعرض: «فوق» بتاعة الشاشة مش هي بتاعة الجهاز
        switch (getWindowManager().getDefaultDisplay().getRotation()) {
            case Surface.ROTATION_90:
                x = SensorManager.AXIS_Y;
                y = SensorManager.AXIS_MINUS_X;
                break;
            case Surface.ROTATION_180:
                x = SensorManager.AXIS_MINUS_X;
                y = SensorManager.AXIS_MINUS_Y;
                break;
            case Surface.ROTATION_270:
                x = SensorManager.AXIS_MINUS_Y;
                y = SensorManager.AXIS_X;
                break;
            default:
        }
        if (x != SensorManager.AXIS_X && SensorManager.remapCoordinateSystem(matrix, x, y, turned)) {
            m = turned;
        }
        SensorManager.getOrientation(m, angles);
        float deg = (float) Math.toDegrees(angles[0]) + declination;
        if (Float.isNaN(deg)) return;
        azimuth = hasReading ? Qibla.smooth(azimuth, deg, 0.15f) : (deg + 360f) % 360f;
        hasReading = true;
        handler.removeCallbacks(silent);

        // m[8]: ١ = نايم على ضهره، وصفر = واقف. بعد ٥٥ درجة ميل الاتجاه بيبقى مش مضمون
        tilted = m[8] < (tilted ? 0.71f : 0.57f);
        if (accuracy != UNKNOWN) compass = Qibla.compass(accuracy, field, compass);

        float turn = Qibla.turn(qibla, azimuth);
        boolean was = aligned;
        aligned = compass != Qibla.BAD && !tilted && Qibla.aligned(was, turn);
        if (aligned && !was) Haptics.strong(this);
        render(compass == Qibla.BAD ? QiblaArt.BAD : tilted ? TILTED
                : aligned ? QiblaArt.ALIGNED : QiblaArt.TURN, turn);
        dial.invalidate();
    }

    // ---------- الكلام ----------

    /** الكلام بيتغيّر بس لما الحالة أو الدرجة تتغيّر، مش مع كل قراية. */
    private void render(int now, float turn) {
        int degrees = now == QiblaArt.TURN ? Math.round(turn) : 0;
        if (now == state && degrees == shownDegrees && compass == shownCompass) return;
        state = now;
        shownDegrees = degrees;
        shownCompass = compass;

        String side = "القبلة ناحية " + Qibla.side(qibla);
        String line = "من " + Prefs.city(this) + "، " + side + ".";
        int ink = color(R.color.ink), green = color(R.color.green_700);
        switch (now) {
            case QiblaArt.BAD:
                say("ماتصدّقش البوصلة دلوقتي", red(),
                        "حرّك الموبايل على شكل ٨، وابعد عن المعدن وعن أي جراب فيه مغناطيس.");
                break;
            case QiblaArt.ALIGNED:
                say("انت على القبلة", green, "الانحراف البسيط مايضرّش.");
                break;
            case QiblaArt.TURN:
                String s = Qibla.say(turn);
                say(s, ink, Math.abs(degrees) >= 170
                        ? "لفّ لحد ما علامة الكعبة تبقى فوق." : line);
                break;
            case TILTED:
                say("نيّم الموبايل", ink, "خلّيه مفرود زي الطبق والشاشة لفوق، عشان الاتجاه يبقى مظبوط.");
                break;
            case WAITING:
                say("ثانية واحدة…", ink, "بنقرا البوصلة.");
                break;
            default:
                say(side, ink, "البوصلة مش شغّالة على الموبايل ده. الزاوية من الشمال مكتوبة فوق.");
        }
        status(now);
        dial.setContentDescription(big.getText());
        dial.invalidate();
    }

    private void say(String title, int color, String line) {
        big.setText(title);
        big.setTextColor(color);
        small.setText(line);
    }

    private void status(int now) {
        boolean known = now != WAITING && now != NONE && accuracy != UNKNOWN;
        status.setVisibility(known ? View.VISIBLE : View.INVISIBLE);
        if (compass == Qibla.BAD) {
            status.setText("● البوصلة مش مظبوطة");
            status.setTextColor(red());
        } else if (compass == Qibla.WEAK) {
            status.setText("● حرّك الموبايل على شكل ٨ عشان تبقى أدق");
            status.setTextColor(color(R.color.ink_soft));
        } else {
            status.setText("● البوصلة سليمة");
            status.setTextColor(color(R.color.green_700));
        }
    }

    /** أحمر بيتقري في الوضعين. */
    private int red() {
        int night = getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES
                ? 0xFFF08A7C : QiblaArt.RED;
    }

    // ---------- الرسم ----------

    @SuppressLint("ViewConstructor")
    private final class DialView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface bold = AdhkarSessionActivity.bold(QiblaActivity.this);
        private final int face = color(R.color.surface);
        private final int ink = color(R.color.ink);
        private final int soft = color(R.color.ink_soft);
        private final int line = color(R.color.divider);

        DialView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas cv) {
            boolean still = state == WAITING || state == NONE;
            float heading = still ? 0 : azimuth;
            QiblaArt.draw(cv, paint, getWidth(), getHeight(), heading, Qibla.turn(qibla, heading),
                    still ? QiblaArt.STILL : state == TILTED ? QiblaArt.TURN : state,
                    face, ink, soft, line, bold);
        }
    }
}
