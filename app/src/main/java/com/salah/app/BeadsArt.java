package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * رسم السبحة: حبّات على خيط متدلّي، وكل عدّة بتنقل حبّة من الشمال لليمين. الخيط قوس من دايرة
 * كبيرة، فالمسافة بين الحبّات ثابتة على طوله. حبّة دهبي كل ٣٣.
 */
final class BeadsArt {

    static final int TOP = 0xFF12402D;
    static final int BOTTOM = 0xFF081F16;

    /** على شاشة عرضها ٣٦٠: نص قطر الحبّة، والمسافة بين كل حبّتين، والفراغ اللي بتعدّيه الحبّة. */
    private static final float WIDTH = 360f;
    private static final float R = 23f;
    private static final float STEP = 47f;
    private static final float GAP = 40f;
    /** نص قطر قوس الخيط. */
    private static final float ROPE = 236f;

    // الحبّة مرسومة بنص قطر ١ والمكان والحجم من الـ canvas، فمفيش حاجة بتتعمل في كل فريم
    private static final Shader GREEN = ball(0xFF6FD6A6, 0xFF17845A, 0xFF0B5439, 0xFF05301F);
    private static final Shader GOLD = ball(0xFFFFF0BF, 0xFFE2B04A, 0xFFB47D1E, 0xFF6B4508);
    private static final Shader SHADE = new RadialGradient(0, 0, 1f,
            new int[]{0x66000000, 0x33000000, 0}, new float[]{0, 0.6f, 1f}, Shader.TileMode.CLAMP);
    private static final Shader GLOSS = new LinearGradient(0, -0.72f, 0, -0.18f,
            0xD9FFFFFF, 0x0AFFFFFF, Shader.TileMode.CLAMP);
    private static final RectF HIGHLIGHT = new RectF(-0.52f, -0.78f, 0.34f, -0.2f);
    private static final RectF RIM = new RectF(-R * 0.84f, -R * 0.84f, R * 0.84f, R * 0.84f);
    private static final RectF ROPE_BOX = new RectF(-ROPE, -ROPE, ROPE, ROPE);

    private BeadsArt() {
    }

    private static Shader ball(int light, int mid, int dark, int edge) {
        return new RadialGradient(-0.3f, -0.38f, 1.45f, new int[]{light, mid, dark, edge},
                new float[]{0, 0.34f, 0.72f, 1f}, Shader.TileMode.CLAMP);
    }

    /** ارتفاع القوس كله على العرض ده. */
    static float height(float w) {
        float half = WIDTH / 2;
        return (ROPE - (float) Math.sqrt(ROPE * ROPE - half * half) + 2 * R + 14) * w / WIDTH;
    }

    /**
     * @param w     عرض الشاشة، و bottom أوطى نقطة للرسمة
     * @param shown العدد اللي واصلة له الحبّات؛ بيبقى بين رقمين وهي بتتحرّك
     */
    static void draw(Canvas cv, Paint p, float w, float bottom, double shown) {
        cv.save();
        cv.translate(w / 2, bottom);
        cv.scale(w / WIDTH, w / WIDTH);
        cv.translate(0, -R - 10 - ROPE);

        // الخيط: ضل وبعده الخيط نفسه
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5.5f);
        p.setColor(0x40000000);
        cv.drawArc(ROPE_BOX, 25, 130, false, p);
        p.setStrokeWidth(2.8f);
        p.setColor(0xFFC8952F);
        cv.drawArc(ROPE_BOX, 25, 130, false, p);
        p.setStyle(Paint.Style.FILL);

        long base = (long) Math.floor(shown);
        for (long n = base - 6; n <= base + 7; n++) {
            // u: صفر = آخر حبّة اتعدّت (يمين الفراغ)، وواحد = اللي عليها الدور (شماله)
            float u = (float) (n - shown);
            float t = Math.max(0, Math.min(1, u));
            double a = ((0.5f - u) * STEP + GAP * (0.5f - t * t * (3 - 2 * t))) / ROPE;
            if (Math.abs(a) > 1.05) continue;
            bead(cv, p, ROPE * (float) Math.sin(a), ROPE * (float) Math.cos(a),
                    (float) Math.toDegrees(-a), n % 33 == 0);
        }
        cv.restore();
    }

    private static void bead(Canvas cv, Paint p, float x, float y, float tilt, boolean gold) {
        float r = gold ? R + 2 : R;
        cv.save();
        cv.translate(x, y);
        p.setColor(0xFFFFFFFF);

        cv.save();
        cv.translate(0, r * 0.42f);
        cv.scale(r * 1.12f, r * 1.02f);
        p.setShader(SHADE);
        cv.drawCircle(0, 0, 1, p);
        cv.restore();

        cv.save();
        cv.scale(r, r);
        p.setShader(gold ? GOLD : GREEN);
        cv.drawCircle(0, 0, 1, p);
        p.setShader(GLOSS);
        cv.drawOval(HIGHLIGHT, p);
        cv.restore();

        // لمعة منعكسة من تحت
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(1.6f);
        p.setColor(gold ? 0x66FFF0BF : 0x5096F0C6);
        cv.drawArc(RIM, 35, 60, false, p);
        p.setStrokeCap(Paint.Cap.BUTT);

        // الحبّة الدهبي ليها طوقين على الخيط
        if (gold) {
            cv.save();
            cv.rotate(tilt);
            p.setStrokeWidth(2.4f);
            p.setColor(0xFFF6D98A);
            cv.drawLine(-r - 0.5f, -5, -r - 0.5f, 5, p);
            cv.drawLine(r + 0.5f, -5, r + 0.5f, 5, p);
            cv.restore();
        }
        p.setStyle(Paint.Style.FILL);
        cv.restore();
    }
}
