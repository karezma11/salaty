package com.salah.app;

import android.text.Layout;
import android.text.TextUtils;

/** بيوصّل الصوت بالرسم: من رقم الآية ومكان الصوت فيها لمكان الكلمة على السطور. */
final class ReciteFollow {

    private static final float TURN_MS = 900;

    private final ReciteScreen screen;
    private final int sura;
    /** اسم السورة، بيتكتب في قلب الوردة لما مفيش كلمة شغّالة. */
    private final String name;
    private CharSequence text = "";
    private int[] start = {}, end = {};
    private int count = 1;
    private WordTimings timings;
    /** آية لسه بصوت القارئ القديم، فتوقيت الجديد مش ليها. */
    private int skip;

    /** الآية المتجهزة، وعلى أنهي سطور (لو حجم الخط اتغيّر السطور بتتعمل من جديد). */
    private int ayah;
    private Layout placedOn;
    private WordTimings.Aya times;
    private int[] spots;
    private long turned;
    private int word = -1;

    ReciteFollow(ReciteScreen screen, int sura, String name) {
        this.screen = screen;
        this.sura = sura;
        this.name = name;
        screen.stage.now.name = name;
        screen.bare = sura == 1 || sura == 9;
    }

    void text(CharSequence text, int[] start, int[] end, int count) {
        this.text = text;
        this.start = start;
        this.end = end;
        this.count = count;
        placedOn = null;
    }

    void timings(WordTimings t, int skip) {
        timings = t;
        this.skip = skip;
        placedOn = null;
    }

    /**
     * تلاوة شغّالة: الآية ومكان الصوت فيها (−1 لو لسه مابدأش) وطول ملفها.
     *
     * @return مكان الكلمة في النص لو كلمة جديدة نوّرت، أو −1
     */
    int play(int playing, float ms, int length, long time) {
        ReciteNow now = screen.stage.now;
        Layout l = screen.body.getLayout();
        if (l == null || playing < 1 || playing >= start.length || end[playing] == 0
                || end[playing] > l.getText().length()) {
            rest(1, 0);
            return -1;
        }
        if (playing != ayah || l != placedOn) prepare(playing, l, time);
        if (times != null && length > 0 && !timings.fits(times, length)) {
            times = null;
            word = -2;
            screen.stage.aya = whole(l);
        }
        now.on = true;
        now.place(ayah, count, length > 0 ? Math.max(0, ms) / length : 0);
        now.turn = ReciteNow.clamp((time - turned) / TURN_MS);
        if (times == null) now.wholeAyah();
        else now.at(times, ms);
        if (now.word == word) return -1;
        word = now.word;
        now.text = times == null ? name : word < 0 ? "" : TextUtils.substring(text,
                start[ayah] + spots[2 * word], start[ayah] + spots[2 * now.wordEnd + 1]);
        return word < 0 ? -1 : start[ayah] + spots[2 * word];
    }

    private void prepare(int playing, Layout l, long time) {
        // الآية اللي بعدها على طول بتلفّ الوردة، وأول آية بتظهر في مكانها
        if (playing != ayah) turned = ayah == 0 ? time - (long) TURN_MS : time;
        ayah = playing;
        placedOn = l;
        word = -2;
        int from = start[ayah], to = end[ayah];
        if (ayah != skip) skip = 0;
        times = timings == null || skip > 0 ? null : timings.of(ayah);
        if (times != null) {
            // السطر الجديد اللي بعد البسملة مكان مسافة: الأماكن بتفضل زي ما هي
            spots = WordTimings.words(TextUtils.substring(text, from, to).replace('\n', ' '),
                    sura, ayah);
            if (spots.length != times.on.length * 2) times = null;
        }
        screen.stage.aya = times == null ? whole(l) : ReciteText.place(l, from, to, spots);
    }

    /** الآية من غير كلمات. البسملة مش في ملف الصوت، فمابتنوّرش مع الآية الأولى. */
    private RecitePage.Aya whole(Layout l) {
        int from = start[ayah], to = end[ayah];
        int basmala = ayah == 1 ? TextUtils.indexOf(text, '\n', from, to - 1) : -1;
        return ReciteText.place(l, basmala < 0 ? from : basmala + 1, to, null);
    }

    /** مفيش تلاوة: الكلام كله واضح، والمنظر ماشي مع القراية. */
    void rest(int reading, float progress) {
        ReciteNow now = screen.stage.now;
        ayah = 0;
        placedOn = null;
        now.on = false;
        now.wholeAyah();
        now.lit = 0;
        now.since = 60_000;
        now.turn = 1;
        now.text = name;
        now.place(Math.max(1, reading), count, 0);
        now.p = ReciteNow.clamp(progress);
        screen.stage.aya = null;
    }
}
