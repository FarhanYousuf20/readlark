# Phase 3 gate check

Gate: **every P0 feature has a technical home.** Checked 2026-12-02 against the R1 P0 list and the R2 Must bucket. Result: **passed**, with the open items below carried into Phase 4 and 5.

## P0 features and where they live

| P0 requirement | Module(s) | Data | Contract or error codes | Architecture section |
| --- | --- | --- | --- | --- |
| FR-IMP-01/02 Import from picker, share, open with | `:app`, `:text` (PdfTextSource) | library.db Document; SAF persisted grant | E-IMP-01, -02, -03, -05 | §4, §13 |
| FR-IMP-03 Paste text | `:app`, `:text` | library.db Document (source = paste), extract.db | E-SYS-01 | §4 |
| FR-IMP-04 Scan detection | `:text` | extract.db ExtractedPage.hasText | E-IMP-04 | §4.1 |
| FR-LIB-01/02 Library, delete with cache | `:app`, `:segments` | library.db, segindex.db | A6 §4 deletion | §8.4 |
| FR-PLY-01..03 Controls, screen off, lock screen, Bluetooth, car | `:playback` (SessionPlayer, MediaSessionService) | ReadingPosition | E-PLY-02 | §7, §9 |
| FR-PLY-04 Speed with live limits | `:playback`, `:models` (EngineCapabilityRepo) | segindex.db EngineCapability | E-PLY-01 | §6, §11.3 |
| FR-PLY-05 Never stutter | `:playback`, `:segments` scheduler | segment store | E-PLY-01 | §5, §7 |
| FR-VOC-01 System voice first | `:tts-system` | none | E-TTS-03 | §11.1 |
| FR-VOC-02 Download neural voice | `:models` (ModelSource), `:tts-mediapipe` | segindex.db InstalledModel | E-DL-01..05 | §14, A4 §1–2 |
| FR-VOC-03 Benchmark and default | `:models` | EngineCapability | none | §11.3 |
| FR-VOC-04 32-bit and RAM gate | `:models` | none | E-DL-05 | §11.2, §11.6 |
| FR-TXT-01/02 Header, footer, text cleanup | `:text` (pure JVM) | extract.db SpeechUnit | none | §4, golden tests §4.7 |
| FR-HLT-01 Sentence highlight | `:app` reader, `:playback` position events | SpeechUnit anchors | none | §10 |
| FR-RDR-01/02 Reflow, tap to read | `:app` | extract.db | none | §10 |
| FR-SLP-01 Sleep timer | `:playback` | DataStore (last choice) | none | §9 sleep timer |
| FR-RES-01 Exact resume | `:playback` | library.db ReadingPosition | E-SYS-01 | §9 resume |
| FR-SET-01 Light and dark theme | `:app` (Theme.kt from U5 tokens) | DataStore | none | §17 |
| FR-DIA-01 Diagnostics | `:diagnostics` | ring log file | AT-05 | §16 |
| FR-ABT-01 About, licences, donation link | `:app` | none | none | §2 |

No P0 feature is without a module, a data home and a test hook.

## Unfinished, carried forward

- Two settings found during A5 and A6 need screens in U4: **Hide title on lock screen** (T-09) and **Exclude library from backup** (T-08).
- Weekly mirror health job and Gradle dependency verification go into the B3 plan (A5 AT-09, A8).
- Error catalogue (A4 §4) becomes the B1 overview tab.

## Decisions that would be expensive to change later

These have working defaults, so they do not block the documents. Each is due before the first commit, which is after the spike.

| Decision | Default in force | Why it is expensive later |
| --- | --- | --- |
| Final app name | Working name "Audio Reader"; package name kept neutral | Package id and store listing are permanent on Play |
| minSdk | 28 | Raising it later drops users; lowering it needs a different PDF library |
| GPL-3.0-only or -or-later | -or-later | Relicensing needs every contributor's consent |
| One signing key for all channels | Yes | Users can't update across channels if keys differ |
| EPUB in v1 | No, unless the survey says 40% or more | Changes the text pipeline and the reader UI |
