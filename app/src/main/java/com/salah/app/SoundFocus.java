package com.salah.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.util.List;

/**
 * دور التطبيق في صوت الموبايل. أندرويد بيبلّغ بالمكالمة (بدأت أو خلصت) اللي حاجز الدور بس، ومن
 * غيره التلاوة كانت بتفضل شغّالة فوق المكالمة. نسخة لكل مشغّل.
 */
final class SoundFocus implements AudioManager.OnAudioFocusChangeListener {

    interface Player {
        /** مكالمة أو صوت تاني خد الدور. comesBack: مؤقت، و{@link #onTurn} هتتنادى لما يخلص. */
        void onSilence(boolean comesBack);

        /** الدور رجع لنا. */
        void onTurn();
    }

    private final Player player;
    private AudioFocusRequest request;
    private boolean mine;

    SoundFocus(Player player) {
        this.player = player;
    }

    /** بيحجز الدور قبل التشغيل. false = فيه مكالمة: مانشغّلش، والدور بيجي لوحده لما تخلص. */
    boolean take(Context c) {
        if (mine) return true;
        try {
            AudioManager am = c.getSystemService(AudioManager.class);
            if (request == null) {
                request = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build())
                        .setAcceptsDelayedFocusGain(true)
                        .setOnAudioFocusChangeListener(this, new Handler(Looper.getMainLooper()))
                        .build();
            }
            int answer = am.requestAudioFocus(request);
            mine = answer == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            // رفض من غير مكالمة = عيب في الموبايل، ومايصحّش يسكّت التطبيق
            if (mine || answer == AudioManager.AUDIOFOCUS_REQUEST_FAILED && !inCall(c)) return true;
            Toast.makeText(c, "فيه مكالمة، والصوت هيشتغل لما تخلص", Toast.LENGTH_LONG).show();
            return false;
        } catch (RuntimeException e) {
            return true;
        }
    }

    void leave(Context c) {
        mine = false;
        if (request == null || c == null) return;
        try {
            c.getSystemService(AudioManager.class).abandonAudioFocusRequest(request);
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            mine = true;
            player.onTurn();
        } else if (change == AudioManager.AUDIOFOCUS_LOSS
                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            mine = false;
            player.onSilence(change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        }
        // الباقي صوت إشعار ثانية: مابنوقفش التلاوة عشانه
    }

    /**
     * فيه مكالمة أو تليفون بيرن دلوقتي؟ للأذان والمنبّه: دول بيسألوا بنفسهم بدل ما يستنوا الدور،
     * عشان أي تطبيق تاني يطلّع صوت في نفس اللحظة مايسكّتش الأذان.
     */
    static boolean inCall(Context c) {
        try {
            AudioManager am = c.getSystemService(AudioManager.class);
            List<AudioPlaybackConfiguration> sounds = am.getActivePlaybackConfigurations();
            int[] usages = new int[sounds.size()];
            for (int i = 0; i < usages.length; i++) {
                usages[i] = sounds.get(i).getAudioAttributes().getUsage();
            }
            return isCall(am.getMode(), usages);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** usages: أنواع الأصوات الشغّالة على الموبايل دلوقتي. */
    static boolean isCall(int mode, int... usages) {
        if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_RINGTONE) return true;
        for (int u : usages) {
            // واتساب وأمثاله بيرنّوا بصوتهم من غير ما يغيّروا وضع الموبايل
            if (u == AudioAttributes.USAGE_NOTIFICATION_RINGTONE) return true;
            // الوضع ده لوحده مش كفاية: فيه تطبيقات بتسيبه بعد ما المكالمة تخلص، والأذان كان هيفضل ساكت
            if (mode == AudioManager.MODE_IN_COMMUNICATION
                    && (u == AudioAttributes.USAGE_VOICE_COMMUNICATION
                    || u == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)) return true;
        }
        return false;
    }
}
