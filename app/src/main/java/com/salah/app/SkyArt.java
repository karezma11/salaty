package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * «السما الحيّة»: سما الرئيسية على حسب وقت المستخدم. الكلام على اليمين وفوق، فالسما هناك غامقة
 * دايمًا، والنور والشمس والقمر والنجوم في الشباك اللي على الشمال فوق المآذن.
 */
final class SkyArt {

    /** الأساس على ارتفاع الرأس: فوق، وعند النص، وعند الأفق. */
    private static final float[] BASE = {0f, 0.5f, 0.92f};
    /** النور بيقلّ كده كل ما بعدنا عن نصه (المسافة من ٠ لـ ١، والقوة). */
    private static final float[] AWAY = {0f, 0.35f, 0.72f, 1f};
    private static final float[] POWER = {1f, 0.74f, 0.15f, 0f};
    /** نور الشمس والقمر حواليهم على طول، من غير نور الأفق. */
    private static final float SUN_HALO = 0.5f, MOON_HALO = 0.3f;

    private static final int SUN = 0xFFFFE9B0, MOON = 0xFFF7E8B8, WINDOW = 0xFFFFCF6B;
    private static final int NEAR = 0xFF04150F, FAR = 0xFF0A2420;

    /**
     * ألوان كل وقت: {فوق، نص، تحت، نور الأفق، قوته ٪}. التلاتة الأولانيين غامقين كفاية عشان
     * الكلام الأبيض والأخضر الفاتح يتقري عليهم (SkyArtTest بيقيسهم على اليوم كله).
     */
    private static final int[][] LOOK = {
            {0xFF060F24, 0xFF0B1A38, 0xFF14284D, 0xFF35518F, 45},   // الليل
            {0xFF0A1838, 0xFF1A2856, 0xFF2D386C, 0xFF7D74B4, 60},   // أول الفجر
            {0xFF10244F, 0xFF2D3569, 0xFF573D6B, 0xFFEB8F7C, 82},   // الفجر بيبان
            {0xFF153D6B, 0xFF3B4874, 0xFF74485B, 0xFFFFB868, 96},   // الشروق
            {0xFF0E4A78, 0xFF195A7E, 0xFF215F74, 0xFFBFE4E6, 78},   // الضحى
            {0xFF0A4774, 0xFF0F5878, 0xFF156274, 0xFFA6DFE4, 78},   // الضهر
            {0xFF12466F, 0xFF29557A, 0xFF4A5868, 0xFFFBE3C8, 82},   // العصر
            {0xFF1C3C68, 0xFF474869, 0xFF774B42, 0xFFFFC468, 94},   // قبل المغرب
            {0xFF1A285A, 0xFF55325C, 0xFF87402F, 0xFFFF9A48, 98},   // المغرب
            {0xFF121D47, 0xFF332857, 0xFF572F52, 0xFFDC6A78, 76},   // الشفق
            {0xFF091430, 0xFF112046, 0xFF1C2E55, 0xFF5A5C9E, 52},   // العشا
    };
    private static final int NIGHT = 0, DAWN = 1, ROSE = 2, SUNRISE = 3, MORNING = 4, NOON = 5,
            AFTERNOON = 6, GOLDEN = 7, SUNSET = 8, DUSK = 9, EVENING = 10;

    private SkyArt() {
    }

    // ---------- الحساب ----------

    /** السما في لحظة معيّنة. الشمس والقمر: across من ٠ (الشرق، شمال) لـ ١، وup ارتفاعهم من ٠ لـ ١. */
    static final class State {
        int top, mid, low, glow;
        float glowPower;
        /** ٠ بالنهار و١ بالليل: النجوم وشبابيك المآذن. */
        float night;
        boolean sun, moon;
        float sunAcross, sunUp, moonAcross, moonUp;
        /** القمر بيبان بعد الغروب على طول، قبل النجوم. */
        float moonPower;
        /** عمر القمر بالأيام: ٠ محاق و١٤٫٨ بدر. */
        float moonAge;
    }

