package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * رسم «فوانيس الصيام»: فانوس لكل يوم متعلّق على حبل زينة، في ليلة رمضان. الفانوس مرسوم مرة على
 * وحدات ثابتة (نص العرض ١٤ والطول ٤٨) والحجم من الـ canvas، فالتدرّجات بتتعمل مرة واحدة بس.
 */
final class LanternsArt {

    static final int TOP = 0xFF0A4A33;
    static final int BOTTOM = 0xFF081A33;

    static final int GOLD = 0xFFE2B04A, GOLD_LIGHT = 0xFFF3D27A;
    private static final int GOLD_DARK = 0xFFA06F1D;
    /** لون القضا: بنفسجي هادي، مش أحمر ومش تحذير. */
    static final int OWED = 0xFFCDBDF2;
    static final int REPAID = 0xFF9FE3BF;
    private static final int NUMBER = 0xFFD5E6F2;

    /** طول الفانوس بالوحدات من غير الحبل. */
    static final float HEIGHT = 48f;

    /** إزاز الفوانيس المنوّرة: كل فانوس بلون زي فوانيس الصاج. {من جوه، من برّه} */
    private static final int[][] GLASS = {
            {0xFFFFD77A, 0xFFE58A1F}, {0xFFFFB38A, 0xFFC7382F}, {0xFFFFE08A, 0xFFDB9A1E},
            {0xFF9FF0DC, 0xFF12807A}, {0xFFFFC0A8, 0xFFB03468}, {0xFFA9D4FF, 0xFF2C62B8}};
    private static final Shader[] LIT = new Shader[GLASS.length];
    private static final Shader LIT_REPAID = glass(0xFFC9FFDD, 0xFF16845A);
    private static final Shader HALO = new RadialGradient(0, 25, 27,
            new int[]{0xA6FFD27A, 0x59FFC25A, 0x1AFFB84A, 0x00FFB84A},
            new float[]{0, 0.42f, 0.74f, 1f}, Shader.TileMode.CLAMP);
    private static final Shader METAL = new LinearGradient(-13, 0, 13, 0,
            new int[]{0xFFB98127, 0xFFFFE9A8, 0xFFE2B04A, 0xFF9A6A1C}, new float[]{0, 0.36f, 0.62f, 1f},
            Shader.TileMode.CLAMP);
    private static final Shader DULL = new LinearGradient(-13, 0, 13, 0,
            new int[]{0xFF6A644F, 0xFFB3A785, 0xFF8A8062, 0xFF544E3C},
            new float[]{0, 0.36f, 0.62f, 1f}, Shader.TileMode.CLAMP);
    private static final Shader LILAC = new LinearGradient(-13, 0, 13, 0,
            new int[]{0xFF8878BC, 0xFFE4D9FF, 0xFFB3A3E2, 0xFF7162A6},
            new float[]{0, 0.36f, 0.62f, 1f}, Shader.TileMode.CLAMP);

    private static final Path CAP = new Path(), BODY = new Path(), RIBS = new Path(),
            BASE = new Path(), FLAME = new Path(), CORE = new Path(), ARROW = new Path(),
            CHECK = new Path();
    private static final RectF RIM = new RectF(-10.6f, 13.2f, 10.6f, 16.2f);
    private static final RectF TURN = new RectF(-2.5f, -2.5f, 2.5f, 2.5f);
    private static final RectF BOX = new RectF();

