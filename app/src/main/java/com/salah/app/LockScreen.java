package com.salah.app;

import android.app.KeyguardManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

/**
 * أساس الشاشات اللي بتفتح فوق القفل (الأذان، ومنبّه الفجر والسحور): بتنوّر الشاشة وتبان من غير
 * ما تفك القفل. النظام هو اللي بيفتحها من الإشعار (full screen intent)، وعلى موبايلات كتير ممكن
 * يمنعها، فالإشعار لازم يفضل فيه كل حاجة مهمة (زرار الإيقاف قبل أي حاجة).
 */
abstract class LockScreen extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // قبل الرسمة ما تجهز: أخضر غامق مش أبيض يبهر العين بالليل
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF052A1D));
        // الرسمة تاخد الشاشة كلها لحد ورا شريط الحالة
        getWindow().setStatusBarColor(0);
        getWindow().setNavigationBarColor(0);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }

    protected boolean locked() {
        KeyguardManager km = getSystemService(KeyguardManager.class);
        return km != null && km.isKeyguardLocked();
    }

    /** يسيب الشاشة تطفي عادي (بعد ما الصوت يخلص). */
    protected void letScreenSleep() {
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
}
