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
 * رسم شاشة منبّه الفجر: سما بتنوّر بالراحة ورا جامع، وحلقة «دوس واستنى» اللي الشمس بتطلع جواها.
 * ونفس المنظر بالليل بفوانيس للسحور. كل المقاسات بالـ dp، والكلام والزراير مش هنا.
 */
final class WakeArt {

    static final int GOLD = 0xFFE2B04A, GOLD_LIGHT = 0xFFF3D27A, WARM = 0xFFFFC07A;

    /** بعد الإيقاف: الشمس طلعت. */
    static final float MORNING = 1.5f;

    /** السما {فوق، نص، عند الأفق} كل نص درجة نور. فوق غامقة دايمًا عشان الكلام الأبيض يتقري. */
    private static final int[][] SKY = {
            {0xFF081230, 0xFF12224C, 0xFF2B3A6C},
            {0xFF0D1C46, 0xFF2D3570, 0xFF80597C},
            {0xFF14295C, 0xFF56497F, 0xFFE08A6A},
            {0xFF24508C, 0xFF9A6F8C, 0xFFFFC98A},
    };

    private WakeArt() {
    }

    static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = 0;
        for (int s = 24; s >= 0; s -= 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            r = r << 8 | Math.round(x + (y - x) * t);
        }
        return r;
    }

    private static int alpha(int color, float a) {
        return color & 0xFFFFFF | Math.round(255 * Math.max(0f, Math.min(1f, a))) << 24;
    }

    private static int[] skyAt(float dawn) {
        float x = Math.max(0f, Math.min(MORNING, dawn)) * 2;
        int i = Math.min(SKY.length - 2, (int) x);
        int[] out = new int[3];
        for (int k = 0; k < 3; k++) out[k] = mix(SKY[i][k], SKY[i + 1][k], x - i);
        return out;
    }

    /** مقاس الجامع: على عرض الشاشة، ومايزيدش عن ٤٠٪ من طولها. */
    private static float scale(float w, float h) {
        return Math.min(w / 300f, h * 0.4f / 256f);
    }

    /** طول القبة بالهلال من تحت الشاشة: اللي فوقها فاضي للحلقة. */
    static float domeHeight(float w, float h) {
        return 262 * scale(w, h);
    }

    // ---------- الفجر ----------

    /**
     * @param dawn    من ٠ (لسه ليل) لـ ١ (الأفق نوّر)، و{@link #MORNING} بعد الإيقاف
     * @param textEnd آخر سطر الكلام اللي فوق: مفيش نجوم وراه، بتبان زي نقط الحروف
     */
    static void dawn(Canvas c, Paint p, float w, float h, float dawn, float textEnd) {
        reset(p);
        float s = scale(w, h), ground = h, horizon = h - 118 * s;
        int[] sky = skyAt(dawn);
        p.setShader(new LinearGradient(0, 0, 0, horizon, sky, new float[]{0f, 0.58f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // هلال آخر الشهر: بيطلع قبل الشمس، ومنوّر من ناحيتها
        float mx = w * 0.87f, my = Math.max(textEnd + 26, horizon - 268 * s);
        stars(c, p, w, horizon, textEnd, 1f - dawn * 0.9f, mx, my);
        moon(c, p, mx, my, 11, 1f - dawn * 0.55f, 62);

        // نور الشمس اللي جاية من ورا الجامع
        glow(c, p, w / 2, horizon, (0.42f + 0.38f * dawn) * h, WARM, 0.16f + 0.46f * dawn);
        glow(c, p, w / 2, horizon, (0.16f + 0.16f * dawn) * h, 0xFFFFE3B0, 0.05f + 0.5f * dawn);

        int far = mix(sky[2], 0xFF0C1A2A, 0.62f), near = mix(sky[2], 0xFF04120E, 0.9f);
        city(c, p, w, ground, s, far);
        mosque(c, p, w / 2, ground, s, near, alpha(mix(sky[2], WARM, 0.5f), 0.25f + 0.5f * dawn),
                1f - 0.55f * dawn);
        shade(c, p, w, h, 120 * s);
    }

    /** كارت الإعدادات: نفس المنظر مقصوص، الجامع تحت والسما ورا الكلام. */
    static void card(Canvas c, Paint p, float w, float h, float dawn) {
        // المئذنة بتوصل ١٠٦ من تحت الكارت، والكلام فوقها
        float full = 288, cut = 34;
        c.save();
        c.clipRect(0, 0, w, h);
        c.translate(0, h + cut - full);
        dawn(c, p, w, full, dawn, full - cut - 110);
        c.restore();
        // الكارت أطول من المنظر لو الخط كبير: نكمّل السما فوق
        if (h + cut > full) {
            p.setColor(skyAt(dawn)[0]);
            c.drawRect(0, 0, w, h + cut - full + 1, p);
        }
    }

    // ---------- السحور ----------

    /** المنظر الثابت (بيتحفظ صورة)، والفوانيس لوحدها عشان بتتمرجح. */
    static void night(Canvas c, Paint p, float w, float h, float textEnd) {
        reset(p);
        float s = scale(w, h), horizon = h - 118 * s;
        p.setShader(new LinearGradient(0, 0, 0, horizon,
                new int[]{0xFF061027, 0xFF0C2442, 0xFF17505A}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        stars(c, p, w, horizon, textEnd, 1f, -99, 0);
        glow(c, p, w / 2, horizon, h * 0.42f, 0xFF6FD0B0, 0.16f);
        city(c, p, w, h, s, 0xFF0D2F3A);
        mosque(c, p, w / 2, h, s, 0xFF04161A, 0x4DF3D27A, 1f);
        shade(c, p, w, h, 120 * s);
    }

    /** حبل الفوانيس بعد الكلام: واحد كبير في النص واتنين صغيرين. swing بالدرجات. */
    static void lanterns(Canvas c, Paint p, float w, float h, float textEnd, float swing) {
        reset(p);
        float space = h - domeHeight(w, h) - textEnd;
        // لو الخط كبير والشاشة صغيرة الفانوس يصغر بدل ما يغطي الكلام
        float size = Math.max(56, Math.min(150, space - 34)), y = textEnd + 6, sag = 22;
        float half = Math.min(w / 2, 260);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f);
        p.setColor(0xFFC9A24A);
        Path rope = new Path();
        rope.moveTo(w / 2 - half, y);
        rope.quadTo(w / 2, y + 2 * sag, w / 2 + half, y);
        c.drawPath(rope, p);
        // لمبات صغيرة ونجوم على الحبل
        for (int i = 1; i < 16; i++) {
            float t = i / 16f, x = w / 2 - half + 2 * half * t, ry = y + 4 * sag * t * (1 - t);
            if (Math.abs(x - w / 2) < size * 0.3f || i == 3 || i == 13) continue;
            if (i % 2 == 0) {
                glow(c, p, x, ry + 3, 9, 0xFFFFE3A0, 0.5f);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFE9B8);
                c.drawCircle(x, ry + 3, 2.1f, p);
            } else {
                RamadanArt.star(c, p, x, ry + 7, 4.2f, 230);
            }
        }
        float small = size * 0.56f;
        for (int i = 3; i <= 13; i += 10) {
            float t = i / 16f;
            lantern(c, p, w / 2 - half + 2 * half * t, y + 4 * sag * t * (1 - t), small,
                    i == 3 ? 0xFF1C8A80 : 0xFFB23A4E, -swing * 1.3f);
        }
        lantern(c, p, w / 2, y + sag, size, 0xFFE08A2B, swing);
    }

    /** فانوس نحاس بزجاج ملوّن. x وy نقطة التعليق، وsize طوله كله. */
    private static void lantern(Canvas c, Paint p, float x, float y, float size, int glass,
                                float swing) {
        float u = size / 100f;
        c.save();
        c.translate(x, y);
        c.rotate(swing);
        c.scale(u, u);
        glow(c, p, 0, 60, 74, mix(glass, 0xFFFFD98A, 0.6f), 0.5f);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(GOLD);
        c.drawLine(0, 0, 0, 9, p);
        c.drawCircle(0, 12.5f, 3.6f, p);

        // القبة والهلال اللي عليها
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(-22, 0, 22, 0,
                new int[]{0xFFA97B22, GOLD_LIGHT, 0xFFA97B22}, null, Shader.TileMode.CLAMP));
        Path metal = new Path();
        metal.moveTo(-17, 34);
        metal.cubicTo(-17, 22, -4, 24, 0, 15);
        metal.cubicTo(4, 24, 17, 22, 17, 34);
        metal.close();
        metal.moveTo(-14, 88);
        metal.lineTo(14, 88);
        metal.lineTo(9, 96);
        metal.lineTo(-9, 96);
        metal.close();
        c.drawPath(metal, p);
        c.drawRoundRect(new RectF(-21, 33, 21, 38.5f), 2, 2, p);
        c.drawRoundRect(new RectF(-20, 83.5f, 20, 89), 2, 2, p);
        p.setShader(null);

        // الزجاج: نور من جوه، غامق عند الحروف
        Path body = new Path();
        body.moveTo(-18, 38);
        body.lineTo(18, 38);
        body.lineTo(25, 58);
        body.lineTo(18, 84);
        body.lineTo(-18, 84);
        body.lineTo(-25, 58);
        body.close();
        p.setShader(new RadialGradient(0, 64, 31, new int[]{0xFFFFF6D8, 0xFFFFD27A,
                mix(glass, 0xFFFFD27A, 0.15f)}, new float[]{0f, 0.38f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(body, p);
        p.setShader(null);

        // التقسيمة: معيّن في النص وعمدان، زي الفانوس النحاس
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF9A6E1E);
        p.setStrokeWidth(1.3f);
        Path lines = new Path();
        lines.moveTo(-8, 38);
        lines.lineTo(-11, 58);
        lines.lineTo(-8, 84);
        lines.moveTo(8, 38);
        lines.lineTo(11, 58);
        lines.lineTo(8, 84);
        lines.moveTo(0, 46);
        lines.lineTo(11, 58);
        lines.lineTo(0, 74);
        lines.lineTo(-11, 58);
        lines.close();
        lines.moveTo(-25, 58);
        lines.lineTo(-11, 58);
        lines.moveTo(11, 58);
        lines.lineTo(25, 58);
        c.drawPath(lines, p);
        p.setStrokeWidth(2.2f);
        p.setColor(GOLD);
        c.drawPath(body, p);

        // الشرّابة
        p.setStrokeWidth(1.4f);
        c.drawLine(0, 96, 0, 100, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(0, 102, 2.4f, p);
        c.restore();
    }

    // ---------- الحلقة ----------

    /**
     * مكان الحلقة {س، ص، نص القطر} في المساحة اللي بين الكلام والزراير (w×h): فوق القبة، ولو المكان
     * ضيق (شاشة صغيرة وخط كبير) بتنزل عليها بدل ما تصغر قوي.
     *
     * @param dome القبة داخلة قد إيه في المساحة دي من تحت
     */
    static float[] place(float w, float h, float dome) {
        float free = h - Math.max(0, dome);
        float r = Math.min(92, Math.min(w * 0.27f, free / 2 - 10));
        if (r < 62) {
            r = Math.max(20, Math.min(62, h / 2 - 6));
            free = Math.max(free, 2 * r + 12);
        }
        return new float[]{w / 2, free / 2, r};
    }

    /**
     * الحلقة: كل ما تستنى الشمس بتطلع جواها والدهبي بيلفّ حواليها.
     *
     * @param held من ٠ لـ ١
     */
    static void ring(Canvas c, Paint p, float cx, float cy, float r, float held, float dawn,
                     String label, Typeface font, float textSize) {
        reset(p);
        float in = r - 7;
        glow(c, p, cx, cy, r * (1.35f + 0.25f * held), WARM, 0.14f + 0.2f * dawn + 0.35f * held);
        p.setColor(0xB0061426);
        c.drawCircle(cx, cy, r, p);

        Path disc = new Path();
        disc.addCircle(cx, cy, in, Path.Direction.CW);
        c.save();
        c.clipPath(disc);
        float line = cy + r * 0.44f, sun = line + r * (0.15f - 0.2f * held);
        glow(c, p, cx, line, r * (0.8f + 0.5f * held), 0xFFFF9E5E, 0.22f + 0.55f * held);
        glow(c, p, cx, sun, r * 0.62f, 0xFFFFDF9C, 0.25f + 0.6f * held);
        rays(c, p, cx, sun, r, held);
        p.setColor(mix(0xFFF2B25C, 0xFFFFE7AE, held));
        c.drawCircle(cx, sun, r * 0.235f, p);
        // الأفق اللي الشمس بتطلع من وراه
        p.setColor(0xFF071A24);
        c.drawRect(cx - r, line, cx + r, cy + r, p);
        p.setColor(alpha(GOLD_LIGHT, 0.45f + 0.5f * held));
        c.drawRect(cx - r, line - 0.6f, cx + r, line + 0.6f, p);
        c.restore();

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(7);
        p.setColor(0x4DFFFFFF);
        c.drawCircle(cx, cy, r - 3.5f, p);
        if (held > 0) {
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(8);
            p.setColor(GOLD);
            RectF box = new RectF(cx - r + 3.5f, cy - r + 3.5f, cx + r - 3.5f, cy + r - 3.5f);
            c.drawArc(box, -90, 360 * Math.min(1f, held), false, p);
            p.setStrokeCap(Paint.Cap.BUTT);
        }

        p.setStyle(Paint.Style.FILL);
        p.setTypeface(font);
        p.setTextAlign(Paint.Align.CENTER);
        // الكلام مايطلعش برّه الدايرة مع الخط الكبير، ولا ينزل على الشمس
        textSize = Math.min(textSize, r * 0.42f);
        p.setTextSize(textSize);
        float width = p.measureText(label), max = in * 1.66f;
        if (width > max) p.setTextSize(textSize * max / width);
        p.setColor(0xFFFFFFFF);
        c.drawText(label, cx, cy - r * 0.22f, p);
        p.setTypeface(null);
    }

    /** شعاع قصير حوالين الشمس، بيطول وهي بتطلع. */
    private static void rays(Canvas c, Paint p, float x, float y, float r, float held) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(r * 0.028f);
        p.setColor(alpha(0xFFFFE3A8, 0.4f + 0.5f * held));
        for (int i = 0; i <= 8; i++) {
            double a = Math.PI * (i / 8.0);
            float dx = (float) Math.cos(a), dy = (float) -Math.sin(a);
            float from = r * 0.31f, to = r * (0.36f + 0.09f * held + (i % 2 == 0 ? 0.03f : 0f));
            c.drawLine(x + dx * from, y + dy * from, x + dx * to, y + dy * to, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
    }

    /** بعد الإيقاف: الشمس مكان الحلقة. */
    static void sun(Canvas c, Paint p, float cx, float cy, float r) {
        reset(p);
        glow(c, p, cx, cy, r * 2.3f, 0xFFFFD08A, 0.75f);
        glow(c, p, cx, cy, r * 1.2f, 0xFFFFF0C4, 0.8f);
        p.setShader(new RadialGradient(cx, cy, r * 0.62f, new int[]{0xFFFFFBEA, 0xFFFFE9B4},
                null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 0.6f, p);
        p.setShader(null);
    }

    // ---------- أجزاء المنظر ----------

    private static void reset(Paint p) {
        p.reset();
        p.setAntiAlias(true);
        p.setDither(true);
        p.setStyle(Paint.Style.FILL);
    }

    private static void glow(Canvas c, Paint p, float x, float y, float r, int color, float a) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new RadialGradient(x, y, r, new int[]{alpha(color, a), alpha(color, a * 0.42f),
                alpha(color, 0)}, new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    /** غمّقة خفيفة تحت، عشان الزراير تتقري. */
    private static void shade(Canvas c, Paint p, float w, float h, float height) {
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(0, h - height, 0, h, 0x00030C12, 0xB3030C12,
                Shader.TileMode.CLAMP));
        c.drawRect(0, h - height, w, h, p);
        p.setShader(null);
    }

    /** mx وmy: الهلال، عشان مفيش نجمة تبان جواه. */
    private static void stars(Canvas c, Paint p, float w, float horizon, float textEnd, float a,
                              float mx, float my) {
        if (a <= 0) return;
        p.setStyle(Paint.Style.FILL);
        int n = Math.round(w * horizon / 2600f);
        for (int i = 0; i < n; i++) {
            // نسبتين ذهبيتين: موزّعة بالتساوي من غير عشوائية
            float x = (i * 0.7548777f + 0.13f) % 1f * w, y = (i * 0.5698403f + 0.07f) % 1f * horizon;
            boolean side = x < w * 0.09f || x > w * 0.91f;
            if (y < textEnd && !side || Math.hypot(x - mx, y - my) < 20) continue;
            // بتختفي قرب الأفق
            float fade = Math.min(1f, (horizon - y) / (horizon * 0.3f));
            p.setColor(alpha(0xFFFFFFFF, a * fade * (0.35f + (i * 37 % 60) / 100f)));
            c.drawCircle(x, y, 0.55f + (i % 4) * 0.3f, p);
        }
    }

    /** هلال رفيع. tilt بيلفّ الناحية المنوّرة لتحت (ناحية الشمس). */
    private static void moon(Canvas c, Paint p, float x, float y, float r, float a, float tilt) {
        glow(c, p, x, y, r * 3.2f, 0xFFF7E6B0, 0.2f * a);
        Path moon = new Path();
        moon.addCircle(0, 0, r, Path.Direction.CW);
        Path cut = new Path();
        cut.addCircle(-r * 0.42f, 0, r * 0.93f, Path.Direction.CW);
        moon.op(cut, Path.Op.DIFFERENCE);
        c.save();
        c.translate(x, y);
        c.rotate(tilt);
        p.setColor(alpha(0xFFF7E3A3, a));
        c.drawPath(moon, p);
        c.restore();
    }

    /** بيوت بعيدة وقباب صغيرة ورا الجامع. */
    private static void city(Canvas c, Paint p, float w, float ground, float s, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        Path path = new Path();
        int i = 0;
        for (float x = -14 * s; x < w + 20; i++) {
            float bw = (20 + i * 17 % 24) * s, top = ground - (96 + i * 29 % 44) * s;
            path.addRect(x, top, x + bw + 1, ground, Path.Direction.CW);
            if (i % 5 == 2) {
                path.moveTo(x + 2 * s, top + 1);
                path.cubicTo(x, top - 13 * s, x + bw / 2 - 1, top - 14 * s, x + bw / 2, top - 23 * s);
                path.cubicTo(x + bw / 2 + 1, top - 14 * s, x + bw, top - 13 * s, x + bw - 2 * s, top + 1);
                path.close();
            }
            if (i % 5 == 4) {
                float m = x + bw / 2;
                path.addRect(m - 3.4f * s, top - 38 * s, m + 3.4f * s, top + 1, Path.Direction.CW);
                path.addRect(m - 5.2f * s, top - 24 * s, m + 5.2f * s, top - 21 * s, Path.Direction.CW);
                path.moveTo(m - 3.4f * s, top - 37 * s);
                path.quadTo(m, top - 46 * s, m, top - 54 * s);
                path.quadTo(m, top - 46 * s, m + 3.4f * s, top - 37 * s);
                path.close();
            }
            x += bw;
        }
        c.drawPath(path, p);
    }

    /**
     * الجامع: قبة ومئذنتين على الجنبين. المركز عند cx والأرض عند ground.
     *
     * @param rim   خط النور على حروف القبة والمآذن
     * @param light نور الشبابيك
     */
    private static void mosque(Canvas c, Paint p, float cx, float ground, float s, int color,
                               int rim, float light) {
        c.save();
        c.translate(cx, ground);
        c.scale(s, s);

        Path hall = new Path();
        // السور بشرّافاته
        hall.addRect(-92, -92, 92, 0, Path.Direction.CW);
        for (float x = -92; x < 90; x += 11.5f) {
            hall.moveTo(x + 0.5f, -91);
            hall.lineTo(x + 0.5f, -97);
            hall.lineTo(x + 4f, -102);
            hall.lineTo(x + 7.5f, -97);
            hall.lineTo(x + 7.5f, -91);
            hall.close();
        }
        hall.addRect(-50, -122, 50, -90, Path.Direction.CW);
        hall.addRect(-53, -126, 53, -121, Path.Direction.CW);
        hall.addRect(-40, -142, 40, -125, Path.Direction.CW);

        Path dome = new Path();
        dome.moveTo(-41, -141);
        dome.cubicTo(-53, -172, -30, -196, -10, -212);
        dome.quadTo(-2, -219, 0, -230);
        dome.quadTo(2, -219, 10, -212);
        dome.cubicTo(30, -196, 53, -172, 41, -141);
        dome.close();

        Path towers = new Path();
        for (int side = -1; side <= 1; side += 2) tower(towers, side * 101);

        // خط النور الأول وبعده الجسم فوقه: بيفضل منه الحرف بس
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(2.6f);
        p.setColor(rim);
        c.drawPath(dome, p);
        c.drawPath(towers, p);
        c.drawPath(hall, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        // أفتح سنّة من فوق، عشان مايبقاش بقعة سودا
        p.setShader(new LinearGradient(0, -312, 0, -60, mix(color, rim | 0xFF000000, 0.2f), color,
                Shader.TileMode.CLAMP));
        c.drawPath(towers, p);
        c.drawPath(dome, p);
        c.drawPath(hall, p);
        p.setShader(null);

        finial(c, p, 0, -230, 1f, mix(color, GOLD, 0.75f));
        finial(c, p, -101, -311, 0.62f, mix(color, GOLD, 0.75f));
        finial(c, p, 101, -311, 0.62f, mix(color, GOLD, 0.75f));

        // خطوط القبة والشرايط، يدوب باينة
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.8f);
        p.setColor(alpha(rim, 0.2f));
        Path ribs = new Path();
        for (int side = -1; side <= 1; side += 2) {
            ribs.moveTo(side * 16, -141);
            ribs.cubicTo(side * 22, -172, side * 13, -198, 0, -222);
        }
        ribs.moveTo(-40, -133);
        ribs.lineTo(40, -133);
        c.drawPath(ribs, p);
        p.setStyle(Paint.Style.FILL);

        // الشبابيك منوّرة
        float a = 0.35f + 0.65f * light;
        for (int i = -3; i <= 3; i++) window(c, p, i * 11f, -128, 4.4f, 8.5f, a * 0.9f);
        for (int i = -1; i <= 1; i++) window(c, p, i * 30f, -96, 11, 19, a);
        window(c, p, -73, -62, 13, 25, a * 0.8f);
        window(c, p, 73, -62, 13, 25, a * 0.8f);
        window(c, p, 0, -18, 26, 56, a * 0.8f);
        window(c, p, -101, -150, 6.5f, 15, a);
        window(c, p, 101, -150, 6.5f, 15, a);
        window(c, p, -101, -228, 4.6f, 11, a);
        window(c, p, 101, -228, 4.6f, 11, a);
        c.restore();
    }

    private static void tower(Path t, float x) {
        t.addRect(x - 14, -196, x + 14, 0, Path.Direction.CW);
        balcony(t, x, 14, 20, -196);
        t.addRect(x - 9.5f, -262, x + 9.5f, -200, Path.Direction.CW);
        balcony(t, x, 9.5f, 14.5f, -262);
        t.addRect(x - 5.5f, -284, x + 5.5f, -266, Path.Direction.CW);
        t.moveTo(x - 7, -283);
        t.cubicTo(x - 9.5f, -296, x - 1.5f, -300, x, -312);
        t.cubicTo(x + 1.5f, -300, x + 9.5f, -296, x + 7, -283);
        t.close();
    }

    /** شرفة المئذنة: مقرنص بيوسع لفوق وعليه السور. */
    private static void balcony(Path t, float x, float in, float out, float y) {
        // نفس اتجاه المستطيلات، وإلا مكان التقاطع بيطلع فاضي
        t.moveTo(x - in, y + 9);
        t.lineTo(x - out, y);
        t.lineTo(x - out, y - 7);
        t.lineTo(x + out, y - 7);
        t.lineTo(x + out, y);
        t.lineTo(x + in, y + 9);
        t.close();
    }

    private static void finial(Canvas c, Paint p, float x, float y, float k, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRect(x - 0.9f * k, y - 12 * k, x + 0.9f * k, y + 5 * k, p);
        c.drawCircle(x, y - 3 * k, 2.6f * k, p);
        Path moon = new Path();
        moon.addCircle(x, y - 19 * k, 8 * k, Path.Direction.CW);
        Path cut = new Path();
        cut.addCircle(x, y - 22.4f * k, 6.9f * k, Path.Direction.CW);
        moon.op(cut, Path.Op.DIFFERENCE);
        c.drawPath(moon, p);
    }

    /** شباك بعقد مدبّب، قاعدته عند y ونوره دافي. */
    private static void window(Canvas c, Paint p, float x, float y, float w, float h, float a) {
        Path q = new Path();
        q.moveTo(x - w / 2, y);
        q.lineTo(x - w / 2, y - h * 0.58f);
        q.quadTo(x - w / 2, y - h * 0.84f, x, y - h);
        q.quadTo(x + w / 2, y - h * 0.84f, x + w / 2, y - h * 0.58f);
        q.lineTo(x + w / 2, y);
        q.close();
        p.setColor(alpha(0xFFFFCB6B, a));
        c.drawPath(q, p);
    }
}