    static {
        for (int i = 0; i < GLASS.length; i++) LIT[i] = glass(GLASS[i][0], GLASS[i][1]);
        // قبة الفانوس بطرفها
        CAP.moveTo(-8.6f, 13.6f);
        CAP.cubicTo(-9, 8.4f, -2.6f, 8.6f, 0, 4.6f);
        CAP.cubicTo(2.6f, 8.6f, 9, 8.4f, 8.6f, 13.6f);
        CAP.close();
        BODY.moveTo(-8.8f, 16);
        BODY.lineTo(8.8f, 16);
        BODY.lineTo(12.6f, 25.5f);
        BODY.lineTo(8.2f, 39);
        BODY.lineTo(-8.2f, 39);
        BODY.lineTo(-12.6f, 25.5f);
        BODY.close();
        // العضم: ضلعين بيميلوا مع الجسم، وحزام في النص
        RIBS.moveTo(-3.6f, 16);
        RIBS.lineTo(-5.2f, 25.5f);
        RIBS.lineTo(-3.4f, 39);
        RIBS.moveTo(3.6f, 16);
        RIBS.lineTo(5.2f, 25.5f);
        RIBS.lineTo(3.4f, 39);
        RIBS.moveTo(-12.6f, 25.5f);
        RIBS.lineTo(12.6f, 25.5f);
        BASE.moveTo(-8.6f, 38.4f);
        BASE.lineTo(8.6f, 38.4f);
        BASE.lineTo(10.4f, 41.6f);
        BASE.lineTo(6.6f, 44.6f);
        BASE.lineTo(-6.6f, 44.6f);
        BASE.lineTo(-10.4f, 41.6f);
        BASE.close();
        flame(FLAME, 21, 36, 4.2f);
        flame(CORE, 27.5f, 35, 2.1f);
        // سهم راجع لأوله: «هيترجّع»
        ARROW.moveTo(-0.4f, -4.4f);
        ARROW.lineTo(-0.4f, -0.6f);
        ARROW.lineTo(2.6f, -2.5f);
        ARROW.close();
        CHECK.moveTo(-2.3f, 0.2f);
        CHECK.lineTo(-0.6f, 1.9f);
        CHECK.lineTo(2.4f, -1.7f);
    }

    private LanternsArt() {
    }

    private static Shader glass(int in, int out) {
        return new RadialGradient(0, 29, 17, new int[]{0xFFFFF7DC, in, out},
                new float[]{0, 0.4f, 1f}, Shader.TileMode.CLAMP);
    }

    private static void flame(Path p, float top, float bottom, float half) {
        float mid = top + (bottom - top) * 0.62f;
        p.moveTo(0, top);
        p.cubicTo(half * 0.5f, mid - half * 1.4f, half, mid - half * 0.4f, half, mid);
        p.cubicTo(half, bottom - half * 0.2f, half * 0.5f, bottom, 0, bottom);
        p.cubicTo(-half * 0.5f, bottom, -half, bottom - half * 0.2f, -half, mid);
        p.cubicTo(-half, mid - half * 0.4f, -half * 0.5f, mid - half * 1.4f, 0, top);
        p.close();
    }

    // ---------- الحبل ----------

    /** الحبل مشدود من الناحيتين ومرخي في النص: نزوله عند مكان معيّن (من ٠ لـ ١ على العرض). */
    static float sag(float at, float depth) {
        float t = 2 * at - 1;
        return depth * (1 - t * t);
    }

