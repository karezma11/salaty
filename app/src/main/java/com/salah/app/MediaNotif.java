package com.salah.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;


import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;

/**
 * إشعار التشغيل بشكل مشغّل الصوت بتاع أندرويد (MediaStyle + MediaSession):
 * بيظهر فوق في كارت التشغيل مش في قسم Silent، بخلفية خضرا وأيقونة الهلال،
 * وأزرار بأيقونات، وبيتحكم من شاشة القفل والسماعة البلوتوث.
 */
final class MediaNotif {

    /** اللي الخدمة بتعمله لما المستخدم يضغط من الإشعار أو السماعة. */
    interface Controls {
        void toggle();

        void next();

        void stop();

        /** زرار الهلال: مؤقت النوم. */
        void sleep();
    }

    private static final String CUSTOM_SLEEP = "salaty.sleep";
    private static final String CUSTOM_STOP = "salaty.stop";

    private static Bitmap art;

    private final MediaSession session;
    /** اللي مكتوب في الكارت دلوقتي. */
    private boolean playing;

    MediaNotif(Context c, String tag, Controls controls) {
        session = new MediaSession(c, tag);
        session.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                // السماعة والعربية بيبعتوا «شغّل» و«وقّف» حوالين المكالمة، مش «اعكس»
                if (!playing) controls.toggle();
            }

            @Override
            public void onPause() {
                if (playing) controls.toggle();
            }

            @Override
            public void onSkipToNext() {
                controls.next();
            }

            @Override
            public void onStop() {
                controls.stop();
            }

            @Override
            public void onCustomAction(String action, android.os.Bundle extras) {
                if (CUSTOM_SLEEP.equals(action)) {
                    controls.sleep();
                } else if (CUSTOM_STOP.equals(action)) {
                    controls.stop();
                }
            }
        });
        session.setActive(true);
    }

    void release() {
        session.setActive(false);
        session.release();
    }

    /**
     * يبني الإشعار. next = null لو مفيش "التالي".
     * الأزرار: تشغيل/إيقاف، التالي (لو موجود)، الهلال (مؤقت النوم)، إنهاء.
     */
    Notification build(Context c, String channel, String title, String text, boolean playing,
                       PendingIntent open, PendingIntent toggle, PendingIntent next,
                       PendingIntent sleep, boolean sleepOn, PendingIntent stop) {
        this.playing = playing;
        Bitmap artwork = artwork(c);
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, text)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                .build());
        long actions = PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_PLAY
                | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_STOP;
        if (next != null) actions |= PlaybackState.ACTION_SKIP_TO_NEXT;
        // أندرويد ١٣+ بيرسم أزرار كارت التشغيل من الـ MediaSession مش من أزرار الإشعار،
        // فالهلال و«إنهاء» لازم يبقوا custom actions كمان
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(actions)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN, playing ? 1f : 0f)
                .addCustomAction(new PlaybackState.CustomAction.Builder(CUSTOM_SLEEP,
                        "مؤقت النوم", sleepOn ? R.drawable.ic_sleep_on : R.drawable.ic_sleep)
                        .build())
                .addCustomAction(new PlaybackState.CustomAction.Builder(CUSTOM_STOP,
                        "إنهاء", R.drawable.ic_stop).build())
                .build());

        Notification.Builder b = new Notification.Builder(c, channel)
                .setSmallIcon(Notifications.smallIcon(c))
                .setColor(CARD_BG)
                .setColorized(true)
                .setLargeIcon(artwork)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setDeleteIntent(stop)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setOngoing(playing);

        b.addAction(action(c, playing ? R.drawable.ic_pause : R.drawable.ic_play,
                playing ? "إيقاف مؤقت" : "تشغيل", toggle));
        if (next != null) b.addAction(action(c, R.drawable.ic_next, "التالي", next));
        b.addAction(action(c, sleepOn ? R.drawable.ic_sleep_on : R.drawable.ic_sleep,
                "مؤقت النوم", sleep));
        b.addAction(action(c, R.drawable.ic_stop, "إنهاء", stop));

        // المقفول: تشغيل/إيقاف والهلال وإنهاء («التالي» في المفتوح)
        int[] compact = next != null ? new int[]{0, 2, 3} : new int[]{0, 1, 2};
        b.setStyle(new Notification.MediaStyle()
                .setMediaSession(session.getSessionToken())
                .setShowActionsInCompactView(compact));
        return b.build();
    }

    private static Notification.Action action(Context c, int icon, String label,
                                              PendingIntent pi) {
        return new Notification.Action.Builder(Icon.createWithResource(c, icon), label, pi)
                .build();
    }

    /**
     * صورة الكارت (الشكل ج): أندرويد بيفرشها خلفية للكارت كله، فلازم تبقى هادية:
     * أخضر غامق وهلال ذهبي باهت على جنب، عشان الكلام يفضل مقروء.
     */
    static synchronized Bitmap artwork(Context c) {
        if (art != null) return art;
        int w = 512, h = 512;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(CARD_BG);
        Drawable moon = c.getDrawable(R.drawable.ic_notification);
        if (moon != null) {
            moon = moon.mutate();
            moon.setTint(GOLD);
            moon.setAlpha(90); // باهت
            // على الشمال، بعيد عن الكلام اللي على اليمين
            moon.setBounds(20, 120, 300, 400);
            moon.draw(canvas);
        }
        art = bmp;
        return art;
    }

    static final int CARD_BG = 0xFF085041;
    static final int GOLD = 0xFFE2B04A;
}
