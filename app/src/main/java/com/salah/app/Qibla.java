package com.salah.app;

/** حساب اتجاه القبلة بالدرجات من الشمال الحقيقي، في اتجاه عقارب الساعة. */
public final class Qibla {

    private static final double KAABA_LAT = 21.4225;
    private static final double KAABA_LNG = 39.8262;

    private Qibla() {
    }

    public static double bearing(double lat, double lng) {
        double phi = Math.toRadians(lat);
        double phiK = Math.toRadians(KAABA_LAT);
        double dLng = Math.toRadians(KAABA_LNG - lng);
        double y = Math.sin(dLng);
        double x = Math.cos(phi) * Math.tan(phiK) - Math.sin(phi) * Math.cos(dLng);
        double deg = Math.toDegrees(Math.atan2(y, x));
        return (deg + 360.0) % 360.0;
    }

    /** اللفة المطلوبة بالدرجات في (−١٨٠، ١٨٠]: موجبة = يمين، وسالبة = شمال. */
    static float turn(double bearing, double heading) {
        double d = ((bearing - heading) % 360 + 360) % 360;
        return (float) (d > 180 ? d - 360 : d);
    }

    /** تنعيم حركة البوصلة مع مراعاة اللفة عند ٣٦٠. */
    static float smooth(float from, float to, float k) {
        return ((from + turn(to, from) * k) % 360f + 360f) % 360f;
    }

    /** بيدخل «على القبلة» عند ٥ درجات ومابيخرجش غير بعد ٨، عشان مايرعشش على الحد. */
    static boolean aligned(boolean was, float turn) {
        return Math.abs(turn) <= (was ? 8f : 5f);
    }

    /** الجملة الكبيرة. قرب الـ١٨٠ اليمين والشمال واحد، فبنقول «وراك» بدل ما يفضلوا يتبدّلوا. */
    static String say(float turn) {
        int n = Math.round(Math.abs(turn));
        if (n >= 170) return "القبلة وراك";
        return (turn > 0 ? "لفّ يمين " : "لفّ شمال ") + Ui.arabicDigits(n)
                + (n >= 3 && n <= 10 ? " درجات" : " درجة");
    }

    /** ناحية القبلة بالكلام من زاويتها عن الشمال. */
    static String side(double bearing) {
        String[] sides = {"الشمال", "الشمال الشرقي", "الشرق", "الجنوب الشرقي",
                "الجنوب", "الجنوب الغربي", "الغرب", "الشمال الغربي"};
        return sides[(int) Math.round(bearing / 45.0) % 8];
    }

    /** حالة البوصلة. */
    static final int GOOD = 0;
    static final int WEAK = 1;
    static final int BAD = 2;

    /**
     * نصدّق البوصلة ولا لأ: دقة الحساس (زي أرقام SensorManager: صفر = مايتصدّقش، ١ = ضعيف)،
     * وقوة المجال بالميكروتسلا: مجال الأرض من ٢٥ لـ ٦٥، وبرّه كده يبقى فيه معدن أو مغناطيس قريب.
     *
     * @param field القوة، أو صفر لو الموبايل مابيقيسهاش
     */
    static int compass(int accuracy, float field, int was) {
        // خطوة لجوه قبل ما نرجع نصدّقه، عشان الحالة ماترعشش على الحد
        float in = was == BAD ? 3f : 0f;
        if (accuracy <= 0 || (field > 0 && (field < 25f + in || field > 65f - in))) return BAD;
        return accuracy == 1 ? WEAK : GOOD;
    }
}
