package com.salah.app;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathEffect;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * رسم بوصلة القبلة على مربع ٣٢٠×٣٢٠ نصّه في الصفر: القرص والحروف والكعبة على الحافة، وسهم من
 * النص ليها، ومؤشر ثابت فوق (اتجاه الموبايل)، وقوس بيبيّن تلف منين ولحد فين.
 */
final class QiblaArt {

    /** حالات الرسم. */
    static final int TURN = 0;
    static final int ALIGNED = 1;
    /** البوصلة مايتصدّقهاش: السهم باهت والحافة حمرا متقطّعة. */
    static final int BAD = 2;
    /** مفيش قراية: القرص ثابت والشمال فوق. */
    static final int STILL = 3;

    static final int GREEN = 0xFF1B8A5A;
    static final int AMBER = 0xFFC8952F;
    static final int RED = 0xFFC0392B;

    private static final float FACE = 128f;
    private static final float RIM = 140f;
    private static final float KAABA = 98f;
    private static final String[] LETTERS = {"ش", "ق", "ج", "غ"};

    private static final RectF RIM_BOX = new RectF(-RIM, -RIM, RIM, RIM);
    private static final Path NEEDLE = new Path();
    private static final Path NEEDLE_SHADE = new Path();
    private static final Path POINTER = new Path();
    private static final Path ARROW = new Path();
    private static final Path CUBE_LEFT = new Path();
    private static final Path CUBE_RIGHT = new Path();
    private static final Path CUBE_TOP = new Path();
    private static final Path BAND_LEFT = new Path();
    private static final Path BAND_RIGHT = new Path();
    private static final Path DOOR = new Path();
    private static final PathEffect DASH = new DashPathEffect(new float[]{9, 8}, 0);
    private static final Shader GLOW = new RadialGradient(0, 0, 158f,
            new int[]{0x001B8A5A, 0x001B8A5A, 0x661B8A5A, 0x001B8A5A},
            new float[]{0, 0.78f, 0.86f, 1f}, Shader.TileMode.CLAMP);

    static {
        poly(NEEDLE, 0, -70, 17, 24, 0, 13, -17, 24);
        poly(NEEDLE_SHADE, 0, -70, 17, 24, 0, 13);
        poly(POINTER, 0, -126, 13, -154, -13, -154);
        poly(ARROW, 0, 0, -12, -9, -12, 9);
        // الكعبة مجسّمة: وشّين وسطح وحزام دهبي وباب
        poly(CUBE_LEFT, -15, -7, 0, -1, 0, 17, -15, 10);
        poly(CUBE_RIGHT, 0, -1, 15, -7, 15, 10, 0, 17);
        poly(CUBE_TOP, 0, -13, 15, -7, 0, -1, -15, -7);
        poly(BAND_LEFT, -15, -3.4f, 0, 2.8f, 0, 6.2f, -15, -0.4f);
        poly(BAND_RIGHT, 0, 2.8f, 15, -3.4f, 15, -0.4f, 0, 6.2f);
        poly(DOOR, 5, 7, 9.4f, 5.2f, 9.4f, 12.9f, 5, 14.7f);
    }

    private QiblaArt() {
    }

    private static void poly(Path path, float... xy) {
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
    }

    /**
     * @param heading اتجاه الموبايل عن الشمال، و turn اللفة للقبلة (موجبة = يمين)
     * @param face    لون القرص، و ink الحروف، و soft العلامات، و line الحافة
     */
    static void draw(Canvas cv, Paint p, float w, float h, float heading, float turn, int state,
                     int face, int ink, int soft, int line, Typeface bold) {
        float s = Math.min(w, h) / 320f;
        int accent = state == ALIGNED ? GREEN : state == BAD ? RED : AMBER;
        cv.save();
        cv.translate(w / 2, h / 2);
        cv.scale(s, s);
        p.setShader(null);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);

        if (state == ALIGNED) {
            p.setColor(0xFFFFFFFF);
            p.setShader(GLOW);
            cv.drawCircle(0, 0, 158, p);
            p.setShader(null);
        }

