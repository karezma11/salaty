package com.salah.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** رسومات قسم «رمضان والعيد» (الشكل «ب»: فوانيس متعلّقة): السما والنجوم والهلال والفانوس. */
final class RamadanArt {

    static final int GOLD = 0xFFE2B04A;
    static final int GOLD_LIGHT = 0xFFF3D27A;
    static final int GREEN = 0xFF0B5D3B;
    static final int NAVY = 0xFF0A2540;

    static final int TAKBEER = 0;
    static final int SONGS = 1;
    static final int DUAS = 2;
    static final int IMSAKIYA = 3;

    private RamadanArt() {
    }

    /** خلفية الليل: أخضر من فوق لكحلي من تحت. */
    static Shader night(float height) {
        return new LinearGradient(0, 0, 0, height * 0.8f, GREEN, NAVY, Shader.TileMode.CLAMP);
    }

    static void star(Canvas cv, Paint p, float x, float y, float r, int alpha) {
        float[][] pts = {{0, -10}, {2.5f, -3}, {10, -3}, {4, 2}, {6, 9}, {0, 5},
                {-6, 9}, {-4, 2}, {-10, -3}, {-2.5f, -3}};
        Path path = new Path();
        float s = r / 10f;
        for (int i = 0; i < pts.length; i++) {
            float px = x + pts[i][0] * s, py = y + pts[i][1] * s;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(GOLD_LIGHT);
        p.setAlpha(alpha);
        cv.drawPath(path, p);
        p.setAlpha(255);
    }

    static void crescent(Canvas cv, Paint p, float x, float y, float r) {
        Path moon = new Path();
        moon.addCircle(x, y, r, Path.Direction.CW);
        Path cut = new Path();
        cut.addCircle(x + r * 0.45f, y - r * 0.3f, r * 0.85f, Path.Direction.CW);
        moon.op(cut, Path.Op.DIFFERENCE);
        p.setStyle(Paint.Style.FILL);
        p.setColor(GOLD);
        cv.drawPath(moon, p);
    }

    /**
     * فانوس كبير متعلّق من فوق (الوحدات زي الرسمة: العرض ٩٢ والطول تحت الحبل ١٢٦)،
     * وجواه أيقونة القسم واسمه.
     */
    static void lantern(Canvas cv, Paint p, float x, float len, int kind, int color,
                        String label, Typeface font, boolean pressed) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(GOLD);
        cv.drawLine(x, 0, x, len, p);
        cv.save();
        cv.translate(x, len);

        p.setStyle(Paint.Style.FILL);
        p.setColor(GOLD_LIGHT);
        p.setAlpha(pressed ? 70 : 26);
        cv.drawCircle(0, 62, 68, p);
        p.setAlpha(255);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(GOLD);
        cv.drawCircle(0, 4, 4, p);

        p.setStyle(Paint.Style.FILL);
        Path top = new Path();
        top.moveTo(-30, 30);
        top.quadTo(0, 2, 30, 30);
        top.close();
        cv.drawPath(top, p);

        Path body = new Path();
        body.moveTo(-36, 30);
        body.lineTo(36, 30);
        body.lineTo(46, 66);
        body.lineTo(30, 112);
        body.lineTo(-30, 112);
        body.lineTo(-46, 66);
        body.close();
        p.setColor(color);
        cv.drawPath(body, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(GOLD);
        cv.drawPath(body, p);

        p.setStyle(Paint.Style.FILL);
        Path bottom = new Path();
        bottom.moveTo(-30, 112);
        bottom.lineTo(30, 112);
        bottom.lineTo(18, 126);
        bottom.lineTo(-18, 126);
        bottom.close();
        cv.drawPath(bottom, p);

        cv.save();
        cv.translate(-19, 36);
        cv.scale(38f / 48f, 38f / 48f);
        icon(cv, p, kind, GOLD_LIGHT);
        cv.restore();

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(14);
        p.setTypeface(font);
        p.setFakeBoldText(true);
        cv.drawText(label, 0, 96, p);
        p.setFakeBoldText(false);
        p.setTypeface(null);
        cv.restore();
    }

    /** أيقونات الأقسام على مربع ٤٨×٤٨. */
    private static void icon(Canvas cv, Paint p, int kind, int color) {
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(2.8f);
        p.setStyle(Paint.Style.STROKE);
        Path path = new Path();
        switch (kind) {
            case TAKBEER:
                path.moveTo(10, 42);
                path.lineTo(10, 26);
                path.quadTo(10, 14, 24, 8);
                path.quadTo(38, 14, 38, 26);
                path.lineTo(38, 42);
                path.moveTo(24, 8);
                path.lineTo(24, 3);
                path.moveTo(5, 42);
                path.lineTo(43, 42);
                cv.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                Path door = new Path();
                door.moveTo(19, 42);
                door.lineTo(19, 31);
                door.arcTo(new RectF(19, 26, 29, 36), 180, 180);
                door.lineTo(29, 42);
                door.close();
                cv.drawPath(door, p);
                break;
            case SONGS:
                path.moveTo(18, 34);
                path.lineTo(18, 11);
                path.lineTo(38, 6);
                path.lineTo(38, 29);
                cv.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawOval(new RectF(7, 30, 19, 40), p);
                cv.drawOval(new RectF(27, 25, 39, 35), p);
                break;
            case DUAS:
                path.moveTo(22, 42);
                path.lineTo(22, 20);
                path.rQuadTo(-3, -9, -6, -4);
                path.rLineTo(-2, 13);
                path.rLineTo(-6, 6);
                path.rLineTo(6, 9);
                path.moveTo(26, 42);
                path.lineTo(26, 20);
                path.rQuadTo(3, -9, 6, -4);
                path.rLineTo(2, 13);
                path.rLineTo(6, 6);
                path.rLineTo(-6, 9);
                path.moveTo(24, 4);
                path.lineTo(24, 10);
                path.moveTo(15, 7);
                path.lineTo(18, 11);
                path.moveTo(33, 7);
                path.lineTo(30, 11);
                cv.drawPath(path, p);
                break;
            default:
                cv.drawRoundRect(new RectF(7, 10, 41, 42), 6, 6, p);
                path.moveTo(7, 19);
                path.lineTo(41, 19);
                path.moveTo(16, 5);
                path.lineTo(16, 14);
                path.moveTo(32, 5);
                path.lineTo(32, 14);
                cv.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                Path moon = new Path();
                moon.addCircle(25, 31, 7.5f, Path.Direction.CW);
                Path cut = new Path();
                cut.addCircle(29, 28, 6.5f, Path.Direction.CW);
                moon.op(cut, Path.Op.DIFFERENCE);
                cv.drawPath(moon, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
    }
}
