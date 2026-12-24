package com.salah.app;

/**
 * أشكال شاشة التلاوة الـ١٢ وأنوار الكلمة الـ١٢ (اختيار المستخدم من صفحة الأشكال، ٢٤ ديسمبر ٢٠٢٦).
 * هنا الأسماء والألوان والمقاسات بس؛ الرسم في ReciteArt والكلمة المنوّرة في ReciteInk.
 * كل المقاسات بوحدة الرسم: عرض الشاشة = ٣٦٠، والطول على حسب الموبايل.
 */
final class ReciteStyle {

    /** الشكل العادي بتاع التطبيق من زمان، ومالوش دعوة بالرسم ده كله. */
    static final int CLASSIC = 0;
    static final int COUNT = 12;

    /** ترتيب صفوف المشغّل. */
    static final int NAME_BAR_BUTTONS = 0, BUTTONS_BAR_NAME = 1, BAR_NAME_BUTTONS = 2,
            WAVE_NAME_BUTTONS = 3, NAME_BUTTONS = 4;

    static final String[] LIGHTS = {
            "حبر الدهب", "ورقة دهب", "نور القنديل", "الكلمة بتكبر", "خط القلم", "هالة",
            "اللي اتقرا بيهدى", "القلم بيكتب", "خيط الدهب", "تراب الدهب", "إطار الدهب",
            "لون لكل آية"};

    static final String[] LIGHT_NOTES = {
            "الكلمة بتتملى دهب مع الصوت",
            "ورقة دهب بتتزحلق من كلمة للتانية",
            "بقعة نور ماشية مع الكلمة",
            "الكلمة بتكبر وتنوّر وهي بتتقال",
            "خط دهبي بيترسم تحت الكلمة",
            "هالة نور بتفتح ورا الكلمة",
            "الكلمة دهب واللي اتقرا بيبهت",
            "القلم بيكتب الكلمة وهي بتتقال",
            "إبرة بتطرّز حوالين الكلمة",
            "دهب بيتطاير من الكلمة",
            "إطار مزخرف بيتنقل مع الكلمة",
            "كل آية بتاخد لونها"};

    /** لون كل آية (درجة اللون من ٣٦٠) لنور «لون لكل آية» وزجاج القمريّة. */
    static final int[] HUES = {352, 18, 38, 132, 162, 184, 204, 226, 262, 316, 46};

    final int id;
    final String name, note;
    /** النور اللي الشكل بيجي بيه، من ١ لـ ١٢. */
    int light;
    /** الكلام، العنوان، علامة الآية، الكلمة المنوّرة، الدهب، الهالة. */
    int ink, title, mark, lit, gold, glow;
    /** زرار التشغيل ورسمته، وباقي أزرار المشغّل، والجزء الفاضي من شريط التقدّم. */
    int button, buttonIcon, controls, track;
    /** لون شريط الحالة فوق وشريط التنقّل تحت، ولو الشكل فاتح أيقوناتهم بتبقى غامقة. */
    int edgeTop, edgeBottom;
    boolean paper, paperFoot;
    /** العنوان: مكانه من فوق، وتحته «مكية · ١١ آية» ولا لأ. */
    float titleY;
    boolean sub;
    /** الكلام بيبدأ فين، والمسافة بين آخره وأول المشغّل، والهامش على الجنبين. */
    float top, gap, side = 26;
    int player = NAME_BAR_BUTTONS;
    /** المشغّل جوه لوحة بحوافي مدوّرة (روضة الزمرد). */
    boolean panel;
    /** «آية آية»: كل آية لوحدها كبيرة في نص الشاشة. */
    boolean focus;

    private ReciteStyle(int id, String name, String note, int light) {
        this.id = id;
        this.name = name;
        this.note = note;
        this.light = light;
    }

    private ReciteStyle text(int ink, int title, int mark, int lit, int gold, int glow) {
        this.ink = ink;
        this.title = title;
        this.mark = mark;
        this.lit = lit;
        this.gold = gold;
        this.glow = glow;
        return this;
    }

    private ReciteStyle controls(int button, int icon, int controls, int track, int order) {
        this.button = button;
        this.buttonIcon = icon;
        this.controls = controls;
        this.track = track;
        this.player = order;
        return this;
    }

    private ReciteStyle place(float titleY, boolean sub, float top, float gap, float side) {
        this.titleY = titleY;
        this.sub = sub;
        this.top = top;
        this.gap = gap;
        this.side = side;
        return this;
    }