        // الحافة والقرص
        p.setColor(face);
        cv.drawCircle(0, 0, FACE, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(line);
        cv.drawCircle(0, 0, FACE, p);
        p.setStrokeWidth(9);
        if (state == BAD) {
            p.setStrokeWidth(4);
            p.setPathEffect(DASH);
            p.setColor(RED);
        } else if (state == ALIGNED) {
            p.setColor(GREEN);
        }
        cv.drawCircle(0, 0, RIM, p);
        p.setPathEffect(null);

        // قوس اللفة: من فوق لحد الكعبة
        if (state == TURN) {
            p.setStrokeWidth(9);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(AMBER);
            float end = turn - Math.signum(turn) * Math.min(4.5f, Math.abs(turn));
            cv.drawArc(RIM_BOX, -90, end, false, p);
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStyle(Paint.Style.FILL);
            cv.save();
            cv.rotate(turn);
            cv.translate(0, -RIM);
            if (turn < 0) cv.scale(-1, 1);
            cv.translate(5, 0);
            cv.scale(1.25f, 1.25f);
            cv.drawPath(ARROW, p);
            cv.restore();
        }

        ticks(cv, p, heading, soft, ink);
        letters(cv, p, heading, ink, soft, bold);

        // السهم
        cv.save();
        cv.rotate(turn);
        int fade = state == BAD ? 64 : 255;
        p.setStyle(Paint.Style.FILL);
        p.setColor(state == STILL ? AMBER : accent);
        p.setAlpha(fade);
        cv.drawPath(NEEDLE, p);
        p.setColor(0xFF000000);
        p.setAlpha(fade / 6);
        cv.drawPath(NEEDLE_SHADE, p);
        cv.restore();
        p.setColor(face);
        cv.drawCircle(0, 0, 5, p);

        // الكعبة على الحافة وواقفة دايمًا
        double a = Math.toRadians(turn);
        kaaba(cv, p, KAABA * (float) Math.sin(a), -KAABA * (float) Math.cos(a), accent,
                state == BAD);

        // المؤشر الثابت: اتجاه الموبايل، ومالوش معنى من غير بوصلة
        if (state == STILL) {
            cv.restore();
            return;
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(face);
        cv.drawPath(POINTER, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(state == BAD ? RED : state == ALIGNED ? GREEN : ink);
        cv.drawPath(POINTER, p);
        cv.restore();
    }

    private static void ticks(Canvas cv, Paint p, float heading, int soft, int ink) {
        p.setStyle(Paint.Style.STROKE);
        cv.save();
        cv.rotate(-heading);
        for (int i = 0; i < 72; i++) {
            boolean big = i % 18 == 0, mid = i % 6 == 0;
            p.setColor(big ? ink : soft);
            p.setAlpha(big ? 255 : mid ? 190 : 100);
            p.setStrokeWidth(big ? 3f : mid ? 2f : 1.4f);
            cv.drawLine(0, -FACE + 3, 0, -FACE + (big ? 13 : mid ? 10 : 8), p);
            cv.rotate(5);
        }
        cv.restore();
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
    }

    /** الحروف بتلف مع القرص بس بتفضل معدولة عشان تتقري. */
    private static void letters(Canvas cv, Paint p, float heading, int ink, int soft,
                                Typeface bold) {
        p.setTypeface(bold);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(24);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(i * 90 - heading);
            float x = 93 * (float) Math.sin(a), y = -93 * (float) Math.cos(a);
            p.setColor(i == 0 ? ink : soft);
            cv.drawText(LETTERS[i], x, y + 6, p);
        }
        p.setTypeface(null);
    }

    private static void kaaba(Canvas cv, Paint p, float x, float y, int accent,
                              boolean faded) {
        cv.save();
        cv.translate(x, y);
        // فاتحة في الوضعين: الكعبة سودا ومش هتبان على قرص غامق
        p.setColor(0xFFFBF4DF);
        cv.drawCircle(0, 0, 25.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(accent);
        p.setAlpha(faded ? 90 : 255);
        cv.drawCircle(0, 0, 25.5f, p);
        p.setStyle(Paint.Style.FILL);
        cv.translate(0, -2);
        int alpha = faded ? 90 : 255;
        part(cv, p, CUBE_LEFT, 0xFF101613, alpha);
        part(cv, p, CUBE_RIGHT, 0xFF26302B, alpha);
        part(cv, p, CUBE_TOP, 0xFF4B5650, alpha);
        part(cv, p, BAND_LEFT, 0xFFC8952F, alpha);
        part(cv, p, BAND_RIGHT, 0xFFE9BE5C, alpha);
        part(cv, p, DOOR, 0xFFE9BE5C, alpha);
        cv.restore();
    }

    private static void part(Canvas cv, Paint p, Path path, int color, int alpha) {
        p.setColor(color);
        p.setAlpha(alpha);
        cv.drawPath(path, p);
    }
}
