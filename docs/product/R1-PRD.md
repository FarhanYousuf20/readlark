# R1 PRD

Dec 2, 2026

Draft written while the Phase 1 gate is open: v1 scope freezes only after the device spike and the survey.

## Summary

Audio Reader (working name; rename before launch) is a free, open-source Android app that turns PDFs and pasted text into a natural-sounding, offline audiobook for commuters and book listeners. It wins on reliability: playback never stops with the screen off, never breaks mid-word, and always resumes at the exact sentence. Sources: [Phase 1 Discovery](https://claude.ai/artifact/HDHpQr8h3JzL54ojMuSVx8), [Project Context](https://claude.ai/artifact/8cx3vc4eu6gF7TNvno3gY9), and the architecture document (`docs/ARCHITECTURE.md`).

## Problem and goals

Listeners have more text than audio for it, and today's apps are either robotic with ads or natural but $99–$348 a year and online; both camps lose users through lost position and background stops (D1, D3).

| ID | Goal | Target | Measured by |
| --- | --- | --- | --- |
| G1 | Playback never breaks mid-word | 0 mid-word breaks; ≤ 0.1 buffering pauses per listening hour on Live configurations | Soak tests; local diagnostics log |
| G2 | Fast start | First audio ≤ 1.5 s (p95) after tapping play on a cached or system-voice document; ≤ 3 taps from opening a PDF | Instrumented test; manual timing |
| G3 | Exact resume | Resumes in the same sentence in 100% of resume tests, including after process death | Automated tests |
| G4 | Reach (portfolio) | 500 GitHub stars and 5,000 installs within 90 days of launch | GitHub, Play Console, F-Droid |
| G5 | Quality | Play rating ≥ 4.5 with ≥ 50 ratings; user-perceived crash rate < 1.09% and ANR rate < 0.47% (Play's bad-behaviour thresholds, *from memory*) | Play Console Android vitals |
| G6 | Career return | ≥ 3 inbound job or freelance contacts within 90 days | Your inbox |

## Non-goals (v1)

- Cloud voices, accounts, sync, analytics SDKs or telemetry.
- Paid features, ads, trials.
- EPUB (unless the survey moves it in, see R2), web articles, OCR, non-English voices, voice cloning, audio export.
- Tablets and foldables get a working layout, not a tailored one.

## Personas and positioning

Primary: **Priya, daily commuter** on a mid-range phone. Secondary: Marcus (driver), Elena (night listener), Tom (Android developer evaluating the repo). Details in D4.

Positioning: **the free, offline, natural-voice reader that never loses your place or stops when the screen goes off.** Competitors: Speechify and ElevenReader (natural but paid and online), @Voice and ReadEra (free but robotic), Marmalade TTS (free voice engine, no reader).

## Functional requirements

P0 = v1 can't ship without it. P1 = v1 if time allows, else v1.1. P2 = later. *(A)* = an assumption to confirm.

| ID | Requirement | Priority | Acceptance criteria |
| --- | --- | --- | --- |
| FR-IMP-01 | Import a PDF from the system file picker | P0 | Picking a PDF ≤ 200 MB adds it to the library within 2 s plus copy time; the same file twice gives one entry |
| FR-IMP-02 | Import from "Share" and "Open with" | P0 | A PDF shared from WhatsApp or email still opens after a force-stop and a day's wait |
| FR-IMP-03 | Paste text as a new document | P0 | Up to 500,000 characters paste in ≤ 2 s and play like a PDF |
| FR-IMP-04 | Detect scanned (image-only) pages | P0 | A page with content but no text shows "This page is a scan, so it can't be read aloud yet" and playback skips it |
| FR-IMP-05 | Import EPUB | P1 (P0 if the survey says so) | A DRM-free EPUB plays in spine order with chapter titles |
| FR-LIB-01 | Library with title, progress and last-read time | P0 | Sorted by last read; title from PDF metadata, else the file name |
| FR-LIB-02 | Delete a document and its cached audio | P0 | Storage drops by the document's files within 5 s |
| FR-PLY-01 | Play, pause, skip ±30 s, next or previous paragraph | P0 | Each control responds in ≤ 200 ms |
| FR-PLY-02 | Background playback with the screen off | P0 | 60 minutes screen-off on the test matrix with 0 stops (spike E3) |
| FR-PLY-03 | Lock screen, notification, Bluetooth and car controls | P0 | Play/pause/next/previous work from a Bluetooth headset and Android Auto media controls; progress shows the chapter, not the sentence |
| FR-PLY-04 | Speed 0.5x–3.0x in 0.1 steps | P0 | Speed change heard within 0.5 s; slider shows each voice's live limit ("Kokoro: live up to 1.4x") |
| FR-PLY-05 | Never stutter: wait at sentence boundaries if generation falls behind | P0 | No audible break mid-word in the fake-synthesizer stall test; a "Preparing audio" state with an honest wait time appears instead |
| FR-VOC-01 | Works before any download with the system voice | P0 | First launch can play a PDF with no network |
| FR-VOC-02 | Download a neural voice (Kokoro, and Phonon if E1 needs it) | P0 | Resumable, SHA-256 verified, shows size and free space first; survives process death |
| FR-VOC-03 | Benchmark the phone and pick the best default voice that is Live at 1.0x | P0 | Benchmark ≤ 15 s total, runs once per model or app update |
| FR-VOC-04 | Gate neural voices on 32-bit or < 3 GB RAM phones *(A)* | P0 | Those phones never see the download; system voice is the default |
| FR-TXT-01 | Skip running headers, footers and page numbers | P0 | ≤ 1 audible error per 10 pages on 80% of a 30-file book corpus |
| FR-TXT-02 | Rejoin hyphenated words, expand common abbreviations and numbers, say "link" for URLs, drop citation markers | P0 | Golden tests pass byte-for-byte under en, tr, bn, ar phone locales |
| FR-HLT-01 | Highlight the current sentence on the original PDF page | P0 | Highlight changes within one frame (≤ 16 ms) of the audio boundary, including over Bluetooth |
| FR-HLT-02 | Word highlighting where the engine gives real timings | P1 | On by default only for engines that pass E7 |
| FR-RDR-01 | Reflow mode: clean, resizable text view | P0 | Same text as spoken; font size 14–32 sp |
| FR-RDR-02 | Tap a sentence to start reading there | P0 | First audio ≤ 1.5 s (p95) on a cached segment, ≤ one sentence of synthesis time otherwise |
| FR-SLP-01 | Sleep timer: 15/30/45/60 min and end of chapter | P0 | Stops at a sentence end with a 2 s fade *(A)*; position saved |
| FR-RES-01 | Resume at the exact sentence | P0 | After pause, process death or reboot, resumes in the same sentence; after a text-rules update, within one sentence |
| FR-RES-02 | Resume from system media controls after the app was killed | P1 | Last document resumes from the media notification or a Bluetooth play press, user-initiated only |
| FR-SET-01 | Light and dark theme, follow system by default | P0 | Every screen passes WCAG AA contrast in both |
| FR-DIA-01 | Local diagnostics log and "Share diagnostics" | P0 | Log ≤ 5 MB, ≤ 7 days; nothing leaves the phone unless the user shares it |
| FR-ABT-01 | About screen: licences, source link, donation link | P0 | Lists all open-source licences, including model licences |
| FR-CHP-01 | Chapters from the PDF outline, else 10-page parts | P1 | Chapter list jumps to the right sentence |
| FR-PRN-01 | Pronunciation fixes (user dictionary) | P2 | A replaced word is spoken as entered |

## Free vs paid

Everything is free, with no ads and no paid tier (D6). The only money touchpoint is a donation link in About, plus at most one dismissible card after 10 hours of listening.

## Non-functional requirements

Budgets marked *(A)* are first targets; the spike and the first builds confirm them.

| ID | Area | Requirement |
| --- | --- | --- |
| NFR-PERF-01 | Cold start | Library visible ≤ 1.0 s on a Pixel 6a-class phone, ≤ 2.0 s on a \~$200 phone *(A)* |
| NFR-PERF-02 | Smoothness | < 1% of frames over 16 ms while scrolling the PDF and during highlighting *(A)* |
| NFR-PERF-03 | Time to first audio | ≤ 1.5 s p95 for cached or system-voice documents; ≤ one sentence of synthesis otherwise |
| NFR-PERF-04 | Large files | 800-page PDF gives first audio ≤ 2 s on a mid-range phone (extract the current page + 3 first) |
| NFR-SIZE-01 | APK size | ≤ 30 MB per ABI download from Play *(A)*; models never inside the APK |
| NFR-SIZE-02 | Storage | Segment cache ≤ 300 MB LRU, working set < 9 MB; checks free space before every write and download |
| NFR-MEM-01 | Memory | Kokoro only where RAM allows (GPU build \~0.35–0.5 GB peak, CPU build \~0.7–0.95 GB per the [model card](https://huggingface.co/litert-community/Kokoro-82M)); never on < 6 GB for the CPU build |
| NFR-BAT-01 | Battery | Publish mAh per listening hour per voice from E1; target ≤ 8% battery per hour on a mid-range phone with the default voice *(A)* |
| NFR-OFF-01 | Offline | Everything works offline after the optional voice download |
| NFR-SDK-01 | Platform | minSdk 28, targetSdk 36, arm64-v8a for neural voices, 16 KB page support before 1 Feb 2027 |
| NFR-A11Y-01 | Accessibility | WCAG 2.2 AA: 4.5:1 text contrast, 48 dp targets, TalkBack labels and order, 200% font scale, reduced motion; the highlighted sentence is not a live region |
| NFR-L10N-01 | Localisation | English UI and voice in v1; every string in resources; text pipeline locale-independent (Locale.ROOT) |
| NFR-SEC-01 | Security | Network only for model downloads from pinned hosts; models verified by SHA-256; no secrets in the app; PDFs parsed in a sandboxed process |
| NFR-PRV-01 | Privacy | No data collected or shared (Play Data safety: none); diagnostics shared only by the user |
| NFR-REL-01 | Reliability | A TTS crash never interrupts buffered audio; no essential file in cacheDir; backups include only the database and preferences |

## Safety and tone rules

- Plain, calm and honest. Say what is happening and what happens next: "Preparing audio, about 12 seconds", never "Oops!".
- Never overstate: show each voice's real speed limit on this phone; never say "unlimited" or "instant".
- Never guilt the user: no donation nags, no streaks, no badges.
- Never read aloud or log anything the user didn't open. Document text and titles never appear in the diagnostics log.
- Permission asks come with the reason first, and only when needed (notifications at first play on Android 13+).

## Analytics events

There is no analytics SDK and no telemetry. The events below are written only to the local diagnostics log and leave the phone only when the user taps "Share diagnostics". R4 explains how to measure the product without them.

| Event | When | Properties | PII check |
| --- | --- | --- | --- |
| `playback_stall` | Player enters buffering mid-document | duration, voice, speed, R, thermal status | None: no text or title |
| `engine_fallback` | The engine ladder steps down | from, to, reason | None |
| `benchmark_result` | Voice benchmark finishes | voice, R per band, device model, RAM | Device model only |
| `model_download` | Download ends | voice, bytes, result, duration | None |
| `first_audio` | Play to first sound | ms, cache hit | None |

## Dependencies

| Dependency | Status | Risk |
| --- | --- | --- |
| MediaPipe `tasks-audio` (TTS) | New, Nov 2026; arm64 only | API changes; unverified timestamps |
| Kokoro-82M / Phonon model files | Apache-2.0, hosted on Hugging Face; mirror on GitHub releases | File renames; mirror needed |
| AndroidX PDF | 1.0.0-beta01 | API changes before stable |
| Media3 (ExoPlayer, MediaSessionService) | Stable; `ForwardingSimpleBasePlayer` is `@UnstableApi` | Pin the version |
| Hilt, Room, DataStore, Compose | Stable | Low |
| Google Play, F-Droid | Store review | 12 testers × 14 days closed test |

## Risks

| Risk | Likelihood | Impact | Response |
| --- | --- | --- | --- |
| Neural voice too slow on mid-range phones | Medium | High | Spike E1; capability tiers; Phonon or system voice default |
| OEM or Android 17 kills playback | Medium | High | Media3 service, placeholders; spike E3 |
| Book listeners need EPUB | Medium | Medium | Survey; FR-IMP-05 ready as P1 |
| Reflow quality poor on real books | Medium | High | Golden corpus; PdfBox fallback (E8) |
| Scope creep past 240 h | High | Medium | R2 freeze; v1.1 parking lot |

## Release criteria (v1)

- [ ] All P0 requirements pass their acceptance criteria.
- [ ] Architecture invariants I1–I13 have passing tests.
- [ ] 60-minute screen-off soak at 1.0x and at the voice's live limit: 0 mid-word breaks on 3 test phones.
- [ ] Accessibility review (U5) passed.
- [ ] Closed test: 12+ testers for 14 days, no P0 bug open.
- [ ] README with demo GIF, architecture diagram, per-voice speed and battery numbers.

## Open questions

1. Final app name (L1 name check).
2. EPUB in v1? Decided by the survey at the R2 gate.
3. Is Phonon needed in v1? Decided by E1.
4. Does the 1.5x render band move into v1? Decided by E1.
5. Neural voice RAM gate threshold (3 GB is an assumption).
