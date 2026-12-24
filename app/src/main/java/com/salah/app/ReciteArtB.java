package com.salah.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

/** رسم شاشات التلاوة من ٧ لـ ١٢: الكسوة والنيل والخيّامية واللوح ووردة الآيات والقمريّة. */
final class ReciteArtB {

    private ReciteArtB() {
    }

    static ReciteArt of(int id) {
        switch (id) {
            case 7:
                return new Kiswa();
            case 8:
                return new Nile();
            case 9:
                return new Tent();
            case 10:
                return new Board();
            case 11:
                return new Rose();
            case 12:
                return new Window();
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

    /** غرزة خياطة. */
    private static Paint stitch(int color, float width, float on, float off) {
        Paint p = pen(color, width);
        p.setPathEffect(new DashPathEffect(new float[]{on, off}, 0));
        return p;
    }

    /** تدرّج من فوق لتحت. */
    private static Shader down(float y0, float y1, float[] at, int... colors) {
        return new LinearGradient(0, y0, 0, y1, colors, at, Shader.TileMode.CLAMP);
    }

    /** نور ناعم: اللون في النص وبيختفي عند الطرف. */
    private static Shader glow(float cx, float cy, float r, int color) {
        return new RadialGradient(cx, cy, r, new int[]{color, ReciteArt.fade(color, 0.36f),
                ReciteArt.fade(color, 0)}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
    }

    private static void dot(Path p, float x, float y, float r) {
        p.addCircle(x, y, r, Path.Direction.CW);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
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

    // ---------- ٧: كسوة الكعبة ----------

    private static final class Kiswa extends ReciteArt {

        private static final int GOLD = 0xFFD9A93F, LIGHT = 0xFFF7DC8C, DARK = 0xFFC48F2A;
        /** ميل اللمعة، وعرضها، وأماكن اللي بيبرق في الحزام لما تعدّي عليه. */
        private static final float LEAN = 0.325f, WIDE = 190;
        private static final float[] SPARKS = {29, 57, 70, 72, 180, 50, 290, 72, 331, 57};

        private final Paint silk = fill(new LinearGradient(0, 0, WIDE, 0,
                new int[]{0x00FFFFFF, 0x21FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        private final Paint shine = fill(new LinearGradient(0, 0, WIDE, 0,
                new int[]{0x00FFD978, 0x40FFD978, 0x00FFD978}, null, Shader.TileMode.CLAMP));
        private final Paint spark = fill(0xFFFFF6D8), halo = fill(glow(0, 0, 15, 0x99FFE08A));
        private final Path glint = star(0, 0, 4, 8, 1.1f);

        @Override
        void still(Canvas c, float h, float top, float foot) {
            cloth(c, h);
            belt(c);
            // حبلين دهب على الجنبين
            for (float x = 9; x <= 351; x += 342) {
                c.drawLine(x, 118, x, h, pen(0xFF2E2106, 7));
                c.drawLine(x, 118, x, h, pen(new LinearGradient(0, 0, 3.4f, 5,
                        new int[]{0xFF7D5A16, 0xFFF3D27A, 0xFFFFF0B8, 0xFFE2B451, 0xFF7D5A16},
                        new float[]{0, 0.3f, 0.45f, 0.7f, 1}, Shader.TileMode.REPEAT), 5));
            }
            // خط المشغّل
            float y = h - foot + 1.5f;
            Paint line = pen(GOLD, 1);
            c.drawLine(14, y - 1.5f, 346, y - 1.5f, line);
            c.drawLine(14, y + 1.5f, 346, y + 1.5f, line);
            c.drawPath(star(180, y, 4, 7, 4), fill(0xFF0B0B0C));
            c.drawPath(star(180, y, 4, 5, 3), fill(thread()));
        }

        /** حرير أسود منسوج زجزاج، وطيّات خفيفة بالطول. */
        private static void cloth(Canvas c, float h) {
            c.drawRect(0, 0, W, h, fill(0xFF0B0B0C));
            Path wide = new Path(), thin = new Path(), knots = new Path();
            for (float y = -36; y < h + 36; y += 36) {
                zigzag(wide, y + 26);
                zigzag(thin, y + 36);
                for (float x = 12; x < W; x += 48) star(knots, x, y + 29, 4, 4, 2);
            }
            c.drawPath(wide, pen(0x13FFFFFF, 7));
            c.drawPath(thin, pen(0x0DFFFFFF, 2));
            c.drawPath(knots, pen(0x1CFFFFFF, 1));
            int up = 0x0BFFFFFF, in = 0x40000000;
            c.drawRect(0, 0, W, h, fill(new LinearGradient(0, 0, W, 0,
                    new int[]{in, up, 0x26000000, up, 0, up, 0x26000000, up, in}, null,
                    Shader.TileMode.CLAMP)));
        }

        /** القمم والقيعان متماثلة حوالين نص الشاشة. */
        private static void zigzag(Path p, float y) {
            p.moveTo(-12, y);
            for (float x = -12; x < W; x += 48) {
                p.lineTo(x + 24, y - 18);
                p.lineTo(x + 48, y);
            }
        }

        private static void belt(Canvas c) {
            c.drawRect(0, 118, W, 134, fill(down(118, 134, null, 0x99000000, 0)));
            c.drawRect(0, 28, W, 116, fill(0xFF100D07));
            Path seeds = new Path();
            for (int row = 0; row < 7; row++) {
                for (float x = row % 2 * 4; x <= W; x += 8) dot(seeds, x, 48 + row * 8, 0.7f);
            }
            c.drawPath(seeds, fill(0x4DD9A93F));
            Shader thread = thread();
            Paint gold = fill(thread);
            for (float y = 28; y <= 116; y += 88) {
                c.drawLine(0, y, W, y, pen(0xFF2E2106, 6));
                c.drawLine(0, y, W, y, pen(thread, 4));
            }
            c.drawLine(0, 43, W, 43, pen(GOLD, 1));
            c.drawLine(0, 101, W, 101, pen(GOLD, 1));
            Path diamonds = new Path(), beads = new Path();
            for (int i = -10; i <= 10; i++) {
                float x = 180 + i * 17.6f;
                star(diamonds, x, 35.5f, 4, 5, 3);
                star(diamonds, x, 108.5f, 4, 5, 3);
                dot(beads, x + 8.8f, 35.5f, 1);
                dot(beads, x + 8.8f, 108.5f, 1);
            }
            c.drawPath(diamonds, gold);
            c.drawPath(beads, fill(GOLD));
            Path plate = svg("M92 50H268C270 60 280 66 290 72C280 78 270 84 268 94H92C90 84 80 78 70"
                    + " 72C80 66 90 60 92 50Z");
            c.drawPath(plate, pen(0xFF100D07, 8));
            c.drawPath(plate, fill(0xFF0B0A07));
            c.drawPath(plate, pen(thread, 2.5f));
            c.drawPath(svg("M96 54.5H264C267 63 274 68 281 72C274 76 267 81 264 89.5H96C93 81 86 76"
                    + " 79 72C86 68 93 63 96 54.5Z"), pen(0x80D9A93F, 0.8f));
            for (float x = 38; x <= 322; x += 284) {
                c.drawCircle(x, 72, 28, fill(0xFF100D07));
                c.drawCircle(x, 72, 25, fill(0xFF0D0B06));
                c.drawCircle(x, 72, 25, pen(thread, 3));
                c.drawPath(petals(x, 72, 12, 6, 22, 0.2f), gold);
                c.drawPath(star(x, 72, 8, 8, 5), fill(0xFF0D0B06));
                c.drawPath(star(x, 72, 8, 8, 5), pen(0xFFF3D27A, 1));
                c.drawCircle(x, 72, 1.8f, fill(LIGHT));
            }
        }

        /** خيوط قصب مايلة جنب بعض، فاتح وغامق، عشان الدهب يبان متطرّز مش مدهون. */
        private static Shader thread() {
            return new LinearGradient(0, 0, -2.12f, 3.39f, new int[]{LIGHT, LIGHT, DARK, DARK},
                    new float[]{0, 0.45f, 0.55f, 1}, Shader.TileMode.REPEAT);
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            // اللمعة بتعدّي على الشاشة كلها وترتاح شوية، وعند الصفر بتبقى في النص
            float road = W + 2 * WIDE + LEAN * h;
            float x = now.t % (long) (road * 9) / 9f + WIDE + LEAN * h / 2;
            x = x % road - WIDE;
            c.save();
            c.translate(x, 0);
            c.skew(-LEAN, 0);
            c.drawRect(0, 0, WIDE, h, silk);
            c.drawRect(0, 26, WIDE, 118, shine);
            c.restore();
            for (int i = 0; i < SPARKS.length; i += 2) {
                float far = Math.abs(x + WIDE / 2 - LEAN * SPARKS[i + 1] - SPARKS[i]) / 40;
                if (far >= 1) continue;
                float k = ReciteNow.ease(1 - far);
                halo.setAlpha(Math.round(255 * k));
                spark.setAlpha(Math.round(255 * k));
                c.save();
                c.translate(SPARKS[i], SPARKS[i + 1]);
                c.scale(0.4f + 0.6f * k, 0.4f + 0.6f * k);
                c.drawCircle(0, 0, 15, halo);
                c.drawPath(glint, spark);
                c.restore();
            }
        }
    }

    // ---------- ٨: على النيل ----------

    private static final class Nile extends ReciteArt {

        private static final int BANK = 0xFF0A2B38;
        private static final float MOON_X = 84;
        private static final int TWINKLES = 12, SHIMMERS = 15;

        private final Paint star = fill(0xFFFFFFFF), shimmer = fill(0xFFFFF3CF);
        private final Paint ripple = pen(0x29BFE9EA, 1), wake = pen(0xFFFFE3A0, 2.5f);
        private final Paint boat = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Path ripples = new Path(), trail = new Path();
        private final float[] stars = new float[TWINKLES * 3];
        private Sprite hull, sail;
        /** المنظر كله مرسوم حوالين خط المية، وبيصغر على الشاشات القصيرة عشان يفضل تحت الكلام. */
        private float water, k;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float base = h - foot;
            float room = ReciteStyle.of(8).gapFor(h);
            k = room / 172;
            water = base - 110 * k;
            float text = base - room;
            c.drawRect(0, 0, W, water + 1, fill(down(0, water, new float[]{0, 0.6f, 1},
                    0xFF06162A, 0xFF123F57, 0xFF3A7F8A)));
            // نجوم هادية وصغيرة ورا الكلام عشان ماتتلخبطش مع نقط الحروف، والمنوّرة على الأطراف بس
            for (int i = 0; i < 46; i++) {
                float x = noise(i, 5) * W, y = 6 + noise(i, 4) * (text - 6);
                boolean words = y > 26 && Math.abs(x - 180) < (y < top ? 92 : 156);
                star.setAlpha(Math.round(255 * (words ? 0.22f : 0.7f)
                        * (0.45f + 0.55f * noise(i, 6))));
                c.drawCircle(x, y, 0.4f + (words ? 0.3f : 0.7f) * noise(i, 7), star);
            }
            for (int i = 0; i < TWINKLES; i++) {
                boolean high = i < TWINKLES * 2 / 3;
                float in = 6 + noise(i, 9) * (high ? 78 : 14);
                stars[i * 3] = i % 2 == 0 ? in : W - in;
                stars[i * 3 + 1] = high ? 8 + noise(i, 8) * (top - 12)
                        : ReciteNow.mix(top, text, noise(i, 8));
                stars[i * 3 + 2] = 0.8f + 0.7f * noise(i, 10);
            }

            c.save();
            c.translate(0, water);
            moon(c);
            banks(c);
            c.restore();
            river(c, h, base);

            ripples.reset();
            ripples.moveTo(-60, 0);
            for (float x = -60; x < W + 60; x += 60) {
                ripples.rQuadTo(15, -5, 30, 0);
                ripples.rQuadTo(15, 5, 30, 0);
            }
            wake.setStrokeCap(Paint.Cap.ROUND);
            boatPictures();
        }

        private void moon(Canvas c) {
            float y = -34 * k, r = 25 * k;
            c.drawCircle(MOON_X, y, 112 * k, fill(new RadialGradient(MOON_X, y, 112 * k,
                    new int[]{0xA6FFF8E2, 0x6BFFF8E2, 0x26FFF8E2, 0x00FFF8E2},
                    new float[]{0, 0.24f, 0.55f, 1}, Shader.TileMode.CLAMP)));
            c.drawCircle(MOON_X, y, r, fill(new RadialGradient(MOON_X - 7 * k, y - 8 * k, 36 * k,
                    new int[]{0xFFFFFDF2, 0xFFFFF4D6, 0xFFEFD9A4}, new float[]{0, 0.55f, 1},
                    Shader.TileMode.CLAMP)));
            Paint sea = fill(0x1FB08A4A);
            c.drawCircle(MOON_X - 8 * k, y - 5 * k, 6 * k, sea);
            c.drawCircle(MOON_X + 5 * k, y - 11 * k, 4 * k, sea);
            c.drawCircle(MOON_X + 7 * k, y + 5 * k, 7.5f * k, sea);
        }

        /** برّ بعيد فيه جامع وبيوت شبابيكها منوّرة، وقدامه البرّ القريب بالنخل. */
        private void banks(Canvas c) {
            c.save();
            c.scale(1, k);
            c.drawPath(svg("M0 2V-13C40 -20 70 -13 110 -15C160 -18 190 -13 230 -17C280 -22 320 -28"
                    + " 360 -26V2Z"), fill(0xFF1A5262));
            c.restore();
            Paint far = fill(0xFF12404F), lamp = fill(0xFFFFCF7A);
            c.save();
            c.translate(186, -14 * k);
            c.scale(k, k);
            c.drawPath(svg("M-15 4V-9H-11C-12 -17 -5 -20 0 -26C5 -20 12 -17 11 -9H15V4Z"
                    + "M19 4V-27H18V-29H19V-36L21 -41L23 -36V-29H24V-27H23V4Z"
                    + "M-44 4V-5H-34V-9H-24V-3H-15V4ZM24 4V-6H34V-3H44V4Z"), far);
            c.drawPath(svg("M-.5 -25h1v-4h-1z"), far);
            for (float[] w : new float[][]{{-40, -2}, {-31, -5.5f}, {-3, -5}, {2, -5}, {28, -3}}) {
                c.drawRect(w[0], w[1], w[0] + 1.6f, w[1] + 2.4f, lamp);
            }
            c.drawCircle(21, -28, 5, fill(glow(21, -28, 5, 0xB3FFCF7A)));
            c.restore();

            Paint near = fill(BANK);
            c.save();
            c.scale(1, k);
            c.drawPath(svg("M0 2V-8C50 -18 96 -10 150 -9C214 -8 250 -24 300 -22C330 -21 346 -18 360"
                    + " -20V2Z"), near);
            c.restore();
            for (float[] p : new float[][]{{296, -18, 0.95f}, {322, -18, 0.72f}, {272, -16, 0.6f},
                    {346, -16, 0.9f}, {20, -7, 0.5f}, {8, -6, 0.36f}}) {
                c.save();
                c.translate(p[0], p[1] * k);
                c.scale(p[2] * k, p[2] * k);
                c.drawPath(palm(p[0] < 100 ? -1 : 1), near);
                c.restore();
            }
        }

        private static Path palm(int side) {
            Path p = svg("M-2.8 2C-.5 -18 -1.4 -36 -1.4 -50H1.4C1.6 -36 3 -18 2.8 2Z");
            for (int a : new int[]{-112, -84, -56, -28, 0, 28, 56, 84, 112}) {
                double r = Math.toRadians(a * side);
                float x = 27 * sin(r), y = -16 * (float) Math.cos(r) + 9 * Math.abs(sin(r));
                p.moveTo(0, -50);
                p.quadTo(x * 0.55f, -63 + y * 0.6f, x, -50 + y);
                p.quadTo(x * 0.45f, -53 + y * 0.35f, 0, -50);
            }
            dot(p, 0, -51, 2.6f);
            return p;
        }

        private void river(Canvas c, float h, float base) {
            c.drawRect(0, water, W, h, fill(down(water, h, new float[]{0, 0.35f, 1},
                    0xFF2A6A78, 0xFF11404F, 0xFF051A26)));
            // خيال البرّ في المية، ونور القمر مفروش عليها
            c.drawRect(0, water, W, water + 26 * k, fill(down(water, water + 26 * k, null,
                    0xD90A2B38, ReciteArt.fade(BANK, 0))));
            c.save();
            c.translate(MOON_X, water);
            c.scale(1, 2.6f);
            c.clipRect(-60, 0, 60, 60);
            c.drawCircle(0, 0, 44 * k, fill(glow(0, 0, 44 * k, 0x59FFF3CF)));
            c.restore();
            Paint lamp = fill(0x4DFFCF7A);
            for (float x : new float[]{147, 156, 184, 189, 215}) {
                c.drawRoundRect(x - 0.8f, water + 2, x + 0.8f, water + 13 * k, 0.8f, 0.8f, lamp);
            }
            c.drawRect(0, base, W, h, fill(down(base, base + 30, null, 0, 0x33020C14)));
        }

        private void boatPictures() {
            float s = scale * k;
            sail = new Sprite(-34, -96, 34, 2, s);
            Canvas c = sail.canvas;
            Paint wood = pen(0xFF2C1A10, 2.5f);
            wood.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(-3, -2, -1, -66, wood);
            Path cloth = svg("M-24 -9C-9 -38 6 -64 24 -86C27 -56 24 -30 15 -9Z");
            c.drawPath(cloth, fill(new LinearGradient(-14, -40, 26, -28, new int[]{0xFFFFF9E6,
                    0xFFFFF1D0, 0xFFDDBF8A}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP)));
            c.drawPath(svg("M-10 -9C2 -36 12 -58 24 -86M4 -9C12 -34 18 -56 24 -86"),
                    pen(0xFFD9B97E, 1));
            c.drawPath(svg("M-27 -5C-10 -38 6 -64 25 -89"), wood);

            hull = new Sprite(-46, -26, 46, 12, s);
            c = hull.canvas;
            // فانوس صغير على المقدمة
            c.drawCircle(-31, -14, 11, fill(glow(-31, -14, 11, 0xCCFFC864)));
            c.drawLine(-31, -20, -31, -7, pen(0xFF2C1A10, 1.2f));
            c.drawRoundRect(-32.8f, -17, -29.2f, -11.5f, 1.4f, 1.4f, fill(0xFFFFE3A0));
            c.drawPath(svg("M-42 -9C-28 10 24 10 40 -7L35 -4H-32Z"), fill(down(-9, 7, null,
                    0xFF3A2414, 0xFF0A1218)));
            c.drawPath(svg("M-39 -5.500C-25 5 21 5 37 -4.500"), pen(0xFFE2B04A, 1.5f));
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float base = h - foot;
            double t = now.t;
            for (int i = 0; i < TWINKLES; i++) {
                star.setAlpha(Math.round(255 * (0.58f + 0.38f * sin(t / 500 + i * 1.7))));
                c.drawCircle(stars[i * 3], stars[i * 3 + 1], stars[i * 3 + 2], star);
            }
            for (int i = 0; i < SHIMMERS; i++) {
                float w = Math.max(4, (40 - i * 1.4f) * (0.62f + 0.38f * sin(t / 330 + i * 1.9)));
                float x = MOON_X + (5 * sin(t / 500 + i * 2.3) - w / 2) * k;
                float y = water + (5 + i * 7) * k;
                shimmer.setAlpha(Math.round(255 * (0.62f - i * 0.036f)));
                c.drawRoundRect(x, y, x + w * k, y + 2.4f * k, 1.2f, 1.2f, shimmer);
            }
            // الموج: القريب من البرّ متقارب، والقريب مننا أوسع
            float y = -90 * k, step = 22 * k;
            for (int i = 0; y < foot - 6; i++) {
                float drift = (float) (t / (46 + i * 9) % 60);
                ripple.setAlpha(y < 0 ? 41 : 22);
                c.save();
                c.translate(i % 2 == 0 ? -drift : drift - 60, base + y);
                c.drawPath(ripples, ripple);
                c.restore();
                y += step;
                step += 5;
            }

            // المركب هي شريط التقدّم: من اليمين للشمال، والخط الدهبي وراها هو اللي اتقرا
            float x = ReciteNow.mix(320, 40, now.p), deep = base - 78 * k + 1.8f * sin(t / 620);
            trail.rewind();
            trail.moveTo(W + 12, base - 73 * k);
            trail.cubicTo(x + 60 * k, base - 70 * k, x + 50 * k, base - 76 * k,
                    x + 38 * k, base - 75 * k);
            c.drawPath(trail, wake);
            c.save();
            c.translate(x, deep);
            c.rotate(1.6f * sin(t / 780));
            c.scale(k, k);
            float lean = 0.044f * sin(t / 900);
            c.save();
            c.scale(1, -0.5f);
            c.skew(lean, 0);
            boat.setAlpha(56);
            sail.draw(c, boat);
            c.restore();
            boat.setAlpha(255);
            c.save();
            c.skew(lean, 0);
            sail.draw(c, boat);
            c.restore();
            hull.draw(c, boat);
            c.restore();
        }
    }

    // ---------- ٩: الخيّامية ----------

    private static final class Tent extends ReciteArt {

        private static final int RED = 0xFF8B1A26, NAVY = 0xFF17305E, AMBER = 0xFFF0A63A,
                CREAM = 0xFFFFF0D2;
        private static final int[] CLOTH = {CREAM, 0xFF1C8F8B, AMBER, NAVY};
        private static final float ROPE = 88, PITCH = 44;

        private final Sprite[] flags = new Sprite[4];
        private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint band = pen(AMBER, 3), shade = pen(0x59000000, 1.2f);

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float floor = h - foot - 4;
            field(c, h, (top + floor) / 2);
            border(c, floor);
            ceiling(c);
            base(c, h, floor);
            for (int i = 0; i < flags.length; i++) flags[i] = flag(i, scale);
        }

        private static void field(Canvas c, float h, float middle) {
            RadialGradient light = new RadialGradient(0, 0, 100, new int[]{0xFFA92433, 0xFF7A1420},
                    null, Shader.TileMode.CLAMP);
            Matrix wide = new Matrix();
            wide.setScale(2.7f, 0.0075f * h);
            wide.postTranslate(180, middle);
            light.setLocalMatrix(wide);
            c.drawRect(0, 0, W, h, fill(light));
            // خيوط القماش نفسه
            Path weave = new Path();
            for (float y = 88; y < h; y += 2.4f) {
                weave.moveTo(34, y);
                weave.lineTo(326, y);
            }
            c.drawPath(weave, pen(0x0D000000, 0.8f));
            // الوردة الكبيرة قريبة من لون القماش عشان الكلام يفضل واضح
            c.save();
            c.translate(180, middle);
            c.drawPath(petals(0, 0, 16, 34, 136, 0.19f), fill(0x80B4303C));
            c.drawPath(petals(0, 0, 16, 34, 136, 0.19f), stitch(0x26FFF0D2, 0.8f, 3, 3));
            c.drawPath(petals(0, 0, 16, 14, 78, 0.18f), fill(0x807A1420));
            c.drawPath(star(0, 0, 16, 34, 24), fill(0x80B4303C));
            c.drawPath(star(0, 0, 8, 14, 8), fill(0x667A1420));
            c.restore();
        }

        /** شريطين على الجنبين. الوحدات بتتمطّ سنّة عشان تملا الطول بالظبط من غير نص وحدة. */
        private static void border(Canvas c, float floor) {
            float from = 134, to = floor - 5, half = 6.5f;
            c.drawRect(0, ROPE, 34, floor + 2, fill(NAVY));
            c.drawRect(326, ROPE, W, floor + 2, fill(NAVY));
            int n = Math.max(1, Math.round((to - from - 2 * half) / PITCH));
            float pitch = (to - from - 2 * half) / n;
            for (int side = 0; side < 2; side++) {
                float x = side == 0 ? 17 : 343;
                for (int i = 0; i <= n; i++) {
                    c.save();
                    c.translate(x, from + half + i * pitch);
                    c.scale(1, pitch / PITCH);
                    patch(c, svg("M-13 0L0 -6.500L13 0L0 6.500Z"), CLOTH[(i + side) % 3]);
                    if (i < n) {
                        c.translate(0, PITCH / 2);
                        petal(c, CLOTH[(i + side) % 3], CLOTH[(i + side + 1) % 3]);
                    }
                    c.restore();
                }
            }
            for (float x = 34; x <= 326; x += 292) {
                c.drawLine(x, ROPE, x, floor, pen(0x40000000, 5));
                c.drawLine(x, ROPE, x, floor, pen(AMBER, 3));
            }
            Paint seam = stitch(0xB3FFF0D2, 1.2f, 5, 4);
            c.drawLine(38.5f, ROPE, 38.5f, floor - 3, seam);
            c.drawLine(321.5f, ROPE, 321.5f, floor - 3, seam);
        }

        private static void petal(Canvas c, int color, int heart) {
            patch(c, svg("M0 -19C9 -11 13 -7 13 0C13 7 9 11 0 19C-9 11 -13 7 -13 0C-13 -7 -9 -11 0"
                    + " -19Z"), color);
            c.drawPath(svg("M0 -14.500C6.500 -9 9.800 -5 9.800 0C9.800 5 6.500 9 0 14.500C-6.500 9"
                            + " -9.800 5 -9.800 0C-9.800 -5 -6.500 -9 0 -14.500Z"),
                    stitch(color == CREAM ? 0x998B1A26 : 0x99FFF0D2, 0.7f, 2, 1.8f));
            c.drawPath(star(0, 0, 8, 8.5f, 5), fill(RED));
            c.drawCircle(0, 0, 3, fill(heart));
        }

        /** حتة قماش متخيّطة فوق اللي تحتها: ليها ضل بسيط. */
        private static void patch(Canvas c, Path shape, int color) {
            c.save();
            c.translate(0.5f, 1);
            c.drawPath(shape, fill(0x4D000000));
            c.restore();
            c.drawPath(shape, fill(color));
        }

        private static void ceiling(Canvas c) {
            c.drawRect(0, 0, W, ROPE + 2, fill(NAVY));
            Path grain = new Path();
            for (float y = 1; y < ROPE; y += 2.4f) {
                grain.moveTo(0, y);
                grain.lineTo(W, y);
            }
            c.drawPath(grain, pen(0x0FFFFFFF, 0.7f));
            for (int i = 0; i < 9; i++) {
                float x = 20 + i * 40;
                patch(c, star(x, 14, 8, 11, 7), CLOTH[i % 3]);
                c.drawCircle(x, 14, 2.4f, fill(i % 3 == 2 ? RED : NAVY));
                if (i > 0) patch(c, star(x - 20, 14, 4, 4, 2.4f), 0xFFB4303C);
            }
            c.drawLine(0, 28, W, 28, pen(AMBER, 3));
            c.drawLine(0, 32, W, 32, stitch(0x80FFF0D2, 1, 5, 4));
            c.drawLine(0, 84, W, 84, stitch(0x80FFF0D2, 1, 5, 4));
            Path plate = svg("M70 36H290C292 46 302 52 310 58C302 64 292 70 290 80H70C68 70 58 64 50"
                    + " 58C58 52 68 46 70 36Z");
            c.drawPath(plate, pen(AMBER, 3));
            patch(c, plate, CREAM);
            c.drawPath(svg("M75 40.500H285C288 49 296 54 303 58C296 62 288 67 285 75.500H75C72 67 64"
                    + " 62 57 58C64 54 72 49 75 40.500Z"), stitch(RED, 1.2f, 4, 3));
            for (float x = 26; x <= 334; x += 308) {
                patch(c, star(x, 58, 8, 14, 9), AMBER);
                c.drawPath(star(x, 58, 8, 7, 4), fill(CREAM));
                c.drawCircle(x, 58, 1.8f, fill(RED));
            }
        }

        /** القماشة الكحلي ورا المشغّل. */
        private static void base(Canvas c, float h, float floor) {
            c.drawRect(0, floor, W, h, fill(NAVY));
            Path ghosts = new Path();
            for (int row = 0; floor + 34 + row * 34 < h + 17; row++) {
                for (float x = row % 2 * 20; x <= W; x += 40) {
                    star(ghosts, x, floor + 34 + row * 34, 8, 11, 7);
                }
            }
            c.drawPath(ghosts, pen(0x0FFFFFFF, 1));
            c.drawLine(0, floor + 1, W, floor + 1, pen(AMBER, 3));
            c.drawLine(0, floor + 6.5f, W, floor + 6.5f, stitch(0xB3FFF0D2, 1.2f, 5, 4));
        }

        /** علم مثلّث بشرّابة. نقطة الصفر هي مكان تعليقه، فبيتهز حواليها. */
        private static Sprite flag(int i, float scale) {
            int color = CLOTH[i], other = CLOTH[(i + 2) % 4];
            Sprite s = new Sprite(-24, -2, 24, 62, scale);
            Canvas c = s.canvas;
            Path shape = svg("M-20 0H20V16C20 28 8 30 0 40C-8 30 -20 28 -20 16Z");
            for (int k = 3; k > 0; k--) {
                c.save();
                c.translate(0, k * 1.4f);
                c.drawPath(shape, fill(0x1F000000));
                c.restore();
            }
            Paint thread = pen(0xFFD98C1F, 0.9f);
            for (int k = -2; k <= 2; k++) c.drawLine(0, 43, k * 1.5f, 53 - Math.abs(k), thread);
            c.drawPath(shape, fill(color));
            c.drawPath(shape, fill(down(0, 14, null, 0x33000000, 0)));
            c.drawPath(svg("M-16 3V15C-16 24 -6 26 0 34C6 26 16 24 16 15V3"),
                    stitch(other, 1.2f, 3, 2.5f));
            c.drawPath(star(0, 15, 4, 7.5f, 4), fill(other));
            c.drawCircle(0, 43, 2.6f, fill(AMBER));
            c.drawCircle(-0.8f, 42.2f, 0.8f, fill(0xFFFFE3A8));
            return s;
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            for (int i = 0; i < 9; i++) {
                c.save();
                c.translate(20 + i * 40, ROPE);
                c.rotate(3.2f * sin(now.t / 640d + i * 0.7));
                flags[i % 4].draw(c, smooth);
                c.restore();
            }
            // الحبل فوق الأعلام بيخبّي طرفها وهي بتتهز
            c.drawLine(0, ROPE + 1.8f, W, ROPE + 1.8f, shade);
            c.drawLine(0, ROPE, W, ROPE, band);
        }
    }

    // ---------- ١٠: لوح الكُتّاب ----------

    private static final class Board extends ReciteArt {

        private final Paint sun = fill(new LinearGradient(0, 0, 150, 0,
                new int[]{0x00FFF9E0, 0x99FFF9E0, 0x00FFF9E0}, null, Shader.TileMode.CLAMP));
        private final Matrix slant = new Matrix();
        /** الطفل الأبيض اللي بيتكتب عليه. */
        private Path clay;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float base = h - foot, end = base - 10;
            clay = svg("M30 146C30 104 92 98 122 88H238C268 98 330 104 330 146V" + (end - 32)
                    + "C330 " + (end - 20) + " 324 " + (end - 14) + " 312 " + (end - 14) + "H48C36 "
                    + (end - 14) + " 30 " + (end - 20) + " 30 " + (end - 32) + "Z");
            mat(c, h, base);
            wood(c, end);
            wash(c, end);
            // خشبة المشغّل
            c.drawRect(0, base, W, h, fill(down(base, h, null, 0xFF38200C, 0xFF241305)));
            Path veins = new Path();
            for (int i = 0; base + 12 + i * 9 < h; i++) {
                float y = base + 12 + i * 9 + 5 * noise(i, 3);
                veins.moveTo(0, y);
                veins.cubicTo(110, y - 6 + 12 * noise(i, 5), 240, y + 6 - 12 * noise(i, 7), W, y);
            }
            c.drawPath(veins, pen(0x14F6C98A, 1));
            c.drawRect(0, base - 6, W, base, fill(down(base - 6, base, null, 0, 0x73000000)));
            c.drawLine(0, base + 1, W, base + 1, pen(0xFFA87432, 2));
            c.drawLine(0, base + 2.6f, W, base + 2.6f, pen(0x59000000, 1.2f));
        }

        /** حصيرة مضفورة. */
        private static void mat(Canvas c, float h, float base) {
            c.drawRect(0, 0, W, base, fill(0xFF43290F));
            Path across = new Path(), along = new Path();
            for (float y = 0; y < base; y += 24) {
                for (float x = 0; x < W; x += 24) {
                    for (int i = 0; i < 4; i++) {
                        float s = 2 + i * 3;
                        across.moveTo(x, y + s);
                        across.lineTo(x + 12, y + s);
                        across.moveTo(x + 12, y + 12 + s);
                        across.lineTo(x + 24, y + 12 + s);
                        along.moveTo(x + 12 + s, y);
                        along.lineTo(x + 12 + s, y + 12);
                        along.moveTo(x + s, y + 12);
                        along.lineTo(x + s, y + 24);
                    }
                }
            }
            c.drawPath(across, pen(0xFF5C3D1D, 2));
            c.drawPath(along, pen(0xFF4F3417, 2));
            c.drawRect(0, 0, W, base, fill(new RadialGradient(180, base * 0.45f, base * 0.75f,
                    new int[]{0, 0x99120802}, new float[]{0.3f, 1}, Shader.TileMode.CLAMP)));
        }

        private static void wood(Canvas c, float end) {
            Path board = svg("M148 66V26C148 10 212 10 212 26V66C222 84 344 80 344 142V" + (end - 26)
                    + "C344 " + (end - 8) + " 336 " + end + " 318 " + end + "H42C24 " + end + " 16 "
                    + (end - 8) + " 16 " + (end - 26) + "V142C16 80 138 84 148 66Z");
            // الضل من غير blur: كذا طبقة خفيفة كل واحدة أوسع من اللي قبلها
            c.save();
            c.translate(0, 6);
            for (int i = 1; i <= 10; i++) {
                Paint soft = pen(0x0F000000, i * 2.4f);
                soft.setStrokeJoin(Paint.Join.ROUND);
                c.drawPath(board, soft);
            }
            c.restore();
            c.drawPath(board, fill(new LinearGradient(0, 0, W, end, new int[]{0xFFC08A4A,
                    0xFF94602B, 0xFF6E431A}, null, Shader.TileMode.CLAMP)));
            c.save();
            c.clipPath(board);
            Path grain = new Path();
            for (int i = 0; i < 40; i++) {
                float x = 14 + i * 8.6f + 5 * noise(i, 3);
                grain.moveTo(x, 0);
                grain.cubicTo(x - 9 + 18 * noise(i, 5), end * 0.3f, x + 9 - 18 * noise(i, 7),
                        end * 0.7f, x - 4 + 8 * noise(i, 9), end);
            }
            c.drawPath(grain, pen(0x33502B0C, 1.1f));
            c.restore();
            c.drawPath(board, pen(0xFF4A2A0D, 2));
            c.save();
            c.translate(0, 1.6f);
            c.drawPath(svg("M149.500 64V27C149.500 12 210.500 12 210.500 27V64"),
                    pen(0x59F2C88A, 1.4f));
            c.restore();
            // الدوبارة اللي بيتعلّق منها
            c.drawCircle(180, 38, 9, fill(0xFF2A1606));
            c.drawCircle(180, 38, 9, pen(0xFFE0B06A, 2));
            Path string = svg("M180 32C176 13 160 6 150 -6M180 32C184 13 198 6 206 -6");
            c.save();
            c.translate(1.5f, 3);
            c.drawPath(string, pen(0x4D000000, 3));
            c.restore();
            c.drawPath(string, pen(0xFFD8C39A, 3));
            c.drawPath(string, stitch(0xFFA98F5E, 3, 1, 2.5f));
        }

        /** الطفل: وش فاتح عليه أثر الفرشة وسطور باهتة، وحوافه أغمق. */
        private void wash(Canvas c, float end) {
            c.drawPath(clay, fill(down(88, end, null, 0xFFF8EED4, 0xFFEAD8AE)));
            c.save();
            c.clipPath(clay);
            Paint brush = pen(0x0EB98A45, 7);
            brush.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 16; i++) {
                float y = 96 + noise(i, 3) * (end - 110), x = 20 + 90 * noise(i, 5);
                c.drawLine(x, y, x + 120 + 160 * noise(i, 7), y - 3 + 6 * noise(i, 9), brush);
            }
            Path lines = new Path();
            for (int i = 0; 150 + i * 38 < end - 16; i++) {
                float y = 150 + i * 38;
                lines.moveTo(30, y);
                lines.cubicTo(110, y - 6 + 12 * noise(i, 4), 210, y - 8 + 16 * noise(i, 5), 330,
                        y - 5 + 10 * noise(i, 6));
            }
            c.drawPath(lines, pen(0x33A5742F, 1.2f));
            for (int i = 1; i <= 14; i++) c.drawPath(clay, pen(0x0A9A6420, i * 2.4f));
            c.restore();
            c.drawPath(clay, pen(0xFF7A4B1E, 1.8f));
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            // نور شباك بيتحرك على اللوح. التدرّج هو اللي بيتزحلق جوه شكل الطفل، من غير قصّ
            slant.reset();
            slant.setSkew(-0.404f, 0);
            slant.postTranslate(190 + 110 * sin(now.t / 5200d), 0);
            sun.getShader().setLocalMatrix(slant);
            c.drawPath(clay, sun);
        }
    }

    // ---------- ١١: وردة الآيات ----------

    private static final class Rose extends ReciteArt {

        private static final int PETALS = 12;
        /** نص الوردة، والبتلة من فين لفين، والكلمة جوه دايرة نصف قطرها ROOM، ونور البتلة لحد RISE. */
        private static final float MIDDLE = 244, IN = 90, OUT = 152, ROOM = 72, WORD = 56,
                RISE = OUT / 0.93f;
        private static final int PALE = 0xFFFFD9C7, WINE = 0xFF4A1530, INK = 0xFFFDF0EA,
                LIT = 0xFFFFCF9E;

        private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint number = fill(PALE), word = fill(INK), ring = pen(LIT, 1.5f);
        private final Paint halo = fill(glow(0, 0, 58, 0xB3FF9D6E));
        private final Paint aura = fill(glow(0, 0, 80, 0x59FF8F6A));
        /** الكلمة بتتملى من اليمين: نفس التدرّج بيتمطّ على عرضها ويمشي معاها. */
        private final Shader ink = new LinearGradient(0, 0, -1, 0, LIT, INK, Shader.TileMode.CLAMP);
        private final Matrix place = new Matrix();
        private final Rect bounds = new Rect();
        private Sprite empty, full;
        private Path petal;
        /**
         * نور الآية الشغالة وهو طالع من القلب لبرّه: دواير لونها بيغمق ناحية الحد وبتختفي عنده،
         * وبتكبر مع الآية لحد ما تعدّي طرف البتلة.
         */
        private final Paint flood = fill(new RadialGradient(0, 0, RISE, new int[]{0xFFFFE4C4,
                0xFFFFE4C4, 0xFFF9A783, 0xFFEE7A5A, 0x00EE7A5A},
                new float[]{0, 0.56f, 0.79f, 0.93f, 1}, Shader.TileMode.CLAMP));

        /** أرقام البتلات ومقاس الكلمة بيتحسبوا لما الآية أو الكلمة تتغيّر بس. */
        private final String[] labels = new String[PETALS + 1];
        private int labelled = Integer.MIN_VALUE;
        private String fitted;
        private float size, wide, drop;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float k = top / ReciteStyle.of(11).top, middle = MIDDLE * k;
            RadialGradient night = new RadialGradient(0, 0, 100, new int[]{0xFF6E2C5B, 0xFF3A1640,
                    0xFF1B0A24}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
            Matrix wideNight = new Matrix();
            wideNight.setScale(2.7f, 0.0075f * h);
            wideNight.postTranslate(180, middle);
            night.setLocalMatrix(wideNight);
            c.drawRect(0, 0, W, h, fill(night));

            c.save();
            c.translate(180, middle);
            c.scale(k, k);
            for (int i = 0; i < 9; i++) {
                float r = 182 + i * 28;
                c.drawPath(petals(0, 0, 22, r - 26, r, 0.1f),
                        pen(ReciteArt.fade(0x22FFD0BB, 1 - i * 0.09f), 1));
            }
            hub(c);
            c.restore();

            empty = new Sprite(-36, -OUT - 4, 36, -IN + 4, scale * k);
            full = new Sprite(-36, -OUT - 4, 36, -IN + 4, scale * k);
            petal = svg("M0 -90C34 -104 40 -132 0 -152C-40 -132 -34 -104 0 -90Z");
            Path vein = svg("M0 -95C24 -107 28 -129 0 -145C-28 -129 -24 -107 0 -95Z");
            Paint soft = fill(new RadialGradient(0, 0, OUT, new int[]{0x0AFFD0BB, 0x33FFC4B0},
                    new float[]{0.6f, 1}, Shader.TileMode.CLAMP));
            empty.canvas.drawPath(petal, soft);
            empty.canvas.drawPath(petal, pen(0xA6FFBFA5, 1.3f));
            empty.canvas.drawPath(vein, pen(0x26FFBFA5, 0.8f));
            full.canvas.drawPath(petal, fill(new RadialGradient(0, 0, OUT, new int[]{0xFFFFE4C4,
                    0xFFF9A783, 0xFFEE7A5A}, new float[]{0.6f, 0.85f, 1}, Shader.TileMode.CLAMP)));
            full.canvas.drawPath(petal, pen(0xFFFFE0C8, 1.3f));
            full.canvas.drawPath(vein, pen(0x59FFF4E4, 0.9f));

            word.setTypeface(quran);
            word.setTextAlign(Paint.Align.CENTER);
            number.setTypeface(bold);
            number.setTextAlign(Paint.Align.CENTER);
        }

        /** قلب الوردة: دايرة غامقة، وحواليها حبّات، وجواها شمسة باهتة ورا الكلمة. */
        private static void hub(Canvas c) {
            c.drawCircle(0, 0, 88, fill(new RadialGradient(0, 0, 88, new int[]{0xFF3A1740,
                    0xFF2A1030, 0xFF210B28}, new float[]{0, 0.7f, 1}, Shader.TileMode.CLAMP)));
            Paint line = pen(0x12FFD0BB, 1);
            c.drawPath(petals(0, 0, 16, 12, 40, 0.16f), line);
            c.drawPath(petals(0, 0, 16, 30, 62, 0.15f), line);
            c.drawPath(petals(0, 0, 32, 54, 77, 0.07f), line);
            c.drawCircle(0, 0, 88, pen(0xCCFFBFA5, 1.6f));
            Path beads = new Path();
            for (int i = 0; i < 72; i++) {
                double a = Math.PI * i / 36;
                dot(beads, 82.5f * sin(a), 82.5f * (float) Math.cos(a), i % 6 == 0 ? 1.7f : 0.9f);
            }
            c.drawPath(beads, fill(0x80FFC9AE));
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float k = top / ReciteStyle.of(11).top;
            c.save();
            c.translate(180, MIDDLE * k);
            c.scale(k, k);
            wheel(c, now);
            heart(c, now);
            c.restore();
        }

        /**
         * اللي فوق هي الآية الشغالة، والجاية على شمالها، ومع كل آية الوردة بتلفّ بتلة.
         * السورة اللي آياتها على قد الوردة (٨ لـ ١٢) كل آية ليها بتلتها. وغيرها ١٢ بتلة دايمًا،
         * والبتلة اللي تحت بتغيّر رقمها وهي بتبهت وترجع.
         */
        private void wheel(Canvas c, ReciteNow now) {
            boolean closed = now.count >= 8 && now.count <= PETALS;
            int n = closed ? now.count : PETALS;
            float step = 360f / n;
            if (labelled != now.ayah) {
                labelled = now.ayah;
                for (int i = 0; i <= PETALS; i++) {
                    int ayah = now.ayah - 6 + i;
                    labels[i] = digits(closed ? Math.floorMod(ayah - 1, n) + 1 : ayah);
                }
            }
            float turned = now.ayah > 1 ? ReciteNow.ease(now.turn) : 1;
            c.save();
            c.rotate(-step * (1 - turned));
            c.drawCircle(0, -121, 58, halo);
            c.restore();
            for (int o = (1 - n) / 2; o <= n / 2; o++) {
                int at = o;
                float show = 1;
                if (!closed && o == 6 && turned < 1) {
                    show = Math.abs(2 * turned - 1);
                    if (turned < 0.5f) at = -6;
                }
                int ayah = now.ayah + at;
                if (closed) ayah = Math.floorMod(ayah - 1, n) + 1;
                boolean real = ayah >= 1 && ayah <= now.count;
                float angle = -step * (o + 1 - turned);
                c.save();
                c.rotate(angle);
                picture.setAlpha(Math.round(255 * show * (real ? 1 : 0.35f)));
                float dark = 0;
                if (real && at == 0 && now.on) {
                    float grown = ReciteNow.mix(IN / RISE, 1, now.q);
                    place.setScale(grown, grown);
                    flood.getShader().setLocalMatrix(place);
                    c.drawPath(petal, flood);
                    dark = (now.q - 0.48f) * 10;
                }
                empty.draw(c, picture);
                if (real && ayah < now.ayah) {
                    // اللي لسه خالصة بتهدى سنّة عن وهي بتتقري
                    float calm = ayah == now.ayah - 1 ? ReciteNow.mix(1, 0.86f, turned) : 0.86f;
                    picture.setAlpha(Math.round(255 * show * calm));
                    full.draw(c, picture);
                    dark = 1;
                }
                if (real) {
                    String label = labels[at + 6];
                    number.setTextSize(label.length() > 2 ? 16 : 19);
                    number.setColor(ReciteArt.fade(ReciteArt.blend(PALE, WINE, dark), show));
                    c.translate(0, -121);
                    c.rotate(-angle);
                    c.drawText(label, 0, 7, number);
                }
                c.restore();
            }
        }

        private void heart(Canvas c, ReciteNow now) {
            String text = now.hide ? now.name : now.text;
            if (text.isEmpty()) return;
            if (!text.equals(fitted)) fit(text);
            boolean said = now.on && now.word >= 0 && !now.hide;
            float open = said ? ReciteNow.out(now.since / 200) : 1;
            if (said) {
                aura.setAlpha(Math.round(255 * open * now.lit));
                c.drawCircle(0, 0, 80, aura);
                for (int i = 0; i < 2; i++) {
                    float u = ReciteNow.clamp((now.since - i * 320) / 900);
                    ring.setAlpha(Math.round(204 * now.lit * (1 - u)));
                    if (now.since > i * 320 && u < 1) {
                        c.drawCircle(0, 0, ReciteNow.mix(50, 86, ReciteNow.out(u)), ring);
                    }
                }
                float soft = wide * 0.16f;
                place.setScale(soft, 1);
                place.postTranslate(wide / 2 - now.said * (wide + soft) + soft, 0);
                ink.setLocalMatrix(place);
                word.setShader(ink);
            } else {
                word.setShader(null);
            }
            word.setColor(INK);
            word.setAlpha(Math.round(255 * (said ? open * (0.5f + 0.5f * now.lit) : 0.94f)));
            word.setTextSize(size);
            c.save();
            c.scale(0.88f + 0.12f * open, 0.88f + 0.12f * open);
            c.drawText(text, 0, drop, word);
            c.restore();
        }

        /** أكبر حجم أركان الكلمة فيه لسه جوه الدايرة، وحروفها في نصها. */
        private void fit(String text) {
            fitted = text;
            word.setShader(null);
            word.setTextSize(100);
            word.getTextBounds(text, 0, text.length(), bounds);
            float corner = (float) Math.hypot(bounds.width() / 2f, bounds.height() / 2f);
            size = Math.min(WORD, ROOM * 100 / Math.max(1, corner));
            drop = -(bounds.top + bounds.bottom) / 2f * size / 100;
            wide = bounds.width() * size / 100;
        }

        private static String digits(int n) {
            char[] s = String.valueOf(n).toCharArray();
            for (int i = 0; i < s.length; i++) s[i] += '٠' - '0';
            return new String(s);
        }
    }

    // ---------- ١٢: القمريّة ----------

    private static final class Window extends ReciteArt {

        private static final int PANES = 11, LEAD = 0xFFF4EAD4;
        /** نص الوردة، وقد إيه بتصغر عشان إطارها مايلزقش في القوس، ونص عرض البتلة. */
        private static final float MIDDLE = 134, FIT = 0.955f, WIDE = 0.4f;

        private final Path[] glass = new Path[PANES];
        private final Paint[] light = new Paint[PANES], cast = new Paint[PANES];
        private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG);
        private Sprite lead;

        @Override
        void still(Canvas c, float h, float top, float foot) {
            float k = top / ReciteStyle.of(12).top;
            wall(c, h, k);
            c.save();
            c.translate(180, 0);
            c.scale(k, k);
            c.translate(-180, 0);
            frame(c);
            c.translate(180, MIDDLE);
            c.scale(FIT, FIT);
            Path petal = petals(0, 0, 1, 31, 93, WIDE);
            Matrix turn = new Matrix();
            for (int i = 0; i < PANES; i++) {
                boolean heart = i == PANES - 1;
                double a = Math.toRadians(-36 * i);
                float x = heart ? 0 : 60 * sin(a), y = heart ? 0 : -60 * (float) Math.cos(a);
                glass[i] = new Path();
                if (heart) {
                    dot(glass[i], 0, 0, 26);
                } else {
                    turn.setRotate(-36 * i);
                    petal.transform(turn, glass[i]);
                }
                float hue = ReciteStyle.HUES[i];
                light[i] = fill(new RadialGradient(x, y, 40, new int[]{hsl(hue, 0.86f, 0.68f),
                        hsl(hue, 0.78f, 0.54f), hsl(hue, 0.76f, 0.44f)},
                        new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
                int tone = hsl(hue, 0.85f, 0.6f);
                cast[i] = fill(new RadialGradient(0, 0, 36, new int[]{tone, ReciteArt.fade(tone,
                        0.62f), ReciteArt.fade(tone, 0.2f), ReciteArt.fade(tone, 0)},
                        new float[]{0, 0.4f, 0.75f, 1}, Shader.TileMode.CLAMP));
                c.drawPath(glass[i], fill(new RadialGradient(x, y, 40, hsl(hue, 0.3f, 0.32f),
                        hsl(hue, 0.28f, 0.2f), Shader.TileMode.CLAMP)));
            }
            c.restore();
            lead = lead(scale * k * FIT);
        }

        /** حيطة فاتحة بزخرفة هندسية باهتة. */
        private static void wall(Canvas c, float h, float k) {
            RadialGradient day = new RadialGradient(0, 0, 100, new int[]{0xFFFFFDF6, 0xFFEFE4CD},
                    null, Shader.TileMode.CLAMP);
            Matrix wide = new Matrix();
            wide.setScale(3.2f, 0.009f * h);
            wide.postTranslate(180, MIDDLE * k);
            day.setLocalMatrix(wide);
            c.drawRect(0, 0, W, h, fill(day));
            float s = 60;
            Path lines = new Path();
            for (float y = 0; y < h; y += s) {
                for (float x = 0; x < W; x += s) {
                    star(lines, x + s / 2, y + s / 2, 8, s * 0.42f, s * 0.31f);
                    star(lines, x + s / 2, y + s / 2, 8, s * 0.2f, s * 0.14f);
                    star(lines, x, y, 4, s * 0.2f, s * 0.11f);
                    lines.moveTo(x - s * 0.08f, y + s / 2);
                    lines.lineTo(x + s * 0.08f, y + s / 2);
                    lines.moveTo(x + s / 2, y - s * 0.08f);
                    lines.lineTo(x + s / 2, y + s * 0.08f);
                }
            }
            c.drawPath(lines, pen(0x189A7B4C, 1));
        }

        private static void frame(Canvas c) {
            Path out = svg("M62 246V126C62 50 140 40 180 6C220 40 298 50 298 126V246Z");
            Path in = svg("M72 238V128C72 60 144 50 180 20C216 50 288 60 288 128V238Z");
            c.save();
            c.translate(0, 2);
            for (int i = 1; i <= 9; i++) c.drawPath(out, pen(0x086B4A1E, i * 1.7f));
            c.restore();
            c.drawPath(out, fill(new LinearGradient(62, 0, 298, 246, 0xFFF1E6CD, 0xFFDCCBA6,
                    Shader.TileMode.CLAMP)));
            c.drawPath(out, pen(0xFFC9B48A, 1.5f));
            Paint beads = pen(0x8CB79A62, 1.8f);
            beads.setStrokeCap(Paint.Cap.ROUND);
            beads.setPathEffect(new DashPathEffect(new float[]{0.1f, 5}, 0));
            c.drawPath(svg("M67 242V127C67 55 142 45 180 13C218 45 293 55 293 127V242Z"), beads);
            c.drawPath(in, fill(down(20, 238, null, 0xFF2B2E39, 0xFF1D2028)));
            // زجاج الأركان
            Paint line = pen(LEAD, 2.5f);
            line.setStrokeJoin(Paint.Join.ROUND);
            Path corners = svg("M77 235V178C82 202 96 220 116 232L112 235Z"
                    + "M283 235V178C278 202 264 220 244 232L248 235Z");
            c.drawPath(corners, fill(down(178, 235, null, 0xFF4E8A96, 0xFF2C5561)));
            c.drawPath(corners, line);
            Path crown = star(180, 31, 4, 6, 3);
            c.drawPath(crown, fill(0xFFC98F3A));
            c.drawPath(in, pen(0xFFFFFAF0, 3));
        }

        /** الجص اللي بين الزجاج ولمعته: صورة واحدة بتتحط فوق الألوان المنوّرة. */
        private static Sprite lead(float scale) {
            Sprite s = new Sprite(-103, -103, 103, 103, scale);
            Canvas c = s.canvas;
            Paint line = pen(LEAD, 3.5f), edge = pen(0x40000000, 5.5f);
            line.setStrokeJoin(Paint.Join.ROUND);
            Path petal = petals(0, 0, 1, 31, 93, WIDE);
            Path gleam = svg("M-12.500 -55C-16 -66 -10 -77 -3 -83C-7 -74 -10.500 -66 -9 -56Z");
            Paint white = fill(0x40FFFFFF), amber = fill(0xFFD59A3E);
            c.drawCircle(0, 0, 99, line);
            for (int i = 0; i < 10; i++) {
                c.save();
                c.rotate(36 * i);
                c.drawPath(petal, edge);
                c.drawPath(gleam, white);
                c.restore();
            }
            c.drawCircle(0, 0, 26, edge);
            c.drawPath(svg("M-16 -6C-14 -14 -8 -18 0 -19C-7 -15 -11 -11 -12 -5Z"), white);
            for (int i = 0; i < 10; i++) {
                c.save();
                c.rotate(36 * i);
                c.drawPath(petal, line);
                c.rotate(18);
                c.drawCircle(0, -86, 6, amber);
                c.drawCircle(0, -86, 6, pen(LEAD, 2));
                c.restore();
            }
            c.drawCircle(0, 0, 26, line);
            return s;
        }

        @Override
        void live(Canvas c, float h, float top, float foot, ReciteNow now) {
            float k = top / ReciteStyle.of(12).top, room = h - foot - top;
            // الألوان نازلة على الحيطة ورا الكلام، خفيفة عشان الحبر يفضل واضح
            c.save();
            c.translate(180 + 26 * sin(now.t / 6000d), top + room / 2);
            c.skew(-0.25f, 0);
            c.scale(1.5f, Math.min(1.3f, room / 200));
            for (int i = 0; i < PANES; i++) {
                float o = lit(now, i);
                if (o <= 0) continue;
                cast[i].setAlpha(Math.round(255 * o * (now.on ? 0.3f : 0.18f)));
                c.save();
                c.rotate(-36 * i);
                if (i < PANES - 1) c.translate(0, -60);
                c.scale(0.95f, 1.15f);
                c.drawCircle(0, 0, 36, cast[i]);
                c.restore();
            }
            c.restore();

            c.save();
            c.translate(180, MIDDLE * k);
            c.scale(k * FIT, k * FIT);
            int current = now.on ? (int) (now.p * PANES) : -1;
            for (int i = 0; i < PANES; i++) {
                float o = lit(now, i);
                if (o <= 0) continue;
                float beat = i == current ? 0.92f + 0.08f * sin(now.t / 300d) : 0.86f;
                light[i].setAlpha(Math.round(255 * o * beat));
                c.drawPath(glass[i], light[i]);
            }
            lead.draw(c, picture);
            c.restore();
        }

        /** كل حتة بتنوّر أول ما نصيبها من السورة يبدأ. من غير تلاوة الشباك كله منوّر بهدوء. */
        private static float lit(ReciteNow now, int i) {
            return now.on ? ReciteNow.out((now.p * PANES - i) * 8) : 0.88f;
        }
    }
}
