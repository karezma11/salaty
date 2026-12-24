package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** رسم جلسة الأذكار: دايرة العدّاد وشريط التقدّم الرفيع. ألوان ثابتة على خلفية خضرا غامقة. */
final class RingArt {

    static final int TOP = 0xFF0B5438;
    static final int BOTTOM = 0xFF052C1D;
    private static final int GOLD = 0xFFE2B04A;

    /** الدايرة مرسومة على مربع ١٧٦×١٧٦ ونصها في الصفر. */
    private static final RectF ARC = new RectF(-78, -78, 78, 78);
    private static final Shader SHINE = new LinearGradient(-78, -78, 78, 78,
            0xFFF6D98A, 0xFFD39A2C, Shader.TileMode.CLAMP);
    private static final Path CHECK = new Path();
    private static final RectF SEGMENT = new RectF();

    static {
        CHECK.moveTo(-26, 2);
        CHECK.lineTo(-7, 21);
        CHECK.lineTo(28, -18);
    }

    private RingArt() {
    }

    /**
     * @param done   اللي اتعدّ من الدايرة، من ٠ لـ ١
     * @param number الباقي، أو null = علامة صح (الذكر كمل)
     * @param small  السطر الصغير تحت الرقم
     * @param pulse  لمعة خفيفة مع كل عدّة، من ١ لـ ٠
     */
    static void ring(Canvas cv, Paint p, float w, float h, float done, String number,
                     String small, float pulse, Typeface bold) {
        float s = Math.min(w, h) / 176f;
        cv.save();
        cv.translate(w / 2, h / 2);
        cv.scale(s, s);

        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(16 + Math.round(26 * pulse));
        cv.drawCircle(0, 0, 73, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10);
        p.setColor(0x2EFFFFFF);
        cv.drawCircle(0, 0, 78, p);

        if (done > 0.001f) {
            p.setColor(0xFFFFFFFF);
            p.setShader(SHINE);
            p.setStrokeCap(Paint.Cap.ROUND);
            if (done > 0.999f) cv.drawCircle(0, 0, 78, p);
            else cv.drawArc(ARC, -90, 360 * done, false, p);
            p.setShader(null);
        }

        if (number == null) {
            p.setColor(GOLD);
            p.setStrokeWidth(11);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            cv.drawPath(CHECK, p);
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(bold);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(68);
            cv.drawText(number, 0, 10, p);
            p.setColor(0xFFD9E9E0);
            p.setTextSize(19);
            cv.drawText(small, 0, 42, p);
            p.setTypeface(null);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
        cv.restore();
    }

    /** شرطة لكل ذكر، من اليمين للشمال: دهبي اللي خلص، وفاتح اللي شغّال. */
    static void progress(Canvas cv, Paint p, float w, float h, int index, int total) {
        if (total <= 0) return;
        float gap = Math.min(w * 0.014f, w / total * 0.3f);
        float one = (w - gap * (total - 1)) / total;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < total; i++) {
            float right = w - i * (one + gap);
            SEGMENT.set(right - one, 0, right, h);
            p.setColor(i < index ? GOLD : i == index ? 0xFFFFF3D2 : 0x33FFFFFF);
            cv.drawRoundRect(SEGMENT, h / 2, h / 2, p);
        }
    }
}
