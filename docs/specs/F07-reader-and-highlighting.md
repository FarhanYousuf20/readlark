# F07 Reader and sentence highlighting

**Purpose:** follow along on the real PDF page or in a clean text view, and tap any sentence to hear it from there. **PRD:** FR-HLT-01, FR-RDR-01, FR-RDR-02, FR-HLT-02 (P1: word highlight, only after E7), NFR-PERF-02. **Architecture:** §4 SpeechUnit anchors, §10 highlighting, §17, I4, I11. **Screens:** RD1 (playing, preparing, scan page, page error), RD2 (reflow, text size), U3 steps 4 to 9.

## States

| State | Page view (RD1) | Text view (RD2) |
| --- | --- | --- |
| Opening | Page skeleton at the saved page; player card shows the saved sentence, paused | Text at the saved paragraph, paused |
| Paused | Saved sentence highlighted, no auto-scroll | Same |
| Playing | Current sentence highlighted; page follows the sentence | Same, with a 2 dp `highlight-edge` underline |
| Preparing | Highlight stays on the sentence that will play next; F04 status line | Same |
| Scan page inside a readable book | Page shown, banner "This page is a scan, so it can't be read aloud yet. Playback skips to page {n}." | Page skipped with a one-line divider "Page {n} is a scan" |
| Page render failed | Inline message on the page area with Try again; audio goes on (I11) | Not affected |
| Scan-only book | Page shown, E-IMP-04 banner, Play disabled with the reason | Empty state: E-IMP-04 copy |

## Rules

| Rule | Value |
| --- | --- |
| Highlight source | The current unit comes from the current item and `player.currentPosition`, read once per frame with `withFrameNanos`. Never a separate timer (§10) |
| Highlight timing | Changes within one frame (≤16 ms) of the audio boundary, including over Bluetooth (FR-HLT-01) |
| Highlight look | Page view: `page-highlight` fill drawn as an overlay from the unit's anchors mapped to androidx.pdf selection rectangles. Text view: `highlight` fill plus 2 dp `highlight-edge` underline. 120 ms crossfade; instant with animations off |
| Word highlight | Off in v1 unless E7 confirms real timestamps for the active engine; then a second, lighter fill on the current word (FR-HLT-02) |
| Auto-scroll | Only when the next sentence would leave the visible area; scrolls so the sentence sits in the top third. Any user scroll pauses auto-scroll for 5 s, and a "Back to the sentence" chip appears until tapped or the 5 s pass |
| Tap a sentence | Starts playback at that sentence's first character within 1.5 s p95 on a cached segment, else after one sentence of synthesis (FR-RDR-02). Tapping while paused starts playing: this is a user command, so I5 holds |
| Long-press | Selects the paragraph and offers "Read from here" and "Copy". Copy is the only way text leaves the Reader |
| View switch | Page and Text toggle in the app bar; keeps the same sentence on screen; remembered per book (library.db `Document.readingMode`, A3) |
| Text view font | 14 to 32 sp in 2 sp steps, default 18 sp, one setting for the whole app; multiplied by the system font scale (FR-RDR-01) |
| Text view content | Exactly the speech units that are spoken (F06 output): same text, same order, headers, footers and page numbers removed |
| Zoom | Page view pinch 1x to 4x; double-tap toggles 1x and 2x; the highlight overlay scales with the page |
| Dark theme | The PDF page is never re-coloured; it shows as dimmed paper (#E9E3D7) with `page-highlight` dark (#F7B9A9) |
| Performance | Less than 1% of frames over 16 ms while scrolling and highlighting (NFR-PERF-02); pages render off the main thread, 2 pages ahead and 1 behind |
| TalkBack | The highlighted sentence is not a live region (§17). Text view is navigable by paragraph; each paragraph has a custom action "Read from here" |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Sentence spans two pages | Both parts highlighted; auto-scroll keeps the first part on screen until it has been spoken |
| Multi-column page | Highlight follows the anchors, so it jumps columns correctly; reading order comes from F06 |
| Tap on a header, footer or page number (removed text) | Nothing plays; the tap starts the nearest following sentence |
| Tap on a figure or blank area | Nothing happens |
| Rotation while playing | Audio unaffected; the highlighted sentence stays on screen |
| Very long sentence (over 3 screen lines in text view) | Auto-scroll keeps the current line visible as it plays |
| Seek far ahead with the scrubber | View jumps to the new sentence; F04 preparing state if not synthesized |
| Out of memory while rendering a page | Page error state; render cache dropped; audio continues (I11) |
| pipelineVersion changed | Text view re-segments; the saved position snaps to the nearest unit (F03) |
| 200% font in text view | Text wraps; the player card stays at the bottom and never covers the highlighted sentence |

## Copy

- Back chip: "Back to the sentence"
- Scan page banner: "This page is a scan, so it can't be read aloud yet. Playback skips to page {n}."
- Page error: "This page couldn't be shown. The audio is not affected." Button: "Try again"
- Content descriptions: "Page view", "Text view", "Back to library", "Text size"

## Events

`first_audio` (also after tap-to-read, with `source = tap`), `error_shown`. No event carries the sentence or page text.

## Acceptance tests

1. **F07-AT01** With a 60 fps capture over Bluetooth A2DP, the highlight changes within one frame of the audio boundary for 95% of 200 sentence changes, and is never more than 50 ms off (FR-HLT-01).
2. **F07-AT02** Tap a sentence on a cached segment: first audio within 1.5 s p95 over 50 taps; uncached: within one sentence of synthesis time (FR-RDR-02).
3. **F07-AT03** Text view shows exactly the speech units: golden test compares the rendered text with the spoken unit list for the 20-PDF corpus.
4. **F07-AT04** Scroll away while playing: no auto-scroll for 5 s, chip shown; tap the chip: view returns to the sentence.
5. **F07-AT05** Switch Page and Text view while playing: same sentence on screen, audio uninterrupted.
6. **F07-AT06** Text size 14 and 32 sp, system font 200%: no clipped text, player card never covers the highlight.
7. **F07-AT07** Macrobenchmark: page scroll and highlighting for 2 minutes, under 1% janky frames on the mid-range test phone (NFR-PERF-02).
8. **F07-AT08** Force a page render failure: inline error shows, audio keeps playing, Try again recovers (I11).
9. **F07-AT09** TalkBack on during playback: the highlighted sentence is never announced; "Read from here" custom action starts playback at that paragraph.
10. **F07-AT10** Dark theme: the PDF page is not inverted; the highlight is visible against the dimmed page (contrast of highlight fill to page ≥ 1.3:1 checked in the screenshot test).
11. **F07-AT11** Fold and unfold a foldable (E-fold emulator) and rotate a phone while playing, in Page and Text view: the same sentence stays on screen, audio is uninterrupted, and an open sheet stays open (shared rules: rotation and resize).