    /** حبل صف واحد وأعلام الزينة بين الفوانيس. d = كثافة الشاشة. */
    static void rope(Canvas cv, Paint p, Path scratch, float w, float top, float depth, int cols,
                     int row, float d) {
        p.setShader(null);
        // أعلام ورق صغيرة، في النص بين كل فانوسين
        p.setStyle(Paint.Style.FILL);
        for (int i = 1; i < cols; i++) {
            for (int k = -1; k <= 1; k += 2) {
                float x = w * i / cols + k * 5.4f * d, y = top + sag(x / w, depth);
                int color = FLAGS[(i * 2 + row * 3 + (k > 0 ? 1 : 0)) % FLAGS.length];
                scratch.rewind();
                scratch.moveTo(x - 4.4f * d, y - 0.4f * d);
                scratch.lineTo(x + 4.4f * d, y + 0.2f * d);
                scratch.lineTo(x, y + 8.6f * d);
                scratch.close();
                p.setColor(color);
                cv.drawPath(scratch, p);
            }
        }
        scratch.rewind();
        scratch.moveTo(0, top);
        // نقطة التحكم على ضعف العمق عشان المنحنى يعدّي بنفس حساب sag
        scratch.quadTo(w / 2, top + 2 * depth, w, top);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0xFFC79A45);
        cv.drawPath(scratch, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static final int[] FLAGS = {0xE6D9573F, 0xE6E2B04A, 0xE63E9C8F, 0xE6F0E3C4, 0xE67A5BA6};

    // ---------- الفانوس ----------

    /**
     * فانوس اليوم في خانته.
     *
     * @param w     عرض الخانة، وh طولها
     * @param hang  الحبل عند الخانة دي نازل قد إيه من أول الخانة
     * @param scale حجم الفانوس (بكسل لكل وحدة)
     * @param state من FastingLog
     * @param glow  من ٠ مطفي لـ ١ منوّر: بيمشي بينهم وهو بيولّع
     * @param soon  لسه ماجاش: أهدى شوية
     */
    static void day(Canvas cv, Paint p, float w, float h, float hang, float scale, int day,
                    char state, float glow, boolean today, boolean soon, boolean pressed,
                    String number, float textSize, Typeface font) {
        p.setShader(null);
        if (today || pressed) {
            float in = 1.5f * scale;
            BOX.set(in, hang + 1.5f * scale, w - in, h - in);
            p.setStyle(Paint.Style.FILL);
            p.setColor(pressed ? 0x33FFFFFF : 0x24F3D27A);
            cv.drawRoundRect(BOX, 11 * scale, 11 * scale, p);
            if (today) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.5f * scale);
                p.setColor(GOLD_LIGHT);
                cv.drawRoundRect(BOX, 11 * scale, 11 * scale, p);
            }
        }
        cv.save();
        cv.translate(w / 2, hang);
        cv.scale(scale, scale);
        lantern(cv, p, day, state, glow, soon ? 0.62f : 1f);
        cv.restore();

