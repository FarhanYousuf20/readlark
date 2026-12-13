// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * Every tunable number of the text pipeline, in one place. [A] marks an assumption that the device
 * spike or the 30-book corpus (F06-AT03) settles; "new" marks one the docs do not state (decision
 * log, 4 Dec 2026). Changing any value changes the output, so it bumps [PIPELINE_VERSION].
 */
object TextTuning {
    /** [A] ARCHITECTURE §4.1: a header or footer sits in the top or bottom 8% of the page. */
    const val HEADER_BAND = 0.08f

    /** [A] §4.1: and repeats on at least 60% of the pages compared. */
    const val HEADER_REPEAT = 0.6f

    /** [A, new] Pages compared for repeats: the page and its neighbours, never the order of extraction. */
    const val HEADER_WINDOW_PAGES = 9

    /** [A, new] A line wider than this share of the text area spans the columns (a title). */
    const val WIDE_LINE = 0.55f

    /** [A, new] The narrowest gap between columns, as a share of the page width. */
    const val MIN_GUTTER = 0.02f

    /** [A, new] A column needs at least this many lines, so a lone right-aligned line is not one. */
    const val MIN_COLUMN_LINES = 3

    /** [A] F06: footnotes are smaller than the body text by at least this ratio... */
    const val FOOTNOTE_FONT_RATIO = 0.85f

    /** [A] ...and start below this share of the page height. */
    const val FOOTNOTE_ZONE = 0.6f

    /** [A, new] A line-to-line step this many times the usual one starts a new paragraph. */
    const val PARAGRAPH_PITCH = 1.6f

    /** [A, new] A first-line indent, as a share of the page width. */
    const val INDENT = 0.02f

    /** [A, new] A line ending this share of the column short of its right edge may end a paragraph. */
    const val SHORT_LINE = 0.15f

    /** [A] §4.3: a page with more characters than this fails and is skipped (U08). */
    const val MAX_PAGE_CHARS = 200_000

    /** [A] §4.3: a page taking longer than this fails and is skipped (U08). */
    const val MAX_PAGE_MILLIS = 2_000L

    /** [A] F06: long sentences split at about this many estimated phonemes. */
    const val TARGET_PHONEMES = 100

    /** F06-AT06: no unit is longer than this (Kokoro's limit per run, §4.6; E5 settles it). */
    const val MAX_PHONEMES = 124

    /** [A, new] Phonemes per letter or digit, in tenths: English averages a little under one. */
    const val PHONEMES_PER_LETTER_TENTHS = 9

    /** [A, new] Neither side of a split may be shorter than this. */
    const val MIN_PART_PHONEMES = 20

    /** [A, new] A sentence shorter than this merges with its neighbour in the paragraph. */
    const val SHORT_UNIT_PHONEMES = 8

    /** [new] Anchor runs on one page merge across gaps this long (line breaks, trimmed spaces). */
    const val ANCHOR_MAX_GAP = 4
}

/**
 * The version of the text rules (A3, §4.7). Part of every segment key (§8.3) and of the
 * extraction cache key, so a bump re-extracts and re-renders. Bump it for any output change.
 */
// 2: minus signs and grouped numbers (10 Dec 2026); 3: other scripts' digits, sentence starts, all-caps
// hyphens, blank pages (13 Dec 2026)
const val PIPELINE_VERSION = 3
