# F06 Text cleanup for listening

**Purpose:** the voice reads the book, not the page furniture: no headers, footers, page numbers, broken words or citation noise. **PRD:** FR-TXT-01, FR-TXT-02. **Architecture:** §4.1–4.7, I10, I12. **Screens:** none directly; visible in RD2 reflow and in what is heard. This is a pure-JVM `:text` module spec.

## States

| State | Meaning |
| --- | --- |
| Not extracted | Page queued |
| Extracted | Text and geometry stored in extract.db |
| Segmented | SpeechUnits with anchors stored |
| Failed | Over budget or parser died; page skipped (I11) |
| No text | Scan page (F01) |

## Rules

| Step | Rule |
| --- | --- |
| 1 Extract | Via `PdfTextSource` (androidx.pdf, PdfBox-Android fallback); per-line bounding boxes required \[A, E8\] |
| 2 Normalize | Unicode NFKC right after extraction; other scripts' digits (٣, ३, ３) become 0 to 9, so they are read as numbers (owner, 12 Dec 2026) |
| 3 Headers and footers | A line in the top or bottom 8% of the page that repeats on at least 60% of pages (digits removed before comparing) is dropped \[A\] |
| 3 Page numbers | Lines matching a page-number pattern (digits, roman numerals, "Page n", "n of m") in the top or bottom 8% are dropped |
| 3 Columns | Lines clustered by x-position; read column by column, left to right |
| 3 Footnotes | Smaller font near the page bottom moved to the end of the page; setting "Read footnotes" (default on) \[A, needs font size from E8\] |
| 4 Dehyphenate | Join "infor-" + "mation" only if the joined word is in the bundled list of about 50,000 words; else keep the hyphen. All-caps words join the same way ("INTER-" + "NATIONAL"); a page with nothing to read ends the paragraph before it (owner, 13 Dec 2026) |
| 5 Speech normalize | URLs become "link"; citation markers like \[12\] and (Smith, 2020) removed; numbers, dates, units and common abbreviations expanded by our code. A minus sign stays with its number before a currency, percent or unit ("-10°C" is "minus ten degrees Celsius"), and comma-grouped numbers read whole in percents, ordinals, ranges, units and decimals ("1,000%" is "one thousand percent") (owner, 10 Dec 2026; PIPELINE_VERSION 2) |
| 6 Sentences | Segment, then re-merge breaks after protected abbreviations (Fig., Dr., U.S., e.g., i.e., etc.). A sentence may start after any opening quotes or brackets, or with $, £, €, or a minus sign before a digit (owner, 13 Dec 2026) |
| 7 Long sentences | Split at about 100 estimated phonemes at a clause boundary; merge very short sentences with a neighbour |
| Anchors | Every SpeechUnit keeps (page, charStart, charEnd) into the extracted page text |
| Pauses | `pauseAfter` SENTENCE or PARAGRAPH, inserted by our code; model trailing silence trimmed |
| Determinism | All case, number and format calls use `Locale.ROOT`; detekt rule bans default-locale APIs (I10) |
| Versioning | Any change to output bumps `pipelineVersion`; golden snapshots updated in the same commit |
| Pasted text | Skips steps 1 and 3; docSha = SHA-256 of the NFKC UTF-8 bytes |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Two-column paper with full-width title | Title read first, then column 1, then column 2 |
| Slides (one line per page) | Header rule needs 60% repetition, so slide titles that differ are kept |
| Table of contents pages | Read as text in v1 (no special case) |
| Right-to-left or CJK text | Out of scope (English only); read as extracted, no crash |
| Ligatures and smart quotes | NFKC handles ligatures; quotes normalized to ASCII for the engine |
| Very long page (200,000+ characters) | Over budget: failed, skipped, logged |
| Process death mid-extraction | Resumes by page; output identical (deterministic) |
| Default locale Turkish, Bengali, Arabic | Byte-identical output (I10) |

## Copy

Setting: "Read footnotes" with helper "Footnotes are read at the end of each page." Scan notice in F01.

## Events

`import_result` carries has\_text\_ratio; no text content is ever logged.

## Acceptance tests

1. **F06-AT01** Golden corpus of about 50 PDFs: spoken text and anchors match snapshots byte for byte.
2. **F06-AT02** Golden tests pass with default locale `tr`, `bn` and `ar` (I10).
3. **F06-AT03** On a 30-book corpus, at most 1 audible header, footer or page-number error per 10 pages on 80% of books (FR-TXT-01).
4. **F06-AT04** "infor-" + "mation" joins; "self-" + "aware" keeps the hyphen (not in list as one word).
5. **F06-AT05** "See https://example.com \[12\]." is spoken as "See link."
6. **F06-AT06** No SpeechUnit is longer than 124 estimated phonemes.
7. **F06-AT07** Changing any segment-key input changes the key; changing anything else does not (I12 property test).
8. **F06-AT08** A malformed page fails alone; the rest of the book extracts and playback continues (I11).
