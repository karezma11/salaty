package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Arrays;

/**
 * نص السورة والكلمة المنوّرة، بالبكسل من أول النص. النص بيترسم بقصّ الـ canvas:
 * كل حتة ليها لون واحد بتترسم لوحدها، فمابنلمسش غير السطور اللي باينة.
 * المقاسات متاخدة من صفحة الأشكال على خط ٢٥، وبتكبر وتصغر مع حجم الخط (s).
 */
final class ReciteInk {

    /** «لحد آخر السطر»: أبعد من أي شاشة، عشان التشكيل اللي طالع بره السطر مايتقصّش. */
    static final float FAR = 100_000;

    /** النور ١٢: آخر كام آية اتقروا وبيفضلوا بألوانهم. */
    private static final int KEEP = 12;
    /** مناطق الكلام بترتيب القراية. بين BEFORE وINTRO فيه KEEP منطقة للآيات الملوّنة. */
    private static final int BEFORE = 0, INTRO = KEEP + 1, SAID = INTRO + 1, OLDER = INTRO + 2,
            LAST = INTRO + 3, WORD = INTRO + 4, NEXT = INTRO + 5, AFTER = INTRO + 6,
            ZONES = INTRO + 7;

    /** نص الكلمة بتشكيلها فوق السطر، ونص المسافة بين كلمتين: من حجم الخط. */
    private static final float MID = 0.59f, GAP = 0.12f;
    /** أبعد مكان بيوصله الحبر فوق السطر (علامة الوقف) وتحته (تنوين الكسر)، من حجم الخط. */
    private static final float ABOVE = 2, BELOW = 1.1f;

    /** الكلام فوق ورقة الدهب: غامق في كل الأشكال. */
    private static final int DARK = 0xFF241800;
    private static final int LEAF = 0xFFD99C22;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint veil = new Paint();
    private final Matrix matrix = new Matrix();
    private final Path path = new Path();

    // الرسمة الحالية
    private RecitePage page;
    private ReciteStyle style;
    private ReciteNow now;
    private RecitePage.Aya aya;
    private int light;
    private float viewTop, viewBottom, width, u, s;
    private boolean fadeTop, fadeBottom;

    // الكلمة الشغالة واللي قبلها
    private boolean live;
    private int from, to, row, prevRow;
    private float left, right, prevLeft, prevRight;
    /** مكان النور: بيتزحلق من الكلمة اللي قبلها، أو بيفتح في مكانه لو سطر جديد. */
    private float slideLeft, slideRight, slideOn;
    /** قد إيه النور وصل للكلمة، وقوته، وقوته على الكلمة اللي قبلها لما سابها. */
    private float open, on, was;

    // آخر ٣ كلمات اتقالوا: طولهم وعمرهم، للدهب اللي لسه بيتطاير منهم
    private final int[] heard = {-1, -1, -1};
    private final float[] length = new float[3], age = new float[3], faded = new float[3];
    private int heardAyah, heardEnd;

    // أماكن الآيات اللي اتقرت، طول ما النص بنفس المقاس
    private final RecitePage.Aya[] kept = new RecitePage.Aya[KEEP];
    private final int[] keptAyah = new int[KEEP];
    private float keptSize, keptWidth;
    private int keptLines;

    // المناطق: نهاية كل واحدة وشكلها
    private final int[] cutLine = new int[ZONES - 1];
    private final float[] cutX = new float[ZONES - 1];
    private final int[] color = new int[ZONES], mark = new int[ZONES];
    private final Shader[] shader = new Shader[ZONES];
    private final int[] zone = new int[ZONES];
    private final float[] edge = new float[ZONES];

    // حتة الكلام المستنية تترسم
    private int runFirst, runLast;
    private float runLeft, runRight;
    /** حد زيادة فوق وتحت للحتة دي. (البقرة أطول من FAR، فالطول مالوش غير الـ MAX.) */
    private float high = -Float.MAX_VALUE, low = Float.MAX_VALUE;
    private int runColor, runMark;
    private Shader runShader;

    // تدرّجات بتتعمل مرة واحدة لكل شكل ونور
    private ReciteStyle madeStyle;
    private int madeLight, madeHue;
    private float madeSize;
    private Shader soft, back, sweep, rest;
    /** بمقاسهم الحقيقي: قبل أندرويد ٩ الـ Path بيتغبّش لو الـ canvas متكبّر. */
    private Path star, reed, nib, needle;