    /** فرق ساعتين على دايرة اليوم، من -١٢ لـ ١٢. */
    private static double gap(double from, double to) {
        double d = (to - from) % 24.0;
        return d < -12 ? d + 24 : d >= 12 ? d - 24 : d;
    }

    /** ارتفاع الشمس بالدرجات، والساعة محسوبة من الضهر. */
    static double altitude(double lat, double declination, double fromNoon) {
        double f = Math.toRadians(lat), d = Math.toRadians(declination);
        return Math.toDegrees(Math.asin(Math.sin(f) * Math.sin(d)
                + Math.cos(f) * Math.cos(d) * Math.cos(Math.toRadians(15 * fromNoon))));
    }

    /**
     * @param now  الساعة بالكسور، وt المواقيت الستة من PrayerTimes
     * @param lat  خط العرض، وdeclination ميل الشمس النهارده (PrayerTimes.sunPosition)
     * @param hijriDay يوم الشهر الهجري عند المستخدم، عشان شكل القمر
     */
    static State at(double now, double[] t, double lat, double declination, int hijriDay) {
        double noon = t[PrayerTimes.DHUHR], n = gap(noon, now);
        double fajr = gap(noon, t[PrayerTimes.FAJR]), rise = gap(noon, t[PrayerTimes.SUNRISE]);
        double asr = gap(noon, t[PrayerTimes.ASR]), set = gap(noon, t[PrayerTimes.MAGHRIB]);
        double isha = gap(noon, t[PrayerTimes.ISHA]);
        // المستخدم ممكن يعدّل المواقيت بإيده، أو البلد يبقى نهارها أطول من اللي نتوقعه
        rise = Math.min(-0.5, rise);
        fajr = Math.min(rise - 0.2, fajr);
        set = Math.max(0.5, set);
        asr = Math.max(0.2, Math.min(set - 0.2, asr));
        // العشا ممكن تبقى بعد نص الليل في الصيف في الشمال
        isha = isha < set ? Math.max(set + 0.2, isha + (isha < 0 ? 24 : 0)) : Math.max(set + 0.2, isha);

        double[] when = {fajr - 0.6, fajr, fajr + 0.55 * (rise - fajr), rise,
                rise + Math.min(1.3, -rise * 0.4), 0, asr, set - Math.min(0.7, (set - asr) * 0.5), set,
                set + 0.45 * (isha - set), isha, isha + 0.6};
        int[] look = {NIGHT, DAWN, ROSE, SUNRISE, MORNING, NOON, AFTERNOON, GOLDEN, SUNSET, DUSK,
                EVENING, NIGHT};
        // بعد نص الليل بنعدّ من امبارح: السما ممكن لسه في عشا طويلة
        double at = n < when[0] && n + 24 < when[11] ? n + 24 : n;
        int i = 0;
        while (i < when.length && when[i] <= at) i++;
        int[] a = LOOK[look[Math.max(0, i - 1)]], b = LOOK[look[i % when.length]];
        float f = i == 0 || i == when.length ? 0
                : (float) ((at - when[i - 1]) / (when[i] - when[i - 1]));

        State s = new State();
        s.top = mix(a[0], b[0], f);
        s.mid = mix(a[1], b[1], f);
        s.low = mix(a[2], b[2], f);
        s.glow = mix(a[3], b[3], f);
        s.glowPower = (a[4] + (b[4] - a[4]) * f) / 100f;
        s.night = at <= fajr || at >= isha ? 1
                : at < rise ? clamp((float) (1 - (at - fajr) / (0.6 * (rise - fajr))))
                : at < set ? 0 : clamp((float) (((at - set) / (isha - set) - 0.35) / 0.65));

        double up = altitude(lat, declination, n);
        s.sun = n > rise - 0.6 && n < set + 0.6 && up > -7;
        s.sunAcross = clamp((float) (n < 0 ? 0.5 - 0.5 * n / rise : 0.5 + 0.5 * n / set));
        s.sunUp = (float) Math.sin(Math.toRadians(up));
        // القمر بيتأخر عن الشمس كل يوم من عمره ٤٩ دقيقة تقريبًا، وبيفضل فوق ١٢ ساعة ونص
        s.moonAge = moonAge(hijriDay, now);
        double moon = gap(s.moonAge * 24 / SYNODIC, n) / 12.4 + 0.5;
        s.moonPower = at < 0 ? clamp((float) ((rise - at) / (0.35 * (rise - fajr))))
                : clamp((float) ((at - set) / (0.35 * (isha - set))));
        s.moon = moonShows(hijriDay) && moon > 0 && moon < 1 && s.moonPower > 0;
        s.moonAcross = (float) moon;
        s.moonUp = (float) Math.sin(Math.PI * moon);
        return s;
    }

