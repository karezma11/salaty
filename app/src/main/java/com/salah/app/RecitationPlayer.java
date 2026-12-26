package com.salah.app;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import java.io.File;
import java.io.IOException;

/**
 * تشغيل التلاوة آية بعد آية.
 * بيفضل شغال حتى لو الشاشة اتقفلت، وبيخطر الشاشة والخدمة بالآية الحالية.
 */
public final class RecitationPlayer {

    public interface Listener {
        /** تغيّرت الآية الجارية. */
        void onAyah(int sura, int ayah);

        /** خلصت السورة أو وقف التشغيل. */
        void onStopped();

        /** وقفت مؤقتًا أو كمّلت، من أي مكان (زرار، إشعار، مكالمة). */
        void onPauseChanged();
    }

    private static MediaPlayer player;
    private static Context app;
    /** شاشة السورة، بتروح وتيجي. */
    private static Listener listener;
    /** الخدمة اللي بتعرض الإشعار، بتفضل طول التشغيل. */
    private static Listener watcher;
    private static int sura;
    private static int ayah;
    private static int lastAyah;
    private static boolean paused;
    /** واقفة عشان مكالمة، وهتكمّل لوحدها لما تخلص. */
    private static boolean held;
    /** ملف الآية جهز. السؤال عن مكانه أو تشغيله قبل كده بيطلّع خطأ بيوقّف التلاوة. */
    private static boolean ready;
    private static final SoundFocus focus = new SoundFocus(new SoundFocus.Player() {
        @Override
        public void onSilence(boolean comesBack) {
            // اللي المستخدم وقّفها بإيده مش هتكمّل بعد المكالمة
            boolean byUs = isActive() && (held || !paused);
            pause();
            held = byUs && comesBack;
        }

        @Override
        public void onTurn() {
            if (held) resume();
        }
    });

    /** تكرار كل آية (1 = مرة واحدة). */
    private static int repeatEach = 1;
    private static int playedTimes;
    /** نطاق التكرار داخل السورة، و0 يعني السورة كلها. */
    private static int rangeFrom, rangeTo;
    private static int rangeRepeats = 1;
    private static int rangeDone;
    /** يكمّل للسورة اللي بعدها لوحده. */
    private static boolean continuous;
    /** قايمة سور بترتيب معيّن (قوائم «استمع للقرآن»)، أو null = السورة اللي بعدها في المصحف. */
    private static int[] suraQueue;
    private static int queuePos;
    private static float speed = 1.0f;
    /** صوت التلاوة (مؤقت النوم بيوطّيه في آخر آية). */
    private static float volume = 1f;

    private RecitationPlayer() {
    }

    public static int currentSura() {
        return sura;
    }

    public static int currentAyah() {
        return ayah;
    }

    public static int lastAyah() {
        return lastAyah;
    }

