package com.salah.app;

import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.io.IOException;

/**
 * صوت منبّه الفجر: رنّات هادية بتعلى بالراحة على صوت المنبّه، واهتزاز. بيقف من الشاشة أو من
 * الإشعار أو لوحده بعد ١٠ دقايق، ولو الأذان بدأ بيسكت ويسيبه.
 */
public class WakeService extends Service {

    static final long MAX_MS = 10 * 60000L;
    private static final long RAMP_MS = 40000L;

    private static WakeService running;

    private final Handler main = new Handler(Looper.getMainLooper());
    private long startedAt;
    private MediaPlayer player;
    private Vibrator vibrator;
    private PowerManager.WakeLock lock;
    private AudioFocusRequest focus;
    private AudioAttributes attrs;
    private boolean vibrates;
    /** ساكت عشان مكالمة. */
    private boolean hushed;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (running != WakeService.this) return;
            long passed = SystemClock.elapsedRealtime() - startedAt;
            if (AdhanService.isOn()) {
                WakeAlarm.stop(WakeService.this);
            } else if (passed >= MAX_MS) {
                WakeAlarm.timedOut(WakeService.this);
            } else {
                volume(passed);
                boolean call = SoundFocus.inCall(WakeService.this);
                if (call != hushed) hush(call);
                main.postDelayed(this, 500);
            }
        }
    };

    static boolean isOn() {
        return running != null;
    }

    /** بدأ يرن إمتى (elapsedRealtime)، أو 0: نور الشاشة بيكمّل من مكانه لو اتقفلت واتفتحت. */
    static long since() {
        WakeService s = running;
        return s == null ? 0 : s.startedAt;
    }

    static void end() {
        WakeService s = running;
        if (s != null) s.finish();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(WakeAlarm.ID, WakeAlarm.notification(this),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(WakeAlarm.ID, WakeAlarm.notification(this));
            }
        } catch (RuntimeException e) {
            // من ١٢ لفوق النظام بيشيل شرط الإشعار قبل ما يرفض، فالخروج هنا مابيوقعش التطبيق
            if (running == null) {
                WakeAlarm.fallback(this, e);
                stopSelf();
            }
            return START_NOT_STICKY;
        }
        if (running != null) return START_NOT_STICKY;
        running = this;
        startedAt = SystemClock.elapsedRealtime();
        // «إيقاف» اتداس قبل ما الخدمة تلحق تبدأ
        if (WakeAlarm.ringing(this) == WakeAlarm.NONE) {
            finish();
            return START_NOT_STICKY;
        }
        begin();
        return START_NOT_STICKY;
    }

    private void begin() {
        hushed = false;
        attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            if (pm != null) {
                lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "salaty:wake");
                lock.acquire(MAX_MS + 60000L);
            }
            // اللي نايم على تلاوة أو إذاعة: المنبّه مايرنّش فوقها
            RecitationPlayer.pause();
            Audio.pause();
            AudioManager am = getSystemService(AudioManager.class);
            if (am != null) {
                focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(attrs).build();
                am.requestAudioFocus(focus);
            }
        } catch (RuntimeException ignored) {
            // كل ده تحسين، المهم الصوت
        }
        boolean sound = play(attrs, true) || play(attrs, false);
        AdhanCheck.record(this, !sound ? "منبّه الفجر: الصوت فشل"
                : AdhanCheck.alarmVolume(this) == 0 ? "منبّه الفجر رن — بس صوت المنبّه على صفر"
                : "منبّه الفجر رن");
        // من غير صوت الاهتزاز هو اللي فاضل، حتى لو مقفول
        vibrates = WakeAlarm.vibrates(this) || !sound;
        if (vibrates) vibrate();
        main.post(tick);
    }

    /** المنبّه بيسكت طول المكالمة، وبيرجع يرن بعدها. */
    private void hush(boolean on) {
        hushed = on;
        try {
            if (player != null) {
                if (on) player.pause();
                else player.start();
            }
            if (on && vibrator != null) vibrator.cancel();
        } catch (RuntimeException ignored) {
        }
        if (!on && vibrates) vibrate();
    }

    /** own: رنّة التطبيق، وإلا نغمة المنبّه بتاعة الموبايل. */
    private boolean play(AudioAttributes attrs, boolean own) {
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(attrs);
            if (own) {
                try (AssetFileDescriptor f = getAssets().openFd("alarm/wake.wav")) {
                    mp.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
                }
            } else {
                mp.setDataSource(this,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            }
            mp.setLooping(true);
            mp.prepare();
            player = mp;
            volume(0);
            mp.start();
            return true;
        } catch (IOException | RuntimeException e) {
            player = null;
            mp.release();
            return false;
        }
    }

    /** من ١٠٪ لـ ١٠٠٪ في ٤٠ ثانية، بالتربيع عشان الودن تحس إنه بيعلى بانتظام. */
    private void volume(long passed) {
        if (player == null) return;
        float f = WakeAlarm.ramps(this) ? Math.min(1f, passed / (float) RAMP_MS) : 1f;
        float v = 0.1f + 0.9f * f * f;
        try {
            player.setVolume(v, v);
        } catch (IllegalStateException ignored) {
        }
    }

    private void vibrate() {
        try {
            vibrator = getSystemService(Vibrator.class);
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createWaveform(
                        new long[]{0, 300, 250, 300, 1650}, 0), attrs);
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void release() {
        main.removeCallbacks(tick);
        if (running == this) running = null;
        if (player != null) {
            try {
                player.stop();
            } catch (IllegalStateException ignored) {
            }
            player.release();
            player = null;
        }
        try {
            if (lock != null && lock.isHeld()) lock.release();
            if (vibrator != null) vibrator.cancel();
            AudioManager am = getSystemService(AudioManager.class);
            if (am != null && focus != null) am.abandonAudioFocusRequest(focus);
        } catch (RuntimeException ignored) {
        }
        vibrator = null;
        focus = null;
        lock = null;
    }

    private void finish() {
        release();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        release();
        super.onDestroy();
    }
}
