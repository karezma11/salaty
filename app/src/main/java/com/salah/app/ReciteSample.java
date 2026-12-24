package com.salah.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewOutlineProvider;

import java.util.List;

/** عيّنة نور في شاشة الاختيار: كلمتين بألوان الشكل المختار، والنور واقف على الأولى. */
@SuppressLint("ViewConstructor")
final class ReciteSample extends View {

    private static final int GOLD = 0xFFE2B04A;
    private static final float ROUND = 14;

    private final int light;
    private final String name;
    private final ReciteInk ink = new ReciteInk();
    private final ReciteNow now = new ReciteNow();
    private final RecitePage page;
    private final RecitePage.Aya aya;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final int wide;
    private ReciteStyle style = ReciteStyle.of(1);
    private boolean on;

    ReciteSample(Context c, int light, List<Quran.Aya> ayas) {
        super(c);
        this.light = light;
        name = light == 0 ? "الآية كلها" : ReciteStyle.LIGHTS[light - 1];
        setContentDescription("نور: " + name);
        d = getResources().getDisplayMetrics().density;
        // نور القنديل أوسع من العيّنة
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), ROUND * d);
            }
        });
        setClipToOutline(true);

        // أول كلمتين من الآية التانية في الضحى
        String text = ayas.get(1).text;
        int one = text.indexOf(' '), two = text.indexOf(' ', one + 1);
        text = text.substring(0, two);
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Ui.quranTypeface(c));
        p.setTextSize(19 * d);
        wide = Math.round(112 * d);
        Layout l = layout(text, p, wide);
        page = ReciteText.page(l, new int[1]);
        aya = ReciteText.place(l, 0, two, light == 0 ? null : new int[]{0, one, one + 1, two});

        now.on = true;
        now.t = 700;
        now.place(4, 11, 0.4f);
        now.wholeAyah();
        if (light > 0) {
            now.words = true;
            now.word = now.wordEnd = 0;
            now.said = 0.62f;
            now.since = 420;
        }
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(12 * getResources().getDisplayMetrics().scaledDensity, 15 * d));
    }

    static Layout layout(CharSequence text, TextPaint p, int width) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), p, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(0, ReciteText.lines(text))
                .setIncludePad(false)
                .build();
    }

    /** look = null مع الشكل العادي: الأنوار مش بتاعته، فمفيش نور متعلّم. */
    void show(ReciteStyle look, int chosen) {
        if (look != null) style = look;
        on = look != null && chosen == light;
        setSelected(on);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = ROUND * d;
        paint.setStyle(Paint.Style.FILL);
        c.drawColor(ground(style));
        int save = c.save();
        c.translate((w - wide) / 2, 34 * d - page.base(0));
        ink.draw(c, page, style, light, now, aya, -h, 2 * h, wide, d, false, false);
        c.restoreToCount(save);
        paint.setColor(ReciteArt.fade(style.ink, 0.85f));
        c.drawText(name, w / 2, h - 8 * d, paint);
        if (!on) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * d);
        paint.setColor(GOLD);
        c.drawRoundRect(d, d, w - d, h - d, r, r, paint);
    }

    /** لون اللي ورا الكلام في الشكل ده، لما مفيش مكان للرسم كله. */
    private static int ground(ReciteStyle s) {
        switch (s.id) {
            case 2:
                return s.edgeBottom;
            case 9:
                return 0xFF8E1B2A;
            case 10:
                return 0xFFF3E3BE;
            default:
                return s.edgeTop;
        }
    }

    /** صور الأشكال الصغيرة: نفس الرسم والكلام، من غير ما الشاشة نفسها تتبني ١٣ مرة. */
    static final class Cards {
        private final Context c;
        private final int w, h;
        private final String text;
        private final Typeface quran, bold;

        Cards(Context c, List<Quran.Aya> ayas, int w, int h) {
            this.c = c;
            this.w = w;
            this.h = h;
            StringBuilder b = new StringBuilder();
            for (Quran.Aya a : ayas) {
                b.append(a.number == 1 ? WordTimings.basmalaLine(a.text, 93) : a.text)
                        .append(Quran.ayaMark(a.number));
            }
            text = b.toString();
            quran = Ui.quranTypeface(c);
            bold = Ui.boldTypeface(c);
        }

        Bitmap draw(int id) {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(b);
            float u = w / ReciteArt.W, tall = h / u;
            float round = 9 * c.getResources().getDisplayMetrics().density / u;
            canvas.scale(u, u);
            Path corners = new Path();
            corners.addRoundRect(0, 0, ReciteArt.W, tall, round, round, Path.Direction.CW);
            canvas.clipPath(corners);
            if (id == ReciteStyle.CLASSIC) classic(canvas, tall);
            else styled(canvas, tall, ReciteStyle.of(id), u);
            return b;
        }

        private void styled(Canvas canvas, float tall, ReciteStyle s, float u) {
            float top = s.topFor(tall), foot = 132;
            ReciteArt art = ReciteArt.of(s.id);
            art.scale = u;
            art.quran = quran;
            art.bold = bold;
            ReciteNow now = new ReciteNow();
            now.on = true;
            now.t = 1500;
            now.place(6, 11, 0.5f);
            now.wholeAyah();
            now.text = "الضحى"; // قلب الوردة
            canvas.drawColor(s.edgeTop);
            art.still(canvas, tall, top, foot);
            art.live(canvas, tall, top, foot, now);
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            title(canvas, p, s.title, s.titleY * top / s.top + 21);
            lines(canvas, p, s.ink, s.side, top, tall - foot - s.gapFor(tall), s.focus ? 44 : 32);
            float middle = tall - 48;
            p.setColor(s.button);
            canvas.drawCircle(180, middle, 32, p);
            p.setColor(s.controls);
            for (int i = -2; i <= 2; i++) {
                if (i != 0) canvas.drawCircle(180 + i * 64, middle, 7, p);
            }
        }

        private void classic(Canvas canvas, float tall) {
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            canvas.drawColor(c.getColor(R.color.bg));
            p.setColor(c.getColor(R.color.green_900));
            canvas.drawRect(0, 0, ReciteArt.W, 92, p);
            p.setColor(c.getColor(R.color.surface));
            canvas.drawRoundRect(14, 106, 346, tall - 90, 20, 20, p);
            canvas.drawRect(0, tall - 76, ReciteArt.W, tall, p);
            p.setColor(c.getColor(R.color.highlight));
            canvas.drawRect(32, 240, 328, 300, p);
            p.setColor(c.getColor(R.color.green_700));
            canvas.drawCircle(314, tall - 38, 26, p);
            title(canvas, p, 0xFFFFFFFF, 56);
            lines(canvas, p, c.getColor(R.color.ink), 32, 112, tall - 96, 32);
        }

        private void title(Canvas canvas, TextPaint p, int color, float base) {
            p.setTypeface(bold);
            p.setColor(color);
            p.setTextSize(28);
            p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("سورة الضحى", ReciteArt.W / 2, base, p);
            p.setTextAlign(Paint.Align.LEFT);
        }

        private void lines(Canvas canvas, TextPaint p, int color, float side, float top,
                           float bottom, float size) {
            p.setTypeface(quran);
            p.setTextSize(size);
            p.setColor(color);
            Layout l = layout(text, p, Math.round(ReciteArt.W - 2 * side));
            canvas.save();
            canvas.clipRect(0, top, ReciteArt.W, bottom);
            canvas.translate(side, top);
            l.draw(canvas);
            canvas.restore();
        }
    }
}
