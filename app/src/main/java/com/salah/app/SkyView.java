package com.salah.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.Calendar;

/**
 * «السما الحيّة» ورا رأس الرئيسية. بتقرا المواقيت والتاريخ الهجري بنفسها وبتتحدّث كل دقيقة،
 * والنجوم بتلمع بالليل لو الحركة مش متقفلة. بتقف خالص أول ما الشاشة تستخبى.
 */
final class SkyView extends View {

    /** لمعة النجوم حوالي ١٤ مرة في الثانية: أكتر من كده بطارية على الفاضي. */
    private static final int FRAME = 70;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable minute = this::everyMinute;
    private final Runnable twinkle = this::everyFrame;
    private final Rect seen = new Rect();
    private final float d;
    private SkyArt.Scene scene;
    private boolean moving;
    /** مكان الكلام بالبكسل؛ صفر = لسه مانعرفش. */
    private float headerBottom, textLeft;

    SkyView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        // زينة بس، والوقت مكتوب في الرأس
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * الكلام اللي السما لازم تفضل غامقة وراه. header صف المدينة والتاريخ، وtexts الرأس كله.
     * لازم يكونوا مرصوصين في نفس مكان السما. من غيرها بنفترض إن الكلام في النص اليمين.
     */
    void avoid(View header, ViewGroup texts) {
        texts.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            float bottom = header.getBottom();
            float left = leftOf(texts, header, 0);
            // العدّ بيتغيّر كل ثانية: بنضيّق على طول، وبنوسّع بس لما الفرق يستاهل
            boolean fits = left >= textLeft - 2 * d && left < textLeft + 30 * d;
            if (fits && Math.abs(bottom - headerBottom) < 2 * d) return;
            headerBottom = bottom;
            if (!fits) textLeft = left;
            rebuild();
        });
    }

    /** أول الكلام من الشمال تحت صف المدينة. */
    private static float leftOf(ViewGroup g, View skip, float x) {
        float min = Float.MAX_VALUE;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v == skip || v.getVisibility() != VISIBLE) continue;
            float at = x + v.getLeft();
            if (v instanceof ViewGroup) {
                min = Math.min(min, leftOf((ViewGroup) v, skip, at));
            } else if (v instanceof TextView) {
                Layout text = ((TextView) v).getLayout();
                if (text == null || text.getLineCount() == 0) continue;
                if (v.getBackground() == null) {
                    float line = text.getLineLeft(0);
                    for (int k = 1; k < text.getLineCount(); k++) {
                        line = Math.min(line, text.getLineLeft(k));
                    }
                    at += ((TextView) v).getTotalPaddingLeft() + line;
                }
                min = Math.min(min, at);
            }
        }
        return min;
    }

    // ---------- التحديث ----------

    private void everyMinute() {
        rebuild();
        handler.postDelayed(minute, 60_000 - System.currentTimeMillis() % 60_000);
    }

    private void everyFrame() {
        // لو الرئيسية متمرّرة لتحت، السما مش باينة فمفيش داعي نرسم
        if (getLocalVisibleRect(seen)) invalidate();
        handler.postDelayed(twinkle, FRAME);
    }

    private void rebuild() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        try {
            Context c = getContext();
            Calendar now = Calendar.getInstance();
            double hours = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            double declination = PrayerTimes.sunPosition(Hijri.jd(now) - 0.5 + hours / 24)[0];
            scene = new SkyArt.Scene(
                    new SkyArt.Place(w, h, headerBottom > 0 ? headerBottom : h * 0.31f,
                            textLeft > 0 ? textLeft : w * 0.42f),
                    SkyArt.at(hours, Scheduler.timesFor(c, 0), Prefs.lat(c), declination,
                            Hijri.today(c).day));
        } catch (Exception e) {
            // زينة: لو الحساب فشل يفضل آخر شكل
        }
        handler.removeCallbacks(twinkle);
        moving = scene != null && scene.sky.night > 0.05f && !Prefs.lessMotion(getContext());
        if (moving && isShown()) handler.postDelayed(twinkle, FRAME);
        invalidate();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        handler.removeCallbacks(minute);
        handler.removeCallbacks(twinkle);
        if (visible) everyMinute();
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(minute);
        handler.removeCallbacks(twinkle);
        super.onDetachedFromWindow();
    }

    // ---------- الرسم ----------

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        // السما بتاخد طول الرأس، ومابتكبّروش
        setMeasuredDimension(getDefaultSize(0, widthSpec),
                MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                        ? MeasureSpec.getSize(heightSpec) : 0);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        rebuild();
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (scene == null) {
            cv.drawColor(RamadanArt.GREEN);
            return;
        }
        // باقي القسمة عشان الكسور ماتضيعش لما الموبايل يفضل شغّال أيام
        SkyArt.paint(cv, paint, scene,
                moving ? SystemClock.uptimeMillis() % 1_000_000 / 1000f : -1);
    }
}