    private ReciteStyle edges(int top, int bottom, boolean paper, boolean paperFoot) {
        this.edgeTop = top;
        this.edgeBottom = bottom;
        this.paper = paper;
        this.paperFoot = paperFoot;
        return this;
    }

    /**
     * أول الكلام على شاشة طولها h وحدة. الوردة والقمريّة والقنديل رسوماتهم كبيرة،
     * فبيصغروا على الشاشات القصيرة عشان الكلام ياخد حقه.
     */
    float topFor(float h) {
        float most = id == 11 ? 0.5f : 0.4f;
        return Math.min(top, h * most);
    }

    /** نفس الفكرة للمنظر اللي بين الكلام والمشغّل (النيل والجامع). */
    float gapFor(float h) {
        return Math.min(gap, h * 0.24f);
    }

    /** الشاشة العريضة (الموبايل بالعرض أو مفرود) مالهاش مكان للرسم: بنرجع للشكل العادي. */
    static boolean fits(int widthPx, int heightPx) {
        return heightPx >= widthPx * 1.45f;
    }

    static ReciteStyle of(int id) {
        return ALL[Math.max(1, Math.min(COUNT, id)) - 1];
    }

    private static final ReciteStyle[] ALL = {
            new ReciteStyle(1, "روضة الزمرد",
                    "زخرفة هندسية وقوس دهبي على أخضر", 1)
                    .text(0xFFE9F3EC, 0xFFF6DFA0, 0xFFE2B654, 0xFFFFD05E, 0xFFF6C24A, 0xFFFFD77A)
                    .controls(0xFFE8B84A, 0xFF1D1500, 0xFFE9F3EC, 0x2BFFFFFF, NAME_BAR_BUTTONS)
                    .place(84, true, 130, 0, 30).edges(0xFF0B4A38, 0xFF042A21, false, false),
            new ReciteStyle(2, "المصحف المذهّب",
                    "صفحة مصحف بإطار مزخرف وعنوان في لوحة لازورد", 2)
                    .text(0xFF1D1A12, 0xFFFFE7A8, 0xFFA4761A, 0xFF8A5A00, 0xFFF3C04C, 0xFFE9A91E)
                    .controls(0xFF17466F, 0xFFFFE9B5, 0xFF1D1A12, 0x2E17466F, BUTTONS_BAR_NAME)
                    .place(56, false, 104, 30, 42).edges(0xFF17466F, 0xFFFFFAEA, false, true),
            new ReciteStyle(3, "نور القنديل",
                    "المكان ضلمة والقنديل بيتمرجح. حلو للقراية بالليل", 3)
                    .text(0xFFF3DFBA, 0xFFFFDF9B, 0xFFD59B3C, 0xFFFFF3CF, 0xFFF2B845, 0xFFFFD77A)
                    .controls(0xFFE8AB3F, 0xFF1F1200, 0xFFF3DFBA, 0x24FFFFFF, NAME_BAR_BUTTONS)
                    .place(182, false, 220, 0, 26).edges(0xFF4A2B10, 0xFF0E0703, false, false),
            new ReciteStyle(4, "آية آية",
                    "الآية اللي بتتقري كبيرة في نص الشاشة. أسهل شكل للقراية والحفظ", 4)
                    .text(0xFFEEFAF7, 0xFFD5F3EA, 0xFF7FD6C0, 0xFFFFE08A, 0xFFFFD766, 0xFFFFD77A)
                    .controls(0xFFFFFFFF, 0xFF0A4A4D, 0xFFEEFAF7, 0x33FFFFFF, BAR_NAME_BUTTONS)
                    .place(38, true, 96, 0, 24).edges(0xFF07383F, 0xFF07383F, false, false),
            new ReciteStyle(5, "خط النور",
                    "أبيض نضيف وموجة صوت حيّة. أوضح قراية بالنهار", 5)
                    .text(0xFF10241B, 0xFF0B5D3B, 0xFF0B7A4B, 0xFF0B6B43, 0xFFEAB63E, 0xFFF2B52C)
                    .controls(0xFFF0C35E, 0xFF10241B, 0xFFFFFFFF, 0x33FFFFFF, WAVE_NAME_BUTTONS)
                    .place(38, true, 100, 24, 26).edges(0xFFFFFFFF, 0xFF0B5D3B, true, false),
            new ReciteStyle(6, "من الليل للضحى",
                    "السما بتنوّر والشمس بتطلع كل ما تقرّب من آخر السورة", 6)
                    .text(0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFD98A, 0xFFFFE9A6, 0xFFFFD05C, 0xFFFFD77A)
                    .controls(0xFFFFD05C, 0xFF1B1200, 0xFFFFFFFF, 0x40FFFFFF, BAR_NAME_BUTTONS)
                    .place(38, true, 96, 100, 26).edges(0xFF050C26, 0xFF071A26, false, false),
            new ReciteStyle(7, "كسوة الكعبة",
                    "حرير أسود وحزام دهب مطرّز، ولمعة بتعدّي على القماش", 9)
                    .text(0xFFECE6D8, 0xFFF8DF97, 0xFFD9A93F, 0xFFFFD876, 0xFFE9B945, 0xFFFFD77A)
                    .controls(0xFFE2B04A, 0xFF140E00, 0xFFECE6D8, 0x24FFFFFF, NAME_BAR_BUTTONS)
                    .place(60, false, 122, 6, 32).edges(0xFF0B0B0C, 0xFF0B0B0C, false, false),
            new ReciteStyle(8, "على النيل",
                    "ليل وقمر ونخل، ومركب شراعي بيمشي مع السورة لحد آخرها", 10)
                    .text(0xFFF3FAF9, 0xFFFFFFFF, 0xFFBFE3DC, 0xFFFFE9AD, 0xFFFFD87F, 0xFFFFD77A)
                    .controls(0xFFF6ECD0, 0xFF0B2C39, 0xFFF3FAF9, 0x33FFFFFF, NAME_BUTTONS)
                    .place(34, true, 92, 172, 26).edges(0xFF06162A, 0xFF051A26, false, false),
            new ReciteStyle(9, "الخيّامية",
                    "قماش رمضان المصري الأحمر والكحلي، والشراريب بتتهز", 11)
                    .text(0xFFFFF3DC, 0xFF7A1420, 0xFFFFC65C, 0xFFFFD978, 0xFFFFC65C, 0xFFFFD77A)
                    .controls(0xFFF0A63A, 0xFF2A1200, 0xFFFFF3DC, 0x33FFFFFF, NAME_BAR_BUTTONS)
                    .place(45, false, 136, 8, 43).edges(0xFF17305E, 0xFF17305E, false, false),
            new ReciteStyle(10, "لوح الكُتّاب",
                    "اللوح الخشب بتاع زمان، والقلم بيكتب عليه. حلو للحفظ", 8)
                    .text(0xFF2B1A0C, 0xFF6B3A10, 0xFF9A5A1A, 0xFF8A3D06, 0xFFC98A2E, 0xFFE0A040)
                    .controls(0xFFEDCF92, 0xFF2B1A0C, 0xFFF6E6C4, 0x2BFFFFFF, BUTTONS_BAR_NAME)
                    .place(103, false, 138, 38, 44).edges(0xFF3E2913, 0xFF2C1808, false, false),
            new ReciteStyle(11, "وردة الآيات",
                    "الكلمة كبيرة في قلب وردة، وكل بتلة آية بتنوّر", 7)
                    .text(0xFFFDF0EA, 0xFFFFD9C7, 0xFFE9A58C, 0xFFFFCF9E, 0xFFFFB98A, 0xFFFF9D6E)
                    .controls(0xFFFFC3A3, 0xFF2C1024, 0xFFFDF0EA, 0x2BFFFFFF, NAME_BAR_BUTTONS)
                    .place(26, true, 404, 6, 26).edges(0xFF4A1C48, 0xFF1B0A24, false, false),
            new ReciteStyle(12, "القمريّة",
                    "شباك زجاج ملوّن، كل آية بتنوّر حتة ولونها بينزل على الكلام", 12)
                    .text(0xFF2A2118, 0xFF5A3A1A, 0xFF9A6A1E, 0xFF7A4A00, 0xFFE0A83A, 0xFFEEB040)
                    .controls(0xFF2F5D73, 0xFFFFF6E2, 0xFF2A2118, 0x222A2118, NAME_BAR_BUTTONS)
                    .place(254, false, 290, 4, 26).edges(0xFFFFFDF6, 0xFFEFE4CD, true, true),
    };

    static {
        ALL[0].panel = true;
        ALL[3].focus = true;
    }
}
