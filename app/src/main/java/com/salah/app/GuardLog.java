package com.salah.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * دفتر «حارس الأذان»: كل أذان كان المفروض يطلع إمتى، وطلع إمتى. من غير أندرويد عشان الاختبارات.
 * بيتكتب كنص: "due:prayer:mode:fired:result;..." (الأوقات بالمللي).
 */
final class GuardLog {

    /** نتيجة اللي وصل. */
    static final int WAITING = 0, PLAYED = 1, NOTIFIED = 2, BLOCKED = 3, FAILED = 4, OFF = 5;

    /** حالة الأذان للعرض. */
    static final int PENDING = 0, ON_TIME = 1, LATE = 2, MISSED = 3, BROKEN = 4, UNKNOWN = 5;

    /** أقل من كده يبقى في وقته. */
    static final long LATE_MS = 2 * 60000L;
    private static final int KEEP = 30;

    static final class Entry {
        final long due;
        final int prayer, mode;
        long fired;
        int result;

        Entry(long due, int prayer, int mode, long fired, int result) {
            this.due = due;
            this.prayer = prayer;
            this.mode = mode;
            this.fired = fired;
            this.result = result;
        }
    }

    private GuardLog() {
    }

    static List<Entry> parse(String text) {
        List<Entry> out = new ArrayList<>();
        if (text == null) return out;
        for (String part : text.split(";")) {
            String[] p = part.split(":");
            if (p.length != 5) continue;
            try {
                out.add(new Entry(Long.parseLong(p[0]), Integer.parseInt(p[1]),
                        Integer.parseInt(p[2]), Long.parseLong(p[3]), Integer.parseInt(p[4])));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    static String join(List<Entry> all) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : all) {
            if (sb.length() > 0) sb.append(';');
            // append(long/int) مابيتأثرش بلغة الموبايل (String.format بيكتب أرقام عربي)
            sb.append(e.due).append(':').append(e.prayer).append(':').append(e.mode)
                    .append(':').append(e.fired).append(':').append(e.result);
        }
        return sb.toString();
    }

    /** جدولة جديدة: اللي جاي بيتبدّل كله، واللي فات بيفضل زي ما هو (آخر ٣٠). */
    static List<Entry> expect(List<Entry> old, List<Entry> upcoming, long now) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : old) {
            // «طلع» ولسه قدّامه وقت = الساعة رجعت لورا: لازم يطلع تاني في وقته الحقيقي
            if (e.due <= now || e.fired > 0 && e.due - now < 60000L) out.add(e);
        }
        for (Entry e : upcoming) {
            if (e.due > now && find(out, e.due, e.prayer) == null) out.add(e);
        }
        Collections.sort(out, (a, b) -> Long.compare(a.due, b.due));
        int past = 0;
        for (Entry e : out) if (e.due <= now) past++;
        while (past-- > KEEP) out.remove(0);
        return out;
    }

    static Entry find(List<Entry> all, long due, int prayer) {
        for (Entry e : all) {
            if (e.prayer == prayer && Math.abs(e.due - due) < 1000L) return e;
        }
        return null;
    }

    /** bootAt: إمتى الموبايل اتفتح آخر مرة. أذان قبلها ماوصلش = الموبايل كان مقفول، مش عطل. */
    static int status(Entry e, long now, long bootAt) {
        if (e.fired > 0) {
            if (e.result == BLOCKED || e.result == FAILED) return BROKEN;
            return e.fired - e.due > LATE_MS ? LATE : ON_TIME;
        }
        if (e.result == OFF || (e.due < bootAt && e.due <= now)) return UNKNOWN;
        return e.due > now - LATE_MS ? PENDING : MISSED;
    }

    /** آخر مشكلة (ماطلعش أو طلع مكسور) بعد وقت معيّن، أو null. اتأخر من غير ما يضيع مش مشكلة هنا. */
    static Entry lastProblem(List<Entry> all, long now, long bootAt, long after) {
        Entry last = null;
        for (Entry e : all) {
            if (e.due <= after) continue;
            int s = status(e, now, bootAt);
            if (s == MISSED || s == BROKEN) last = e;
        }
        return last;
    }

    /** اللي فات من الأحدث للأقدم. */
    static List<Entry> history(List<Entry> all, long now, int max) {
        List<Entry> out = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && out.size() < max; i--) {
            if (all.get(i).due <= now) out.add(all.get(i));
        }
        return out;
    }
}
