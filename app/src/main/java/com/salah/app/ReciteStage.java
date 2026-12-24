package com.salah.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.widget.ScrollView;

/**
 * المسرح ورا النص: الخلفية والكلام والكلمة المنوّرة. بيتحرك بس والتلاوة شغّالة،
 * وساعة القراية من غير صوت بيرسم مع اللف وخلاص عشان البطارية.
 */
final class ReciteStage extends View {

    /** بيملا الحالة قبل كل رسمة، ويرجّع: STOP أو MOVE، أو WAIT = الصوت واقف مؤقتًا، اسأل كمان شوية. */
    interface Source {
        int tick(ReciteNow now, long uptime);
    }

    static final int STOP = 0, MOVE = 33, WAIT = 250;

    final ReciteNow now = new ReciteNow();
    final ReciteStyle style;
    /** من ٠ (الآية كلها) لـ ١٢. */
    int light;
    /** مكان الآية الشغالة، أو null. */
    RecitePage.Aya aya;
    /** وضع الحفظ: علامات الآيات بس. */
    boolean hide;

    private final boolean still;
    private final ReciteInk ink = new ReciteInk();
    private final ReciteText body;
    private final ScrollView scroll;
    private final View player, bar;
    private Source source;
    private ReciteArt art;
    private Bitmap back;
    /** العرض المتصغّر في شاشة الاختيار محتاج تنعيم. */
    private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
    private int builtW, builtH, builtTop, builtFoot;
    private boolean running;
    private long last;
    private final Runnable step = this::step;

    ReciteStage(Context c, ReciteStyle style, ReciteText body, ScrollView scroll, View player,
                View bar) {
        super(c);
        this.style = style;
        this.body = body;
        this.scroll = scroll;
        this.player = player;
        this.bar = bar;
        still = Prefs.lessMotion(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        // شريط مؤقت النوم بيظهر ويختفي لوحده، فمكان النص بيتغيّر من غير لفّ
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (t != ot || b != ob) invalidate();
        });
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            // من غير تلاوة المركب والشمس ماشيين مع القراية نفسها
            if (running) repaint();
            else refresh();
        });
    }

    void source(Source s) {
        source = s;
    }

    /** يبدأ الحركة، أو يكمّلها لو شغّالة. */
    void start() {
        if (!running) {
            running = true;
            last = SystemClock.uptimeMillis();
        }
        removeCallbacks(step);
        step();
        // نور جديد مع «تقليل الحركة»: مايستناش الكلمة اللي بعدها
        repaint();
    }

    void stop() {
        running = false;
        removeCallbacks(step);
    }

    /** رسمة واحدة بالحالة الجديدة، من غير حركة. */
    void refresh() {
        if (source != null) source.tick(now, SystemClock.uptimeMillis());
        if (still) freeze();
        repaint();
    }

    private void step() {
        long time = SystemClock.uptimeMillis();
        int word = now.word, ayah = now.ayah;
        boolean read = now.read;
        int wait = source == null ? STOP : source.tick(now, time);
        running = wait != STOP;
        boolean moving = wait == MOVE && !still;
        // الصوت وقف: ساعة الحركة بتقف مكانها وتكمّل منه، من غير نطّة
        if (moving) now.t += Math.min(100, time - last);
        last = time;
        if (still) freeze();
        if (moving || !running || word != now.word || ayah != now.ayah || read != now.read) {
            repaint();
        }
        if (!running) return;
        // الكلمة وهي بتتنقل والوردة وهي بتلف محتاجين كل فريم، والباقي هادي
        if (moving && (now.since < ReciteNow.FADE_MS || now.turn < 1)) postOnAnimation(step);
        else postDelayed(step, wait);
    }

    /** «تقليل الحركة»: الكلمة بتنوّر مرة واحدة من غير ما تتملى أو تتزحلق. */
    private void freeze() {
        now.said = now.word < 0 ? 0 : 1;
        now.since = 60_000;
        now.lit = now.read ? 0 : 1;
        now.turn = 1;
    }

    private void repaint() {
        invalidate();
        if (bar != null) bar.invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (body.plain) {
            c.drawColor(style.edgeTop);
            return;
        }
        try {
            paint(c);
        } catch (RuntimeException e) {
            // أي مشكلة في الرسم على موبايل غريب: الكلام يفضل مقري والتلاوة شغّالة
            body.plain = true;
            body.mark[0] = style.mark;
            post(body::invalidate);
        }
    }

    private void paint(Canvas c) {
        now.hide = hide;
        float u = getWidth() / ReciteArt.W;
        int textTop = scroll.getTop(), textBottom = scroll.getBottom();
        int foot = player.getHeight();
        if (getWidth() != builtW || getHeight() != builtH || textTop != builtTop
                || foot != builtFoot) {
            build(textTop, foot);
        }
        if (back == null) {
            c.drawColor(style.edgeTop);
        } else {
            c.drawBitmap(back, 0, 0, smooth);
            int save = c.save();
            c.scale(u, u);
            art.live(c, getHeight() / u, textTop / u, foot / u, now);
            c.restoreToCount(save);
        }
        RecitePage page = body.page();
        if (page == null) return;
        float x = body.getLeft() + body.getTotalPaddingLeft();
        float y = textTop + body.getTop() + body.getTotalPaddingTop() - scroll.getScrollY();
        // الحروف بتقف عند حدود النص، والنور نفسه بيعدّيها بالراحة
        float glow = hide ? 0 : 60 * u;
        int save = c.save();
        c.clipRect(0, textTop - glow, getWidth(), textBottom + glow);
        c.translate(x, y);
        if (hide) {
            page.draw(c, page.lineAt(textTop - y), page.lineAt(textBottom - y),
                    style.ink & 0xFFFFFF, null, style.mark);
        } else {
            ink.draw(c, page, style, light, now, now.on ? aya : null, textTop - y, textBottom - y,
                    body.getLayout().getWidth(), u, scroll.canScrollVertically(-1),
                    scroll.canScrollVertically(1));
        }
        c.restoreToCount(save);
    }

    /** الجزء الثابت من الخلفية بيترسم مرة واحدة على جنب ويتحفظ صورة. */
    private void build(int textTop, int foot) {
        builtW = getWidth();
        builtH = getHeight();
        builtTop = textTop;
        builtFoot = foot;
        final int w = builtW, h = builtH;
        final ReciteArt fresh = ReciteArt.of(style.id);
        fresh.scale = w / ReciteArt.W;
        fresh.quran = Ui.quranTypeface(getContext());
        fresh.bold = Ui.boldTypeface(getContext());
        new Thread(() -> {
            Bitmap picture;
            try {
                picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(picture);
                c.scale(fresh.scale, fresh.scale);
                c.drawColor(style.edgeTop);
                fresh.still(c, h / fresh.scale, textTop / fresh.scale, foot / fresh.scale);
            } catch (RuntimeException | OutOfMemoryError e) {
                return; // لون الشكل بيفضل لوحده ورا الكلام
            }
            post(() -> {
                if (w != builtW || h != builtH || textTop != builtTop || foot != builtFoot) return;
                art = fresh;
                back = picture;
                repaint();
            });
        }).start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