    private static final double SYNODIC = 29.53;

    /** عمر القمر من يوم الشهر: ليلة ١٤ آخر الليل بدر، وليلة أول الشهر هلال عمره يوم. */
    static float moonAge(int hijriDay, double now) {
        double age = hijriDay + 0.4 + (now - 12) / 24;
        return (float) (((age % SYNODIC) + SYNODIC) % SYNODIC);
    }

    /** آخر الشهر وأول يوم القمر مابيتشافش، فمابنرسموش. */
    static boolean moonShows(int hijriDay) {
        return hijriDay >= 2 && hijriDay <= 28;
    }

    /** الجزء المنوّر من ٠ لـ ١. */
    static double moonLit(double age) {
        return (1 - Math.cos(2 * Math.PI * age / SYNODIC)) / 2;
    }

    // ---------- الأماكن ----------

    /** أماكن كل حاجة على مقاس الرأس. headerBottom آخر صف المدينة، وtextLeft أول الكلام من الشمال. */
    static final class Place {
        final float w, h, u, headerBottom, textLeft, horizon, radius;
        final float glowX, glowY, glowW, glowH, halo;

        Place(float w, float h, float headerBottom, float textLeft) {
            this.w = w;
            this.h = h;
            u = Math.min(h / 250f, w / 360f);
            this.headerBottom = headerBottom;
            this.textLeft = Math.max(44 * u, Math.min(w * 0.46f, textLeft));
            horizon = h - 52 * u;
            radius = Math.min(13 * u, this.textLeft * 0.2f);
            halo = radius * 2.5f;
            glowX = this.textLeft * 0.46f;
            glowY = horizon + 6 * u;
            glowW = this.textLeft * 0.68f;
            // الشباك الضيق (خط كبير) نوره يفضل عند الأفق، مش عمود طالع
            glowH = Math.max(30 * u, Math.min(glowW * 1.5f, (glowY - headerBottom) * 1.02f));
        }

        /** الشمس والقمر بيمشوا جوه الشباك بس، ونورهم بيخلص قبل ما الكلام يبدأ. */
        float x(float across) {
            float from = radius + 7 * u, to = Math.max(from, textLeft - halo);
            return from + (to - from) * across;
        }

        float y(float up) {
            // تحت الأفق بينزل أسرع عشان يستخبى ورا البيوت
            if (up < 0) return horizon - up * 330 * u;
            float peak = Math.min(horizon - radius, headerBottom + radius + 9 * u);
            return horizon + (peak - horizon) * up;
        }
    }

    /** قوة النور على مسافة من ٠ لـ ١. */
    static float falloff(double d) {
        if (d >= 1) return 0;
        int i = 1;
        while (AWAY[i] < d) i++;
        float f = (float) ((d - AWAY[i - 1]) / (AWAY[i] - AWAY[i - 1]));
        return POWER[i - 1] + (POWER[i] - POWER[i - 1]) * f;
    }

    /** لون السما في نقطة (من غير المباني)، بنفس حساب الرسم: للاختبار. */
    static int colorAt(State s, Place g, float x, float y) {
        float v = y / g.h;
        int c = v < BASE[1] ? mix(s.top, s.mid, clamp(v / BASE[1]))
                : mix(s.mid, s.low, clamp((v - BASE[1]) / (BASE[2] - BASE[1])));
        c = mix(c, s.glow, s.glowPower
                * falloff(Math.hypot((x - g.glowX) / g.glowW, (y - g.glowY) / g.glowH)));
        if (s.sun) {
            c = mix(c, SUN, SUN_HALO * falloff(Math.hypot(x - g.x(s.sunAcross), y - g.y(s.sunUp))
                    / g.halo));
        }
        if (s.moon) {
            c = mix(c, MOON, moonHalo(s) * falloff(Math.hypot(x - g.x(s.moonAcross),
                    y - g.y(s.moonUp)) / g.halo));
        }
        return c;
    }

