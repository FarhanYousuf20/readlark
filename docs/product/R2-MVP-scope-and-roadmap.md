# R2 MVP scope and roadmap

The MVP is the smallest app that proves the core value (an hour of screen-off listening to a PDF with a natural voice, resumed exactly) and tests the riskiest assumption (a neural voice keeps up on a mid-range phone). It fits about 240 hours: 12 weeks at 20 hours a week, plus a 14-day closed test. **Draft: freezes at the R2 gate after the spike and the survey.**

## MoSCoW

| Bucket | Requirements | Why |
| --- | --- | --- |
| **Must** | All P0 in R1: import (picker, share, paste, scan detection), library, playback with screen off, media controls, speed with live limits, never-stutter waiting, system voice first, voice download and benchmark, 32-bit/RAM gate, header/footer cleanup, sentence highlight on page, reflow with tap-to-read, sleep timer, exact resume, dark theme, diagnostics, About | Each one is either the core job (D4 jobs 1–6) or a top quit reason in D3 |
| **Should** | FR-HLT-02 word highlighting, FR-CHP-01 chapters, FR-RES-02 media resumption after kill | Improve long sessions but the core job works without them |
| **Could** | FR-PRN-01 pronunciation fixes; 1.5x render band | Polish; the band depends on E1 |
| **Won't (v1)** | EPUB\*, web articles, OCR, other languages, ML Kit GenAI TTS, audio export, voice cloning, separate `:synth` process, tablet-specific layout | See below |

\*EPUB moves to Must if 40%+ of surveyed listeners say it's their main format.

## What was cut, why, and when it returns

| Cut | Why | Returns |
| --- | --- | --- |
| Word highlighting (if not ready) | Depends on E7 timestamps | v1.1 |
| Chapters from outline | Nice for books, not needed to listen | v1.1 |
| Media resumption after kill | Edge case; in-app resume covers most | v1.1 |
| 1.5x render band | Only worth it if E1 shows cheaper fast speech | v1.1 (v1 if E1 says so) |
| `:synth` process | Crash isolation; CPU fallback on Mali covers v1 | v1.1 (v1 if E2 shows Mali crashes) |
| Pronunciation fixes | Low frequency | v1.1 |
| F04 "faster voice" offer (PL6, third long wait in 10 minutes) | With wait-once a slow voice waits about every 5 minutes, so it would show often; revisit with the speed work (owner, 13 Dec 2026) | v1.1 |
| Faster natural voice (owner, 13 Dec 2026) | Measure first, silently, on the R-budget phone: other `targetBucket` values (16, 32, 128); where each sentence's time goes (phonemes, model, file); Kokoro on the CPU alone and while the GPU copy runs. Then: overlap the non-model work with the next sentence, longer calls for runs of short sentences, and, if the CPU copy sounds the same and is fast enough, two workers at once (GPU and CPU) for R above 1.0 | v1.1 |
| EPUB | Not proven needed yet | v2, or v1 per survey |
| Web articles | Different extraction problem | v2 |
| OCR for scans | ML Kit adds size and complexity | v2 |
| Other languages | Pipeline is English-tuned | v2 |
| ML Kit GenAI TTS | Closed-source, Play-only, coverage unknown | v2, or v1.1 if E11 is strong |
| Audio export | Copyright and scope | Not planned |
| Voice cloning | Off-mission, misuse risk | Not planned |

## Roadmap

&#91;embedded content: roadmap · 5 phases, 3 gates, weeks counted from the start of the spike\]

Weeks count from the day the spike starts; calendar dates get set at the scope freeze. v1.1 adds no new user features, only reliability and polish behind interfaces v1 already defines.
