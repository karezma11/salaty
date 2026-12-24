package com.salah.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** رسم شاشات التلاوة من ١ لـ ٦: الروضة والمصحف والقنديل وآية آية وخط النور والليل للضحى. */
final class ReciteArtA {

    private ReciteArtA() {
    }

    static ReciteArt of(int id) {
        switch (id) {
            case 1:
                return new Garden();
            case 2:
                return new Mushaf();
            case 3:
                return new Lamp();
            case 4:
                return new Verse();
            case 5:
                return new Line();
            case 6:
                return new Dawn();
            default:
                throw new IllegalArgumentException("شكل " + id);
        }
    }

    // ---------- أدوات صغيرة للرسامين الستة ----------

    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setColor(color);
        return p;
    }

    private static Paint fill(Shader s) {
        Paint p = fill(0xFF000000);
        p.setShader(s);
        return p;
    }

    private static Paint pen(int color, float width) {
        Paint p = fill(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        return p;
    }

    private static Paint pen(Shader s, float width) {
        Paint p = pen(0xFF000000, width);
        p.setShader(s);
        return p;
    }

    private static Shader line(float x0, float y0, float x1, float y1, float[] at, int... colors) {
        return new LinearGradient(x0, y0, x1, y1, colors, at, Shader.TileMode.CLAMP);
    }

    /** نور ناعم حوالين النقطة صفر: اللون في النص وبيختفي عند الطرف. */
    private static Shader glow(float r, int color) {
        return new RadialGradient(0, 0, r, new int[]{color, ReciteArt.fade(color, 0.36f),
                ReciteArt.fade(color, 0)}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
    }

    /** تدرّج بيضاوي مالي الشاشة، نصه عند جزء cy من طولها. */
    private static Shader oval(float h, float cy, float r, float[] at, int... colors) {
        Shader s = new RadialGradient(0, 0, 1, colors, at, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(r * ReciteArt.W, r * h);
        m.postTranslate(ReciteArt.W / 2, cy * h);
        s.setLocalMatrix(m);
        return s;
    }

    /** طرف الشاشة بيدوب في لون شريط النظام اللي جنبه، فمايبانش خط بينهم. */
    private static Paint melt(int edge, float from, float to) {
        return fill(line(0, from, 0, to, new float[]{0, 0.4f, 0.75f, 1}, edge,
                ReciteArt.fade(edge, 0.5f), ReciteArt.fade(edge, 0.12f), ReciteArt.fade(edge, 0)));
    }

    private static void dot(Path p, float x, float y, float r) {
        p.addCircle(x, y, r, Path.Direction.CW);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }

    /** شبكة نجوم مثمّنة زي حشوات المساجد. مربع كل نجمة s، والشبكة متماثلة حوالين نص الشاشة. */
    private static Path girih(float s, float h) {
        Path p = new Path();
        for (float y = s / 2; y < h + s; y += s) {
            for (float x = 180 - 4 * s; x < 180 + 4.5f * s; x += s) {
                ReciteArt.star(p, x, y, 8, s * 0.42f, s * 0.31f);
                ReciteArt.star(p, x, y, 8, s * 0.2f, s * 0.14f);
                p.moveTo(x + s * 0.42f, y);
                p.lineTo(x + s * 0.58f, y);
                p.moveTo(x, y + s * 0.42f);
                p.lineTo(x, y + s * 0.58f);
                p.moveTo(x + s * 0.3f, y + s * 0.3f);
                p.lineTo(x + s * 0.7f, y + s * 0.7f);
                p.moveTo(x + s * 0.7f, y + s * 0.3f);
                p.lineTo(x + s * 0.3f, y + s * 0.7f);
            }
        }
        return p;
    }

    /** الشمسة: طبقات بتلات زي اللي في أول المصاحف. */
    private static Path shamsa(float cx, float cy, float r) {
        Path p = ReciteArt.petals(cx, cy, 16, r * 0.16f, r * 0.52f, 0.16f);
        p.addPath(ReciteArt.petals(cx, cy, 16, r * 0.38f, r * 0.8f, 0.15f));
        p.addPath(ReciteArt.petals(cx, cy, 32, r * 0.7f, r, 0.07f));
        dot(p, cx, cy, r * 0.15f);
        dot(p, cx, cy, r * 0.6f);
        dot(p, cx, cy, r * 0.86f);
        ReciteArt.star(p, cx, cy, 8, r * 0.14f, r * 0.09f);
        return p;
    }

    /** حتة من الرسمة محفوظة صورة، عشان تتلف وتتهز من غير ما تتحسب من الأول كل مرة. */
    private static final class Sprite {
        final RectF box;
        final Bitmap picture;
        final Canvas canvas;

        Sprite(float left, float top, float right, float bottom, float scale) {
            int w = Math.max(1, (int) Math.ceil((right - left) * scale));
            int h = Math.max(1, (int) Math.ceil((bottom - top) * scale));
            picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            box = new RectF(left, top, left + w / scale, top + h / scale);
            canvas = new Canvas(picture);
            canvas.scale(scale, scale);
            canvas.translate(-left, -top);
        }

        void draw(Canvas c, Paint p) {
            c.drawBitmap(picture, null, box, p);
        }
    }

    // ---------- ١: روضة الزمرد ----------

    private static final class Garden extends ReciteArt {

        private static final int GOLD = 0xFFD9A93F;
        /** كل دورة: اللمعة بتطلع على الجنبين، وتتقابل عند النجمة، وبعدين سكوت. */
        private static final int ROUND = 19_000, CLIMB = 13_000, BLOOM = 3_400;
        private static final int STEPS = 64;

        /** نقط على نص القوس الشمال بمسافات متساوية، عشان اللمعة تمشي بسرعة واحدة. */
        private final float[] xs = new float[STEPS + 1], ys = new float[STEPS + 1];
        private final float curve;
        private final Shader spark = glow(46, 0xFFFFF6D2);
        private final Matrix place = new Matrix();
        private final Paint thread = pen(spark, 3), halo = fill(glow(30, 0x40FFE7A0)),
                bloom = fill(glow(34, 0xB3FFE7A0)), bright = fill(0xFFFFF6D2);
        private final Path star = star(0, 0, 8, 7.5f, 3.6f);
        private Path half;

        Garden() {
            int n = 600;
            float[] far = new float[n + 1];
            for (int i = 1; i <= n; i++) {
                far[i] = far[i - 1] + (float) Math.hypot(
                        archX(i / (float) n) - archX((i - 1) / (float) n),
                        archY(i / (float) n) - archY((i - 1) / (float) n));
            }
            curve = far[n];
            for (int k = 0, i = 0; k <= STEPS; k++) {
                while (i < n && far[i] < curve * k / STEPS) i++;
                xs[k] = archX(i / (float) n);
                ys[k] = archY(i / (float) n);
            }
        }

        /** نفس منحنى القوس الشمال اللي في still. */
        private static float archX(float u) {
            float v = 1 - u;
            return 14 * v * v * v + 42 * v * v * u + 366 * v * u * u + 180 * u * u * u;
        }

        private static float archY(float u) {
            float v = 1 - u;
            return 170 * v * v * v + 288 * v * v * u + 276 * v * u * u + 24 * u * u * u;
        }

        @Override
        void still(Canvas c, float h, float top, float foot) {
            c.drawRect(0, 0, W, h, fill(oval(h, 0.32f, 0.8f, null, 0xFF0F6B50, 0xFF042A21)));
            c.drawPath(girih(64, h), pen(0x2EF0CF7C, 1));
            c.drawRect(0, 0, W, 30, melt(ReciteStyle.of(1).edgeTop, 0, 30));

            Path arch = svg("M14 " + (h + 4) + "V170C14 96 122 92 180 24C238 92 346 96 346 170V"
                    + (h + 4));
            c.drawPath(arch, pen(0x24000000, 14));
            c.drawPath(arch, pen(0x2E000000, 8));
            c.drawPath(arch, fill(0xD905382B));
            Shader metal = line(0, 0, 0, h, new float[]{0, 0.06f, 0.16f, 0.3f, 0.55f, 0.8f, 1},
                    0xFFFFEFB4, 0xFFF3D27A, 0xFFD9A93F, 0xFFC08C2C, 0xFFE3BC5C, 0xFFB98529, 0xFFD9A93F);
            c.drawPath(arch, pen(metal, 2.5f));
            c.drawPath(svg("M21 " + (h + 4) + "V172C21 103 126 98 180 35C234 98 339 103 339 172V"
                    + (h + 4)), pen(0x80D9A93F, 1));
            for (float x = 42; x <= 318; x += 276) medallion(c, x, 46);
            c.drawLine(180, 22, 180, 12, pen(GOLD, 2));
            c.drawPath(star(180, 8, 8, 6, 3.5f), fill(0xFFF3D27A));

            half = svg("M14 " + (h + 4) + "V170C14 96 122 92 180 24");
        }

        /** وردة مدوّرة في كل ركن فوق القوس، زي وشوش الأبواب القديمة. */
        private static void medallion(Canvas c, float x, float y) {
            c.drawCircle(x, y, 25, fill(0x8005382B));
            c.drawCircle(x, y, 25, pen(0xB3D9A93F, 1.2f));
            c.drawCircle(x, y, 22, pen(0x59D9A93F, 0.7f));
            c.drawPath(petals(x, y, 8, 7, 20.5f, 0.3f), fill(0x40D9A93F));
            c.drawPath(petals(x, y, 8, 7, 20.5f, 0.3f), pen(0xB3E9C468, 0.9f));
            c.drawPath(star(x, y, 8, 7, 4.4f), fill(0xD9E9C468));
            c.drawCircle(x, y, 2.2f, fill(0xFF05382B));
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float t = now.t % ROUND;
            float u = t / CLIMB;
            if (u < 1) {
                // بتبدأ من ورا المشغّل
                float far = ReciteNow.mix(foot - 30, h - 170 + curve, u), x = 14, y = h - far;
                if (y < 170) {
                    float at = Math.min(STEPS, (far - (h - 170)) / curve * STEPS);
                    int i = Math.min(STEPS - 1, (int) at);
                    x = ReciteNow.mix(xs[i], xs[i + 1], at - i);
                    y = ReciteNow.mix(ys[i], ys[i + 1], at - i);
                }
                int seen = Math.round(190 * Math.min(1, (1 - u) * 12));
                thread.setAlpha(seen);
                halo.setAlpha(seen);
                place.setTranslate(x, y);
                spark.setLocalMatrix(place);
                glint(c, x, y);
                c.save();
                c.scale(-1, 1, 180, 0);
                glint(c, x, y);
                c.restore();
            }
            float b = (t - CLIMB + 700) / BLOOM;
            if (b > 0 && b < 1) {
                float k = sin(Math.PI * b);
                bloom.setAlpha(Math.round(255 * k));
                bright.setAlpha(Math.round(255 * k));
                c.save();
                c.translate(180, 8);
                c.drawCircle(0, 0, 34, bloom);
                c.drawPath(star, bright);
                c.restore();
            }
        }

        private void glint(Canvas c, float x, float y) {
            c.save();
            c.clipRect(x - 48, y - 48, x + 48, y + 48);
            c.drawPath(half, thread);
            c.translate(x, y);
            c.drawCircle(0, 0, 30, halo);
            c.restore();
        }
    }

    // ---------- ٢: المصحف المذهّب ----------

    private static final class Mushaf extends ReciteArt {

        private static final int BLUE = 0xFF17466F, GOLD = 0xFFD9A93F, PAPER = 0xFFFFFAEA,
                RED = 0xFF8F2F2A;
        private static final String PLATE = "M52 40H308C308 50 318 56 324 68C318 80 308 86 308 96"
                + "H52C52 86 42 80 36 68C42 56 52 50 52 40Z";
        /** اللمعة على الدهب: عرضها وكل كام مللي ثانية بتعدّي. */
        private static final float WIDE = 130;
        private static final int ROUND = 15_000;

        private final Shader sheen = line(0, 0, WIDE, WIDE * 0.6f, null,
                0x00FFFFF0, 0xCCFFFFF0, 0x00FFFFF0);
        private final Matrix place = new Matrix();
        private final Paint outer = pen(sheen, 4), inner = pen(sheen, 3.5f), rim = pen(sheen, 2.5f),
                leaf = fill(sheen);
        private final Path plate = svg(PLATE);
        private Path stars;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float end = h - foot - 2, low = end - 12;
            c.drawRect(0, 0, W, h, fill(PAPER));
            Shader gold = line(4, 4, 356, end, new float[]{0, 0.18f, 0.36f, 0.5f, 0.66f, 0.84f, 1},
                    0xFFF7DF94, 0xFFDDAE48, 0xFFF9E7A6, 0xFFC8922C, 0xFFF1CF76, 0xFFC8922C, 0xFFF3D480);
            c.drawRect(4, 4, 356, end, fill(BLUE));
            band(c, low);
            c.drawRect(4, 4, 356, end, pen(gold, 4));
            c.drawRect(27, 27, 333, end - 23, fill(PAPER));
            // أطراف الورقة أدفا شوية من نصها
            c.save();
            c.clipRect(27, 27, 333, end - 23);
            c.drawRect(27, 27, 333, end - 23, fill(oval(end, 0.5f, 0.75f, new float[]{0, 0.6f, 1},
                    0x00D9A93F, 0x08D9A93F, 0x2ED9A93F)));
            c.restore();
            c.drawRect(27, 27, 333, end - 23, pen(gold, 3.5f));
            c.drawRect(32, 32, 328, end - 28, pen(BLUE, 0.8f));
            corner(c, 16, 16, gold);
            corner(c, 344, 16, gold);
            corner(c, 16, low, gold);
            corner(c, 344, low, gold);

            c.drawPath(plate, fill(line(0, 40, 0, 96, null, 0xFF1D5484, 0xFF123A5E)));
            c.save();
            c.clipPath(plate);
            c.translate(0, 68 - 16);
            c.drawPath(girih(32, 40), pen(0x24F0CF7C, 0.8f));
            c.restore();
            c.drawPath(plate, pen(gold, 2.5f));
            c.drawPath(svg("M60 46H300C301 54 309 60 315 68C309 76 301 82 300 90H60C59 82 51 76 45 68"
                    + "C51 60 59 54 60 46Z"), pen(GOLD, 0.9f));
            for (float x = 72; x <= 288; x += 216) {
                c.drawPath(star(x, 68, 8, 13, 8), fill(GOLD));
                c.drawPath(star(x, 68, 8, 7, 3.5f), fill(RED));
                c.drawCircle(x, 68, 1.6f, fill(0xFFFFF0C4));
            }

            stars = new Path();
            for (float x = 16; x <= 344; x += 328) {
                star(stars, x, 16, 8, 13, 8.4f);
                star(stars, x, low, 8, 13, 8.4f);
            }
            for (float x = 72; x <= 288; x += 216) star(stars, x, 68, 8, 13, 8);
        }

        /** اللوزات والنجوم اللي بينها، والمسافة بتتظبط عشان يخلصوا بالظبط عند الأركان. */
        private static void band(Canvas c, float low) {
            Path almonds = new Path(), hearts = new Path(), small = new Path();
            int across = 14, down = Math.max(1, Math.round((low - 50) / 21));
            for (int i = 0; i < across; i++) {
                float x = 33 + (i + 0.5f) * 294f / across;
                for (float y = 16; y <= low; y += low - 16) {
                    almond(almonds, x, y, 4, 8);
                    almond(hearts, x, y, 2, 4);
                    if (i > 0) star(small, x - 147f / across, y, 4, 4.4f, 1.7f);
                }
            }
            for (int i = 0; i < down; i++) {
                float step = (low - 50) / down, y = 33 + (i + 0.5f) * step;
                for (float x = 16; x <= 344; x += 328) {
                    almond(almonds, x, y, 8, 4);
                    almond(hearts, x, y, 4, 2);
                    if (i > 0) star(small, x, y - step / 2, 4, 4.4f, 1.7f);
                }
            }
            c.drawPath(almonds, pen(0x99D9A93F, 2));
            c.drawPath(almonds, fill(0xFFFFF0C4));
            c.drawPath(hearts, fill(RED));
            c.drawPath(small, fill(GOLD));
        }

        /** لوزة: a نص عرضها وb نص طولها، وراسها في الاتجاه الطويل. */
        private static void almond(Path p, float x, float y, float a, float b) {
            if (b > a) {
                p.moveTo(x, y - b);
                p.cubicTo(x + a * 1.25f, y - b / 2, x + a * 1.25f, y + b / 2, x, y + b);
                p.cubicTo(x - a * 1.25f, y + b / 2, x - a * 1.25f, y - b / 2, x, y - b);
            } else {
                p.moveTo(x - a, y);
                p.cubicTo(x - a / 2, y - b * 1.25f, x + a / 2, y - b * 1.25f, x + a, y);
                p.cubicTo(x + a / 2, y + b * 1.25f, x - a / 2, y + b * 1.25f, x - a, y);
            }
            p.close();
        }

        private static void corner(Canvas c, float x, float y, Shader gold) {
            c.drawRect(x - 15.2f, y - 15.2f, x + 15.2f, y + 15.2f, fill(RED));
            c.drawRect(x - 15.2f, y - 15.2f, x + 15.2f, y + 15.2f, pen(gold, 1.6f));
            c.drawPath(star(x, y, 8, 13, 8.4f), fill(GOLD));
            c.drawPath(star(x, y, 8, 7.5f, 3.8f), fill(0xFFFFF6DD));
            c.drawCircle(x, y, 2.4f, fill(BLUE));
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float end = h - foot - 2;
            // المايلة بتعدّي من الركن للركن في نص الوقت، والنص التاني سكوت
            float x = (now.t % ROUND) / (ROUND * 0.5f) * (W + end * 0.6f + 2 * WIDE) - 2 * WIDE;
            if (x > W + end * 0.6f) return;
            place.setTranslate(x, 0);
            sheen.setLocalMatrix(place);
            c.drawRect(4, 4, 356, end, outer);
            c.drawRect(27, 27, 333, end - 23, inner);
            c.drawPath(plate, rim);
            c.drawPath(stars, leaf);
        }
    }

    // ---------- ٣: نور القنديل ----------

    private static final class Lamp extends ReciteArt {

        private static final int MOTES = 14;

        private final Paint light = fill(new RadialGradient(0, 0, 150,
                new int[]{0xBFFFCF6B, 0x38FFB23E, 0x00FFB23E}, new float[]{0, 0.4f, 1},
                Shader.TileMode.CLAMP));
        private final Paint core = fill(glow(24, 0xCCFFF7DA)), mote = fill(0xFFFFE0A0),
                flame = fill(0xFFFFFFFF), smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Path fire = svg("M0 9C-7 3 -4 -2 0 -10C4 -2 7 3 0 9Z");
        private Sprite lamp;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float k = top / 220;
            c.drawRect(0, 0, W, h, fill(oval(h, 0.2f, 0.85f, new float[]{0, 0.45f, 1},
                    0xFF5A3413, 0xFF2A1709, 0xFF0E0703)));
            c.drawRect(0, 0, W, 44, melt(ReciteStyle.of(3).edgeTop, 0, 44));
            // زخرفة الحيطة بتبان أكتر جنب النور
            Shader lit = new RadialGradient(180, 136 * k, h * 0.62f,
                    new int[]{0x66F0B45C, 0x1CE0A04A, 0x10E0A04A}, new float[]{0, 0.34f, 1},
                    Shader.TileMode.CLAMP);
            c.drawPath(girih(52, h), pen(lit, 1));

            lamp = new Sprite(140, -14, 220, 180, scale * k);
            lantern(lamp.canvas);
        }

        private static void lantern(Canvas c) {
            Shader brass = line(154, 0, 206, 0, new float[]{0, 0.22f, 0.4f, 0.62f, 0.85f, 1},
                    0xFF8A5A16, 0xFFE3B550, 0xFFFFF1B8, 0xFFD79F38, 0xFFA06E1C, 0xFF7A4E12);
            Paint gold = fill(brass), edge = pen(0xFF7A4E12, 0.9f);
            // السلسلة
            Path links = new Path();
            for (int i = 0; i < 9; i++) {
                float y = -10 + i * 8.4f;
                links.addOval(new RectF(177.8f, y - 3, 182.2f, y + 3), Path.Direction.CW);
                links.moveTo(180, y + 3);
                links.lineTo(180, y + 5.4f);
            }
            c.drawPath(links, pen(0xFFC99738, 1.3f));
            Path arms = svg("M180 66L159 91M180 66L201 91M180 66V82");
            c.drawPath(arms, pen(0xFF5E3C0E, 2.4f));
            c.drawPath(arms, pen(0xFFD9A845, 1.4f));
            c.drawCircle(180, 65, 3.4f, pen(0xFFE3B550, 1.6f));

            // الغطا
            Path dome = svg("M166 91C166 83 174 82 180 77C186 82 194 83 194 91Z");
            c.drawPath(dome, gold);
            c.drawPath(dome, edge);
            Path cap = svg("M157 91H203L194 109H166Z");
            c.drawPath(cap, gold);
            Path cuts = new Path();
            for (int i = 0; i < 7; i++) {
                float x = 164 + i * 5.33f;
                cuts.addPath(svg("M-1.5 5C-1.5 1 0 0 0 -2C0 0 1.5 1 1.5 5Z", x, 98));
            }
            c.drawPath(cuts, fill(0xFF5E3208));
            c.drawPath(cap, edge);
            c.drawRoundRect(154, 88.6f, 206, 92.6f, 2, 2, gold);
            c.drawRoundRect(154, 88.6f, 206, 92.6f, 2, 2, edge);

            // الإزاز
            Path glass = svg("M166 108C146 118 144 146 164 158H196C216 146 214 118 194 108Z");
            c.drawPath(glass, fill(new RadialGradient(180, 135, 32, new int[]{0xFFFFF6CF, 0xFFFFD271,
                    0xFFEB9A2E, 0xFFB4641A}, new float[]{0, 0.42f, 0.78f, 1}, Shader.TileMode.CLAMP)));
            c.save();
            c.clipPath(glass);
            Path arches = new Path(), gems = new Path(), leaves = new Path();
            for (int i = -3; i <= 3; i++) {
                // الشبابيك اللي على الجنب بتضيق عشان القنديل يبان مدوّر
                float x = 180 + 31 * sin(i * 0.42), w = 6.2f * cos(i * 0.42);
                arches.moveTo(x - w, 143);
                arches.lineTo(x - w, 131);
                arches.cubicTo(x - w, 126, x - w * 0.3f, 125, x, 121.5f);
                arches.cubicTo(x + w * 0.3f, 125, x + w, 126, x + w, 131);
                arches.lineTo(x + w, 143);
                dot(gems, 180 + 31 * sin((i + 0.5) * 0.42), 123.4f, 1.3f);
                star(leaves, x, 149.6f, 4, 3, 1.2f);
            }
            c.drawPath(arches, pen(0xB3A85A14, 1.1f));
            c.drawPath(gems, fill(0xE0A8321E));
            for (float y = 113; y <= 150; y += 32.6f) {
                float tall = y < 120 ? 5 : 7;
                c.drawRect(140, y, 220, y + tall, fill(line(148, 0, 212, 0, new float[]{0, 0.5f, 1},
                        0xFF0F4A3D, 0xFF2F9A7E, 0xFF0F4A3D)));
                c.drawLine(140, y, 220, y, pen(brass, 1.3f));
                c.drawLine(140, y + tall, 220, y + tall, pen(brass, 1.3f));
            }
            c.drawPath(leaves, fill(0xE6FFE3A0));
            c.restore();
            c.drawPath(glass, pen(brass, 1.6f));

            // القاعدة
            Path foot = svg("M167 157H193L199 169H161Z");
            c.drawPath(foot, gold);
            c.drawPath(svg("M172 158.5L168.5 168M180 158.5V168M188 158.5L191.5 168"),
                    pen(0x995E3208, 1));
            c.drawPath(foot, edge);
            c.drawRoundRect(159, 168, 201, 171.4f, 1.7f, 1.7f, gold);
            c.drawRoundRect(159, 168, 201, 171.4f, 1.7f, 1.7f, edge);
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float k = top / 220;
            // النور بيترعش بموجتين مش راكبين على بعض، زي النار الحقيقية
            float flick = sin(now.t / 310d) * 0.6f + sin(now.t / 173d) * 0.4f;
            c.save();
            c.scale(k, k, 180, 0);
            // تراب خفيف طالع في النور، فوق العنوان بس عشان مايتقريش نقط
            for (int i = 0; i < MOTES; i++) {
                int life = 9000 + 700 * i;
                float u = (float) ((now.t + 3700L * i) % life) / life;
                float x = 180 + 210 * (noise(i, 3) - 0.5f) + 9 * sin(u * 6 + i);
                float y = 172 - 160 * u * (0.6f + 0.4f * noise(i, 5));
                mote.setAlpha(Math.round(120 * sin(Math.PI * u)));
                c.drawCircle(x, y, 0.6f + 0.8f * noise(i, 7), mote);
            }
            c.save();
            c.rotate(5 * sin(now.t / 900d), 180, -10);
            c.save();
            c.translate(180, 136);
            c.scale(1 + 0.09f * flick, 1 + 0.09f * flick);
            c.drawCircle(0, 0, 150, light);
            c.restore();
            lamp.draw(c, smooth);
            c.translate(180, 135);
            core.setAlpha(Math.round(215 + 40 * flick));
            c.drawCircle(0, 0, 24, core);
            c.scale(1 - 0.05f * flick, 1 + 0.12f * flick, 0, 9);
            c.drawPath(fire, flame);
            c.restore();
            c.restore();
        }
    }

    // ---------- ٤: آية آية ----------

    private static final class Verse extends ReciteArt {

        private static final float R = 210;

        private final Paint teal = fill(new RadialGradient(0, 0, 290, 0xBF1FA58E, 0x001FA58E,
                Shader.TileMode.CLAMP));
        private final Paint violet = fill(new RadialGradient(0, 0, 270, 0xCC5A3D86, 0x005A3D86,
                Shader.TileMode.CLAMP));
        private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        private Paint ceiling, floor;
        private Sprite rose;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            int edge = ReciteStyle.of(4).edgeTop;
            c.drawRect(0, 0, W, h, fill(edge));
            ceiling = melt(edge, 0, 80);
            floor = melt(edge, h, h - 80);
            // أقل من جودة الشاشة كفاية: خطوطها بتتنعّم وهي بتلف كده كده، والصورة الكبيرة بتاكل ذاكرة
            rose = new Sprite(-R - 2, -R - 2, R + 2, R + 2, Math.min(scale, 2.5f));
            rose.canvas.drawPath(petals(0, 0, 16, R * 0.16f, R * 0.52f, 0.16f), fill(0x0AD9FFF3));
            rose.canvas.drawPath(petals(0, 0, 32, R * 0.7f, R, 0.07f), fill(0x0DD9FFF3));
            rose.canvas.drawPath(shamsa(0, 0, R), pen(0x2ED9FFF3, 1));
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            double a = now.t / 2600d;
            blob(c, 180 + 130 * cos(a), h * 0.28f + 90 * sin(a * 0.8), 290, teal);
            blob(c, 180 - 140 * cos(a * 0.9), h * 0.78f + 80 * sin(a), 270, violet);
            c.drawRect(0, 0, W, 80, ceiling);
            c.drawRect(0, h - 80, W, h, floor);
            c.save();
            c.translate(180, (top + h - foot) / 2);
            // الباقي بيتحسب بأرقام صحيحة الأول: الساعة كبيرة والـ float بيقرّبها فاللفّة تتقطّع
            c.rotate(now.t % 79_200 / 220f);
            float beat = 1 + 0.025f * sin(now.t / 420d);
            c.scale(beat, beat);
            rose.draw(c, smooth);
            c.restore();
        }

        private static void blob(Canvas c, float x, float y, float r, Paint p) {
            c.save();
            c.translate(x, y);
            c.drawCircle(0, 0, r, p);
            c.restore();
        }
    }

    // ---------- ٥: خط النور ----------

    private static final class Line extends ReciteArt {

        private static final int GREEN = 0xFF0B5D3B;
        /** نص طول الموجة ونص ارتفاعها: موجة واحدة بعرض الشاشة. */
        private static final float HALF = 180, TALL = 9;

        private final Path wave = new Path(), crest = new Path();
        private final Paint body = fill(GREEN), back = fill(0x330B5D3B), gold = pen(0xFFF0C35E, 3);
        private final Shader spark = line(0, 0, 150, 0, new float[]{0, 0.4f, 0.5f, 0.6f, 1},
                0x00D98A12, 0xE6D98A12, 0xFFFFE9A6, 0xE6D98A12, 0x00D98A12);
        private final Paint shine = pen(spark, 3);
        private final Matrix place = new Matrix();

        @Override
        void still(Canvas c, float h, float top, float foot) {
            c.drawRect(0, 0, W, h, fill(0xFFFFFFFF));
            c.drawPath(petals(180, -6, 32, 105, 150, 0.07f), fill(0x0D0B5D3B));
            c.drawPath(petals(180, -6, 16, 57, 120, 0.15f), fill(0x080B5D3B));
            c.drawPath(shamsa(180, -6, 150), pen(0x1F0B5D3B, 1));
            Path tips = new Path();
            for (int i = 0; i < 32; i++) {
                double a = Math.PI * (i + 0.5) / 16;
                float y = -6 - 141 * cos(a);
                // مفيش نقط جنب الكلام: النقطة جنب الحرف ممكن تتقري منه
                if (y < top - 12) dot(tips, 180 + 141 * sin(a), y, 1.2f);
            }
            c.drawPath(tips, fill(0x8CF0C35E));

            float line = h - foot - 2;
            c.drawRect(0, line + TALL, W, h, body);
            crest.reset();
            crest.moveTo(-2 * HALF, line - TALL);
            for (int i = -2; i < 4; i++) {
                float x = i * HALF, from = i % 2 == 0 ? line - TALL : line + TALL;
                float to = 2 * line - from;
                crest.cubicTo(x + HALF * 0.3642f, from, x + HALF * 0.6358f, to, x + HALF, to);
            }
            wave.reset();
            wave.addPath(crest);
            wave.lineTo(4 * HALF, line + TALL + 8);
            wave.lineTo(-2 * HALF, line + TALL + 8);
            wave.close();
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            c.save();
            c.translate(210 - now.t % 25_200 / 70f, -6);
            c.drawPath(wave, back);
            c.restore();
            float x = 80 - now.t % 36_000 / 100f;
            c.save();
            c.translate(x, 0);
            c.drawPath(wave, body);
            c.drawPath(crest, gold);
            // لمعة ماشية على الخط من اليمين للشمال زي القراية، وطرفينها غامقين عشان تبان على الأبيض
            place.setTranslate(W + 40 - now.t % 9000 / 9000f * (W + 230) - x, 0);
            spark.setLocalMatrix(place);
            c.drawPath(crest, shine);
            c.restore();
        }
    }

    // ---------- ٦: من الليل للضحى ----------

    private static final class Dawn extends ReciteArt {

        /** السما من فوق وفي النص وعند الأرض، وكل صف عند جزء من السورة. */
        private static final float[] WHEN = {0, 0.3f, 0.55f, 1};
        private static final int[][] SKY = {
                {0xFF050C26, 0xFF141C48, 0xFF2C2A5C}, {0xFF101E4E, 0xFF38326C, 0xFF8E5270},
                {0xFF184078, 0xFF465A8C, 0xFFCE7C54}, {0xFF12588C, 0xFF1E709E, 0xFF3C84A0}};
        private static final int GROUND = 0xFF071A26;
        /**
         * النجوم مجموعات كل واحدة بتلمع لوحدها. أول FAINT منهم خفيفة وفي كل حتة، والباقي بيلمع
         * بعيد عن الكلام بس: النجمة جنب الحرف ممكن تتقري نقطة منه.
         */
        private static final int GROUPS = 8, FAINT = 4;

        private final int[] shown = new int[3], want = new int[3];
        private final Paint sky = fill(0xFF000000), smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint sun = fill(new RadialGradient(0, 0, 150,
                new int[]{0xFFFFFBEA, 0xFFFFE79A, 0xFFFFD673, 0x66FFE2AE, 0x1EFFE6BE, 0x00FFE6BE},
                new float[]{0, 0.14f, 0.175f, 0.2f, 0.45f, 1}, Shader.TileMode.CLAMP));
        private final Paint blaze = fill(glow(1, 0xB3FFA05A)), lamps = fill(0xFFFFCB66);
        private final Paint moon = fill(0xFFFFF1CC), moonlight = fill(glow(44, 0x66DDE6FF));
        private final Paint[] stars = new Paint[GROUPS];
        private final float[][] dots = new float[GROUPS][18];
        private final Path crescent = new Path();
        private final Paint far = fill(GROUND), near = fill(GROUND);
        private Paint ceiling;
        private Path windows, hill, town;
        private Sprite front;

        Dawn() {
            for (int i = 0; i < GROUPS; i++) {
                stars[i] = pen(0xFFFFFFFF, i < FAINT ? 0.8f + i * 0.1f : 0.6f + i * 0.25f);
                stars[i].setStrokeCap(Paint.Cap.ROUND);
            }
            crescent.addArc(new RectF(-12, -12, 12, 12), 31.5f, 241.7f);
            crescent.arcTo(new RectF(-6.2f, -12.6f, 14.6f, 8.2f), 250.1f, -195.5f);
            crescent.close();
        }

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float ground = h - foot;
            c.drawRect(0, ground - 1, W, h, fill(GROUND));
            for (int i = 0; i < GROUPS * 9; i++) {
                float x = W * noise(i, 4), y = 6 + (ground - 110) * noise(i, 5);
                if (i % GROUPS >= FAINT) {
                    // على الجنبين، أو فوق العنوان، أو تحت آخر الكلام
                    int where = i / GROUPS % 3;
                    if (where == 0) x = x < 180 ? 3 + x * 0.1f : 339 + (x - 180) * 0.1f;
                    else if (where == 1) y = 6 + 24 * noise(i, 5);
                    else y = ground - 92 + 50 * noise(i, 5);
                }
                dots[i % GROUPS][i / GROUPS * 2] = x;
                dots[i % GROUPS][i / GROUPS * 2 + 1] = y;
            }
            ceiling = melt(ReciteStyle.of(6).edgeTop, 0, 70);
            sky.setShader(null);

            front = new Sprite(0, ground - 112, W, ground + 1, scale);
            Canvas f = front.canvas;
            f.translate(0, ground);
            palm(f, 27, 52, -5);
            palm(f, 47, 38, 6);
            windows = new Path();
            mosque(f, windows, 240);
            f.drawPath(svg("M0 1V-3C60 -7 120 -2 180 -4C250 -6 310 -2 360 -5V1Z"), fill(GROUND));
            windows.offset(0, ground);
            hill = svg("M0 -10C80 -32 150 -18 220 -26C280 -34 330 -22 360 -30V1H0Z", 0, ground);
            town = svg("M60 1V-20H72V-26H84V-19H98V-24H112V-17H128V1Z"
                    + "M132 1V-22C132 -29 140 -30 141 -35C142 -30 150 -29 150 -22V1Z"
                    + "M156 1V-46L158.5 -51L161 -46V1Z"
                    + "M312 1V-28H326V-34H338V-26H350V-31H360V1Z", 0, ground);
        }

        /** نخلة: جريدها بيطلع لفوق وبعدين يتدلّى، والسعف مايل على الجريدة. */
        private static void palm(Canvas c, float x, float tall, float lean) {
            Path trunk = new Path(), leaves = new Path(), dates = new Path();
            float cx = x + lean, cy = -tall;
            trunk.moveTo(x - 1.6f, 0);
            trunk.quadTo(x - 1.2f, -tall / 2, cx - 0.8f, cy);
            trunk.lineTo(cx + 0.8f, cy);
            trunk.quadTo(x + 1.4f, -tall / 2, x + 2.2f, 0);
            trunk.close();
            for (int i = 0; i < 11; i++) {
                double a = Math.toRadians(-115 + i * 23);
                float reach = 14 + 5 * noise(i, 3), sx = sin(a), up = cos(a);
                // الجريدة قوس من القلب للطرف، والطرف نازل
                float mx = cx + reach * 0.6f * sx, my = cy - reach * (0.35f + 0.45f * up);
                float ex = cx + reach * 1.05f * sx, ey = cy - reach * (0.55f * up - 0.12f);
                leaves.moveTo(cx, cy);
                leaves.quadTo(mx, my - 1.6f, ex, ey);
                leaves.quadTo(mx - 0.6f * sx, my + 2.4f, cx, cy);
                leaves.close();
            }
            dot(dates, cx - 2.2f, cy + 2.6f, 1.5f);
            dot(dates, cx + 2.2f, cy + 2.8f, 1.5f);
            Paint dark = fill(GROUND);
            c.drawPath(trunk, dark);
            c.drawPath(leaves, dark);
            c.drawPath(dates, dark);
        }

        /** جامع مصري بقبة كبيرة ومئذنتين، وشبابيكه بتترسم لوحدها عشان نورها بيطفي الصبح. */
        private static void mosque(Canvas c, Path lit, float x) {
            Path p = svg("M-54 1V-34H54V1ZM-23 -33V-43H23V-33ZM-24 -42C-31 -58 -13 -68 0 -83"
                    + "C13 -68 31 -58 24 -42ZM-0.8 -82V-90H0.8V-82Z"
                    + "M-49 -33C-52 -43 -43 -46 -38 -53C-33 -46 -24 -43 -27 -33Z"
                    + "M27 -33C24 -43 33 -46 38 -53C43 -46 52 -43 49 -33Z", x, 0);
            for (int i = -6; i <= 6; i++) {
                float at = x + i * 8.4f;
                p.addPath(svg("M-2.6 1V-2.4L0 -5.4L2.6 -2.4V1Z", at, -34));
            }
            for (int side = -1; side <= 1; side += 2) {
                p.addPath(svg("M-6 1V-42H6V1ZM-6 -41L-9 -45V-48H9V-45L6 -41ZM-4.6 -47V-68H4.6V-47Z"
                        + "M-4.6 -67L-7.4 -71V-73.5H7.4V-71L4.6 -67ZM-3 -73V-82H3V-73Z"
                        + "M-3 -81C-6 -87 -2.6 -92 0 -97C2.6 -92 6 -87 3 -81ZM-0.7 -96V-102H0.7V-96Z",
                        x + side * 64, 0));
                for (float y = -57; y <= -20; y += 18.5f) arch(lit, x + side * 64, y, 1.3f, 6);
            }
            c.drawPath(p, fill(GROUND));
            for (float at = -64; at <= 64; at += 64) hilal(c, x + at, at == 0 ? -93.2f : -105);
            for (int i = -2; i <= 2; i++) {
                if (i != 0) arch(lit, x + i * 18, -8, 3.4f, 15);
                arch(lit, x + i * 8, -35, 1.4f, 5.4f);
            }
            arch(lit, x, -4, 6, 22);
        }

        /** هلال صغير فوق المئذنة وطرفينه لفوق. */
        private static void hilal(Canvas c, float x, float y) {
            Path p = new Path();
            p.addArc(new RectF(x - 3.4f, y - 3.4f, x + 3.4f, y + 3.4f), -35.8f, 251.6f);
            p.arcTo(new RectF(x - 2.8f, y - 4.3f, x + 2.8f, y + 1.3f), 190, -200);
            p.close();
            c.drawPath(p, fill(GROUND));
        }

        private static void arch(Path p, float x, float y, float w, float tall) {
            p.moveTo(x - w, y);
            p.lineTo(x - w, y - tall * 0.6f);
            p.quadTo(x - w, y - tall * 0.85f, x, y - tall);
            p.quadTo(x + w, y - tall * 0.85f, x + w, y - tall * 0.6f);
            p.lineTo(x + w, y);
            p.close();
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float ground = h - foot, night = ReciteNow.clamp(1 - now.p * 2.3f);
            paintSky(ground, now.p);
            c.drawRect(0, 0, W, ground, sky);
            c.drawRect(0, 0, W, 70, ceiling);
            if (night > 0) {
                for (int i = 0; i < GROUPS; i++) {
                    float shine = 0.55f + 0.45f * sin(now.t / 700d + i * 1.7);
                    stars[i].setAlpha(Math.round((i < FAINT ? 90 : 255) * night * shine));
                    c.drawPoints(dots[i], stars[i]);
                }
                c.save();
                c.translate(48, 44);
                moonlight.setAlpha(Math.round(255 * night));
                c.drawCircle(0, 0, 44, moonlight);
                moon.setAlpha(Math.round(255 * night));
                c.drawPath(crescent, moon);
                c.restore();
            }
            // النور بيفرش على الأفق قبل الشمس، وبيهدى لما الدنيا تنوّر
            float up = ReciteNow.out((now.p - 0.25f) / 0.6f);
            float red = ReciteNow.clamp((now.p - 0.1f) / 0.3f)
                    * (1 - 0.8f * ReciteNow.clamp((now.p - 0.6f) / 0.4f));
            c.save();
            c.clipRect(0, 0, W, ground);
            c.translate(108, ground);
            if (red > 0) {
                blaze.setAlpha(Math.round(255 * red));
                c.save();
                c.scale(300, 120);
                c.drawRect(-1, -1, 1, 1, blaze);
                c.restore();
            }
            if (up > 0) {
                c.translate(0, ReciteNow.mix(98, -64, up));
                c.drawCircle(0, 0, 150, sun);
            }
            c.restore();
            c.drawPath(hill, far);
            c.drawPath(town, near);
            front.draw(c, smooth);
            if (night > 0) {
                lamps.setAlpha(Math.round(235 * night));
                c.drawPath(windows, lamps);
            }
        }

        /** تدرّج جديد بس لما لون فيه يتغيّر فعلًا (كل كام ثانية). */
        private void paintSky(float ground, float p) {
            int i = 0;
            while (i < WHEN.length - 2 && p > WHEN[i + 1]) i++;
            float q = (p - WHEN[i]) / (WHEN[i + 1] - WHEN[i]);
            for (int k = 0; k < 3; k++) want[k] = blend(SKY[i][k], SKY[i + 1][k], q);
            if (sky.getShader() != null && want[0] == shown[0] && want[1] == shown[1]
                    && want[2] == shown[2]) return;
            System.arraycopy(want, 0, shown, 0, 3);
            sky.setShader(line(0, 0, 0, ground, new float[]{0, 0.64f, 1}, shown.clone()));
            // البعيد لونه من لون الأفق، بس من غير شفافية عشان الشمس تطلع من وراه مش من خلاله
            far.setColor(blend(shown[2], 0xFF0B2436, 0.55f));
            near.setColor(blend(shown[2], 0xFF0A2030, 0.8f));
        }
    }
}
