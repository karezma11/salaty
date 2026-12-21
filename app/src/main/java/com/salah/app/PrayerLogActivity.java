package com.salah.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** سجل الصلوات: إحصائيات الأسبوع فوق، وتحتها صلوات النهارده للتسجيل. */
public class PrayerLogActivity extends BaseActivity {

    private LinearLayout list;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_simple_list);
        TextView title = findViewById(R.id.screenTitle);
        title.setText("سجل الصلوات");
        Ui.applyNaskh(title, true);
        ((TextView) findViewById(R.id.screenSub)).setText(
                "اضغط على الصلاة لتسجيلها: منفردًا ← جماعة ← إلغاء");
        list = findViewById(R.id.list);
    }

    private void render() {
        list.removeAllViews();
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        PrayerStatsView.fill(stats);
        list.addView(stats);

        TextView today = new TextView(this);
        today.setText("صلوات النهارده");
        today.setTextSize(15);
        today.setTextColor(getColor(R.color.ink));
        Ui.applyNaskh(today, true);
        int side = Math.round(20 * getResources().getDisplayMetrics().density);
        today.setPadding(side, side / 3, side, side / 2);
        list.addView(today);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int p : PrayerLog.FARD) {
            final int prayer = p;
            View row = inflater.inflate(R.layout.item_setting, list, false);
            TextView label = row.findViewById(R.id.label);
            label.setText(PrayerTimes.NAMES[prayer]);
            Ui.applyNaskh(label, true);
            TextView value = row.findViewById(R.id.value);
            value.setText(PrayerLog.label(PrayerLog.state(this, 0, prayer)));
            row.setOnClickListener(v -> {
                int st = PrayerLog.cycle(this, 0, prayer);
                value.setText(PrayerLog.label(st));
                PrayerStatsView.fill(stats);
                // علامات ✓ وزراير «صلّيت» في الإشعارات تفضل زي السجل
                Notifications.updateTimes(this);
                AdhanService.refreshIfRunning();
            });
            list.addView(row);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }
}