    public static boolean isPlaying() {
        try {
            return player != null && player.isPlaying();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    /** واقفة بإيد المستخدم أو عشان مكالمة، مش السكتة اللي بين آية والتانية. */
    static boolean isPaused() {
        return player != null && paused;
    }

    public static boolean isActive() {
        return player != null;
    }

    public static int repeatEach() {
        return repeatEach;
    }

    public static void setRepeatEach(int n) {
        repeatEach = Math.max(1, n);
        playedTimes = 0;
    }

    public static int rangeFrom() {
        return rangeFrom;
    }

    public static int rangeTo() {
        return rangeTo;
    }

    public static int rangeRepeats() {
        return rangeRepeats;
    }

    /** يحدد مقطع للتكرار؛ from=0 يلغي النطاق. */
    public static void setRange(int from, int to, int repeats) {
        rangeFrom = Math.max(0, from);
        rangeTo = Math.max(0, to);
        rangeRepeats = Math.max(1, repeats);
        rangeDone = 0;
    }

    public static boolean continuous() {
        return continuous;
    }

    public static void setContinuous(boolean on) {
        continuous = on;
    }

    public static float speed() {
        return speed;
    }

    /** يغيّر سرعة التلاوة فورًا. */
    public static void setSpeed(float s) {
        speed = Math.max(0.5f, Math.min(2.0f, s));
        applySpeed();
    }

    private static void applySpeed() {
        try {
            if (player != null && player.isPlaying()) {
                player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
            }
        } catch (Exception ignored) {
            // بعض الأجهزة مش بتدعم تغيير السرعة
        }
    }

    /** يغيّر صوت التلاوة (من ٠ لـ ١)، ومؤقت النوم بيستخدمه للتوطية. */
    static void setVolume(float v) {
        volume = Math.max(0f, Math.min(1f, v));
        try {
            if (player != null) player.setVolume(volume, volume);
        } catch (IllegalStateException ignored) {
        }
    }

    /** الوقت الباقي في الآية الشغالة، أو 0 لو مش معروف. */
    static long ayahRemainingMs() {
        try {
            if (player == null || !player.isPlaying()) return 0;
            int d = player.getDuration();
            if (d <= 0) return 0;
            float sp = speed > 0 ? speed : 1f;
            return (long) (Math.max(0, d - player.getCurrentPosition()) / sp);
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    /** مكاننا في ملف الآية بالمللي ثانية، أو −1 لو مش شغّالة. */
    static int positionMs() {
        try {
            // السؤال قبل ما الملف يجهز بيطلّع خطأ بيوقّف التلاوة، فـ isPlaying الأول
            return player != null && player.isPlaying() ? player.getCurrentPosition() : -1;
        } catch (IllegalStateException e) {
            return -1;
        }
    }

    /** مكان الصوت وهو واقف، أو −1. */
    static int pausedMs() {
        try {
            return isPaused() && ready ? player.getCurrentPosition() : -1;
        } catch (IllegalStateException e) {
            return -1;
        }
    }

    /** طول ملف الآية الشغالة بالمللي ثانية، أو −1. */
    static int durationMs() {
        try {
            return player != null && ready && (paused || player.isPlaying())
                    ? player.getDuration() : -1;
        } catch (IllegalStateException e) {
            return -1;
        }
    }

    /** تربط الشاشة بالتشغيل الجاري من غير ما تبدأ من الأول. */
    public static void attach(Listener l) {
        listener = l;
    }

    /** تفصل الشاشة من غير ما توقف التلاوة. */
    public static void detach(Listener l) {
        if (listener == l) listener = null;
    }

    public static void setWatcher(Listener w) {
        watcher = w;
    }

    private static void fireAyah() {
        Listener l = listener;
        Listener w = watcher;
        // «كمّل من آخر مرة» في شاشة الاستماع
        if (app != null && sura > 0 && ayah > 0) Prefs.setListenPos(app, sura, ayah);
        if (l != null) l.onAyah(sura, ayah);
        if (w != null) w.onAyah(sura, ayah);
    }

    private static void fireStopped() {
        Listener l = listener;
        Listener w = watcher;
        if (l != null) l.onStopped();
        if (w != null) w.onStopped();
    }

    /** السورة اللي بتتحمّل دلوقتي في الخلفية عشان تيجي بعد اللي شغالة، أو 0. */
    private static volatile int prefetching;

    /**
     * «صفر خطوات يدوية»: وهي بتسمع سورة والتكملة شغالة، السورة اللي بعدها بتتحمّل لوحدها
     * آية آية في خيط جانبي (الخدمة foreground شغالة فالتطبيق مش هيتقفل).
     */
    private static void prefetchNextSura() {
        final Context c = app;
        final int next = nextSura();
        if (!continuous || c == null || next < 1) return;
        if (prefetching == next || !Downloads.online(c)) return;
        prefetching = next;
        new Thread(() -> {
            try {
                java.util.List<Quran.Sura> all = Quran.suras(c);
                if (next > all.size()) return;
                int ayas = all.get(next - 1).ayas;
                for (int a = 1; a <= ayas && prefetching == next; a++) {
                    Downloads.fetchAyah(c, next, a);
                }
            } catch (Exception ignored) {
            } finally {
                if (prefetching == next) prefetching = 0;
                Recitation.invalidate();
            }
        }).start();
    }

    /** السورة اللي هتيجي بعد الشغالة (من القايمة أو المصحف)، أو 0. */
    public static int nextSura() {
        if (suraQueue != null) {
            return queuePos + 1 < suraQueue.length ? suraQueue[queuePos + 1] : 0;
        }
        return sura >= 1 && sura < 114 ? sura + 1 : 0;
    }

    /** نسخة من القايمة الشغالة (أو null)، ومكان السورة الشغالة فيها. */
    public static int[] queue() {
        return suraQueue == null ? null : suraQueue.clone();
    }

    public static int queuePos() {
        return queuePos;
    }

    /** قوائم «استمع للقرآن»: سور ورا بعض بترتيب القايمة، من السورة رقم from فيها. */
    public static boolean startQueue(Context c, int[] queue, int from, int fromAyah, Listener l) {
        if (queue == null || from < 0 || from >= queue.length) return false;
        java.util.List<Quran.Sura> all = Quran.suras(c);
        int s = queue[from];
        if (s < 1 || s > all.size()) return false;
        boolean ok = startInternal(c, s, fromAyah, all.get(s - 1).ayas, l, queue, from);
        return ok;
    }

    /** يبدأ سورة من آية معينة. يرجع false لو الصوت مش متاح. */
    public static boolean start(Context c, int suraIndex, int fromAyah, int ayahCount, Listener l) {
        return startInternal(c, suraIndex, fromAyah, ayahCount, l, null, 0);
    }

    private static boolean startInternal(Context c, int suraIndex, int fromAyah, int ayahCount,
                                         Listener l, int[] queue, int from) {
        suraQueue = queue;
        queuePos = from;
        if (queue != null) continuous = true;
        releaseOnly();
        app = c.getApplicationContext();
        listener = l;
        sura = suraIndex;
        ayah = Math.max(1, fromAyah);
        lastAyah = ayahCount;
        paused = held = false;
        playedTimes = 0;
        rangeDone = 0;
        boolean ok = playCurrent();
        if (ok) prefetchNextSura();
        return ok;
    }

    /** يشغّل التكملة لوحدها (شاشة «استمع للقرآن» والكهف)، ويبدأ تحميل اللي بعدها. */
    public static void setContinuousAndPrefetch(boolean on) {
        continuous = on;
        if (on && player != null) prefetchNextSura();
    }

    private static final android.os.Handler waiter =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private static int waits;

    private static boolean playCurrent() {
        if (app == null || ayah > lastAyah) {
            finish();
            return false;
        }
        // الآية لسه بتتحمّل (السورة الجاية بتنزل في الخلفية): نستنى شوية بدل ما نقف
        if (prefetching == sura && Recitation.externalFile(app, sura, ayah) == null
                && waits < 60) {
            waits++;
            ready = false;
            final int s = sura, a = ayah;
            waiter.postDelayed(() -> {
                if (sura == s && ayah == a && app != null) playCurrent();
            }, 1500);
            return true;
        }
        waits = 0;
        MediaPlayer mp = new MediaPlayer();
        AssetFileDescriptor fd = null;
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            File external = Recitation.externalFile(app, sura, ayah);
            if (external != null) {
                mp.setDataSource(external.getAbsolutePath());
            } else {
                fd = app.getAssets().openFd(Recitation.assetName(sura, ayah));
                mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            }
            mp.setOnCompletionListener(p -> next());
            mp.setOnErrorListener((p, what, extra) -> {
                finish();
                return true;
            });
            // prepare() كان بيقفل الواجهة لحد ما الملف يتقري؛ دلوقتي بيحصل في الخلفية
            final int startedSura = sura;
            final int startedAyah = ayah;
            mp.setOnPreparedListener(p -> {
                if (player != p || sura != startedSura || ayah != startedAyah) {
                    return;
                }
                ready = true;
                try {
                    p.setVolume(volume, volume);
                    // المكالمة ممكن تيجي في السكتة اللي بين آيتين
                    if (!paused) {
                        p.start();
                        applySpeed();
                    }
                } catch (IllegalStateException ignored) {
                }
                fireAyah();
                prefetchNext();
            });
            releaseOnly();
            player = mp;
            ready = false;
            if (!paused && !focus.take(app)) paused = held = true;
            mp.prepareAsync();
            fireAyah();
            return true;
        } catch (IOException | IllegalStateException e) {
            mp.release();
            finish();
            return false;
        } finally {
            if (fd != null) {
                try {
                    fd.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    /** يجهّز الآية اللي بعدها وهي لسه بتتقري، عشان مفيش فاصل. */
    private static void prefetchNext() {
        final int s = sura, a = ayah + 1, last = lastAyah;
        final Context c = app;
        if (c == null || a > last) return;
        // في خيط منفصل، عشان ما نعطّلش الواجهة
        new Thread(() -> readAhead(c, s, a)).start();
    }

    private static void readAhead(Context app, int sura, int ayah) {
        try {
            File f = Recitation.externalFile(app, sura, ayah);
            if (f == null) return;
            // قراءة أول بايتات الملف بتخلي النظام يحطّه في الذاكرة المؤقتة
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[8192];
                int left = 64 * 1024, read;
                while (left > 0 && (read = in.read(buf)) > 0) left -= read;
            }
        } catch (Exception ignored) {
        }
    }

    private static void next() {
        // مؤقت النوم: الوقت خلص والآية اللي كانت شغالة خلصت
        if (SleepTimer.expired()) {
            finish();
            return;
        }

        // تكرار نفس الآية
        playedTimes++;
        if (playedTimes < repeatEach) {
            playCurrent();
            return;
        }
        playedTimes = 0;

        int end = rangeFrom > 0 && rangeTo >= rangeFrom ? rangeTo : lastAyah;

        if (ayah < end) {
            ayah++;
            playCurrent();
            return;
        }

        // وصلنا لآخر المقطع
        if (rangeFrom > 0) {
            rangeDone++;
            if (rangeDone < rangeRepeats) {
                ayah = rangeFrom;
                playCurrent();
                return;
            }
            rangeDone = 0;
            if (rangeTo < lastAyah) {
                // المقطع خلص، نكمّل باقي السورة عادي
                setRange(0, 0, 1);
                ayah++;
                playCurrent();
                return;
            }
        }

        // آخر السورة
        if (SleepTimer.isEndOfSura()) {
            finish();
            return;
        }
        if (continuous && nextSura() > 0 && app != null) {
            int nextSura = nextSura();
            java.util.List<Quran.Sura> all = Quran.suras(app);
            if (nextSura <= all.size() && Recitation.available(app, nextSura)) {
                sura = nextSura;
                if (suraQueue != null) queuePos++;
                ayah = 1;
                lastAyah = all.get(nextSura - 1).ayas;
                playCurrent();
                prefetchNextSura();
                return;
            }
        }
        finish();
    }

    public static void pause() {
        held = false;
        if (player == null || paused) return;
        paused = true;
        try {
            if (player.isPlaying()) player.pause();
        } catch (IllegalStateException ignored) {
        }
        firePause();
    }

    public static void resume() {
        if (player == null || !paused) return;
        held = !focus.take(app);
        if (held) return;
        paused = false;
        try {
            if (ready) {
                player.start();
                applySpeed();
            }
        } catch (IllegalStateException ignored) {
        }
        firePause();
    }

    private static void firePause() {
        Listener l = listener;
        Listener w = watcher;
        if (l != null) l.onPauseChanged();
        if (w != null) w.onPauseChanged();
    }

    /** ينتقل لآية معينة في نفس السورة. */
    public static void jumpTo(int targetAyah) {
        if (player == null || targetAyah < 1 || targetAyah > lastAyah) return;
        ayah = targetAyah;
        playedTimes = 0; // تكرار الآية الجديدة بيتعدّ من الأول
        paused = held;
        playCurrent();
    }

    private static void releaseOnly() {
        if (player != null) {
            try {
                player.stop();
            } catch (IllegalStateException ignored) {
            }
            player.release();
            player = null;
        }
    }

    public static void stop() {
        releaseOnly();
        setRange(0, 0, 1);
        repeatEach = 1;
        playedTimes = 0;
        paused = held = false;
        focus.leave(app);
        sura = 0;
        ayah = 0;
        volume = 1f;
        suraQueue = null;
        fireStopped();
        listener = null;
        SleepTimer.playbackEnded();
    }

    private static void finish() {
        releaseOnly();
        paused = held = false;
        focus.leave(app);
        volume = 1f;
        fireStopped();
        SleepTimer.playbackEnded();
    }
}