    ReciteInk() {
        veil.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    /**
     * @param light      ٠ = الآية كلها، ومن ١ لـ ١٢ = ReciteStyle.LIGHTS
     * @param aya        مكان الآية الشغالة، أو null: الكلام كله عادي من غير نور
     * @param u          كام بكسل في الوحدة (العرض ٣٦٠ وحدة)
     * @param fadeTop    فيه كلام فوق اللي باين: السطور بتبهت قبل ما توصل للحافة
     */
    void draw(Canvas c, RecitePage page, ReciteStyle style, int light, ReciteNow now,
              RecitePage.Aya aya, float viewTop, float viewBottom, float width, float u,
              boolean fadeTop, boolean fadeBottom) {
        if (page.lineCount() == 0) return;
        this.page = page;
        this.style = style;
        this.now = now;
        this.aya = aya;
        this.viewTop = viewTop;
        this.viewBottom = viewBottom;
        this.width = width;
        this.u = u;
        this.fadeTop = fadeTop;
        this.fadeBottom = fadeBottom;
        s = page.size() / 25;
        if (aya == null || !now.on || aya.lastLine >= page.lineCount()) {
            heard[0] = heard[1] = heard[2] = -1;
            Arrays.fill(kept, null);
            look(BEFORE, style.ink, null, 1);
            Arrays.fill(cutLine, Integer.MAX_VALUE);
            text(c);
            return;
        }
        this.light = now.words && aya.line.length > 0 ? light : 0;
        int hue = light == 12 ? hue(now.ayah) : -1;
        prepare(hue);
        remember();
        keep();
        locate();
        zones(hue);
        looks(hue);
        behind(c, hue);
        text(c);
        if (live || this.light == 8) above(c);
    }

    // ---------- الكلمة الشغالة ----------

    /** مدة الكلمة مش مكتوبة في الحالة، فبنحسبها وهي بتتقال ونفتكرها شوية بعدها. */
    private void remember() {
        int first = now.words ? now.word : -1;
        if (now.ayah != heardAyah || first != heard[0]) {
            // اللي بعدها على طول بس: لو المستخدم نطّ لحتة تانية مافيش كلمة قبلها
            boolean follows = now.ayah == heardAyah && heard[0] >= 0 && first == heardEnd + 1;
            for (int i = 2; i > 0; i--) {
                heard[i] = follows ? heard[i - 1] : -1;
                length[i] = length[i - 1];
                age[i] = age[i - 1];
                faded[i] = faded[i - 1];
            }
            heard[0] = first;
            heardAyah = now.ayah;
            length[0] = 0;
        }
        heardEnd = now.wordEnd;
        age[0] = now.since;
        faded[0] = now.lit;
        if (!now.read && now.said > 0) length[0] = now.since / now.said;
        else if (now.lit > 0 && now.read) length[0] = now.since - (1 - now.lit) * ReciteNow.FADE_MS;
        if (length[0] > 30_000) {
            // «تقليل الحركة» بيدّي وقت كبير ثابت: ناخد لحظة حلوة ونقف عندها
            length[0] = 800;
            age[0] = now.read ? 60_000 : 800;
        }
    }

    private void keep() {
        if (page.size() != keptSize || width != keptWidth || page.lineCount() != keptLines) {
            Arrays.fill(kept, null);
            keptSize = page.size();
            keptWidth = width;
            keptLines = page.lineCount();
        }
        kept[now.ayah % KEEP] = aya;
        keptAyah[now.ayah % KEEP] = now.ayah;
    }

    private void locate() {
        int n = aya.line.length;
        live = light > 0 && now.word >= 0 && now.wordEnd < n;
        if (light == 0) return;
        to = live ? now.wordEnd : 0;
        from = live ? now.word : 0;
        row = aya.line[to];
        // كلمتين بنفس التوقيت على سطرين: النور على اللي في السطر التاني
        while (aya.line[from] != row) from++;
        left = aya.left[to];
        right = aya.right[from];

        boolean known = from > 0;
        if (known) {
            prevRow = aya.line[from - 1];
            prevLeft = aya.left[from - 1];
            prevRight = aya.right[from - 1];
        } else {
            before();
        }
        open = live ? ReciteNow.out(now.since / 190) : 0;
        on = live ? now.lit : 0;
        was = !known ? 0 : heard[1] >= 0 ? faded[1] : 1;
        if (known && prevRow == row) {
            slideLeft = ReciteNow.mix(prevLeft, left, open);
            slideRight = ReciteNow.mix(prevRight, right, open);
            slideOn = ReciteNow.mix(was, 1, open);
        } else {
            float half = (right - left) * (1 - open) / 2;
            slideLeft = left + half;
            slideRight = right - half;
            slideOn = open;
        }
    }

    /** قبل أول كلمة: القنديل والقلم بيستنوا عند آخر الآية اللي فاتت (علامتها وبعدها كلمة). */
    private void before() {
        prevRow = row;
        prevLeft = prevRight = right;
        if (now.ayah < 2) return;
        if (page.right(aya.firstLine) - aya.startX > 20 * s) {
            prevRow = aya.firstLine;
            prevLeft = aya.startX + 30 * s;
        } else if (aya.firstLine > 0) {
            prevRow = aya.firstLine - 1;
            prevLeft = page.left(prevRow) + 30 * s;
        } else {
            return;
        }
        prevRight = prevLeft + 45 * s;
    }

    // ---------- المناطق ----------

    private void zones(int hue) {
        float gap = GAP * page.size();
        int z = INTRO - 1;
        cut(z, aya.firstLine, aya.startX + gap);
        for (int n = now.ayah - 1; hue >= 0 && z > 0 && n > 0; n--) {
            RecitePage.Aya old = kept[n % KEEP];
            if (old == null || keptAyah[n % KEEP] != n) break;
            boolean words = old.line.length > 0;
            cut(--z, words ? old.line[0] : old.firstLine, (words ? old.right[0] : old.startX) + gap);
        }
        for (; z > 0; z--) cut(z - 1, cutLine[z], cutX[z]);

        boolean whole = light == 0;
        for (z = INTRO; z < NEXT; z++) {
            // البسملة جوه الآية الأولى بس مش من كلامها، فالمتقال بيبدأ من أول كلمة
            cut(z, whole ? aya.firstLine : aya.line[0], whole ? aya.startX + gap : start(0));
        }
        boolean closes = aya.endX - page.left(aya.lastLine) < gap;
        cut(NEXT, aya.lastLine, closes ? -FAR : aya.endX + gap);
        if (!live) return;
        int older = Math.max(0, from - 2), last = Math.max(0, from - 1);
        cut(SAID, aya.line[older], start(older));
        cut(OLDER, aya.line[last], start(last));
        cut(LAST, row, start(from));
        cut(WORD, row, end(to));
        if (light == 2 && from > 0 && prevRow == row) {
            // الحروف بتغمق تحت الورقة بالظبط وهي بتتزحلق
            cutX[LAST] = ReciteNow.mix(start(from - 1), start(from), open);
            cutX[WORD] = ReciteNow.mix(start(from), end(to), open);
        }
        // بعد آخر كلمة مافيش غير علامة الآية، ولونها واحد في المنطقتين
        if (to == aya.line.length - 1 && !style.focus) cut(NEXT, row, cutX[WORD]);
    }

    /** نهاية المنطقة z. */
    private void cut(int z, int line, float x) {
        cutLine[z] = line;
        cutX[z] = x;
    }

    private float start(int w) {
        // الميم الصغيرة طالعة من الكلمة اللي قبلها، فالقصّ بيقرّب من دي
        float gap = (w > 0 && aya.meem[w - 1] ? 0.05f : GAP) * page.size();
        // علامة الوقف بين كلمتين بتفضل مع اللي قبلها: القصّ جنب الكلمة مش في نص المسافة كلها
        return aya.right[w] + (w > 0 && aya.line[w - 1] == aya.line[w]
                ? Math.min(gap, (aya.left[w - 1] - aya.right[w]) / 2) : gap);
    }

    private float end(int w) {
        if (w + 1 == aya.line.length) return aya.left[w] - GAP * page.size();
        // آخر كلمة في السطر: كل اللي على شمالها بتاعها (علامة الوقف)
        return aya.line[w + 1] == aya.line[w] ? start(w + 1)
                : page.left(aya.line[w]) - 0.6f * page.size();
    }

    /**
     * يقسّم سطر على المناطق من اليمين للشمال، ويرمي اللي مالهاش كلام فيه.
     * zone وleft: رقم كل حتة وحدها الشمال. بيرجّع عددهم.
     */
    static int split(int line, float lo, float hi, int[] cutLine, float[] cutX, int[] zone,
                     float[] left) {
        int n = 0;
        float right = FAR;
        for (int z = 0; ; z++) {
            float x = -FAR;
            if (z < cutLine.length && line >= cutLine[z]) {
                x = line > cutLine[z] || cutX[z] >= hi ? FAR : cutX[z] <= lo ? -FAR : cutX[z];
            }
            if (x >= right) continue;
            zone[n] = z;
            left[n++] = right = x;
            if (x == -FAR) return n;
        }
    }

    /** لون كل منطقة على حسب النور. */
    private void looks(int hue) {
        int ink = style.ink, lit = style.lit;
        float dim = style.focus ? 0.26f : 0.56f;
        int past = ReciteArt.fade(ink, dim + 0.12f), said = ink, next = ink, after = past;
        Shader spot = null, thread = null;
        switch (light) {
            case 1:
                said = lit;
                break;
            case 2:
                past = after = ReciteArt.fade(ink, dim + 0.2f);
                break;
            case 3:
                past = after = ink;
                spot = rest;
                break;
            case 4:
                past = after = ReciteArt.fade(ink, dim);
                break;
            case 6:
                said = ReciteArt.blend(ink, lit, 0.7f);
                past = after = ReciteArt.fade(ink, dim + 0.14f);
                break;
            case 7:
                past = said = ReciteArt.fade(ink, 0.46f);
                after = ink;
                break;
            case 8:
                past = ink;
                next = after = ReciteArt.fade(ink, 0.27f);
                break;
            case 9:
                thread = rest;
                past = ink;
                next = after = ReciteArt.fade(ink, 0.82f);
                break;
            case 11:
                past = after = ReciteArt.fade(ink, dim + 0.14f);
                break;
            case 12:
                past = after = ReciteArt.fade(ink, dim + 0.16f);
                said = tint(hue);
                break;
        }
        if (light == 0 && hue >= 0) next = tint(hue);
        // اللي قبل أول آية هو البسملة: دايمًا واضحة
        boolean opening = now.ayah == 1;
        float far = style.focus ? 0.26f : 1;
        look(BEFORE, opening ? ink : past, opening ? spot : spot != null ? spot : thread, far);
        for (int z = 1, n = now.ayah - KEEP; hue >= 0 && z < INTRO; z++, n++) {
            if (n > 0) look(z, ReciteArt.fade(tint(hue(n)), 0.85f), null, far);
        }
        look(INTRO, ink, spot, 1);
        look(SAID, said, spot != null ? spot : thread, 1);
        look(OLDER, said, shader[SAID], 1);
        look(LAST, said, shader[SAID], 1);
        look(NEXT, next, spot, 1);
        look(AFTER, after, spot, far);
        look(WORD, said, shader[SAID], 1);
        if (!live) return;

        // اللي النور بيمشي عنها بتهدى بالراحة بدل ما تطفي مرة واحدة
        float leave = was * (1 - ReciteNow.out(now.since / 220));
        switch (light) {
            case 1:
            case 8:
            case 9:
                if (!now.read) look(WORD, ink, sweep, 1);
                break;
            case 2:
                look(WORD, ReciteArt.blend(ink, DARK, (on * slideOn - 0.3f) / 0.3f), null, 1);
                break;
            case 12:
                // على الغامق الزجاج بنفس لون الكلمة، فالكلمة نفسها بتفتح لحد قرب الأبيض
                if (!paper()) {
                    look(WORD, ReciteArt.blend(said, ReciteArt.hsl(hue, 0.9f, 0.95f), on * open),
                            null, 1);
                }
                break;
            case 4:
                // بيترسموا لوحدهم بعد الباقي عشان بيكبروا فوق اللي جنبهم
                if (grow() > 0.01f) look(WORD, 0, null, 0);
                if (leave > 0.01f && from > 0) look(LAST, 0, null, 0);
                break;
            case 10:
                glint(LAST, 1);
                glint(OLDER, 2);
                glint(WORD, 0);
                break;
            case 3:
            case 5:
            case 6:
            case 7:
            case 11:
                if (leave > 0.02f) look(LAST, ReciteArt.blend(said, lit, leave), null, 1);
                if (on > 0) {
                    look(WORD, ReciteArt.blend(now.read ? said : next, lit, on * open), null, 1);
                }
                break;
        }
    }

    private void look(int z, int ink, Shader s, float markAlpha) {
        color[z] = ink;
        shader[z] = s;
        mark[z] = ReciteArt.fade(style.mark, markAlpha);
    }

    private static int hue(int ayah) {
        return ReciteStyle.HUES[Math.floorMod(ayah - 1, ReciteStyle.HUES.length)];
    }

    /** لون آية النور ١٢: غامق على الورق وفاتح على الشاشة الغامقة. */
    private int tint(int hue) {
        return paper() ? ReciteArt.hsl(hue, 0.78f, 0.31f) : ReciteArt.hsl(hue, 0.92f, 0.78f);
    }

    private boolean paper() {
        int c = style.ink;
        return (c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255) < 1280;
    }

    /** النور ١٠: الكلمة بتفضل دهبي شوية بعد ما تتقال. */
    private void glint(int z, int i) {
        if (heard[i] < 0) return;
        float g = glint(i);
        if (g > 0.02f) look(z, ReciteArt.blend(style.ink, style.lit, g), null, 1);
    }

    private float glint(int i) {
        return ReciteNow.clamp(1 - (age(i) - length[i]) / 1300);
    }

    /** عمر الكلمة رقم i من ورا، من ساعة ما بدأت. */
    private float age(int i) {
        float t = age[0];
        for (int k = 1; k <= i; k++) t += age[k];
        return t;
    }

    private float grow() {
        return ReciteNow.out(now.since / 220) * on;
    }

    // ---------- النص ----------

    private void text(Canvas c) {
        runColor = runMark = 0;
        int last = page.lineAt(viewBottom);
        for (int i = page.lineAt(viewTop); i <= last; i++) {
            float a = shown(i);
            if (a < 0.01f) continue;
            int n = split(i, page.left(i), page.right(i), cutLine, cutX, zone, edge);
            float x = FAR;
            for (int k = 0; k < n; k++) {
                int z = zone[k];
                // المناطق اللي ليها نفس الشكل بتترسم مرة واحدة
                while (k + 1 < n && color[zone[k + 1]] == color[z] && mark[zone[k + 1]] == mark[z]
                        && shader[zone[k + 1]] == shader[z]) k++;
                int tone = ReciteArt.fade(color[z], a), sign = ReciteArt.fade(mark[z], a);
                if (z == WORD && light == 2 && live) {
                    // الغامق جوه ورقة الدهب بس: علامة الوقف طالعة فوقها على لون الشاشة
                    flush(c);
                    low = page.base(i) - MID * page.size() - 21 * s;
                    run(c, i, edge[k], x, ReciteArt.fade(style.ink, a), null, sign);
                    flush(c);
                    high = low;
                    low = Float.MAX_VALUE;
                    run(c, i, edge[k], x, tone, null, sign);
                    flush(c);
                    high = -Float.MAX_VALUE;
                } else {
                    run(c, i, edge[k], x, tone, shader[z], sign);
                }
                x = edge[k];
            }
        }
        flush(c);
    }

    /** السطور الكاملة اللي ليها نفس الشكل بتتجمّع في رسمة واحدة. */
    private void run(Canvas c, int line, float l, float r, int color, Shader shader, int mark) {
        if (l == -FAR && r == FAR && runLeft == -FAR && runRight == FAR && line == runLast + 1
                && color == runColor && shader == runShader && mark == runMark) {
            runLast = line;
            return;
        }
        flush(c);
        runLeft = l;
        runRight = r;
        runFirst = runLast = line;
        runColor = color;
        runShader = shader;
        runMark = mark;
    }

    private void flush(Canvas c) {
        if (runColor >>> 24 != 0) {
            int save = c.save();
            float top = Math.max(page.base(runFirst) - ABOVE * page.size(), Math.max(viewTop, high));
            float bottom = Math.min(page.base(runLast) + BELOW * page.size(), Math.min(viewBottom, low));
            c.clipRect(runLeft, top, runRight, bottom);
            if (top < bottom) letters(c, top, bottom);
            c.restoreToCount(save);
        }
        runColor = 0;
        runLast = -2;
    }

    /**
     * الحروف المتوصّلة بتركب على بعضها، فلو اترسمت شفافة بيبان خط فاتح عند كل وصلة.
     * عشان كده الكلام الباهت بيترسم كامل على طبقة لوحده، والطبقة كلها هي اللي بتبهت.
     */
    private void letters(Canvas c, float top, float bottom) {
        int alpha = runColor >>> 24;
        // القنديل والقلم تدرّجهم نفسه بيبهّت الحروف
        boolean dims = runShader != null && (light == 3 || light == 8);
        if (alpha == 255 && !dims) {
            page.draw(c, runFirst, runLast, runColor, runShader, runMark);
            return;
        }
        page.draw(c, runFirst, runLast, 0, null, runMark);
        c.saveLayerAlpha(Math.max(runLeft, -width), top, Math.min(runRight, 2 * width), bottom, alpha);
        page.draw(c, runFirst, runLast, runColor | 0xFF000000, dims ? null : runShader, 0);
        if (dims) {
            veil.setShader(runShader);
            c.drawPaint(veil);
        }
        c.restore();
    }

    /**
     * السطر باين قد إيه: بيبهت وهو بيقرّب من الحافة ويختفي قبل ما يتقصّ.
     * والبهتان نفسه بيزيد مع أول اللف، فأول سطر مابيبهتش فجأة.
     */
    private float shown(int line) {
        float a = 1, range;
        if (fadeTop && (range = Math.min(22 * u, 4 * (viewTop - page.top(0)))) > 0) {
            a = near((page.base(line) - 0.9f * page.size() - viewTop) / range);
        }
        if (fadeBottom && (range = Math.min(30 * u,
                4 * (page.bottom(page.lineCount() - 1) - viewBottom))) > 0) {
            a *= near((viewBottom - page.base(line) - 0.25f * page.size()) / range);
        }
        return a;
    }

    private static float near(float x) {
        x = ReciteNow.clamp(x);
        return x * (2 - x);
    }

    // ---------- ورا الكلام ----------

    private void behind(Canvas c, int hue) {
        if (light == 0) {
            band(c, hue);
            return;
        }
        float a = shown(row), mid = page.base(row) - MID * page.size(), cx = (left + right) / 2;
        if (light == 3) lamp(c, a);
        if (light == 5) underline(c);
        if (light == 1 || light == 8 || light == 9) {
            aim(right - (right - left) * now.said, (right - left) * (light == 1 ? 0.16f : 0.08f));
        }
        if (!live) return;
        float half = (right - left) / 2, l = slideLeft, r = slideRight, k;
        switch (light) {
            case 1:
                // التوهّج ورا اللي اتملى بس
                glow(c, right - half * now.said, mid, half * now.said, a * on * open * 0.55f);
                break;
            case 2:
                k = on * slideOn * a;
                l -= 7 * s;
                r += 7 * s;
                aura(c, l, mid - 18 * s, r, mid + 24 * s, 14 * s, 10 * s, LEAF, k * 0.36f);
                gild(c, l, mid - 21 * s, r, mid + 21 * s, 14 * s, 10, k);
                break;
            case 3:
                glow(c, cx, mid, half, a * on * open * 0.6f);
                break;
            case 4:
                k = grow();
                blob(c, back, cx, mid + s, half + 26 * s, 44 * s, on * 0.5f * open * a);
                glow(c, cx, mid, half * 1.2f, k * a * 0.4f);
                break;
            case 6:
                k = ReciteNow.out(now.since / 420);
                float big = half + 44 * s, ring = now.since / 900;
                float at = (l + r) / 2, size = big * (0.55f + 0.45f * k);
                blob(c, back, at, mid + s, size, size, on * 0.75f * k * a);
                glow(c, cx, mid, half, a * on * open * 0.8f);
                if (ring < 1) {
                    size = 0.45f + 0.75f * ReciteNow.out(ring);
                    stroke(style.lit, on * (1 - ring) * 0.9f * a, 2 * u * size);
                    c.drawCircle(at, mid + s, big * size, pen);
                }
                break;
            case 7:
                blob(c, back, (l + r) / 2, mid + s, half + 30 * s, 38 * s, on * 0.3f * open * a);
                break;
            case 10:
                glow(c, cx, mid, half, glint(0) * a * 0.6f);
                // ورا الحروف: الحبيبات قد النقط، ولو فوقها بتتقري غلط
                for (int i = 2; i >= 0; i--) if (heard[i] >= 0) dust(c, i);
                break;
            case 11:
                r = Math.max(r, l + 14 * s);
                fill(style.gold, on * slideOn * 0.2f * a);
                c.drawRoundRect(l - 5 * s, mid - 23 * s, r + 5 * s, mid + 25 * s, 12 * s, 12 * s, fill);
                break;
            case 12:
                k = on * slideOn * a;
                l -= 6 * s;
                r += 6 * s;
                aura(c, l, mid - 20 * s, r, mid + 22 * s, 9 * s, 14 * s,
                        ReciteArt.hsl(hue, 0.95f, 0.6f), k * 0.14f);
                gild(c, l, mid - 20 * s, r, mid + 22 * s, 9 * s, 45, k);
                stroke(ReciteArt.hsl(hue, 0.8f, 0.52f), 0.85f * k, 1.5f * u);
                c.drawRoundRect(l, mid - 20 * s, r, mid + 22 * s, 9 * s, 9 * s, pen);
                break;
        }
    }

    /** من غير توقيت كلمات: شريط نور ورا كل سطر من الآية. */
    private void band(Canvas c, int hue) {
        int tone = hue < 0 ? style.lit : ReciteArt.hsl(hue, 0.9f, paper() ? 0.45f : 0.66f);
        boolean words = aya.line.length > 0;
        int first = words ? aya.line[0] : aya.firstLine;
        int last = Math.min(aya.lastLine, page.lineAt(viewBottom));
        for (int i = Math.max(first, page.lineAt(viewTop)); i <= last; i++) {
            float l = page.left(i), r = page.right(i);
            // endX هي بداية الآية اللي بعدها، فالشريط بيقف قبل المسافة اللي بينهم
            if (i == aya.lastLine) l = Math.max(l, aya.endX + 2 * GAP * page.size());
            if (i == first) r = words ? aya.right[0] : aya.startX;
            float mid = page.base(i) - MID * page.size();
            if (r - l < 2 * s) continue;
            fill(tone, 0.14f * shown(i));
            c.drawRoundRect(l - 4 * s, mid - 22 * s, r + 4 * s, mid + 24 * s, 13 * s, 13 * s, fill);
        }
    }

    /** بقعة القنديل ماشية من كلمة لكلمة، والكلام بيضلّم كل ما يبعد عنها. */
    private void lamp(Canvas c, float a) {
        float e = live ? ReciteNow.ease(now.since / 420) : 0;
        float x = ReciteNow.mix((prevLeft + prevRight) / 2, (left + right) / 2, e);
        float y = ReciteNow.mix(page.base(prevRow), page.base(row), e) - MID * page.size() + s;
        float r = (112 + 5 * (float) Math.sin(now.t / 260.0)) * 0.7f * s;
        blob(c, back, x, y, r, r, 0.9f * a);
        matrix.setScale(170 * s, 136 * s);
        matrix.postTranslate(x, y);
        rest.setLocalMatrix(matrix);
    }

    /** خط تحت كل كلمة اتقالت، والشغالة خطها بيمشي مع الصوت. */
    private void underline(Canvas c) {
        if (!live) return;
        int top = page.lineAt(viewTop), bottom = page.lineAt(viewBottom);
        for (int i = to; i >= 0 && aya.line[i] >= top; i--) {
            if (aya.line[i] > bottom) continue;
            float y = page.base(aya.line[i]) - MID * page.size() + 21 * s;
            float r = aya.right[i];
            // كلمتين مع بعض: الخط بيعدّي على الأولى وبعدين التانية
            float l = i < from ? aya.left[i] : Math.max(aya.left[i], right - (right - left) * now.said);
            if (l >= r) continue;
            fill(style.gold, shown(aya.line[i]));
            c.drawRoundRect(l, y - 1.75f * s, r, y + 1.75f * s, 1.75f * s, 1.75f * s, fill);
        }
    }

    // ---------- فوق الكلام ----------

    private void above(Canvas c) {
        float a = shown(row), mid = page.base(row) - MID * page.size();
        switch (light) {
            case 4:
                float leave = was * (1 - ReciteNow.out(now.since / 220));
                if (leave > 0.01f && from > 0) grown(c, from - 1, from - 1, leave);
                if (grow() > 0.01f) grown(c, from, to, grow());
                break;
            case 5:
                float x = right - (right - left) * now.said;
                blob(c, soft, x, mid + 21 * s, 15 * s, 15 * s, on * a);
                blob(c, back, x, mid + 21 * s, 7 * s, 7 * s, on * a);
                break;
            case 8:
                writer(c, a);
                break;
            case 9:
                stitches(c, mid, on * a);
                break;
            case 11:
                int save = c.save();
                c.translate((slideLeft + slideRight) / 2, mid + s);
                frame(c, on * slideOn * a);
                c.scale(1, -1);
                frame(c, on * slideOn * a);
                c.restoreToCount(save);
                break;
        }
    }

    /** النور ٤: الكلمة أكبر من حجمها، ومن غير ما تطلع بره الشاشة لو في أول السطر أو آخره. */
    private void grown(Canvas c, int first, int last, float g) {
        int line = aya.line[last];
        float l = aya.left[last], r = aya.right[first], cx = (l + r) / 2;
        // الكلمة الطويلة بتكبر أقل: آخرها المسافة اللي بينها وبين اللي جنبها
        float k = 1 + Math.min(0.24f, 0.5f * page.size() / (r - l)) * g;
        float out = (r - l) * k / 2, room = 14 * u;
        float push = Math.max(0, -room - (cx - out)) - Math.max(0, cx + out - width - room);
        int save = c.save();
        c.translate(push, 0);
        c.scale(k, k, cx, page.base(line) - MID * page.size());
        c.clipRect(end(last), page.base(line) - ABOVE * page.size(), start(first),
                page.base(line) + BELOW * page.size());
        float a = shown(line);
        page.draw(c, line, line, ReciteArt.fade(ReciteArt.blend(style.ink, style.lit, g * 1.6f), a), null,
                ReciteArt.fade(style.mark, a));
        c.restoreToCount(save);
    }

    /** النور ٨: قلم بوص بيمشي مع الكلمة، ولو الشيخ ساكت بيترفع ويستنى. */
    private void writer(Canvas c, float a) {
        float e = live ? ReciteNow.ease(now.since / 260) : 0;
        float x = ReciteNow.mix(prevLeft, right - (right - left) * (live ? now.said : 0), e);
        float y = ReciteNow.mix(page.base(prevRow), page.base(row), e) - MID * page.size();
        double t = now.t;
        float shake = (float) (3.5 * Math.sin(t / 85) + 2 * Math.sin(t / 47)) * on;
        float lift = live ? Math.max(1 - on, (1 - was) * (1 - e)) : 1;
        int save = c.save();
        c.translate(x, y + (9 + shake - 14 * lift) * s);
        c.rotate(40 + 3 * (float) Math.sin(t / 150));
        float k = 0.72f * s;
        fill(0xFFCF9A4E, a);
        c.drawPath(reed, fill);
        stroke(0xFFF3D399, a, 2.5f * k);
        c.drawLine(2 * k, -18 * k, 2 * k, -106 * k, pen);
        stroke(0xFF6E431A, a, k);
        c.drawPath(reed, pen);
        stroke(0xFF8A5A24, a, 1.5f * k);
        c.drawLine(-6 * k, -52 * k, 6 * k, -52 * k, pen);
        c.drawLine(-6 * k, -55 * k, 6 * k, -55 * k, pen);
        fill(0xFF1B1008, a);
        c.drawPath(nib, fill);
        c.restoreToCount(save);
    }

    /** النور ٩: غرز حوالين الكلمة من نص اليمين لفوق وبعدين شمال، والإبرة في آخرها. */
    private void stitches(Canvas c, float mid, float a) {
        if (a < 0.01f) return;
        float w = (right - left) / 2 + 5 * s, h = 22 * s, r = Math.min(13 * s, w);
        float cx = (left + right) / 2, cy = mid + s;
        float all = 4 * (w + h) - (8 - 2 * (float) Math.PI) * r;
        float done = ReciteNow.clamp(now.said / 0.94f) * all;
        path.rewind();
        for (float d = 0; d < done; d += 8 * s) {
            ring(d, w, h, r);
            path.moveTo(cx + ringX, cy + ringY);
            ring(Math.min(d + 5 * s, done), w, h, r);
            path.lineTo(cx + ringX, cy + ringY);
        }
        stroke(style.gold, a, 2.4f * u);
        pen.setStrokeCap(Paint.Cap.ROUND);
        c.drawPath(path, pen);
        if (done >= all) return;
        ring(done, w, h, r);
        int save = c.save();
        c.translate(cx + ringX, cy + ringY);
        c.rotate(ringTurn - 14);
        fill(0xFFF4F6F8, a);
        c.drawPath(needle, fill);
        stroke(0xFF6B7480, a, 0.7f * s);
        c.drawPath(needle, pen);
        c.restoreToCount(save);
    }

    private float ringX, ringY, ringTurn;

    /** نقطة على مستطيل بزوايا مدوّرة بعد مسافة d من نص الجنب اليمين لفوق، واتجاه الخيط عندها. */
    private void ring(float d, float w, float h, float r) {
        float bend = (float) Math.PI / 2 * r;
        for (int side = 0; ; side++) {
            // أول جنب وآخر جنب نص بس
            float len = side % 2 == 0 ? h - r : w - r;
            float straight = side == 0 || side == 4 ? len : 2 * len;
            float begin = side == 0 ? 0 : -len;
            boolean curve = d > straight && side < 4;
            float along = curve ? straight : d, turn = 0;
            if (curve) {
                d -= straight;
                if (d > bend) {
                    d -= bend;
                    continue;
                }
                turn = d / r;
            }
            // الجنب اليمين الأول، والباقي هو نفسه ملفوف ربع لفّة شمال
            float x = (side % 2 == 0 ? w : h) - r + r * (float) Math.cos(turn);
            float y = -(begin + along) - r * (float) Math.sin(turn);
            ringX = side == 1 ? y : side == 2 ? -x : side == 3 ? -y : x;
            ringY = side == 1 ? -x : side == 2 ? -y : side == 3 ? x : y;
            ringTurn = -90 * (side + 1) - (float) Math.toDegrees(turn);
            return;
        }
    }

    /** النور ١٠: حبيبات ونجوم دهب بتطلع من مكان الصوت في الكلمة وتطير. */
    private void dust(Canvas c, int i) {
        int w = Math.min(heard[i] + (i == 0 ? to - now.word : 0), aya.line.length - 1);
        int line = aya.line[w];
        float a = shown(line), t = age(i), wide = aya.right[w] - aya.left[w];
        float top = page.base(line) - 1.62f * page.size();
        int n = Math.min(60, Math.max(9, Math.round(length[i] / 75)));
        for (int k = 0; k < n; k++) {
            float v = (k + 0.5f) / n, g = (t - v * length[i]) / 1150;
            if (g <= 0 || g >= 1) continue;
            int seed = k * 5 + w * 11;
            float a1 = ReciteArt.noise(seed, 7), a2 = ReciteArt.noise(seed, 11);
            float a3 = ReciteArt.noise(seed, 13);
            float x = aya.right[w] - wide * v + ((a1 - 0.5f) * 16 - g * 16 * a2) * s;
            float y = top + (51.5f * (0.36f + 0.34f * a2) - g * (20 + 30 * a3)) * s;
            float size = (1.5f + 2.6f * a3) * (1 - g * 0.6f);
            float seen = Math.min(1, g * 7) * (1 - g) * a;
            if (k % 3 != 0) {
                fill(style.gold, seen);
                c.drawCircle(x, y, size * 0.62f * s, fill);
                continue;
            }
            fill(style.lit, seen);
            int save = c.save();
            c.translate(x, y);
            c.rotate((float) Math.toDegrees(g));
            c.scale(size / 4, size / 4); // النجمة معمولة على أكبر مقاس
            c.drawPath(star, fill);
            c.restoreToCount(save);
        }
    }

    /** النور ١١: نص الإطار اللي فوق، والنص التاني هو نفسه مقلوب. */
    private void frame(Canvas c, float a) {
        float x = Math.max(slideRight - slideLeft, 14 * s) / 2 + 5 * s, y = -23.5f * s;
        path.rewind();
        path.moveTo(-x, y + 11 * s);
        path.cubicTo(-x, y + 3 * s, 3 * s - x, y, 10 * s - x, y);
        path.lineTo(x - 10 * s, y);
        path.cubicTo(x - 3 * s, y, x, y + 3 * s, x, y + 11 * s);
        stroke(style.gold, a, 2.2f * u);
        pen.setStrokeCap(Paint.Cap.ROUND);
        c.drawPath(path, pen);
        fill(style.gold, a);
        c.drawCircle(-x, y + 15 * s, 1.9f * s, fill);
        c.drawCircle(x, y + 15 * s, 1.9f * s, fill);
        int save = c.save();
        c.translate(0, y);
        c.rotate((float) Math.toDegrees(now.t / 1400.0 % (Math.PI / 4)));
        c.drawPath(star, fill);
        c.restoreToCount(save);
    }

    // ---------- أدوات ----------

    private void prepare(int hue) {
        if (style == madeStyle && light == madeLight && hue == madeHue && s == madeSize) return;
        madeStyle = style;
        madeLight = light;
        madeHue = hue;
        madeSize = s;
        int ink = style.ink, lit = style.lit, gold = style.gold, glow = style.glow;
        int clear = ReciteArt.fade(glow, 0);
        soft = radial(new int[]{ReciteArt.fade(glow, 0.5f), ReciteArt.fade(glow, 0.2f), clear},
                0, 0.55f, 1);
        switch (light) {
            case 1:
                sweep = across(lit, ink);
                break;
            case 2:
                back = new LinearGradient(0, 0, 1, 0, new int[]{0xFFFFF0B8, gold, LEAF},
                        new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
                break;
            case 3:
                back = radial(new int[]{ReciteArt.fade(glow, 0.56f), ReciteArt.fade(glow, 0.36f),
                        ReciteArt.fade(glow, 0.18f), ReciteArt.fade(glow, 0.06f), clear},
                        0, 0.3f, 0.6f, 0.82f, 1);
                rest = radial(new int[]{ink, ink, ReciteArt.fade(ink, 0.2f)}, 0, 0.13f, 1);
                break;
            case 5:
                back = radial(new int[]{0xFFFFFFFF, gold, ReciteArt.fade(gold, 0)}, 0, 0.45f, 1);
                break;
            case 4:
            case 7:
                back = radial(new int[]{glow, ReciteArt.fade(glow, 0.45f), clear}, 0, 0.5f, 1);
                break;
            case 6:
                back = radial(new int[]{ReciteArt.fade(glow, 0.85f), ReciteArt.fade(glow, 0.26f),
                        clear}, 0, 0.55f, 1);
                break;
            case 8:
                sweep = across(ink, ReciteArt.fade(ink, 0.22f));
                reed = shape("M-2 0L3 -1.5L6 -18V-104C6 -109 -6 -109 -6 -104V-18Z", 0.72f * s);
                nib = shape("M-2 0L3 -1.5L5 -12L-4.5 -12Z", 0.72f * s);
                break;
            case 9:
                sweep = across(lit, ink);
                int thin = ReciteArt.blend(ink, gold, 0.72f);
                rest = new LinearGradient(0, 0, 2.65f * s, 1.41f * s, new int[]{lit, lit, thin, thin},
                        new float[]{0, 0.5f, 0.5f, 1}, Shader.TileMode.REPEAT);
                needle = shape("M0 0L4 -1.6H21C24 -1.6 24 1.6 21 1.6H4Z", s);
                break;
            case 10:
                star = ReciteArt.star(0, 0, 4, 9.2f * s, 2.2f * s);
                break;
            case 11:
                star = ReciteArt.star(0, 0, 8, 5.4f * s, 3.1f * s);
                break;
            case 12:
                back = new LinearGradient(0, 0, 1, 0,
                        ReciteArt.fade(ReciteArt.hsl(hue, 0.95f, 0.66f), 0.5f),
                        ReciteArt.fade(ReciteArt.hsl(hue, 0.9f, 0.52f), 0.26f), Shader.TileMode.CLAMP);
                break;
        }
    }

    private Path shape(String d, float scale) {
        Path p = ReciteArt.svg(d);
        matrix.setScale(scale, scale);
        p.transform(matrix);
        return p;
    }

    /** بقعة نصف قطرها ١: بتتكبّر وقت الرسم فمابتتعملش تاني. */
    private static Shader radial(int[] colors, float... at) {
        return new RadialGradient(0, 0, 1, colors, at, Shader.TileMode.CLAMP);
    }

    /** تدرّج طوله ١ بيتحط على الكلمة بـ aim. */
    private static Shader across(int a, int b) {
        return new LinearGradient(0, 0, 1, 0, a, b, Shader.TileMode.CLAMP);
    }

    /** لون الكلمة بيتغيّر عند x، والحد نفسه ناعم على طول len ناحية الشمال. */
    private void aim(float x, float len) {
        matrix.setScale(-Math.max(1, len), 1);
        matrix.postTranslate(x, 0);
        sweep.setLocalMatrix(matrix);
    }

    private void blob(Canvas c, Shader shader, float x, float y, float rx, float ry, float alpha) {
        if (alpha < 0.01f) return;
        fill(0xFF000000, alpha);
        fill.setShader(shader);
        int save = c.save();
        c.translate(x, y);
        c.scale(rx, ry);
        c.drawCircle(0, 0, 1, fill);
        c.restoreToCount(save);
    }

    /** توهّج هادي ورا الحروف. */
    private void glow(Canvas c, float x, float y, float half, float alpha) {
        // الحروف نفسها أوطى من نص الكلمة بتشكيلها
        blob(c, soft, x, y + 5 * s, half + 13 * s, 23 * s, alpha);
    }

    /** ظل أو نور ناعم حوالين لوحة: كام طبقة خفيفة بدل Blur اللي مش مضمون على الكارت. */
    private void aura(Canvas c, float l, float t, float r, float b, float round, float wide,
                      int color, float alpha) {
        fill(color, alpha / 8);
        for (int i = 1; i <= 8; i++) {
            float e = wide * i * (i + 6) / 112;
            c.drawRoundRect(l - e, t - e, r + e, b + e, round + e, round + e, fill);
        }
    }

    /** لوحة مدوّرة بتدرّج back، مايل بالدرجات دي. */
    private void gild(Canvas c, float l, float t, float r, float b, float round, float tilt,
                      float alpha) {
        double a = Math.toRadians(tilt);
        float dx = (float) Math.cos(a), dy = (float) Math.sin(a), len = (r - l) * dx + (b - t) * dy;
        matrix.setScale(len, len);
        matrix.postRotate(tilt);
        matrix.postTranslate((l + r - dx * len) / 2, (t + b - dy * len) / 2);
        back.setLocalMatrix(matrix);
        fill(0xFF000000, alpha);
        fill.setShader(back);
        c.drawRoundRect(l, t, r, b, round, round, fill);
    }

    private void fill(int color, float alpha) {
        fill.setShader(null);
        fill.setColor(ReciteArt.fade(color, alpha));
    }

    private void stroke(int color, float alpha, float w) {
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.BUTT);
        pen.setColor(ReciteArt.fade(color, alpha));
        pen.setStrokeWidth(w);
    }
}
