#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Writes the bundled sample book (F11: 6 pages, about 40 KB, read like any book).

The text is original to this project (it grew out of the design mockups' "The Quiet Engine") and is
dedicated to the public domain under CC0 1.0. Standard library only; run from the repo root:
    python3 -I scripts/make_sample_pdf.py
"""
import sys
import textwrap

OUT = "app/src/main/assets/sample/the-quiet-engine.pdf"
TITLE = "The Quiet Engine"
PAGE_W, PAGE_H = 612, 792
MARGIN = 72
SIZE, LEADING = 17, 28
WRAP = 50  # characters per line at 17 pt Helvetica in 468 pt

CHAPTERS = [
    ("Chapter 1 - The Hum", [
        "By the time the river froze, the town had stopped asking where the sound came from. It was simply "
        "there, under the wind and the dogs and the church bell, a floor that every other noise stood on.",
        "Nobody could say when it had started. Some said the spring after the flood; old Marek said it had "
        "always been there, and that they had only now stopped talking long enough to hear it.",
        "It was low and even, lower than any voice, and it came from everywhere at once. Children put their "
        "ears to the well stones and swore it was louder there. Dogs ignored it. The church bell, which had "
        "always rung a little flat, now seemed to ring in tune with something under the hill.",
        "Ada was nine that winter. She kept a notebook of the places where the sound was strongest, and by "
        "the first snow the notebook had a map in it: the well, the mill, the cold room under the baker's "
        "shop, and a ring of crosses that closed, every time she drew it again, around the ridge above the town.",
    ]),
    ("Chapter 2 - The Ridge", [
        "Ada climbed the ridge on the third morning of the cold. The engine did not roar; it hummed, and the "
        "hum carried the whole valley. She had expected smoke, or a wheel, or a door in the hill. There was "
        "only the sound, and the frost on the grass lying flat in one direction, as if combed.",
        "She knelt and put her palm to the ground. Warm. Not warm like a hearth, warm like a sleeping animal, "
        "a slow warmth that came and went, came and went, the way her brother's breath did when he slept "
        "with his face to the wall.",
        "Behind her, the town began its day without her: shutters, a cart, someone calling a name she did "
        "not catch. She stayed until her knees ached and her fingers lost their feeling, counting the slow "
        "rise and fall, and when she walked home she found she was walking in time with it.",
        "That night she wrote a single line under the map: It is not a machine. It is breathing.",
    ]),
    ("Chapter 3 - The Thaw", [
        "She told no one but Marek. He listened with his eyes closed, the way he listened to the bell on "
        "Sundays, and when she had finished he nodded as if she had told him the price of flour. \"Then let "
        "it sleep,\" he said. \"Things that breathe like that are tired, not angry.\"",
        "So she let it sleep. Through the long middle of the winter she went up the ridge once a week, sat "
        "with her palm on the warm ground, and came down again. She never dug. She never brought a lamp. "
        "She only listened, and wrote down the number of breaths in a minute, and watched the number fall.",
        "In the spring the river ran again, and nobody noticed for a week that the hum had stopped. The "
        "bell rang flat on Easter morning, the baker complained that his cold room was cold again, and the "
        "children stopped putting their ears to the stones.",
        "Ada kept the notebook, and the map, and a warm stone from the ridge that took a whole summer to go "
        "cool in her hand. When people asked her, years later, what the sound had been, she always gave the "
        "same answer: something that needed a quiet winter, and got one.",
        "THE END",
    ]),
]


def esc(text):
    return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def pages():
    """Each chapter starts a page and runs onto the next; returns a list of lists of (x, y, size, text)."""
    out = []
    for heading, paragraphs in CHAPTERS:
        lines = [(heading, 20)]
        for p in paragraphs:
            lines.append(("", SIZE))
            lines += [(l, SIZE) for l in textwrap.wrap(p, WRAP)]
        page, y = [], PAGE_H - MARGIN - 20
        for text, size in lines:
            if y < MARGIN + 40:
                out.append(page)
                page, y = [], PAGE_H - MARGIN - 20
            if text:
                page.append((MARGIN, y, size, text))
            y -= LEADING if size == SIZE else 40
        out.append(page)
    return out


def build():
    body = pages()
    objects = ["<< /Type /Catalog /Pages 2 0 R >>", None,
               "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
               "<< /Title (%s) /Author (Readlark) >>" % esc(TITLE)]
    kids = []
    for n, items in enumerate(body, start=1):
        ops = ["BT /F1 9 Tf %d %d Td (THE QUIET ENGINE) Tj ET" % (MARGIN, PAGE_H - 40),
               "BT /F1 9 Tf %d %d Td (%d) Tj ET" % (PAGE_W // 2, 36, n)]
        ops += ["BT /F1 %d Tf %d %d Td (%s) Tj ET" % (s, x, y, esc(t)) for x, y, s, t in items]
        stream = "\n".join(ops)
        objects.append("<< /Length %d >>\nstream\n%s\nendstream" % (len(stream), stream))
        content = len(objects)
        objects.append("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %d %d] /Contents %d 0 R "
                       "/Resources << /Font << /F1 3 0 R >> >> >>" % (PAGE_W, PAGE_H, content))
        kids.append("%d 0 R" % len(objects))
    objects[1] = "<< /Type /Pages /Kids [%s] /Count %d >>" % (" ".join(kids), len(kids))
    out = bytearray(b"%PDF-1.4\n")
    offsets = []
    for i, obj in enumerate(objects, start=1):
        offsets.append(len(out))
        out += ("%d 0 obj\n%s\nendobj\n" % (i, obj)).encode("latin-1")
    xref = len(out)
    out += ("xref\n0 %d\n0000000000 65535 f \n" % (len(objects) + 1)).encode()
    out += "".join("%010d 00000 n \n" % o for o in offsets).encode()
    out += ("trailer\n<< /Size %d /Root 1 0 R /Info 4 0 R >>\nstartxref\n%d\n%%%%EOF\n"
            % (len(objects) + 1, xref)).encode()
    return bytes(out), len(body)


if __name__ == "__main__":
    data, count = build()
    with open(OUT, "wb") as f:
        f.write(data)
    print("%s: %d pages, %d bytes" % (OUT, count, len(data)), file=sys.stderr)
