#!/usr/bin/env python3
"""بيعمل ملفات توقيت الكلمات app/src/main/assets/words/<القارئ>.bin («الكلمة بتنوّر»).

المصدر: quran-align لـ Collin Fair، رخصة CC BY 4.0
  https://github.com/cpfair/quran-align/releases/tag/release-2016-11-24
  quran-align-data-2016-11-24.zip
  SHA-256 5eeb045d8a7895208c94d2d7ec243567f8f550728835411527c4ffa1e789c9b7

التشغيل (من غير نت، والملف المتنزّل بيتقرا بس):
  python -I tools/words/build_words.py <مكان الـ zip>

القارئ بيدخل هنا بس لو التوقيتات معمولة على نفس تسجيل everyayah اللي التطبيق بينزّله (Reciters.java).
السديس: ملفه في الـ zip رسالة خطأ مش توقيتات، والغامدي مش موجود فيه.
العفاسي والشريم توقيتاتهم على ملفات 128 والتطبيق بينزّل 64، فمش داخلين.

اللي اتراجع على الصوت نفسه (رؤوس إطارات الـ MP3، من غير سماع):
  عبد الباسط، الـ 6236 ملف: الملف بيخلص بعد آخر كلمة بـ 0.70 ث (الوسيط)، و19 آية بس أكتر من 1.5 ث.
    أول كلمة قصاد أول صوت: 5ms (الوسيط). بعد السكتة، الكلمة بتبدأ مع رجوع الصوت في 84% من 4134 سكتة
    (بتوقيتات الحصري على نفس الصوت: 13%)، والباقي تقريبًا كله أماكن الشيخ رجع عاد فيها كلام.
  الحصري والمنشاوي، 12 آية لكل واحد: 0.9 لـ 4.7 ث، و0.3 لـ 3.1 ث بعد آخر كلمة (سكوت أو مدّ).

صيغة الملف (الأرقام الكبيرة الأول):
  بايت: أقصى زيادة مقبولة لطول ملف الآية عن آخر كلمة، بعُشر الثانية
  114 × بايتين: طول كتلة كل سورة، وبعدها الكتل ورا بعض
  الآية: varint عدد الكلمات (0 = مفيش توقيت، الآية كلها بتتظلل زي الأول)
         لكل كلمة: varint = (المسافة عن بداية اللي قبلها << 1) | «بتطفي بدري»، ولو بتطفي بدري varint = بعد قد إيه
         وفي الآخر varint = نهاية آخر كلمة من بدايتها. الوحدة 10ms.
"""
import json
import struct
import sys
import zipfile
from pathlib import Path

APP = Path(__file__).resolve().parents[2] / 'app/src/main/assets'

# القارئ في التطبيق: (ملف التوقيت = فولدر everyayah، أقصى زيادة بالثانية)
RECITERS = {
    'basit': ('Abdul_Basit_Murattal_64kbps', 1.5),
    'husary': ('Husary_64kbps', 6),
    'minshawi': ('Minshawy_Murattal_128kbps', 4),
}

MAX_BACK = 150     # بداية أقدم من اللي قبلها بأكتر من كده = توقيت مش مفهوم
TOGETHER = 80      # كلمتين أقرب من كده بينوّروا مع بعض، العين مش هتلحقهم
LONG_GAP = 1500    # بعد السكتة الطويلة الشيخ غالبًا بيرجع يعيد كلام مالوش توقيت
LONG_WORD = 6000   # كلمة في النص أطول من كده = جواها إعادة
AFTER_WORD = 400   # الكلمة بتفضل منوّرة شوية بعد ما تخلص


def app_words():
    """عدد كلمات كل آية في نص التطبيق، بنفس قاعدة WordTimings.words."""
    out = {}
    for sura in range(1, 115):
        out[sura] = counts = {}
        for line in (APP / 'quran' / f'{sura}.txt').read_text('utf-8').splitlines():
            number, bar, text = line.partition('|')
            if not bar:
                continue
            words = sum(any(c.isalpha() for c in token) for token in text.split(' '))
            if number == '1' and sura not in (1, 9):
                words -= 4  # البسملة مش في ملف الصوت
            counts[int(number)] = words
    return out


def clean(segments, count):
    """[(بداية، إمتى تطفي أو None)] ونهاية آخر كلمة، أو None لو التوقيت مايتوثقش فيه."""
    if not segments or segments[-1][1] != count:
        return None
    words = []
    for first, after, start, end in segments:
        size = after - first
        if first != len(words) or size < 1 or size > 2 or (size == count and count > 1):
            return None
        words += [(start, max(start, end))] * size
    starts = [w[0] for w in words]
    for i in range(count - 2, -1, -1):
        if starts[i] - starts[i + 1] > MAX_BACK:
            return None
        starts[i] = min(starts[i], starts[i + 1])
    for i in range(1, count):
        if starts[i] - starts[i - 1] < TOGETHER:
            starts[i] = starts[i - 1]
    out = []
    for i, start in enumerate(starts):
        off = None
        if i < count - 1:
            end = max(words[i][1], start)
            if starts[i + 1] - end > LONG_GAP:
                off = end + AFTER_WORD
            if i and starts[i + 1] - start > LONG_WORD:
                off = min(off or start + LONG_WORD, start + LONG_WORD)
        out.append((start, off))
    return out, max(words[-1][1], starts[-1])


def varint(n):
    out = bytearray()
    while n > 127:
        out.append(n & 127 | 128)
        n >>= 7
    out.append(n)
    return bytes(out)


def pack(line):
    if line is None:
        return varint(0)
    words, end = line
    out = varint(len(words))
    before = 0
    for start, off in words:
        start //= 10
        out += varint((start - before) << 1 | (off is not None))
        if off is not None:
            out += varint(off // 10 - start)
        before = start
    return out + varint(end // 10 - before)


def main(archive):
    counts = app_words()
    (APP / 'words').mkdir(exist_ok=True)
    with zipfile.ZipFile(archive) as z:
        for reciter, (name, tail) in RECITERS.items():
            rows = {(r['surah'], r['ayah']): r.get('segments', [])
                    for r in json.loads(z.read(name + '.json'))}
            blocks, good, same, dark = [], 0, 0, 0
            for sura, ayat in counts.items():
                block = b''
                for ayah in range(1, len(ayat) + 1):
                    segments = rows.get((sura, ayah), [])
                    line = clean(segments, ayat[ayah])
                    same += bool(segments) and max(s[1] for s in segments) == ayat[ayah]
                    good += line is not None
                    dark += line is not None and any(off is not None for _, off in line[0])
                    block += pack(line)
                blocks.append(block)
            data = (bytes([round(tail * 10)]) + struct.pack('>114H', *map(len, blocks))
                    + b''.join(blocks))
            (APP / 'words' / f'{reciter}.bin').write_bytes(data)
            print(f'{reciter}: عدد الكلمات مطابق {same}، دخل {good} من {len(rows)} آية، '
                  f'فيهم {dark} بتطفي في سكتة أو إعادة، {len(data)} بايت')


if __name__ == '__main__':
    main(sys.argv[1])