    /** البدر نوره حواليه أقوى من الهلال. */
    private static float moonHalo(State s) {
        return MOON_HALO * s.moonPower * (0.25f + 0.75f * (float) moonLit(s.moonAge));
    }

    static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    static int mix(int a, int b, float t) {
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) {
            int x = a >> s & 255, y = b >> s & 255;
            r = r << 8 | Math.round(x + (y - x) * t);
        }
        return r;
    }

    private static int fade(int color, float alpha) {
        return color & 0xFFFFFF | Math.round(255 * clamp(alpha)) << 24;
    }

    // ---------- الرسم ----------

    /** كل اللي بيتجهّز مرة في الدقيقة، عشان الرسم نفسه مايعملش حاجة جديدة. */
    static final class Scene {
        final Place at;
        final State sky;
        private final Shader base, glow, sunHalo, moonHalo;
        private final Path far, near, windows, moon, clouds;
        /** كل نجمة: x، y، نص القطر، الشفافية. */
        private final float[] stars;
        private final int nearColor, farColor, cloudColor;

        Scene(Place at, State sky) {
            this.at = at;
            this.sky = sky;
            base = new LinearGradient(0, 0, 0, at.h, new int[]{sky.top, sky.mid, sky.low}, BASE,
                    Shader.TileMode.CLAMP);
            glow = light(sky.glow, sky.glowPower);
            sunHalo = light(SUN, SUN_HALO);
            moonHalo = light(MOON, moonHalo(sky));
            far = farRoofs(at);
            near = new Path();
            windows = new Path();
            mosque(at, near, windows);
            moon = moonPath(sky.moonAge);
            clouds = clouds(at);
            stars = stars(at, sky);
            nearColor = mix(sky.low, NEAR, 0.86f);
            cloudColor = fade(mix(sky.glow, 0xFFFFFFFF, 0.4f), 0.3f * (1 - sky.night));
            farColor = mix(mix(sky.low, sky.glow, 0.12f * (1 - sky.night)), FAR, 0.6f);
        }

        /** نور دايرة نص قطرها ١؛ المكان والحجم من الـ canvas. */
        private static Shader light(int color, float power) {
            int[] c = new int[AWAY.length];
            for (int i = 0; i < c.length; i++) c[i] = fade(color, power * POWER[i]);
            return new RadialGradient(0, 0, 1, c, AWAY, Shader.TileMode.CLAMP);
        }
    }

    /** @param twinkle الوقت بالثواني للنجوم اللي بتلمع، أو أقل من ٠ = سما ساكنة */
    static void paint(Canvas cv, Paint p, Scene s, float twinkle) {
        Place g = s.at;
        State k = s.sky;
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
        p.setShader(s.base);
        cv.drawRect(0, 0, g.w, g.h, p);
        light(cv, p, s.glow, g.glowX, g.glowY, g.glowW, g.glowH);
        p.setShader(null);

        if (k.night > 0.02f) {
            p.setColor(0xFFFFFFFF);
            for (int i = 0; i < s.stars.length; i += 4) {
                float a = s.stars[i + 3];
                // نجمة من كل تلاتة بتلمع، كل واحدة على مزاجها
                if (twinkle >= 0 && i % 12 == 0) {
                    a *= 0.62f + 0.38f * (float) Math.sin(twinkle * (1.1 + i % 28 * 0.05) + i);
                }
                p.setAlpha(Math.round(255 * a * k.night));
                cv.drawCircle(s.stars[i], s.stars[i + 1], s.stars[i + 2], p);
            }
            p.setAlpha(255);
        }
        if (k.moon) moon(cv, p, s);
        if (k.sun) {
            float x = g.x(k.sunAcross), y = g.y(k.sunUp);
            light(cv, p, s.sunHalo, x, y, g.halo, g.halo);
            p.setShader(null);
            // دهبي وهي قريبة من الأفق، وفاتحة وهي عالية
            float up = clamp(k.sunUp * 3);
            p.setColor(mix(0xFFFFB95A, 0xFFFFE7A8, up));
            cv.drawCircle(x, y, g.radius, p);
            p.setColor(mix(0xFFFFDC9A, 0xFFFFF6DC, up));
            cv.drawCircle(x, y, g.radius * 0.82f, p);
        }
        if (k.night < 0.98f) {
            p.setColor(s.cloudColor);
            cv.drawPath(s.clouds, p);
        }

        p.setColor(s.farColor);
        cv.drawPath(s.far, p);
        p.setColor(s.nearColor);
        cv.drawPath(s.near, p);
        if (k.night > 0.02f) {
            p.setColor(WINDOW);
            p.setAlpha(Math.round(235 * k.night));
            cv.drawPath(s.windows, p);
            p.setAlpha(255);
        }
    }

    private static void light(Canvas cv, Paint p, Shader shader, float x, float y, float rx, float ry) {
        cv.save();
        cv.translate(x, y);
        cv.scale(rx, ry);
        p.setShader(shader);
        cv.drawCircle(0, 0, 1, p);
        cv.restore();
    }

    private static void moon(Canvas cv, Paint p, Scene s) {
        Place g = s.at;
        float x = g.x(s.sky.moonAcross), y = g.y(s.sky.moonUp), r = g.radius * 0.92f;
        light(cv, p, s.moonHalo, x, y, g.halo, g.halo);
        p.setShader(null);
        cv.save();
        cv.translate(x, y);
        // الجزء المنوّر بيبص ناحية الشمس: بيميل لتحت كل ما القمر قرّب من الأفق
        cv.rotate((s.sky.moonAcross - 0.5f) * 84);
        cv.scale(r, r);
        // باقي القرص باين خفيف، زي الهلال الحقيقي
        p.setColor(0xFFC9D6F2);
        p.setAlpha(Math.round(16 * s.sky.night));
        cv.drawCircle(0, 0, 1, p);
        p.setColor(MOON);
        p.setAlpha(Math.round(255 * s.sky.moonPower));
        cv.drawPath(s.moon, p);
        p.setAlpha(255);
        cv.restore();
    }

    /** الجزء المنوّر على دايرة نص قطرها ١: منوّر من اليمين والشهر بيكبر، ومن الشمال وهو بيصغر. */
    private static Path moonPath(float age) {
        double phase = 2 * Math.PI * age / SYNODIC;
        boolean growing = phase < Math.PI;
        // عرض الحد بين النور والضلمة: ١ هلال رفيع، ٠ نص قمر، -١ بدر
        float edge = (float) Math.cos(phase);
        Path m = new Path();
        m.moveTo(0, -1);
        m.arcTo(new RectF(-1, -1, 1, 1), -90, growing ? 180 : -180, false);
        float side = growing ? edge : -edge, c = 0.5523f;
        m.cubicTo(side * c, 1, side, c, side, 0);
        m.cubicTo(side, -c, side * c, -1, 0, -1);
        m.close();
        return m;
    }

    /** نجوم في الشريط اللي فوق وفي الشباك بس: ورا الكلام بتبان زي نقط الحروف. */
    private static float[] stars(Place g, State s) {
        int n = 46, k = 0;
        float[] out = new float[n * 4];
        float mx = g.x(s.moonAcross), my = g.y(s.moonUp);
        for (int i = 0; i < n; i++) {
            float a = (i * 0.618034f + 0.1f) % 1f, b = (i * 0.7548777f + 0.35f) % 1f, x, y;
            if (i % 3 == 0) {
                x = 6 * g.u + a * (g.w - 12 * g.u);
                y = 3 * g.u + b * 13 * g.u;
            } else {
                x = 4 * g.u + a * (g.textLeft - 14 * g.u);
                y = g.headerBottom + 4 * g.u + b * (g.horizon - 34 * g.u - g.headerBottom);
            }
            if (s.moon && Math.hypot(x - mx, y - my) < g.radius * 1.7f) continue;
            out[k++] = x;
            out[k++] = y;
            out[k++] = (0.55f + (i * 7 % 5) * 0.19f) * g.u;
            out[k++] = 0.5f + (i * 11 % 6) * 0.1f;
        }
        return java.util.Arrays.copyOf(out, k);
    }

    /** سحابات رفيعة جوه الشباك، كل واحدة خيوط مدبّبة من الناحيتين. */
    private static Path clouds(Place g) {
        Path p = new Path();
        float u = g.u, x = g.textLeft, y = g.headerBottom, room = g.horizon - y;
        // شباك ضيق: السحابة فيه بتبان خربشة
        if (x < 80 * u) return p;
        streak(p, x * 0.34f, y + room * 0.24f, x * 0.3f, 2.6f * u);
        streak(p, x * 0.47f, y + room * 0.24f + 4 * u, x * 0.2f, 1.7f * u);
        streak(p, x * 0.72f, y + room * 0.42f, x * 0.21f, 2.2f * u);
        streak(p, x * 0.62f, y + room * 0.42f + 3.6f * u, x * 0.15f, 1.5f * u);
        streak(p, x * 0.2f, y + room * 0.62f, x * 0.17f, 1.8f * u);
        return p;
    }

    private static void streak(Path p, float x, float y, float half, float thick) {
        p.moveTo(x - half, y);
        p.cubicTo(x - half * 0.4f, y - thick, x + half * 0.2f, y - thick, x + half, y);
        p.cubicTo(x + half * 0.3f, y + thick * 0.7f, x - half * 0.3f, y + thick * 0.7f, x - half, y);
        p.close();
    }

    // ---------- القاهرة من بعيد ----------

    /** بيوت وقباب ومآذن صغيرة على عرض الرأس كله. واطية، عشان الكلام فوقها. */
    private static Path farRoofs(Place g) {
        Path p = new Path();
        float u = g.u, base = g.h - 30 * u;
        p.addRect(0, base, g.w, g.h, Path.Direction.CW);
        int i = 0;
        for (float x = -6 * u; x < g.w; i++) {
            // ورا الكلام بيوت واطية بس: المئذنة هناك بتبان كأنها حرف
            boolean clear = x < g.w * 0.45f && x > mosque(g) + 40 * u || x < mosque(g);
            float w = (17 + (i * 17) % 20) * u, h = (5 + (i * 29) % 17) * (clear ? u : 0.45f * u);
            p.addRect(x, base - h, x + w, base + 1, Path.Direction.CW);
            if (i % 4 == 1) {
                dome(p, x + w / 2, base - h + 0.5f * u, w * 0.36f, (clear ? 13 : 9) * u);
            } else if (clear && i % 4 == 3) {
                minaret(p, x + w / 2, base, 40 * u + h, 0.55f * u);
            }
            x += w - 0.5f * u;
        }
        return p;
    }

    /** نص الجامع القريب. */
    private static float mosque(Place g) {
        return Math.min(g.w * 0.2f, 90 * g.u);
    }

    /** الجامع القريب: قبة وشرّافات ومئذنتين مملوكي، وشبابيكه اللي بتنوّر بالليل. */
    private static void mosque(Place g, Path p, Path lit) {
        float u = g.u, x = mosque(g), base = g.h - 24 * u;
        p.addRect(0, base, g.w, g.h, Path.Direction.CW);
        float l = x - 32.5f * u, r = x + 32.5f * u, roof = base - 25 * u;
        p.addRect(l, roof, r, base + 1, Path.Direction.CW);
        for (float c = l + 0.5f * u; c < r - 3 * u; c += 6 * u) {
            // الشرّافات: سنّة مدبّبة كل ٦
            p.moveTo(c, roof + 0.5f * u);
            p.lineTo(c, roof - 2.4f * u);
            p.lineTo(c + 2 * u, roof - 5 * u);
            p.lineTo(c + 4 * u, roof - 2.4f * u);
            p.lineTo(c + 4 * u, roof + 0.5f * u);
            p.close();
        }
        p.addRect(x - 17 * u, roof - 9 * u, x + 17 * u, roof + 1, Path.Direction.CW);
        dome(p, x, roof - 8.5f * u, 18.5f * u, 33 * u);
        minaret(p, l - 6 * u, base, 104 * u, u);
        minaret(p, r + 5.4f * u, base, 82 * u, 0.9f * u);

        door(lit, x, base - 3 * u, 4.2f * u, 14 * u);
        for (int i = -1; i <= 1; i += 2) {
            door(lit, x + i * 12.5f * u, base - 5 * u, 2.6f * u, 9.5f * u);
            door(lit, x + i * 23 * u, base - 5 * u, 2.6f * u, 9.5f * u);
            door(lit, x + i * 7 * u, roof - 2.2f * u, 1.3f * u, 4.6f * u);
        }
        door(lit, x, roof - 2.2f * u, 1.3f * u, 4.6f * u);
        door(lit, l - 6 * u, base - 45 * u, 1.2f * u, 5 * u);
        door(lit, r + 5.4f * u, base - 34 * u, 1.1f * u, 4.5f * u);
    }

    /** قبة مدبّبة بطرفها. كل الأشكال ماشية مع عقارب الساعة، وإلا التداخل بيعمل خروم. */
    private static void dome(Path p, float x, float base, float r, float h) {
        p.moveTo(x - r * 0.93f, base);
        p.cubicTo(x - r * 1.12f, base - h * 0.42f, x - r * 0.5f, base - h * 0.66f, x, base - h * 0.86f);
        p.cubicTo(x + r * 0.5f, base - h * 0.66f, x + r * 1.12f, base - h * 0.42f, x + r * 0.93f, base);
        p.close();
        p.addRect(x - r * 0.05f, base - h, x + r * 0.05f, base - h * 0.8f, Path.Direction.CW);
        p.addCircle(x, base - h * 0.93f, r * 0.1f, Path.Direction.CW);
    }

    /** مئذنة مملوكي: قاعدة مربعة، وبدن، وشرفتين، وجوسق وبصلة فوق. */
    private static void minaret(Path p, float x, float base, float h, float s) {
        float top = base - h;
        p.addRect(x - 6.5f * s, base - h * 0.4f, x + 6.5f * s, base + 1, Path.Direction.CW);
        p.addRect(x - 5 * s, base - h * 0.62f, x + 5 * s, base - h * 0.39f, Path.Direction.CW);
        balcony(p, x, base - h * 0.62f, 7.6f * s, s);
        p.addRect(x - 3.6f * s, base - h * 0.8f, x + 3.6f * s, base - h * 0.61f, Path.Direction.CW);
        balcony(p, x, base - h * 0.8f, 5.6f * s, s);
        p.addRect(x - 2.2f * s, base - h * 0.88f, x + 2.2f * s, base - h * 0.79f, Path.Direction.CW);
        float b = base - h * 0.875f;
        p.moveTo(x - 2 * s, b);
        p.cubicTo(x - 4.6f * s, b - h * 0.045f, x - 1.4f * s, b - h * 0.065f, x, top);
        p.cubicTo(x + 1.4f * s, b - h * 0.065f, x + 4.6f * s, b - h * 0.045f, x + 2 * s, b);
        p.close();
    }

    private static void balcony(Path p, float x, float y, float r, float s) {
        p.moveTo(x - r, y - 1.8f * s);
        p.lineTo(x + r, y - 1.8f * s);
        p.lineTo(x + r, y);
        p.lineTo(x + r * 0.6f, y + 3 * s);
        p.lineTo(x - r * 0.6f, y + 3 * s);
        p.lineTo(x - r, y);
        p.close();
    }

    /** باب أو شباك بعقد. */
    private static void door(Path p, float x, float bottom, float half, float h) {
        float spring = bottom - h + half * 1.4f;
        p.moveTo(x - half, bottom);
        p.lineTo(x - half, spring);
        p.quadTo(x - half, bottom - h + half * 0.3f, x, bottom - h);
        p.quadTo(x + half, bottom - h + half * 0.3f, x + half, spring);
        p.lineTo(x + half, bottom);
        p.close();
    }
}
