package com.salah.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** أساس شاشات «رمضان والعيد» اللي على شكل قايمة: العنوان، ومؤقت النوم، والمشغّل تحت. */
public abstract class RamadanScreen extends BaseActivity implements Audio.Listener {

    protected LinearLayout list;
    private SleepStrip sleepStrip;
    private PlayerBar player;

    protected void setup(String title, String subtitle) {
        setContentView(R.layout.activity_simple_list);
        TextView t = findViewById(R.id.screenTitle);
        t.setText(title);
        Ui.applyNaskh(t, true);
        ((TextView) findViewById(R.id.screenSub)).setText(subtitle);
        list = findViewById(R.id.list);
        sleepStrip = SleepStrip.aboveList(this);
        View scroll = (View) list.getParent();
        player = PlayerBar.attach(this, (ViewGroup) scroll.getParent());
    }

    /** صف زي صفوف الإعدادات. */
    protected View row(String label, String value, View.OnClickListener click) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_setting, list, false);
        TextView l = row.findViewById(R.id.label);
        l.setText(label);
        Ui.applyNaskh(l, true);
        ((TextView) row.findViewById(R.id.value)).setText(value);
        if (click != null) row.setOnClickListener(click);
        list.addView(row);
        return row;
    }

    /** الشاشة تحدّث صفوفها لما الصوت يتغيّر. */
    protected void refresh() {
    }

    @Override
    public void onAudioChanged() {
        runOnUiThread(() -> {
            player.refresh();
            refresh();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        Audio.attach(this);
        onAudioChanged();
        sleepStrip.resume();
    }

    @Override
    protected void onPause() {
        // الصوت بيكمّل في الخلفية
        Audio.detach(this);
        sleepStrip.pause();
        super.onPause();
    }
}
