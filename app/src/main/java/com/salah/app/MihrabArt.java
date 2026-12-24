package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * شاشة الأذان، الشكل «ب»: محراب دهبي على أخضر بنقشة نجوم، جواه سما الصلاة، وقنديل متعلّق.
 * الرسم على عرض ٣٠٠ وحدة والطول حسب الشاشة. الثابت (scene) بيترسم مرة واحدة في صورة،
 * والقنديل والنور بس اللي بيتحركوا (lamp).
 */
final class MihrabArt {

    static final float W = 300f;
    /** القنديل بيخلص هنا، والكلام بيبدأ بعده. */
    static final float TEXT_TOP = 206f;
    private static final float CX = W / 2f;

    private static final int GOLD = 0xFFE2B04A, GOLD_LIGHT = 0xFFF3D27A, GOLD_DARK = 0xFFA97B22;

    /** سما كل صلاة: فوق، ونص، وتحت. غامقة كفاية عشان الكلام الأبيض يتقري عليها. */
    private static final int[][] SKY = {
            {0xFF0E1E4A, 0xFF3F3F78, 0xFF9A5F68},   // الفجر
            {0xFF3A6EA8, 0xFF7A6A8E, 0xFFB08060},   // الشروق (للأمان بس)
            {0xFF155A98, 0xFF2A73A8, 0xFF2F7690},   // الضهر
            {0xFF27608F, 0xFF4D7590, 0xFF94743F},   // العصر
            {0xFF29295C, 0xFF84405F, 0xFFB4603A},   // المغرب
            {0xFF07112A, 0xFF112148, 0xFF1D3056},   // العشا
    };

    private MihrabArt() {
    }

    private static int[] sky(int prayer) {
        return SKY[prayer >= 0 && prayer < SKY.length ? prayer : PrayerTimes.DHUHR];
    }

    /** عقد مدبّب: من تحت الشاشة لفوق وينزل تاني. inset بيصغّره لجوه. */
    private static Path arch(float h, float inset) {
        float l = 18 + inset, r = W - 18 - inset, top = 44 + inset * 1.75f, spring = 236 + inset * 0.4f;
        Path p = new Path();
        p.moveTo(l, h + 40);
        p.lineTo(l, spring);
        p.cubicTo(l, 152 + inset * 0.6f, CX - 38, 128 + inset, CX, top);
        p.cubicTo(CX + 38, 128 + inset, r, 152 + inset * 0.6f, r, spring);
        p.lineTo(r, h + 40);
        p.close();
        return p;
    }

    /** h = طول الشاشة بنفس الوحدات. */
    static void scene(Canvas c, Paint p, float h, int prayer) {
        p.reset();
        p.setAntiAlias(true);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0A4A32, 0xFF052A1D, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, h, p);
        p.setShader(null);
        pattern(c, p, h);
        // ضل من الجناب عشان المحراب يبان داخل لجوه
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(CX, h * 0.42f, h * 0.62f, new int[]{0x00000000, 0x00000000, 0x99021710},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, h, p);
        p.setShader(null);

