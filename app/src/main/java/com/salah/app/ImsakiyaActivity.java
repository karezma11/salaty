package com.salah.app;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * إمساكية رمضان (الشكل «ب»): كارت كبير لليوم المختار، وتحته أيام الشهر كله، ومشاركة
 * الشهر صورة. الحساب على الجهاز لمدينة المستخدم.
 */
public class ImsakiyaActivity extends BaseActivity {

    private static final int BG = 0xFFF6F4EF;
    private static final int INK = 0xFF17211C;

    private float d;
    private int[] days;
    private final List<View> rows = new ArrayList<>();
    private int selected;

    private TextView bigDay, bigDate;
    private final TextView[] tiles = new TextView[3];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        days = Ramadan.monthDays(Calendar.getInstance(), Prefs.hijriOffset(this));
        if (days.length == 0) {
            finish();
            return;
        }
        // في رمضان: النهارده. قبله: أول يوم
        selected = Math.max(0, Math.min(days.length - 1, -days[0]));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);
        root.addView(card(), match());

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), dp(10), dp(12), dp(10));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        for (int i = 0; i < days.length; i++) {
            View row = dayRow(i);
            rows.add(row);
            LinearLayout.LayoutParams lp = match();
            lp.bottomMargin = dp(7);
            list.addView(row, lp);
        }

        TextView share = text("مشاركة الإمساكية صورة", 17, 0xFFFFFFFF, true);
        share.setGravity(Gravity.CENTER);
        share.setBackground(round(RamadanArt.GREEN, 16));
        share.setPadding(dp(12), dp(14), dp(12), dp(14));
        share.setOnClickListener(v -> share());
        LinearLayout.LayoutParams slp = match();
        slp.setMargins(dp(12), dp(6), dp(12), dp(12));
        root.addView(share, slp);
        setContentView(root);

        select(selected);
        scroll.post(() -> scroll.scrollTo(0, rows.get(selected).getTop()));
    }

    // ---------- الشاشة ----------

    private View card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(14), dp(16), dp(14), dp(16));
        card.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{RamadanArt.GREEN, RamadanArt.NAVY}));
        TextView title = text("☾  إمساكية رمضان "
                        + Ui.arabicDigits(Hijri.plusDays(this, days[0]).year) + "  ·  "
                        + Prefs.city(this), 13, RamadanArt.GOLD_LIGHT, false);
        card.addView(title);
        bigDay = text("", 30, 0xFFFFFFFF, true);
        card.addView(bigDay);
        bigDate = text("", 13, 0xFFCFEBDD, false);
        card.addView(bigDate);

        LinearLayout tileRow = new LinearLayout(this);
        String[] names = {"الإمساك", "المغرب", "العشاء"};
        for (int i = 0; i < 3; i++) {
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(4), dp(8), dp(4), dp(8));
            boolean gold = i == 1;
            tile.setBackground(round(gold ? RamadanArt.GOLD : 0x1AFFFFFF, 16));
            int ink = gold ? 0xFF073D28 : 0xFFFFFFFF;
            tile.addView(text(names[i], 12, ink, false));
            tiles[i] = text("", 22, ink, true);
            tile.addView(tiles[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(4), dp(10), dp(4), 0);
            tileRow.addView(tile, lp);
        }
        card.addView(tileRow, match());
        TextView note = text("التاريخ حسابي وممكن يفرق يوم عن الرؤية", 11, 0xFF9FC9B8, false);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note);
        return card;
    }

    private View dayRow(int i) {
        double[] t = Scheduler.timesFor(this, days[i]);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));

        TextView num = text(Ui.arabicDigits(i + 1), 14, RamadanArt.GREEN, true);
        num.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0xFFE3F1EA);
        num.setBackground(circle);
        row.addView(num, new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView when = text(dateText(days[i], "EEEE d MMMM"), 13, INK, false);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wlp.setMarginStart(dp(10));
        row.addView(when, wlp);

        TextView times = text("إمساك " + clock(Ramadan.imsak(t[PrayerTimes.FAJR]))
                + "  ·  مغرب " + clock(t[PrayerTimes.MAGHRIB]), 13, INK, true);
        row.addView(times);
        row.setOnClickListener(v -> select(i));
        return row;
    }

    private void select(int i) {
        selected = i;
        double[] t = Scheduler.timesFor(this, days[i]);
        bigDay.setText(Ui.arabicDigits(i + 1) + " رمضان");
        bigDate.setText(dateText(days[i], "EEEE d MMMM yyyy")
                + "  ·  الفجر " + clock(t[PrayerTimes.FAJR]));
        tiles[0].setText(clock(Ramadan.imsak(t[PrayerTimes.FAJR])));
        tiles[1].setText(clock(t[PrayerTimes.MAGHRIB]));
        tiles[2].setText(clock(t[PrayerTimes.ISHA]));
        for (int k = 0; k < rows.size(); k++) {
            GradientDrawable bg = round(0xFFFFFFFF, 14);
            if (k == i) bg.setStroke(dp(2), RamadanArt.GOLD);
            rows.get(k).setBackground(bg);
            // الأيام اللي فاتت باهتة
            rows.get(k).setAlpha(days[k] < 0 ? 0.55f : 1f);
        }
    }

    // ---------- أدوات ----------

    private static String clock(double hours) {
        String time = PrayerTimes.format(hours);
        int sp = time.indexOf(' ');
        return TimesCard.digits(sp > 0 ? time.substring(0, sp) : time);
    }

    private static String dateText(int offset, String pattern) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, offset);
        return new SimpleDateFormat(pattern, new Locale("ar")).format(c.getTime());
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    private static LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * d);
        return g;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        Ui.applyNaskh(t, bold);
        return t;
    }

    // ---------- المشاركة ----------

    private void share() {
        try {
            File dir = new File(getCacheDir(), "share");
            dir.mkdirs();
            File out = new File(dir, "imsakiya.png");
            Bitmap bmp = render();
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            bmp.recycle();
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", out);
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                    .setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "مشاركة الإمساكية"));
        } catch (Throwable t) {
            Toast.makeText(this, "تعذّرت المشاركة", Toast.LENGTH_SHORT).show();
        }
    }

    /** جدول الشهر كله صورة، من اليمين للشمال. */
    private Bitmap render() {
        int w = 1080, head = 330, line = 54;
        int h = head + line * days.length + 90;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(RamadanArt.night(h));
        cv.drawRect(0, 0, w, h, p);
        p.setShader(null);
        RamadanArt.crescent(cv, p, w / 2f, 70, 34);
        RamadanArt.star(cv, p, 180, 80, 14, 220);
        RamadanArt.star(cv, p, 900, 110, 16, 220);
        RamadanArt.star(cv, p, 320, 50, 9, 160);

        Typeface font = Ui.naskhTypeface(this);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTextAlign(Paint.Align.CENTER);
        if (font != null) text.setTypeface(font);
        text.setColor(RamadanArt.GOLD_LIGHT);
        text.setTextSize(58);
        cv.drawText("إمساكية رمضان "
                + Ui.arabicDigits(Hijri.plusDays(this, days[0]).year), w / 2f, 180, text);
        text.setColor(0xFFCFEBDD);
        text.setTextSize(34);
        cv.drawText(Prefs.city(this), w / 2f, 232, text);

        String[] cols = {"رمضان", "اليوم", "الإمساك", "الفجر", "المغرب", "العشاء"};
        float[] x = {990, 800, 590, 430, 270, 110};
        p.setColor(RamadanArt.GOLD);
        cv.drawRoundRect(new RectF(30, head - 62, w - 30, head - 6), 18, 18, p);
        text.setColor(0xFF073D28);
        text.setTextSize(32);
        for (int c = 0; c < cols.length; c++) cv.drawText(cols[c], x[c], head - 23, text);

        text.setTextSize(31);
        for (int i = 0; i < days.length; i++) {
            float top = head + line * i;
            if (i % 2 == 0) {
                p.setColor(0x14FFFFFF);
                cv.drawRect(30, top, w - 30, top + line, p);
            }
            double[] t = Scheduler.timesFor(this, days[i]);
            String[] cells = {Ui.arabicDigits(i + 1), dateText(days[i], "EEEE d/M"),
                    clock(Ramadan.imsak(t[PrayerTimes.FAJR])), clock(t[PrayerTimes.FAJR]),
                    clock(t[PrayerTimes.MAGHRIB]), clock(t[PrayerTimes.ISHA])};
            for (int c = 0; c < cells.length; c++) {
                text.setColor(c == 4 ? RamadanArt.GOLD_LIGHT : 0xFFFFFFFF);
                cv.drawText(cells[c], x[c], top + 39, text);
            }
        }
        text.setColor(0xFF9FC9B8);
        text.setTextSize(28);
        cv.drawText("تطبيق صلاتي · التاريخ حسابي وممكن يفرق يوم عن الرؤية", w / 2f, h - 34, text);
        return bmp;
    }
}
