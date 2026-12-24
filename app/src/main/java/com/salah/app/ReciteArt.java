package com.salah.app;

import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Typeface;

/**
 * أساس رسم خلفيات شاشة التلاوة. الـ canvas متكبّر جاهز: عرض الشاشة = ٣٦٠ وحدة وطولها h.
 * كل شكل ليه رسّام: still بيترسم مرة واحدة ويتحفظ صورة، وlive بيترسم فوقها مع كل حركة.
 */
abstract class ReciteArt {

    static final float W = 360;

    /** كام بكسل في الوحدة، للي بيحفظ جزء من رسمته صورة. بيتحط قبل still. */
    float scale = 3;
    /** خط المصحف وخط العناوين، للوردة (الكلمة وأرقام الآيات). ممكن يبقوا null. */
    Typeface quran, bold;

    /**
     * الجزء الثابت.
     *
     * @param top  الكلام بيبدأ عند الارتفاع ده
     * @param foot طول المشغّل من تحت: اللي مرسوم وراه بيبدأ من h − foot
     */
    abstract void still(Canvas c, float h, float top, float foot);

    /** الجزء اللي بيتحرك. بيتنادى كل رسمة، فمن غير Path أو Shader جديدة. */
    void live(Canvas c, float h, float top, float foot, ReciteNow now) {
    }

    static ReciteArt of(int id) {
        return id <= 6 ? ReciteArtA.of(id) : ReciteArtB.of(id);
    }

    // ---------- أدوات مشتركة ----------

    /** نجمة بعدد n رؤوس. */
    static Path star(float cx, float cy, int n, float outer, float inner) {
        Path p = new Path();
        star(p, cx, cy, n, outer, inner);
        return p;
    }

    static void star(Path p, float cx, float cy, int n, float outer, float inner) {
        for (int i = 0; i < n * 2; i++) {
            double a = Math.PI * i / n;
            float r = i % 2 == 0 ? outer : inner;
            float x = cx + r * (float) Math.sin(a), y = cy - r * (float) Math.cos(a);
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
    }

    /** دايرة بتلات (الشمسة اللي في أول المصاحف): n بتلة من نصف قطر r0 لـ r1، ونص عرضها wide بالراديان. */
    static Path petals(float cx, float cy, int n, float r0, float r1, float wide) {
        Path p = new Path();
        float a1 = r0 + (r1 - r0) * 0.45f, a2 = r0 + (r1 - r0) * 0.7f;
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            p.moveTo(px(cx, r0, a), py(cy, r0, a));
            p.cubicTo(px(cx, a1, a + wide), py(cy, a1, a + wide),
                    px(cx, a2, a + wide), py(cy, a2, a + wide), px(cx, r1, a), py(cy, r1, a));
            p.cubicTo(px(cx, a2, a - wide), py(cy, a2, a - wide),
                    px(cx, a1, a - wide), py(cy, a1, a - wide), px(cx, r0, a), py(cy, r0, a));
        }
        return p;
    }

    private static float px(float cx, float r, double a) {
        return cx + r * (float) Math.sin(a);
    }

    private static float py(float cy, float r, double a) {
        return cy - r * (float) Math.cos(a);
    }

    /** أرقام ثابتة بين ٠ و١ لمكان النجوم والحبيبات (نفس الأرقام كل مرة). */
    static float noise(int i, int k) {
        double x = Math.sin((i + 1) * k * 12.9898) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    /** نفس اللون بشفافية تانية (من ٠ لـ ١ من شفافيته الأصلية). */
    static int fade(int color, float alpha) {
        return Math.round((color >>> 24) * ReciteNow.clamp(alpha)) << 24 | color & 0xFFFFFF;
    }

    /** خلط لونين. */
    static int blend(int a, int b, float p) {
        int out = 0;
        for (int s = 0; s <= 24; s += 8) {
            out |= Math.round(ReciteNow.mix(a >>> s & 255, b >>> s & 255, ReciteNow.clamp(p))) << s;
        }
        return out;
    }

    /** لون من درجة وتشبّع وإضاءة (زي hsl في الصفحة): h من ٣٦٠، والباقي من ٠ لـ ١. */
    static int hsl(float h, float s, float l) {
        float k = s * Math.min(l, 1 - l);
        return 0xFF000000 | tone(h, k, l, 0) << 16 | tone(h, k, l, 8) << 8 | tone(h, k, l, 4);
    }

    private static int tone(float h, float a, float l, int n) {
        float k = (n + h / 30) % 12;
        return Math.round(255 * (l - a * Math.max(-1, Math.min(Math.min(k - 3, 9 - k), 1))));
    }

    /**
     * يحوّل مسار مكتوب بطريقة SVG لـ Path (M L H V C Q T Z كبيرة وصغيرة، من غير A).
     * بيتنادى وقت تجهيز الرسم بس، مش مع كل حركة.
     */
    static Path svg(String d) {
        return svg(d, 0, 0);
    }

    static Path svg(String d, float dx, float dy) {
        Path p = new Path();
        int i = 0, n = d.length();
        char cmd = 'M';
        float x = dx, y = dy, sx = dx, sy = dy, qx = dx, qy = dy;
        float[] a = new float[6];
        while (true) {
            while (i < n && (d.charAt(i) == ' ' || d.charAt(i) == ',')) i++;
            if (i >= n) return p;
            if (Character.isLetter(d.charAt(i))) cmd = d.charAt(i++);
            char up = Character.toUpperCase(cmd);
            if (up == 'Z') {
                p.close();
                x = qx = sx;
                y = qy = sy;
                continue;
            }
            int need = up == 'C' ? 6 : up == 'Q' ? 4 : up == 'H' || up == 'V' ? 1 : 2;
            for (int k = 0; k < need; k++) {
                while (i < n && (d.charAt(i) == ' ' || d.charAt(i) == ',')) i++;
                int from = i;
                boolean dot = false;
                while (i < n) {
                    char ch = d.charAt(i);
                    if (ch == '-' ? i > from : ch == '.' ? dot : ch < '0' || ch > '9') break;
                    dot |= ch == '.';
                    i++;
                }
                a[k] = Float.parseFloat(d.substring(from, i));
            }
            // المسارات الصغيرة (نسبية) بتتحسب من آخر نقطة، والكبيرة من أول الرسم
            float ox = up == cmd ? dx : x, oy = up == cmd ? dy : y;
            switch (up) {
                case 'M':
                    x = sx = ox + a[0];
                    y = sy = oy + a[1];
                    p.moveTo(x, y);
                    cmd = up == cmd ? 'L' : 'l';
                    break;
                case 'L':
                    x = ox + a[0];
                    y = oy + a[1];
                    p.lineTo(x, y);
                    break;
                case 'H':
                    x = ox + a[0];
                    p.lineTo(x, y);
                    break;
                case 'V':
                    y = oy + a[0];
                    p.lineTo(x, y);
                    break;
                case 'C':
                    p.cubicTo(ox + a[0], oy + a[1], ox + a[2], oy + a[3], ox + a[4], oy + a[5]);
                    x = ox + a[4];
                    y = oy + a[5];
                    break;
                case 'Q':
                    qx = ox + a[0];
                    qy = oy + a[1];
                    x = ox + a[2];
                    y = oy + a[3];
                    p.quadTo(qx, qy, x, y);
                    continue;
                case 'T':
                    qx = 2 * x - qx;
                    qy = 2 * y - qy;
                    x = ox + a[0];
                    y = oy + a[1];
                    p.quadTo(qx, qy, x, y);
                    continue;
                default:
                    throw new IllegalArgumentException(d);
            }
            qx = x;
            qy = y;
        }
    }
}