        // الإطار: دهبي سميك، وأخضر، ودهبي رفيع
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(12);
        p.setColor(0x55000000);
        c.drawPath(arch(h, -1), p);
        // شفافية الفرشة بتأثر على التدرّج كمان، فلازم ترجع كاملة
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 40, 0, h, 0xFF12704A, 0xFF07402A, Shader.TileMode.CLAMP));
        c.drawPath(arch(h, 0), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.4f);
        p.setShader(new LinearGradient(0, 40, W, h, new int[]{GOLD_LIGHT, GOLD, GOLD_DARK, GOLD},
                new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(arch(h, 0), p);
        p.setShader(null);
        beads(c, p, h);

        Path inner = arch(h, 15);
        int[] k = sky(prayer);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 70, 0, h, k, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(inner, p);
        p.setShader(null);
        c.save();
        c.clipPath(inner);
        boolean night = prayer == PrayerTimes.ISHA || prayer == PrayerTimes.FAJR;
        if (night) stars(c, p, h);
        skyline(c, p, h, k[2]);
        // تعتيم ورا الكلام والزراير
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 150, 0, h, new int[]{0x00061A14, 0x59061A14, 0xB3061A14},
                new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 150, W, h, p);
        p.setShader(null);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(GOLD_LIGHT);
        c.drawPath(inner, p);

        finial(c, p);
    }

    /** نقشة النجمة الثمانية: مربعين فوق بعض. */
    private static void pattern(Canvas c, Paint p, float h) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.9f);
        p.setColor(GOLD);
        p.setAlpha(62);
        float step = 37.5f, a = 9.4f;
        for (float y = step / 2; y < h + step; y += step) {
            for (float x = step / 2; x < W + step; x += step) {
                c.save();
                c.translate(x, y);
                c.drawRect(-a, -a, a, a, p);
                c.rotate(45);
                c.drawRect(-a, -a, a, a, p);
                c.restore();
                c.drawLine(x + a * 1.414f, y, x + step - a * 1.414f, y, p);
                c.drawLine(x, y + a * 1.414f, x, y + step - a * 1.414f, p);
            }
        }
        p.setAlpha(255);
    }

    /** حبّات دهبي ماشية مع الإطار بين الخطين. */
    private static void beads(Canvas c, Paint p, float h) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(GOLD);
        for (float y = 250; y < h + 10; y += 22) {
            diamond(c, p, 25.4f, y, 3.1f);
            diamond(c, p, W - 25.4f, y, 3.1f);
        }
        // على القوس نفسه: نفس معادلة العقد في نص المسافة بين الخطين
        float in = 7.5f, l = 18 + in, top = 44 + in * 1.75f, spring = 236 + in * 0.4f;
        for (int i = 1; i <= 7; i++) {
            float t = i / 8f, u = 1 - t;
            float x = u * u * u * l + 3 * u * u * t * l + 3 * u * t * t * (CX - 38) + t * t * t * CX;
            float y = u * u * u * spring + 3 * u * u * t * (152 + in * 0.6f)
                    + 3 * u * t * t * (128 + in) + t * t * t * top;
            diamond(c, p, x, y, 3.1f);
            diamond(c, p, W - x, y, 3.1f);
        }
    }

    private static void diamond(Canvas c, Paint p, float x, float y, float r) {
        Path d = new Path();
        d.moveTo(x, y - r);
        d.lineTo(x + r * 0.72f, y);
        d.lineTo(x, y + r);
        d.lineTo(x - r * 0.72f, y);
        d.close();
        c.drawPath(d, p);
    }

    /** الهلال فوق راس المحراب. */
    private static void finial(Canvas c, Paint p) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(GOLD_LIGHT);
        c.drawCircle(CX, 40, 3.4f, p);
        c.drawRect(CX - 1, 30, CX + 1, 40, p);
        Path moon = new Path();
        moon.addCircle(CX, 24, 7.6f, Path.Direction.CW);
        Path cut = new Path();
        cut.addCircle(CX, 20.6f, 6.4f, Path.Direction.CW);
        moon.op(cut, Path.Op.DIFFERENCE);
        c.drawPath(moon, p);
    }

    /** نجوم فوق وعلى الجناب بس: ورا الكلام بتبان زي نقط الحروف. */
    private static void stars(Canvas c, Paint p, float h) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        for (int i = 0; i < 70; i++) {
            float x = 34 + (i * 0.618034f % 1f) * 232, y = 82 + (i * 0.7548777f % 1f) * 122;
            if (Math.abs(x - CX) < 36) continue;
            p.setAlpha(90 + (i * 37) % 140);
            c.drawCircle(x, y, 0.55f + (i % 4) * 0.28f, p);
        }
        p.setAlpha(255);
    }

    /** مآذن وقباب بعيدة في آخر المحراب. */
    private static void skyline(Canvas c, Paint p, float h, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(mix(color, 0xFF061A14, 0.55f));
        float b = h - 26;
        Path s = new Path();
        s.addRect(0, b - 70, W, h + 10, Path.Direction.CW);
        s.addRect(108, b - 100, 192, b, Path.Direction.CW);
        s.moveTo(112, b - 100);
        s.cubicTo(108, b - 142, 142, b - 146, 150, b - 164);
        s.cubicTo(158, b - 146, 192, b - 142, 188, b - 100);
        s.close();
        for (float x : new float[]{66, 234}) {
            s.addRect(x - 8, b - 150, x + 8, b, Path.Direction.CW);
            s.addRect(x - 11, b - 154, x + 11, b - 149, Path.Direction.CW);
            s.addRect(x - 5.5f, b - 190, x + 5.5f, b - 150, Path.Direction.CW);
            s.addRect(x - 8, b - 193, x + 8, b - 189, Path.Direction.CW);
            s.moveTo(x - 5, b - 192);
            s.cubicTo(x - 7, b - 206, x - 1, b - 208, x, b - 220);
            s.cubicTo(x + 1, b - 208, x + 7, b - 206, x + 5, b - 192);
            s.close();
        }
        c.drawPath(s, p);
    }

    static int mix(int a, int b, float t) {
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) {
            int x = a >> s & 255, y = b >> s & 255;
            r = r << 8 | Math.round(x + (y - x) * t);
        }
        return r;
    }

    /**
     * القنديل وهو بيتمرجح، ونوره.
     *
     * @param swing زاوية بالدرجات
     * @param pulse من ٠ لـ ١: حلقة النور وهي بتوسع وتختفي، أو أقل من ٠ من غير حلقات
     */
    static void lamp(Canvas c, Paint p, float swing, float pulse) {
        p.reset();
        p.setAntiAlias(true);
        c.save();
        c.rotate(swing, CX, 71);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(CX, 158, 84, new int[]{0x88FFE3A0, 0x33FFD27A, 0x00FFD27A},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(CX, 158, 84, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        if (pulse >= 0) {
            for (int i = 0; i < 2; i++) {
                float t = (pulse + i * 0.5f) % 1f;
                p.setStrokeWidth(1.7f);
                p.setColor(GOLD_LIGHT);
                p.setAlpha(Math.round(150 * (1 - t) * Math.min(1, t * 6)));
                c.drawCircle(CX, 160, 34 + 46 * t, p);
            }
            p.setAlpha(255);
        }
        // السلسلة
        p.setStrokeWidth(1.3f);
        p.setColor(GOLD);
        c.drawLine(CX, 71, CX, 114, p);
        for (float y = 78; y < 112; y += 8) c.drawCircle(CX, y, 1.6f, p);
        c.drawCircle(CX, 117, 3.2f, p);
        c.drawLine(CX - 1, 120, CX - 15, 140, p);
        c.drawLine(CX + 1, 120, CX + 15, 140, p);
        c.drawLine(CX, 120, CX, 134, p);
        // جسم القنديل: رقبة مفتوحة وبطن وقاعدة، زي مشكاة الجوامع
        p.setStyle(Paint.Style.FILL);
        Path body = new Path();
        body.moveTo(CX - 18, 137);
        body.lineTo(CX + 18, 137);
        body.lineTo(CX + 10, 152);
        body.cubicTo(CX + 27, 160, CX + 26, 181, CX + 9, 188);
        body.lineTo(CX - 9, 188);
        body.cubicTo(CX - 26, 181, CX - 27, 160, CX - 10, 152);
        body.close();
        p.setShader(new RadialGradient(CX, 168, 30, new int[]{0xFFFFFBE8, 0xFFFFE39A, 0xFFE9A93C},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(body, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f);
        p.setColor(GOLD_DARK);
        c.drawPath(body, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(GOLD_DARK);
        c.drawRoundRect(new RectF(CX - 20, 134.5f, CX + 20, 138.5f), 2, 2, p);
        c.drawRoundRect(new RectF(CX - 11, 150.5f, CX + 11, 153.5f), 1.5f, 1.5f, p);
        Path foot = new Path();
        foot.moveTo(CX - 9, 188);
        foot.lineTo(CX + 9, 188);
        foot.lineTo(CX + 14, 196);
        foot.lineTo(CX - 14, 196);
        foot.close();
        c.drawPath(foot, p);
        // اللهب
        Path flame = new Path();
        flame.moveTo(CX, 158);
        flame.cubicTo(CX + 7, 167, CX + 8, 172, CX + 6, 177);
        flame.cubicTo(CX + 4, 182, CX - 4, 182, CX - 6, 177);
        flame.cubicTo(CX - 8, 172, CX - 4, 167, CX, 158);
        flame.close();
        p.setColor(0xFFF08A2B);
        c.drawPath(flame, p);
        p.setColor(0xFFFFF1B8);
        c.drawOval(new RectF(CX - 2.6f, 170, CX + 2.6f, 179), p);
        c.restore();
    }
}