        p.setStyle(Paint.Style.FILL);
        p.setTypeface(font);
        p.setTextSize(textSize);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(state == FastingLog.OWED ? OWED : state == FastingLog.REPAID ? REPAID
                : today || state == FastingLog.FASTED ? GOLD_LIGHT : NUMBER);
        if (soon) p.setAlpha(190);
        cv.drawText(number, w / 2, h - 0.36f * textSize - 1.5f * scale, p);
        p.setAlpha(255);
        p.setTypeface(null);
    }

    /** الفانوس نفسه: الحلقة عند الصفر، ونازل ٤٨ وحدة. */
    static void lantern(Canvas cv, Paint p, int day, char state, float glow, float strength) {
        boolean owed = state == FastingLog.OWED, repaid = state == FastingLog.REPAID;
        int alpha = Math.round(255 * strength);
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        if (glow > 0) {
            p.setColor(0xFFFFFFFF);
            p.setAlpha(Math.round(255 * glow * (repaid ? 0.55f : 1f)));
            p.setShader(HALO);
            cv.drawCircle(0, 25, 27, p);
            p.setShader(null);
        }

        // الإزاز: مطفي الأول، والنور فوقه
        p.setColor(owed ? 0xFF3B3463 : 0xFF17324A);
        p.setAlpha(alpha);
        cv.drawPath(BODY, p);
        if (glow > 0) {
            p.setColor(0xFFFFFFFF);
            p.setAlpha(Math.round(255 * glow));
            p.setShader(repaid ? LIT_REPAID : LIT[(day + (day - 1) / 6 * 2) % LIT.length]);
            cv.drawPath(BODY, p);
            p.setShader(null);
            p.setColor(0xFFFFB02E);
            p.setAlpha(Math.round(235 * glow));
            cv.drawPath(FLAME, p);
            p.setColor(0xFFFFFBEA);
            p.setAlpha(Math.round(255 * glow));
            cv.drawPath(CORE, p);
        } else {
            // شمعة مطفية باينة من ورا الإزاز
            p.setColor(0xFFFFFFFF);
            p.setAlpha(Math.round(34 * strength));
            cv.drawPath(FLAME, p);
        }

        // المعدن
        Shader frame = owed ? LILAC : glow > 0.5f ? METAL : DULL;
        p.setColor(0xFFFFFFFF);
        p.setAlpha(alpha);
        p.setShader(frame);
        cv.drawPath(CAP, p);
        cv.drawPath(BASE, p);
        cv.drawRoundRect(RIM, 1.4f, 1.4f, p);
        cv.drawCircle(0, 46.4f, 1.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.35f);
        p.setStrokeJoin(Paint.Join.ROUND);
        cv.drawPath(BODY, p);
        p.setStrokeWidth(0.95f);
        cv.drawPath(RIBS, p);
        p.setStrokeWidth(1.3f);
        cv.drawCircle(0, 2.6f, 2.1f, p);
        p.setShader(null);
        // خط غامق رفيع تحت القبة بيفصلها عن الجسم
        p.setStrokeWidth(0.6f);
        p.setColor(owed ? 0xFF4A3F78 : glow > 0.5f ? GOLD_DARK : 0xFF3B3A2E);
        p.setAlpha(alpha);
        cv.drawLine(-9.4f, 16.4f, 9.4f, 16.4f, p);
        cv.drawLine(-8.2f, 38.6f, 8.2f, 38.6f, p);

        if (owed || repaid) badge(cv, p, owed);
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
    }

    /** علامة صغيرة على الكتف، عشان الحالة ماتبقاش باللون بس. */
    private static void badge(Canvas cv, Paint p, boolean owed) {
        cv.save();
        cv.translate(10.6f, 14.4f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF0B1F33);
        cv.drawCircle(0, 0, 6, p);
        p.setColor(owed ? OWED : REPAID);
        cv.drawCircle(0, 0, 5, p);
        p.setColor(owed ? 0xFF2F2358 : 0xFF06402A);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.25f);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (owed) {
            cv.drawArc(TURN, -40, 270, false, p);
            p.setStyle(Paint.Style.FILL);
            cv.drawPath(ARROW, p);
        } else {
            cv.drawPath(CHECK, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        cv.restore();
    }

    // ---------- راس الشاشة ----------

    /** هلال كبير ونجوم على الشمال، والعنوان على اليمين. unit = وحدة الرسم بالبكسل. */
    static void sky(Canvas cv, Paint p, float w, float h, float unit) {
        float x = Math.min(56 * unit, w * 0.2f), y = h * 0.52f, r = 23 * unit;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(x, y, r * 2.6f, new int[]{0x4DF3D27A, 0x1AF3D27A, 0x00F3D27A},
                new float[]{0, 0.5f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(x, y, r * 2.6f, p);
        p.setShader(null);
        Path moon = new Path(), cut = new Path();
        moon.addCircle(x, y, r, Path.Direction.CW);
        cut.addCircle(x + r * 0.42f, y - r * 0.26f, r * 0.84f, Path.Direction.CW);
        moon.op(cut, Path.Op.DIFFERENCE);
        p.setShader(new LinearGradient(x - r, y - r, x + r, y + r, 0xFFFFEBB0, 0xFFDDA63C,
                Shader.TileMode.CLAMP));
        cv.drawPath(moon, p);
        p.setShader(null);
        RamadanArt.star(cv, p, x + r * 0.62f, y - r * 0.3f, r * 0.27f, 255);
        // نجوم خفيفة حوالين الهلال بس، بعيد عن الكلام
        float[][] dots = {{-0.9f, -1.5f, 1.1f}, {1.7f, -1.2f, 0.9f}, {2.1f, 0.4f, 1.2f},
                {-1.8f, 0.2f, 0.9f}, {1.2f, 1.4f, 1f}, {-1.3f, 1.3f, 1.1f}, {0.3f, -1.75f, 0.8f}};
        p.setColor(0xFFFFFFFF);
        for (float[] s : dots) {
            p.setAlpha(170);
            cv.drawCircle(x + s[0] * r, y + s[1] * r, s[2] * unit, p);
        }
        p.setAlpha(255);
    }
}
