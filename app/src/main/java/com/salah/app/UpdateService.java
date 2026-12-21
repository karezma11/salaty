package com.salah.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.io.File;
import java.io.IOException;

/**
 * تنزيل تحديث التطبيق: بأكتر من اتصال مع بعض، ويكمّل والشاشة مقفولة، ومن مكانه لو وقف.
 * (بدل مدير التنزيل بتاع الموبايل اللي كان بطيء جدًا على بعض الأجهزة.)
 */
public class UpdateService extends Service {

    private static final String ACTION_CANCEL = "com.salah.app.UPDATE_CANCEL";
    private static final int NOTIF_ID = 84;
    private static final int CONNECTIONS = 8;

    static volatile boolean running;
    static volatile int percent = -1;
    /** كل تنزيل ليه رقم؛ تغييره بيلغي اللي قبله. */
    private static volatile int generation;

    static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, UpdateService.class));
        } catch (RuntimeException ignored) {
            // النظام منع الخدمة من الخلفية: هيكمّل أول ما التطبيق يتفتح
        }
    }

    static void stopWork() {
        generation++;
        running = false;
        percent = -1;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // لازم startForeground لكل startForegroundService، حتى لو هنقفل على طول
        startForegroundWith(build("جاري التحضير…", percent));
        if (intent != null && ACTION_CANCEL.equals(intent.getAction())) {
            Updater.cancel(this);
            finish();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        if (Updater.state(this) != Updater.DOWNLOADING || Updater.url(this) == null) {
            finish();
            return START_NOT_STICKY;
        }
        running = true;
        percent = -1;
        work(++generation);
        return START_NOT_STICKY;
    }

    private void work(int mine) {
        Context app = getApplicationContext();
        String url = Updater.url(this);
        long size = Updater.size(this);
        File file = Updater.file(this);
        boolean wifiOnly = Updater.wifiOnly(this);
        new Thread(() -> {
            PowerManager.WakeLock wake = null;
            WifiManager.WifiLock wifi = null;
            try {
                PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "salaty:update");
                wake.acquire(60 * 60 * 1000L);
                WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
                wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "salaty:update");
                wifi.acquire();
            } catch (RuntimeException ignored) {
            }
            boolean done = false;
            String error = null;
            try {
                done = SegmentedDownload.fetch(url, size, file, CONNECTIONS,
                        SegmentedDownload.CHUNK, new SegmentedDownload.Control() {
                            private long lastShown;

                            @Override
                            public boolean cancelled() {
                                return mine != generation;
                            }

                            @Override
                            public void await() throws InterruptedException {
                                while (wifiOnly && !cancelled() && !Downloads.onWifi(app)) {
                                    update("مستني الواي فاي", percent);
                                    Thread.sleep(3000);
                                }
                            }

                            @Override
                            public synchronized void progress(long got, long total) {
                                if (cancelled()) return;
                                percent = (int) (got * 100 / total);
                                long now = android.os.SystemClock.elapsedRealtime();
                                if (now - lastShown < 1000) return;
                                lastShown = now;
                                update(Ui.arabicDigits(got / 1048576) + " من "
                                        + Ui.arabicDigits(total / 1048576) + " ميجا", percent);
                            }
                        });
            } catch (IOException e) {
                error = "التنزيل وقف. اتأكد من النت والمساحة وجرّب تاني، وهيكمّل من مكانه.";
            } finally {
                if (wifi != null && wifi.isHeld()) wifi.release();
                if (wake != null && wake.isHeld()) wake.release();
            }
            if (mine != generation) return; // اتلغى أو بدأ غيره
            if (error != null) Updater.fail(app, error);
            else if (done) Updater.onComplete(app);
            running = false;
            finish();
        }).start();
    }

    private void finish() {
        stopForeground(true);
        stopSelf();
    }

    private void update(String text, int progress) {
        android.app.NotificationManager nm =
                getSystemService(android.app.NotificationManager.class);
        if (nm != null && running) nm.notify(NOTIF_ID, build(text, progress));
    }

    private Notification build(String text, int progress) {
        Notifications.ensureChannels(this);
        PendingIntent cancel = PendingIntent.getService(this, 83,
                new Intent(this, UpdateService.class).setAction(ACTION_CANCEL),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, Notifications.CH_RECITATION)
                .setSmallIcon(R.drawable.ic_notification_download)
                .setColor(Notifications.accent(this))
                .setContentTitle("تحديث صلاتي " + Updater.version(this))
                .setContentText(text)
                .setContentIntent(Notifications.openApp(this))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "إلغاء", cancel).build());
        if (progress >= 0) b.setProgress(100, progress, false);
        return b.build();
    }

    private void startForegroundWith(Notification n) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }
}
