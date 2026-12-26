package com.salah.app;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import java.util.List;

/** عرض سورة كاملة، مع تلاوة آية بآية وتظليل الآية الجارية. */
public class SuraActivity extends BaseActivity
        implements RecitationPlayer.Listener, DownloadService.Listener {

    public static final String EXTRA_SURA = "sura";
    public static final String EXTRA_AYA = "aya";
    /** تذكير الكهف: «شغّل التلاوة» بيفتح السورة ويدوس تشغيل. */
    public static final String EXTRA_PLAY = "play";

    private ScrollView scroll;
    private TextView body, playerTitle, playerSub;
    private ImageView playBtn;

    private int suraIndex;
    private String suraTitle = "";
    private int ayahCount;
    private int[] ayahStart;
    private int[] ayahEnd;
    private SpannableStringBuilder text;
    private BackgroundColorSpan highlight;
    private int green, highlightColor;
    private float touchX, touchY;
    private boolean hideText;
    private boolean bodyReady;
    private int pendingJump;
    /** جلسة القراية: من أنهي آية ومن إمتى (للورد والختمة). */
    private int readFrom;
    private long readSince;
    /** آخر آية اتسمعت، عشان نعرف لو التلاوة نطّت لمكان تاني. */
    private int lastHeard;
    private SleepStrip sleepStrip;
    private ReadGlide glide;

    /** «الكلمة بتنوّر»: توقيت السورة للقارئ timingsOf، وكلمات الآية الشغالة. */
    private WordTimings timings;
    private String timingsOf = "";
    private WordTimings.Aya wordTimes;
    private int[] wordSpots;
    private int wordAyah, litWord = -1, litLine;
    private BackgroundColorSpan wordBack;
    private ForegroundColorSpan wordInk;
    private boolean resumed, tapStoppedGlide;
    private long lastTouch;
    private int lastScrollY;
    private final Runnable wordTick = this::tickWord;

    /** شكل من الأشكال الـ١٢، أو null = الشكل العادي (التظليل القديم زي ما هو). */
    private ReciteScreen screen;
    private ReciteFollow follow;
    private final ReciteClock clock = new ReciteClock();
    private int soundAyah, soundLength;
    private boolean shownPaused;
    private View invite;

    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        green = ContextCompat.getColor(this, R.color.green_700);
        highlightColor = ContextCompat.getColor(this, R.color.highlight);
        boolean night = androidx.core.graphics.ColorUtils.calculateLuminance(highlightColor) < 0.4;
        wordBack = new BackgroundColorSpan(night ? 0xFF7A6322 : 0xFFF2C14E);
        wordInk = new ForegroundColorSpan(night ? 0xFFFFE08A : 0xFF073D28);

        suraIndex = getIntent().getIntExtra(EXTRA_SURA, 1);
        List<Quran.Sura> all = Quran.suras(this);
        Quran.Sura sura = (suraIndex >= 1 && suraIndex <= all.size())
                ? all.get(suraIndex - 1) : null;
        ayahCount = sura == null ? 0 : sura.ayas;

        suraTitle = sura == null ? "" : sura.name;
        ReciteStyle style = chosenStyle();
        if (style == null) showClassic();
        else showStyled(style);
        // شكل تاني أو لفّ الموبايل: اللي كان مخفي للحفظ مايظهرش لوحده
        if (savedInstanceState != null && savedInstanceState.getBoolean("hide")) hide(true);

        TextView name = screen == null ? findViewById(R.id.suraName) : screen.title;
        name.setText(sura == null ? "سورة" : "سورة " + sura.name);
        TextView meta = screen == null ? findViewById(R.id.suraMeta) : screen.sub;
        meta.setText(sura == null ? "" : sura.type + " · " + Ui.arabicDigits(sura.ayas) + " آية");
        name.setOnLongClickListener(v -> {
            askAyahNumber();
            return true;
        });

        glide = new ReadGlide(this, scroll, body);
        loadBodyAsync();

        playBtn.setOnClickListener(v -> togglePlay());
        playBtn.setOnLongClickListener(v -> {
            showPlaybackOptions();
            return true;
        });
        playerTitle.setOnClickListener(v -> showPlaybackOptions());
        body.setOnClickListener(v -> {
            if (tapStoppedGlide) return;
            if (hideText) {
                toggleHideText();
            } else {
                showTafsirAtTouch();
            }
        });
        body.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                touchX = ev.getX();
                touchY = ev.getY();
            }
            return false;
        });

        keepScreenOn(Prefs.keepScreenOn(this));
        Prefs.setLastSura(this, suraIndex);
        syncControls();

        int jump = getIntent().getIntExtra(EXTRA_AYA, 0);
        if (jump <= 0) jump = Prefs.lastAyah(this, suraIndex);
        pendingJump = jump;
        if (getIntent().getBooleanExtra(EXTRA_PLAY, false)
                && !(RecitationPlayer.isActive() && RecitationPlayer.currentSura() == suraIndex)) {
            playBtn.post(this::togglePlay);
        }
        // الطلب اتنفّذ: لو الشاشة اتبنت من جديد (شكل تاني أو لفّ الموبايل) مايتكررش
        getIntent().removeExtra(EXTRA_PLAY);
    }

    // ---------- شكل الشاشة ----------

    /** الشكل المختار، أو null لو العادي أو الشاشة بالعرض (الرسم متفصّل على الطول). */
    private ReciteStyle chosenStyle() {
        int id = Prefs.reciteScreen(this);
        android.content.res.Configuration c = getResources().getConfiguration();
        return id != ReciteStyle.CLASSIC && ReciteStyle.fits(c.screenWidthDp, c.screenHeightDp)
                ? ReciteStyle.of(id) : null;
    }

    private void showClassic() {
        setContentView(R.layout.activity_sura);
        // شريط مؤقت النوم فوق شريط التشغيل
        View card = findViewById(R.id.playerCard);
        ViewGroup column = (ViewGroup) card.getParent();
        sleepStrip = SleepStrip.insert(this, column, column.indexOfChild(card));

        Ui.applyNaskh(findViewById(R.id.suraName), true);
        scroll = findViewById(R.id.scroll);
        body = findViewById(R.id.body);
        playerTitle = findViewById(R.id.playerTitle);
        playerSub = findViewById(R.id.playerSub);
        playBtn = findViewById(R.id.playBtn);
        Ui.applyQuranFont(body);
        Ui.applyNaskh(playerTitle, true);
        body.setTextSize(Prefs.quranFontSize(this));
        findViewById(R.id.fontPlus).setOnClickListener(v -> changeFont(2));
        findViewById(R.id.fontMinus).setOnClickListener(v -> changeFont(-2));
        if (!Prefs.seenRecite(this)) inviteStyles(column);
    }

    private void showStyled(ReciteStyle style) {
        screen = new ReciteScreen(this, style);
        setContentView(screen);
        ReciteScreen.edges(getWindow(), style.edgeTop, style.edgeBottom, style.paper,
                style.paperFoot);
        sleepStrip = SleepStrip.insert(this, screen.column, screen.column.getChildCount() - 1);
        scroll = screen.scroll;
        body = screen.body;
        playerTitle = screen.who;
        playerSub = screen.where;
        playBtn = screen.play;
        screen.fontSize(Prefs.quranFontSize(this));
        screen.moon.setOnClickListener(v -> pickSleep());
        screen.before.setOnClickListener(v -> stepAyah(-1));
        screen.after.setOnClickListener(v -> stepAyah(1));
        screen.more.setOnClickListener(v -> showPlaybackOptions());
        follow = new ReciteFollow(screen, suraIndex, suraTitle);
        screen.stage.light = Prefs.reciteLight(this, style);
        screen.stage.source(this::tickStage);
        sleepStrip.setOnChange(this::syncControls);
    }

    /** سطر مرة واحدة فوق المشغّل لغاية ما يشوف الأشكال الجديدة أو يقفله. */
    private void inviteStyles(ViewGroup column) {
        android.widget.LinearLayout strip = new android.widget.LinearLayout(this);
        strip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        strip.setGravity(android.view.Gravity.CENTER_VERTICAL);
        strip.setBackgroundResource(R.drawable.bg_sleep_strip);
        float d = getResources().getDisplayMetrics().density;
        strip.setPaddingRelative(Math.round(14 * d), 0, 0, 0);
        int ink = ContextCompat.getColor(this, R.color.sleep_ink);
        TextView say = new TextView(this);
        say.setText("جديد: ١٢ شكل لشاشة التلاوة. دوس وشوفهم");
        say.setTextColor(ink);
        say.setTextSize(14);
        say.setMinHeight(Math.round(48 * d));
        say.setGravity(android.view.Gravity.CENTER_VERTICAL);
        strip.addView(say, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        TextView close = new TextView(this);
        close.setText("×");
        close.setTextColor(ink);
        close.setTextSize(22);
        close.setGravity(android.view.Gravity.CENTER);
        close.setContentDescription("اقفل السطر ده");
        strip.addView(close, Math.round(48 * d), Math.round(48 * d));
        say.setOnClickListener(v -> openStyles());
        close.setOnClickListener(v -> {
            Prefs.setSeenRecite(this);
            strip.setVisibility(View.GONE);
        });
        android.widget.LinearLayout.LayoutParams lp =
                new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Math.round(12 * d), Math.round(6 * d), Math.round(12 * d), Math.round(6 * d));
        column.addView(strip, 1, lp);
        invite = strip;
    }

    private void openStyles() {
        android.content.res.Configuration c = getResources().getConfiguration();
        startActivity(new android.content.Intent(this, ReciteStyleActivity.class)
                .putExtra(ReciteStyleActivity.EXTRA_FITS,
                        ReciteStyle.fits(c.screenWidthDp, c.screenHeightDp)));
    }

    /** رجع من شاشة الاختيار: شكل تاني = الشاشة تتبني من جديد، ونور تاني بس = يتغيّر مكانه. */
    private boolean styleChanged() {
        ReciteStyle want = chosenStyle();
        if ((want == null) != (screen == null) || want != null && want != screen.style) {
            recreate();
            return true;
        }
        if (screen != null) screen.stage.light = Prefs.reciteLight(this, want);
        return false;
    }

    private boolean mine() {
        return RecitationPlayer.isActive() && RecitationPlayer.currentSura() == suraIndex;
    }

    /** الآية اللي فاتت أو الجاية: بالصوت لو شغّال، وفي «آية آية» بالقراية كمان. */
    private void stepAyah(int by) {
        int to = (mine() ? RecitationPlayer.currentAyah() : firstVisibleAyah()) + by;
        if (to < 1 || to > ayahCount) return;
        if (mine()) RecitationPlayer.jumpTo(to);
        else if (bodyReady) scrollToAyah(to);
    }

    /** الآية بتتغيّر والشاشة مقفولة كمان، ومفيش لازمة نرسم وقتها. */
    private void startStage() {
        if (screen != null && resumed) screen.stage.start();
    }

    /** بتتنادى قبل كل رسمة: الآية والكلمة ومكان الصوت دلوقتي. */
    private int tickStage(ReciteNow now, long time) {
        // وقفت أو كمّلت من الإشعار أو السماعة
        if (RecitationPlayer.isPaused() != shownPaused) syncControls();
        if (!bodyReady || !mine()) {
            // التلاوة خلصت أو كمّلت في سورة تانية
            if (soundAyah != 0) syncControls();
            soundAyah = 0;
            int room = body.getHeight() - scroll.getHeight();
            follow.rest(bodyReady ? firstVisibleAyah() : 1,
                    room > 0 ? scroll.getScrollY() / (float) room : 0);
            return ReciteStage.STOP;
        }
        int ayah = RecitationPlayer.currentAyah();
        if (ayah != soundAyah) {
            soundAyah = ayah;
            soundLength = 0;
            clock.reset();
        }
        if (clock.due(time)) {
            int at = RecitationPlayer.positionMs();
            // وقفت من شاشة القفل والتطبيق مقفول: المكان من المشغّل، مش من ساعتنا اللي فضلت ماشية
            int held = at < 0 ? RecitationPlayer.pausedMs() : -1;
            if (at >= 0) clock.heard(at, time, RecitationPlayer.speed());
            else if (held >= 0) clock.heard(held, time, 0);
            else clock.hold(time);
            if (soundLength <= 0 && (at >= 0 || held >= 0)) soundLength = RecitationPlayer.durationMs();
        }
        int word = follow.play(ayah, clock.at(time), soundLength, time);
        if (word >= 0) followWord(ayah, word);
        return shownPaused ? ReciteStage.WAIT : ReciteStage.MOVE;
    }

    /** خيارات التلاوة والحفظ. */
    private void showPlaybackOptions() {
        boolean words = WordTimings.has(Prefs.reciter(this));
        List<String> items = new java.util.ArrayList<>(java.util.Arrays.asList(
                "تكرار كل آية: " + Ui.arabicDigits(RecitationPlayer.repeatEach()) + "×",
                "تكرار مقطع (من آية لآية)",
                RecitationPlayer.continuous() ? "يكمّل للسورة اللي بعدها ✓" : "يقف عند آخر السورة",
                "سرعة التلاوة: " + speedLabel(),
                hideText ? "أظهر النص (وضع الحفظ شغّال)" : "وضع الحفظ — إخفاء النص",
                SleepTimer.isActive() ? "مؤقت النوم: " + SleepTimer.shortLabel() : "مؤقت النوم",
                glide.isOn() ? "وقّف القراءة من غير إيد" : "القراءة من غير إيد"));
        items.add("شكل الشاشة ونور الكلمة");
        if (screen != null) {
            items.add("كبّر الخط");
            items.add("صغّر الخط");
        } else if (words) {
            items.add(Prefs.wordLight(this) ? "الكلمة بتنوّر مع الشيخ ✓" : "الكلمة بتنوّر مع الشيخ: مقفولة");
        }
        new AlertDialog.Builder(this)
                .setTitle("التلاوة والحفظ")
                .setItems(items.toArray(new String[0]), (d, w) -> {
                    switch (w) {
                        case 0: pickRepeat(); break;
                        case 1: pickRange(); break;
                        case 2:
                            RecitationPlayer.setContinuous(!RecitationPlayer.continuous());
                            Toast.makeText(this, RecitationPlayer.continuous()
                                    ? "هيكمّل للسورة اللي بعدها" : "هيقف عند آخر السورة",
                                    Toast.LENGTH_SHORT).show();
                            break;
                        case 3: pickSpeed(); break;
                        case 4: toggleHideText(); break;
                        case 5: pickSleep(); break;
                        case 6: toggleGlide(); break;
                        case 7: openStyles(); break;
                        default:
                            if (screen != null) {
                                changeFont(w == 8 ? 2 : -2);
                                break;
                            }
                            Prefs.setWordLight(this, !Prefs.wordLight(this));
                            refreshWords();
                    }
                })
                .show();
    }

    private void toggleGlide() {
        if (glide.isOn()) {
            glide.stop();
        } else if (RecitationPlayer.isPlaying() && RecitationPlayer.currentSura() == suraIndex) {
            Toast.makeText(this, "الصفحة ماشية مع التلاوة لوحدها", Toast.LENGTH_SHORT).show();
        } else {
            glide.start();
        }
    }

    private String speedLabel() {
        float sp = RecitationPlayer.speed();
        if (sp <= 0.76f) return "بطيئة";
        if (sp <= 1.01f) return "عادية";
        if (sp <= 1.26f) return "سريعة";
        return "أسرع";
    }

    private void pickRepeat() {
        final int[] choices = {1, 2, 3, 5, 7, 10};
        String[] labels = new String[choices.length];
        for (int i = 0; i < choices.length; i++) {
            labels[i] = choices[i] == 1 ? "مرة واحدة"
                    : Ui.arabicDigits(choices[i]) + " مرات لكل آية";
        }
        new AlertDialog.Builder(this)
                .setTitle("تكرار الآية")
                .setItems(labels, (d, w) -> {
                    RecitationPlayer.setRepeatEach(choices[w]);
                    syncControls();
                })
                .show();
    }

    private void pickRange() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        final android.widget.EditText from = new android.widget.EditText(this);
        from.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        from.setHint("من آية");
        final android.widget.EditText to = new android.widget.EditText(this);
        to.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        to.setHint("إلى آية");
        box.addView(from);
        box.addView(to);

        new AlertDialog.Builder(this)
                .setTitle("تكرار مقطع ٣ مرات")
                .setView(box)
                .setPositiveButton("ابدأ", (d, w) -> {
                    try {
                        int a = Integer.parseInt(from.getText().toString().trim());
                        int b = Integer.parseInt(to.getText().toString().trim());
                        if (a < 1 || b < a || b > ayahCount) {
                            Toast.makeText(this, "أرقام غير صحيحة", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        RecitationPlayer.setRange(a, b, 3);
                        if (!Recitation.available(this, suraIndex)) {
                            offerDownload();
                            return;
                        }
                        RecitationPlayer.start(this, suraIndex, a, ayahCount, this);
                        startService();
                        syncControls();
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "اكتب أرقام", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void pickSpeed() {
        final float[] choices = {0.75f, 1.0f, 1.25f, 1.5f};
        String[] labels = {"بطيئة (للحفظ)", "عادية", "سريعة", "أسرع"};
        new AlertDialog.Builder(this)
                .setTitle("سرعة التلاوة")
                .setItems(labels, (d, w) -> RecitationPlayer.setSpeed(choices[w]))
                .show();
    }

    private void pickSleep() {
        SleepStrip.pick(this, true, () -> {
            sleepStrip.resume();
            syncControls();
        });
    }

    private void hide(boolean on) {
        hideText = on;
        body.setTextColor(on ? 0x00000000
                : screen != null ? screen.style.ink : ContextCompat.getColor(this, R.color.ink));
        if (screen != null) screen.stage.hide = on;
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle out) {
        out.putBoolean("hide", hideText);
        super.onSaveInstanceState(out);
    }

    /** وضع الحفظ: يخفي النص ويسيب الصوت. */
    private void toggleHideText() {
        hide(!hideText);
        if (screen != null) screen.stage.refresh();
        refreshWords();
        Toast.makeText(this, hideText
                ? "النص مخفي — اضغط عليه لإظهاره"
                : "ظهر النص", Toast.LENGTH_SHORT).show();
    }

    /** انتقال سريع لرقم آية. */
    private void askAyahNumber() {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setHint("رقم الآية (١ - " + Ui.arabicDigits(ayahCount) + ")");
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("انتقال لآية")
                .setView(box)
                .setPositiveButton("اذهب", (d, w) -> {
                    try {
                        int n = Integer.parseInt(input.getText().toString().trim());
                        if (n >= 1 && n <= ayahCount) {
                            savePosition();
                            scrollToAyah(n);
                            startReading(n);
                        } else {
                            Toast.makeText(this, "رقم خارج السورة", Toast.LENGTH_SHORT).show();
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "اكتب رقم صحيح", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void changeFont(int delta) {
        // النص بيتقاس من جديد: نرجع لنفس الآية مش للي الشاشة اتفتحت عليها
        if (bodyReady) pendingJump = Math.max(1, firstVisibleAyah());
        int size = Prefs.quranFontSize(this) + delta;
        if (size < 16) size = 16;
        if (size > 46) size = 46;
        Prefs.setQuranFontSize(this, size);
        if (screen != null) screen.fontSize(size);
        else body.setTextSize(size);
        bodyReady = false;
        loadBodyAsync();
    }

    /**
     * البقرة لوحدها 55 ألف حرف. بناء النص وقياسه في الخيط الرئيسي كان بيجمّد
     * الشاشة ثواني، فبنعملهم في الخلفية وبنحط النص جاهز مقاس.
     */
    private void loadBodyAsync() {
        body.setText("جاري التحميل...");
        final android.text.TextPaint paint = new android.text.TextPaint(body.getPaint());
        new Thread(() -> {
            build();
            final androidx.core.text.PrecomputedTextCompat.Params params =
                    new androidx.core.text.PrecomputedTextCompat.Params.Builder(paint)
                            .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE)
                            .setHyphenationFrequency(
                                    android.text.Layout.HYPHENATION_FREQUENCY_NONE)
                            .setTextDirection(
                                    android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                            .build();
            Object pre = null;
            try {
                pre = androidx.core.text.PrecomputedTextCompat.create(text, params);
            } catch (Exception ignored) {
            }
            final Object precomputed = pre;
            runOnUiThread(() -> {
                boolean applied = false;
                if (precomputed instanceof androidx.core.text.PrecomputedTextCompat) {
                    try {
                        androidx.core.widget.TextViewCompat.setTextMetricsParams(body, params);
                        androidx.core.widget.TextViewCompat.setPrecomputedText(body,
                                (androidx.core.text.PrecomputedTextCompat) precomputed);
                        applied = true;
                    } catch (Exception ignored) {
                    }
                }
                if (!applied) {
                    body.setText(text, android.widget.TextView.BufferType.SPANNABLE);
                }
                bodyReady = true;
                if (screen != null) {
                    follow.text(text, ayahStart, ayahEnd, ayahCount);
                    screen.stage.refresh();
                }
                getIntent().removeExtra(EXTRA_AYA);
                int jump = pendingJump;
                if (jump > 1) body.post(() -> scrollToAyah(jump));
                startReading(Math.max(1, jump));
                if (RecitationPlayer.isActive() && RecitationPlayer.currentSura() == suraIndex) {
                    highlightAyah(RecitationPlayer.currentAyah());
                }
            });
        }).start();
    }

    /** يبني نص السورة ويحفظ بداية ونهاية كل آية عشان التظليل. */
    private void build() {
        ayahStart = new int[ayahCount + 2];
        ayahEnd = new int[ayahCount + 2];
        if (screen != null) {
            text = ReciteText.compose(Quran.ayas(this, suraIndex), suraIndex, screen.style.focus,
                    ayahStart, ayahEnd, screen.body.mark);
            return;
        }
        text = new SpannableStringBuilder();
        for (Quran.Aya aya : Quran.ayas(this, suraIndex)) {
            int start = text.length();
            text.append(Quran.keepMarks(aya.text));
            int markStart = text.length();
            text.append(Quran.ayaMark(aya.number));
            text.setSpan(new ForegroundColorSpan(green), markStart, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new RelativeSizeSpan(0.8f), markStart, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (aya.number < ayahStart.length) {
                ayahStart[aya.number] = start;
                ayahEnd[aya.number] = text.length();
            }
        }
    }

    // ---------- التشغيل ----------

    private void togglePlay() {
        if (RecitationPlayer.currentSura() == suraIndex && RecitationPlayer.isActive()) {
            if (RecitationPlayer.isPlaying()) {
                RecitationPlayer.pause();
            } else {
                RecitationPlayer.resume();
            }
            syncControls();
            return;
        }
        if (!Recitation.available(this, suraIndex)) {
            offerDownload();
            return;
        }
        RecitationPlayer.start(this, suraIndex, 1, ayahCount, this);
        startService();
        syncControls();
    }

    /** تشغّل الخدمة اللي بتخلّي التلاوة مكمّلة بعد قفل الشاشة. */
    private void startService() {
        try {
            startForegroundService(new android.content.Intent(this, RecitationService.class)
                    .setAction(RecitationService.ACTION_SHOW));
        } catch (RuntimeException ignored) {
            // النظام منع تشغيل الخدمة: التلاوة تفضل شغالة والشاشة مفتوحة
        }
    }

    /** يحدد الآية اللي المستخدم ضغط عليها ويعرض تفسيرها. */
    private void showTafsirAtTouch() {
        android.text.Layout layout = body.getLayout();
        if (layout == null) return;
        int line = layout.getLineForVertical((int) touchY - body.getTotalPaddingTop());
        int offset = layout.getOffsetForHorizontal(line, touchX - body.getTotalPaddingLeft());
        int found = ayahAt(offset);
        if (found > 0) showTafsir(found);
    }

    /** الآية اللي فيها الحرف ده. آخر كل آية هو أول اللي بعدها، وبعد آخر النص = آخر آية. */
    private int ayahAt(int offset) {
        int last = 0;
        for (int a = 1; ayahEnd != null && a < ayahEnd.length; a++) {
            if (ayahEnd[a] == 0) continue;
            last = a;
            if (offset < ayahEnd[a]) break;
        }
        return last;
    }

    private void showTafsir(int ayah) {
        String text = Tafsir.of(this, suraIndex, ayah);
        String verse = Quran.ayaText(this, suraIndex, ayah);
        if (text == null || text.isEmpty()) {
            text = "مفيش تفسير متاح للآية دي.";
        }

        TextView view = new TextView(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        view.setPadding(pad, pad / 2, pad, 0);
        view.setTextSize(16);
        view.setLineSpacing(0f, 1.25f);
        view.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.ink));
        view.setText(text);
        Ui.applyNaskh(view, false);

        android.widget.ScrollView box = new android.widget.ScrollView(this);
        box.addView(view);

        final boolean marked = Bookmarks.has(this, suraIndex, ayah);
        final String body = verse;

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("الآية " + Ui.arabicDigits(ayah) + " · " + Tafsir.current(this).name)
                .setView(box)
                .setPositiveButton("تشغيل من هنا", (d, w) -> {
                    if (Recitation.ayahAvailable(this, suraIndex, ayah)) {
                        RecitationPlayer.start(this, suraIndex, ayah, ayahCount, this);
                        startService();
                        syncControls();
                    } else {
                        offerDownload();
                    }
                })
                .setNeutralButton("شارك", (d, w) -> {
                    if (body != null) ShareAyah.share(this, suraIndex, suraTitle, ayah, body);
                })
                .setNegativeButton(marked ? "شيل العلامة" : "ضع علامة", (d, w) -> {
                    Bookmarks.toggle(this, suraIndex, ayah);
                    Toast.makeText(this,
                            marked ? "اتشالت العلامة"
                                   : "اتحطت علامة على الآية " + Ui.arabicDigits(ayah),
                            Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
    }

    /** يعرض تحميل السورة لو مش متاحة. */
    private void offerDownload() {
        if (DownloadService.activeSura() == suraIndex) {
            new AlertDialog.Builder(this)
                    .setTitle("جاري التحميل")
                    .setMessage("تلاوة السورة بتتحمّل دلوقتي، استنى شوية.")
                    .setPositiveButton("تمام", null)
                    .show();
            return;
        }
        if (!Downloads.online(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("مفيش اتصال بالإنترنت")
                    .setMessage("تلاوة السورة دي لسه مش متحمّلة على الموبايل.\n\n"
                            + "اتصل بالإنترنت مرة واحدة عشان تحمّلها، وبعدها هتشتغل أوفلاين للأبد.\n\n"
                            + "أو ضع ملفات الآيات يدويًا في:\n" + Recitation.path(this))
                    .setPositiveButton("تمام", null)
                    .show();
            return;
        }
        String net = Downloads.onWifi(this) ? "أنت على واي فاي." : "تنبيه: أنت على بيانات الموبايل.";
        new AlertDialog.Builder(this)
                .setTitle("تحميل تلاوة السورة")
                .setMessage("السورة فيها " + Ui.arabicDigits(ayahCount) + " آية.\n" + net
                        + "\n\nالتحميل مرة واحدة بس، وبعدها التلاوة تشتغل من غير نت.")
                .setPositiveButton("حمّل", (d, w) -> {
                    DownloadService.setListener(this);
                    DownloadService.start(this, suraIndex);
                    playerTitle.setText("جاري التحميل...");
                    playerSub.setText("استنى شوية");
                })
                .setNegativeButton("مش دلوقتي", null)
                .show();
    }

    private void syncControls() {
        boolean mine = RecitationPlayer.currentSura() == suraIndex && RecitationPlayer.isActive();
        shownPaused = RecitationPlayer.isPaused();
        boolean playing = mine && !shownPaused;
        playBtn.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        playBtn.setContentDescription(playing ? "وقّف مؤقتًا" : "شغّل التلاوة");
        if (screen != null) {
            syncStyled(mine);
        } else if (mine) {
            playerTitle.setText(playing ? "جاري التلاوة" : "التلاوة متوقفة مؤقتًا");
            playerSub.setText("الآية " + Ui.arabicDigits(RecitationPlayer.currentAyah())
                    + " من " + Ui.arabicDigits(ayahCount));
        } else if (DownloadService.activeSura() == suraIndex) {
            playerTitle.setText("جاري التحميل...");
        } else if (Recitation.available(this, suraIndex)) {
            playerTitle.setText("تلاوة السورة");
            playerSub.setText("بصوت " + Reciters.current(this).name);
        } else {
            playerTitle.setText("تحميل التلاوة");
            playerSub.setText("اضغط للتحميل مرة واحدة · " + Reciters.current(this).name);
        }
    }

    private void syncStyled(boolean mine) {
        // التنقّل بالآية محتاج صوت شغّال، إلا في «آية آية» فبيقلّب الآيات
        boolean steps = mine || screen.style.focus;
        for (ImageView b : new ImageView[]{screen.before, screen.after}) {
            b.setEnabled(steps);
            b.setAlpha(steps ? 1 : 0.4f);
        }
        screen.moon.setImageResource(
                SleepTimer.isActive() ? R.drawable.ic_sleep_on : R.drawable.ic_sleep);
        if (!mine && DownloadService.activeSura() == suraIndex) {
            playerTitle.setText("جاري التحميل...");
            return;
        }
        playerTitle.setText(Reciters.current(this).name);
        playerSub.setText(mine ? "الآية " + Ui.arabicDigits(RecitationPlayer.currentAyah())
                + " من " + Ui.arabicDigits(ayahCount)
                : Recitation.available(this, suraIndex) ? "دوس للتلاوة"
                : "دوس للتحميل مرة واحدة");
    }

    private void scrollToAyah(int ayah) {
        if (ayah < 1 || ayah >= ayahStart.length) return;
        if (screen != null) {
            screen.reveal(ayahStart[ayah], ayahEnd[ayah], true);
            return;
        }
        android.text.Layout layout = body.getLayout();
        if (layout == null) return;
        int line = layout.getLineForOffset(ayahStart[ayah]);
        int y = layout.getLineTop(line) + body.getTop() - scroll.getHeight() / 3;
        scroll.smoothScrollTo(0, Math.max(0, y));
    }

    /** يظلل الآية الجارية ويمرّر الشاشة ناحيتها. */
    private void highlightAyah(int ayah) {
        if (!bodyReady || ayah < 1 || ayah >= ayahStart.length) return;
        if (screen != null) {
            body.post(() -> scrollToAyah(ayah));
            startStage();
            return;
        }
        CharSequence shown = body.getText();
        if (!(shown instanceof android.text.Spannable)) return;
        android.text.Spannable sp = (android.text.Spannable) shown;
        // تعديل العلامة على نفس النص بيعيد الرسم بس، من غير إعادة قياس السورة كلها
        if (highlight != null) {
            try {
                sp.removeSpan(highlight);
            } catch (Exception ignored) {
            }
        }
        highlight = new BackgroundColorSpan(highlightColor);
        try {
            sp.setSpan(highlight, ayahStart[ayah], ayahEnd[ayah],
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } catch (Exception ignored) {
            return;
        }
        body.post(() -> scrollToAyah(ayah));
        prepareWords(ayah);
    }

    // ---------- الكلمة بتنوّر ----------

    /** توقيتات القارئ المختار، ولو اتغيّر والشاشة مفتوحة بتتقري من جديد. */
    private void loadTimings() {
        final String reciter = Prefs.reciter(this);
        if (reciter.equals(timingsOf)) return;
        final boolean opening = timingsOf.isEmpty();
        timingsOf = reciter;
        prepareWords(0);
        timings = null;
        new Thread(() -> {
            WordTimings t = WordTimings.load(getApplicationContext(), reciter, suraIndex);
            main.post(() -> {
                if (!reciter.equals(timingsOf)) return;
                timings = t;
                if (screen != null) {
                    follow.timings(t, opening || !mine() ? 0 : RecitationPlayer.currentAyah());
                    return;
                }
                // لو القارئ اتغيّر في النص، الآية الشغالة لسه بصوت القديم: نبدأ من اللي بعدها
                if (opening) refreshWords();
            });
        }).start();
    }

    private void refreshWords() {
        if (screen != null) return;
        prepareWords(RecitationPlayer.isActive() && RecitationPlayer.currentSura() == suraIndex
                ? RecitationPlayer.currentAyah() : 0);
    }

    /** يجهّز كلمات الآية. لو مفيش توقيت مطابق للنص بالعدد، الآية بتفضل متظللة كلها زي الأول. */
    private void prepareWords(int ayah) {
        if (screen != null) return;
        clearWord();
        wordTimes = null;
        // وضع الحفظ: نور الكلمة كان هيكشف مكانها
        if (!bodyReady || hideText || timings == null || ayah < 1 || ayah > ayahCount
                || !Prefs.wordLight(this)) return;
        WordTimings.Aya times = timings.of(ayah);
        if (times == null) return;
        wordSpots = WordTimings.words(android.text.TextUtils.substring(text,
                ayahStart[ayah], ayahEnd[ayah]), suraIndex, ayah);
        if (wordSpots.length != times.on.length * 2) return;
        wordTimes = times;
        wordAyah = ayah;
        android.text.Layout layout = body.getLayout();
        litLine = layout == null ? -1 : layout.getLineForOffset(ayahStart[ayah]);
        tickWord();
    }

    private void tickWord() {
        main.removeCallbacks(wordTick);
        if (!resumed || !bodyReady || wordTimes == null) return;
        if (!RecitationPlayer.isActive() || RecitationPlayer.currentSura() != suraIndex) {
            prepareWords(0);
            return;
        }
        int now = RecitationPlayer.positionMs();
        if (now < 0 || RecitationPlayer.currentAyah() != wordAyah) {
            // واقفة مؤقتًا، وممكن تكمّل من الإشعار أو السماعة من غير ما الشاشة تعرف
            main.postDelayed(wordTick, 500);
            return;
        }
        if (litWord < 0 && !timings.fits(wordTimes, RecitationPlayer.durationMs())) {
            wordTimes = null;
            return;
        }
        int y = scroll.getScrollY();
        // كل كلمة بترسم السورة كلها من جديد، فمش والمستخدم بيلف بإيده
        boolean dragging = y != lastScrollY && sinceTouch() < 3000;
        lastScrollY = y;
        if (!dragging) lightWord(wordTimes.first(now));
        main.postDelayed(wordTick, 60);
    }

    private void lightWord(int word) {
        if (word == litWord) return;
        if (word < 0) {
            clearWord();
            return;
        }
        if (!(body.getText() instanceof android.text.Spannable)) return;
        android.text.Spannable sp = (android.text.Spannable) body.getText();
        int start = ayahStart[wordAyah] + wordSpots[2 * word];
        int end = ayahStart[wordAyah] + wordSpots[2 * wordTimes.last(word) + 1];
        try {
            sp.setSpan(wordBack, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sp.setSpan(wordInk, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } catch (Exception ignored) {
            return;
        }
        litWord = word;
        followWord(wordAyah, start);
    }

    private void clearWord() {
        litWord = -1;
        if (!(body.getText() instanceof android.text.Spannable)) return;
        android.text.Spannable sp = (android.text.Spannable) body.getText();
        sp.removeSpan(wordBack);
        sp.removeSpan(wordInk);
    }

    /** الآية الأطول من الشاشة: سطر الكلمة بيفضل في التلت اللي في النص، إلا لو المستخدم لسه لامس الشاشة. */
    private void followWord(int ayah, int offset) {
        android.text.Layout layout = body.getLayout();
        if (layout == null) return;
        int line = layout.getLineForOffset(offset);
        if (line == litLine) return;
        litLine = line;
        int third = scroll.getHeight() / 3;
        int ayahHeight = layout.getLineBottom(layout.getLineForOffset(ayahEnd[ayah] - 1))
                - layout.getLineTop(layout.getLineForOffset(ayahStart[ayah]));
        if (ayahHeight < 2 * third || sinceTouch() < 5000) return;
        int y = layout.getLineTop(line) + body.getTop() + body.getPaddingTop();
        int onScreen = y - scroll.getScrollY();
        if (screen != null && screen.style.focus) {
            // الآية متحطّة على الشاشة من أولها: باينة كلها = مابتتحركش، وإلا بنلفّ لما الكلمة تنزل
            if (ayahHeight <= scroll.getHeight() * 7 / 8 || onScreen >= 0 && onScreen <= 2 * third) return;
        }
        if (onScreen < third || onScreen > 2 * third) {
            scroll.smoothScrollTo(0, Math.max(0, y - third));
        }
    }

    private long sinceTouch() {
        return android.os.SystemClock.elapsedRealtime() - lastTouch;
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        lastTouch = android.os.SystemClock.elapsedRealtime();
        if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
            tapStoppedGlide = glide.touched(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onAyah(int sura, int ayah) {
        main.post(() -> {
            if (sura != suraIndex) return;
            if (lastHeard == 0 || (ayah != lastHeard && ayah != lastHeard + 1)) {
                // التلاوة بدأت من مكان تاني غير اللي كان بيتقري على الشاشة
                recordTo(lastHeard == 0 ? firstVisibleAyah() : lastHeard);
                startReading(ayah);
            }
            lastHeard = ayah;
            glide.stop();
            highlightAyah(ayah);
            syncControls();
        });
    }

    @Override
    public void onPauseChanged() {
        main.post(this::syncControls);
    }

    @Override
    public void onStopped() {
        main.post(() -> {
            if (highlight != null && body.getText() instanceof android.text.Spannable) {
                try {
                    ((android.text.Spannable) body.getText()).removeSpan(highlight);
                } catch (Exception ignored) {
                }
            }
            highlight = null;
            prepareWords(0);
            startStage();
            if (lastHeard == ayahCount) recordTo(ayahCount + 1);
            lastHeard = 0;
            startReading(Math.max(1, firstVisibleAyah()));
            syncControls();
        });
    }

    @Override
    public void onProgress(int sura, int done, int total) {
        if (sura != suraIndex) return;
        runOnUiThread(() -> {
            playerTitle.setText("جاري التحميل...");
            playerSub.setText(Ui.arabicDigits(done) + " من " + Ui.arabicDigits(total) + " آية");
        });
    }

    @Override
    public void onFinished(int sura, boolean ok) {
        if (sura != suraIndex) return;
        runOnUiThread(() -> {
            syncControls();
            if (ok && Recitation.available(this, suraIndex)) {
                RecitationPlayer.start(this, suraIndex, 1, ayahCount, this);
                startService();
                syncControls();
            } else {
                playerSub.setText("التحميل ما كملش — جرّب تاني");
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (styleChanged()) {
            startReading(readFrom); // الوقت في شاشة الاختيار مش قراية
            return;
        }
        if (invite != null && Prefs.seenRecite(this)) invite.setVisibility(View.GONE);
        resumed = true;
        loadTimings();
        DownloadService.setListener(this);
        if (RecitationPlayer.isActive() && RecitationPlayer.currentSura() == suraIndex) {
            RecitationPlayer.attach(this);
            highlightAyah(RecitationPlayer.currentAyah());
        }
        syncControls();
        startStage();
        sleepStrip.resume();
        // الوقت والشاشة مقفولة مش محسوب
        if (bodyReady) {
            boolean heard = RecitationPlayer.isActive()
                    && RecitationPlayer.currentSura() == suraIndex;
            int a = heard ? RecitationPlayer.currentAyah() : firstVisibleAyah();
            lastHeard = heard ? a : 0;
            startReading(Math.max(1, a));
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        main.removeCallbacks(wordTick);
        if (screen != null) screen.stage.stop();
        glide.pause();
        savePosition();
        sleepStrip.pause();
        super.onPause();
    }

    /** يحفظ أول آية ظاهرة على الشاشة عشان يرجّعه لها بعدين، ويسجّل اللي اتقرا في الورد. */
    private void savePosition() {
        if (!bodyReady) return;
        if (RecitationPlayer.isActive() && RecitationPlayer.currentSura() == suraIndex) {
            int now = RecitationPlayer.currentAyah();
            Prefs.setLastAyah(this, suraIndex, now);
            recordTo(now);
            startReading(now);
            return;
        }
        int a = firstVisibleAyah();
        if (a < 1) return;
        Prefs.setLastAyah(this, suraIndex, a);
        // آخر السورة ظاهر على الشاشة = خلّصها
        recordTo(endVisible() ? ayahCount + 1 : a);
        startReading(a);
    }

    /** آخر سطر باين. الأشكال فيها فراغ تحت الكلام، فمش لازم يلف لآخر الفراغ. */
    private boolean endVisible() {
        if (screen == null) return !scroll.canScrollVertically(1);
        return scroll.getScrollY() + scroll.getHeight()
                >= body.getHeight() - body.getPaddingBottom();
    }

    private int firstVisibleAyah() {
        android.text.Layout layout = body.getLayout();
        if (layout == null || ayahStart == null) return 0;
        int top = Math.max(0, scroll.getScrollY() - body.getTop());
        if (screen != null) {
            // في «آية آية» اللي بتتقري هي اللي في النص مش اللي على الحرف
            top = Math.max(0, top - body.getPaddingTop()
                    + (screen.style.focus ? scroll.getHeight() / 2 : 0));
        }
        return ayahAt(layout.getLineStart(layout.getLineForVertical(top)));
    }

    private void startReading(int ayah) {
        readFrom = ayah;
        readSince = android.os.SystemClock.elapsedRealtime();
    }

    /** يسجّل من أول الجلسة لحد قبل الآية دي. */
    private void recordTo(int ayah) {
        if (readFrom < 1 || ayah <= readFrom) return;
        Progress.record(this, suraIndex, readFrom, ayah,
                android.os.SystemClock.elapsedRealtime() - readSince);
    }

    @Override
    protected void onDestroy() {
        // التلاوة بتفضل شغالة في الخلفية: بنفصل الشاشة بس
        RecitationPlayer.detach(this);
        DownloadService.setListener(null);
        super.onDestroy();
    }
}
