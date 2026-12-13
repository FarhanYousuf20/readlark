# Audio Reader: Architecture

> Status: **Draft 1 (2026-12-02).** Pre-implementation. This document consolidates the design from eight review rounds plus two loophole passes. The architecture is settled. The **defaults** (which voice, which speed bands, GPU or CPU) are not: they are decided by the on-device experiments in [§19](#19-on-device-experiments-that-decide-the-defaults). Update this file as results come in.
>
> Intended location: `docs/ARCHITECTURE.md`. "Audio Reader" is a working title: it collides with existing store apps, so expect a rename before the repo goes public.

## How to read the claim markers

Many facts below come from vendor documentation that is weeks old, from a review agent's reading of that documentation, or from reasoning. Each non-obvious claim carries one marker:

| Marker | Meaning |
|---|---|
| **[doc]** | Cited from official Android, Media3, MediaPipe or Play documentation during the design review. Not re-checked for this draft. Re-check against the pinned library version before relying on it. |
| **[unverified]** | Plausible, but nobody has confirmed it in docs or on a device. Each one maps to an experiment in §19 or an item in §20. |
| **[assumption]** | A number or rule we chose. Tunable. Expect it to change after the experiments. |
| **[new]** | Added while writing this document; was not in the review rounds. Review these first. |
| **[src 12-02]** | From a source check on 2026-12-02 (Hugging Face model card for litert-community/Kokoro-82M, Google Developers Blog of 2026-11-10). It changes an earlier assumption. Still confirm on a device. |

Unmarked statements are design decisions or standard Android behavior.

---

## Contents

1. [Goals, non-goals and scope](#1-goals-non-goals-and-scope)
2. [Licensing](#2-licensing)
3. [Processes and Gradle modules](#3-processes-and-gradle-modules)
4. [Text pipeline](#4-text-pipeline)
5. [Synthesis and the scheduler](#5-synthesis-and-the-scheduler)
6. [Speed handling](#6-speed-handling)
7. [Waiting-placeholder playlist](#7-waiting-placeholder-playlist)
8. [Segment store](#8-segment-store)
9. [SessionPlayer: the book-level timeline](#9-sessionplayer-the-book-level-timeline)
10. [Highlighting](#10-highlighting)
11. [Engine ladder and capability tiers](#11-engine-ladder-and-capability-tiers)
12. [Thermal and battery handling](#12-thermal-and-battery-handling)
13. [Storage and backup rules](#13-storage-and-backup-rules)
14. [Model download](#14-model-download)
15. [Release channels](#15-release-channels)
16. [Diagnostics](#16-diagnostics)
17. [Accessibility and UI baseline](#17-accessibility-and-ui-baseline)
18. [Invariants and their tests](#18-invariants-and-their-tests)
19. [On-device experiments that decide the defaults](#19-on-device-experiments-that-decide-the-defaults)
20. [Open questions and risks](#20-open-questions-and-risks)
21. [Glossary](#21-glossary)

---

## 1. Goals, non-goals and scope

### Product goal

A native Kotlin/Compose Android app that reads PDFs and pasted text aloud with an on-device neural voice, highlights the sentence being read on the original PDF page or in a clean reflow view, and never stutters, including at 2x speed with the screen off.

### Primary user

Commuters and book listeners: long background sessions with the screen off, often over Bluetooth. Resume, the sleep timer and screen-off stability therefore weigh most when trade-offs come up (§7, §9, §12).

### Differentiation

The voice alone won't set the app apart: Marmalade TTS (F-Droid, GPLv3, Nov 2026) is a system TTS engine that bundles Kokoro and PocketTTS, so any reader app can use those voices through it [src 12-02]. The lead is reliability (no stalls, screen-off stability), exact resume and clean PDF reading with on-page highlighting. A side effect: on phones with Marmalade installed, our system-voice path already gets a neural voice.

### Engineering goals, in priority order

1. **Audio never breaks mid-word.** If generation cannot keep up, the app waits at a sentence boundary with an honest message. It never stutters, clicks or plays a half-written file.
2. **Playback survives the platform.** Screen off, Doze, background restrictions, process death, a native crash in the TTS runtime, a full disk and thermal throttling each have a defined behavior.
3. **Honest capability.** The app measures what the phone can do and only offers speeds it can sustain. It never promises "live" 2x on a phone that can't do it.
4. **Works before any download.** The system TTS voice is a first-class path, not an error screen. On 32-bit and low-RAM phones it is the product.
5. **A codebase other developers want to read.** Hilt, version catalogs, convention plugins, small modules with clear interfaces, and tests that enforce the invariants in §18.

### Non-goals

- Cloud TTS, accounts, sync, analytics or telemetry. Nothing leaves the phone unless the user shares it (§16).
- Monetization. The project pays off indirectly through credibility, not revenue.
- Voice cloning, EPUB, web articles, OCR and non-English voices in v1.

### Scope

| Release | Product scope | Engineering scope |
|---|---|---|
| **v1** | PDF and pasted text. English only. Kokoro plus the system voice (Phonon if experiment E1 says budget phones need it, see §11). Sentence highlighting on the original page and in reflow mode. Background playback, lock-screen and Bluetooth controls, speed control, sleep timer, resume where you left off. Light theme default, dark theme included. | Waiting-placeholder playlist (§7). Atomic segment writes and pinning (§8). 64-bit and RAM gate with a strong system-voice path (§11). Chapter-level `SessionPlayer` (§9). Text normalization (§4). Capability tiers per voice and speed (§11). Diagnostics log (§16). Crash-marker engine fallback (§11). Single render band at 1.0x (§6). |
| **v1.1** | No new user features. | Synthesis moves to a separate `:synth` process (§3). Second render band at 1.5x (§6). Phoneme-based fragment polish (§4.6). |
| **v2** | EPUB (may move into v1, decided by a user survey at the product gate), web articles, offline OCR for scanned PDFs (ML Kit), more languages. Possibly ML Kit GenAI TTS as a fourth engine (§11.1, E11), earlier if E11 is strong. | Revisit ICU4J for multilingual segmentation (§4.5). |

Every v1.1 item sits behind an interface defined in v1 (`Synthesizer`, `SynthHost`, `SegmentStore`, `RenderBandPolicy`), so deferring it costs no rework.

Two v1.1 items may need to move into v1, depending on experiments:

- **The 1.5x band**, if E1 shows Kokoro's cost scales with output length. With a single 1.0x band, live 2x needs a generation rate of at least 2x real time after throttling, which only flagships are likely to reach [unverified]. See §6.
- **The `:synth` process**, if E2 shows the GPU delegate crashing on Mali. The cheaper alternative is to default Mali devices to CPU in v1.

---

## 2. Licensing

| Part | License | Why |
|---|---|---|
| The app (all modules not listed below) | **GPLv3** | Forks must stay open source, which discourages ad-stuffed re-uploads on Play. |
| `:tts-api`, `:tts-mediapipe`, `:tts-system` | **Apache-2.0** | A reusable Android TTS wrapper is useful to other developers on its own. Apache-2.0 code can be used inside a GPLv3 app; the reverse is not allowed. |
| Model files (Kokoro-82M, Phonon) | Apache-2.0 [doc] | Not bundled in the APK. Downloaded at first run (§14). |

Rules:

- **Dependency direction is enforced.** Apache-2.0 modules must never depend on a GPLv3 module. A Gradle check in `build-logic` (`checkLicenceBoundary`, reading `gradle/module-licences.properties`) fails the build if they do. Shared helpers they need (WAV writer, resampler) live inside `:tts-api`.
- Each Apache module has its own `LICENSE` file and SPDX headers (`SPDX-License-Identifier: Apache-2.0`). GPL modules use `GPL-3.0-or-later` or `GPL-3.0-only`; pick one before the first commit [assumption: `-or-later`].
- Contributions use the DCO (`Signed-off-by`), so contributions to each module are under that module's license.
- **[new] Play flavor and proprietary libraries.** The Play flavor links Play Asset Delivery's client library, which is not open source. As the copyright holder you can add a GPLv3 section 7 additional permission that allows linking Google Play client libraries. Decide this before accepting outside contributions, because every contributor's code would need to be covered. This is not legal advice; check with someone who knows GPL exceptions. **Decided (owner, 7 Dec 2026):** the permission is added, in `LICENSE-EXCEPTION.md`; only the `play` flavor links the libraries, and `checkFossHasNoPlay` fails the build if Play or Play services code reaches `foss`.

---

## 3. Processes and Gradle modules

### Processes

```
v1                                         v1.1
┌───────────────────────────────────┐      ┌─────────────────────────────┐   AIDL   ┌──────────────────────┐
│ main                              │      │ main                        │◄────────►│ :synth               │
│  Compose UI                       │      │  Compose UI                 │          │  SynthService        │
│  PlaybackService (mediaPlayback   │      │  PlaybackService (FGS)      │          │  actor + 1 Synthesizer│
│    foreground service)            │      │  ExoPlayer + SessionPlayer  │          │  writes WAV files    │
│  ExoPlayer + SessionPlayer        │      │  Scheduler, SegmentIndex    │          │  crash-isolated      │
│  Scheduler, SegmentIndex          │      └─────────────────────────────┘          └──────────────────────┘
│  SynthHost (in-process actor)     │
└───────────────────────────────────┘
  + androidx.pdf sandboxed service process (owned by the library, both versions)
  + :pdf isolated service process: PdfBox text on phones without platform text support (P4-03b)
```

- **v1** runs synthesis on a dedicated thread inside the main process, through `InProcessSynthHost`.
- **v1.1** moves it to `:synth` through `RemoteSynthHost` (AIDL). Both implement `SynthHost`, so the scheduler and playback code don't change.
- Only two app processes. A third process for the UI was considered and rejected: it adds AIDL and Hilt complexity for one developer without isolating any real crash risk.
- PDF parsing runs in androidx.pdf's sandboxed service through `SandboxedPdfLoader` [doc], not in our process. Confirm in the merged manifest that the service has its own `android:process` [unverified].

**Multi-process notes [new]:**

- `Application.onCreate()` runs in every process. Check the process name and build only the minimal Hilt graph in `:synth` (no Room, no Media3, no UI).
- `:synth` must be bound from `PlaybackService` with flags that keep it at the service's importance (`BIND_AUTO_CREATE`, plus `BIND_IMPORTANT` or equivalent), so the cached-app freezer and the low-memory killer treat it like the foreground service. Verify with `adb shell dumpsys activity processes` while the screen is off (E10).

### Gradle modules

```mermaid
graph TD
  app[":app<br/>UI, PDF view, reflow, highlighting"] --> playback
  app --> text
  app --> models
  app --> diagnostics
  playback[":playback<br/>Scheduler, AwaitingSegmentDataSource,<br/>ExoPlayer setup, SessionPlayer, Timeline"] --> segments
  playback --> ttsapi
  playback --> text
  synth[":synth-service (v1.1)<br/>AIDL, actor, epochs, watchdog"] --> ttsapi
  synth --> segments
  segments[":segments<br/>SegmentIndex, atomic commit,<br/>pinning, content keys"] --> ttsapi
  ttsmp[":tts-mediapipe (Apache-2.0)<br/>Kokoro, Phonon; arm64 only"] --> ttsapi
  ttssys[":tts-system (Apache-2.0)<br/>Android TextToSpeech to WAV"] --> ttsapi
  ttsapi[":tts-api (Apache-2.0)<br/>Synthesizer, EngineRegistry,<br/>tiers, WAV writer, resampler"]
  models[":models<br/>ModelSource, SHA pinning, mirrors"]
  diagnostics[":diagnostics<br/>ring log, share"]
  text[":text (pure Kotlin/JVM)<br/>extract→clean→normalize→segment"]
```

| Module | Type | Owns |
|---|---|---|
| `:text` | Pure Kotlin/JVM, no Android dependencies | Layout cleanup, dehyphenation, normalization, segmentation, anchors, golden tests. Takes extracted text with geometry as input. |
| `:tts-api` | Android library, Apache-2.0 | `Synthesizer`, `EngineRegistry`, capability tiers, `WavWriter`, `Resampler`, audio format constants. |
| `:tts-mediapipe` | Android library, Apache-2.0 | MediaPipe TTS task wrapper for Kokoro and Phonon. Ships `arm64-v8a` native code only. Never class-loaded unless `Process.is64Bit()`. |
| `:tts-system` | Android library, Apache-2.0 | `TextToSpeech.synthesizeToFile` → resample to 24 kHz mono → WAV. |
| `:segments` | Android library | `SegmentIndex` (the only code that deletes segment files), atomic commit, pin reference counts, content-addressed keys, LRU. |
| `:playback` | Android library | `PlaybackService`, `Scheduler`, `AwaitingSegmentDataSource`, ExoPlayer setup, `SessionPlayer`, timeline model, sleep timer. Also `DocumentAudio` (P4-05): a book's cache size and its removal, the only way `:app` reaches the segment index; `:app` never depends on `:segments`. |
| `:synth-service` | Android library (v1.1) | AIDL interface, `SynthService`, command actor, epochs, crash marker, watchdog. |
| `:models` | Android library | `ModelSource` (`ModelDownloader`: space check, mirrors, retries, stall rule, SHA-256 pinning, verified install) over a `Transfer`; `DownloadManagerTransfer` for `foss`. The flavors live in `:app` (P5-03): `src/foss` wires DownloadManager, `src/play` wires `AssetPackTransfer` (Play Asset Delivery), so `:models` stays flavor-free and Play code exists only in `play`. |
| `:kokoro_pack`, `:phonon_pack` | Play asset packs (Apache-2.0) | One on-demand pack per model for the `play` bundle. The model is staged at build time from `-Preadlark.modelsDir` and checked against the manifest's size and SHA-256; never committed. |
| `:diagnostics` | Android library | Ring log, debug overlay data, share intent. |
| `:app` | Application | Compose UI, PDF page view (androidx.pdf), reflow view, highlight overlay, library screen, onboarding and download screen. |
| `:e2e` | Test APK (`com.android.test`, self-instrumenting), never shipped | End-to-end tests that drive the installed app from another process: shares from its own `FileProvider`, force-stop, clock moves (P2-02; TEST_STRATEGY §5). |

Build conventions: one `libs.versions.toml`, convention plugins in `build-logic/`, Hilt for DI, Media3 pinned to an exact version because `ForwardingSimpleBasePlayer` is `@UnstableApi` [doc].

### Key interfaces (sketch)

```kotlin
// :tts-api
interface Synthesizer : Closeable {
    val engineId: EngineId            // e.g. kokoro-gpu, phonon-cpu, system:<pkg>
    val modelFingerprint: String      // model SHA, or system engine package + versionCode
    suspend fun warmUp()
    /** Writes a complete 24 kHz mono PCM16 WAV to [out]. Must be cancellable. */
    suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult
}

// :playback
interface SynthHost {                 // InProcessSynthHost (v1), RemoteSynthHost (v1.1)
    fun submit(request: SynthRequest) // carries segmentKey, text, band, epoch, priority
    fun cancelEpochsBefore(epoch: Long)
    val events: Flow<SynthEvent>      // SegmentReady(key, durationUs, crc32), Failed, EngineDied
}

// :segments
interface SegmentStore {
    fun state(key: SegmentKey): SegmentState          // Missing, Pending, Ready(file, durationUs)
    suspend fun awaitReady(key: SegmentKey): ReadySegment
    fun pin(key: SegmentKey, reason: PinReason): PinHandle
    fun commit(tmp: File, key: SegmentKey, meta: SegmentMeta)
}
```

---

## 4. Text pipeline

The text pipeline decides whether users trust the app. Reading page numbers, footers or "[12]" aloud sounds like a bug even when playback is perfect.

### 4.1 Stages

```
PDF ─► SandboxedPdfLoader ─► per-page text + geometry
                                   │
                                   ▼  (:text, pure JVM from here)
       NFKC normalize ─► layout cleanup ─► dehyphenate ─► normalize for speech
                                   ─► segment ─► split long sentences ─► SpeechUnits with anchors
```

1. **Extract** text with positions for each page through androidx.pdf (`1.0.0-beta01` at the time of writing, read and render supported down to minSdk 28 [doc]). Wrap it behind our own `PdfTextSource` interface, because beta APIs will change.
   - **[unverified, critical]** Layout cleanup needs per-line or per-glyph bounding boxes, not only selection rectangles. Confirm androidx.pdf exposes them (E8). Fallback: PdfBox-Android (Apache-2.0). Avoid MuPDF, whose AGPL terms would apply to the whole app.
   - **Settled in P4-03 (4 Dec 2026):**
     - androidx.pdf 1.0.0-beta01 gives page text only on Android 12 or later with SDK extension 13. Below that, `getPageContent` throws "Operation supported above S + SDK extension >= 13". Rendering works down to API 28.
     - The owner chose PdfBox-Android for phones without that support. It runs in our own isolated `:pdf` service process with a 256 MB memory cap [A] and a watchdog that ends the process past 4 s on a page [A] (A5 T-01). `DevicePdfTextSource` picks the reader per phone.
     - Line boxes come from androidx.pdf's select-all selection, one box per line (E8 quick run). The call is marked restricted to the library and there is no public alternative, so the version is pinned exactly, device tests check the boxes, and a broken call falls back to stacked line boxes.
     - Neither reader gives an outline, and only PdfBox gives font sizes.
2. **Unicode NFKC** immediately after extraction, before anything else touches the text. This turns ligatures like "ﬁ" into "fi", which the dehyphenation dictionary and the voice both need. Digits of other scripts (Arabic-Indic, Devanagari, fullwidth) become 0 to 9 here, so they are read as numbers (owner, 12 Dec 2026).
   Every regular expression in `:text` is built with `portableRegex`, which writes `\d`, `\w`, `\s` and `\b` out as ASCII classes: Android's ICU engine reads them as Unicode classes, the JVM as ASCII, and a device test (`TextOnDeviceTest`) found the difference. The golden corpus runs on a device too and must match the JVM snapshots byte for byte.
3. **Layout cleanup:**
   - A line is a running header or footer if it appears in the top or bottom 8% of the page on at least 60% of pages, comparing with digits removed [assumption: thresholds].
   - Page numbers removed by regex.
   - Multi-column pages ordered by clustering lines by x-position.
   - Footnotes detected by smaller font size near the page bottom, and moved to the end of the page (or skipped, user setting) [new, depends on E8 giving font size].
4. **Dehyphenation:** join "infor-" + "mation" only if the joined word is in a bundled list of about 50k common words. Otherwise keep the hyphen.
5. **Normalize for speech:**
   - URLs become "link".
   - Citation markers such as `[12]` and `(Smith, 2020)` are removed.
   - Numbers, dates, units and abbreviations are expanded by our code, not left to the model.
6. **Segment** into sentences, then protect abbreviations (e.g., Fig., Dr., U.S.) by re-merging breaks that fall right after them. See §4.5 for which breaker.
7. **Split long sentences** at about 100 estimated phonemes, at clause boundaries (comma, semicolon, "which", "and" after a comma). Merge very short sentences with their neighbor.
8. **Scanned-page detection:** a page whose render has visible content but which has no text is image-only. Tell the user clearly. OCR is v2.

Pasted text skips steps 1 and 3. Its `docSha` is the SHA-256 of its NFKC-normalized UTF-8 bytes.

**As built (P4-02):** step 6 runs before step 5, so the abbreviation list still sees "Fig." and "e.g." when it protects sentence ends; every threshold is a named constant in `:text`'s `TextTuning`.

### 4.2 Speech units and anchors

The output is a list of `SpeechUnit(id, text, anchors, paragraphId, chapterId, pauseAfter)`. Each anchor is `(page, charStart, charEnd)` in the extracted page text, so highlighting and resume always point at the PDF itself, not at our derived text.

`pauseAfter` is `SENTENCE` or `PARAGRAPH`. Our code inserts these pauses (§5.5); the model's own trailing silence is trimmed.

### 4.3 Incremental extraction

An 800-page book must not take 40 s before first audio.

- Extract and segment the current page plus 3 first, then continue in the background on a low-priority, limited-parallelism dispatcher. Never on the playback thread.
- Per-page budget: about 2 s and 200k characters [assumption]. A page over budget is marked failed and skipped.
- If the sandboxed PDF service dies, reconnect, mark that page failed and continue. Playback never stops for a parse failure (I11).
- Results are cached in Room by `(docSha, pipelineVersion)`, in a **separate database file under `noBackupFilesDir`** [new], so a large book's extracted text never counts toward the 25 MB backup quota (§13).
- Target: first audio for an 800-page PDF in under 2 s on a mid-range phone.
- **Playback reads units in 10-page parts** [new, owner 5 Dec 2026]: part *k* is the units that start on pages 10k to 10k + 9, segmented with the pages around them that header detection needs. Playback loads the part holding the start position, then each following part in turn as its pages are extracted. At the end of the loaded parts the playlist holds one more placeholder, for the first unit of the next part, which waits in BUFFERING until that part loads (I1). A seek before the first loaded part reloads from the target's part. The same parts are the chapters of §9 when a PDF has no outline.

### 4.4 Determinism rules (I10)

The same PDF must produce byte-identical speech text on every phone, because the text is part of the segment key (§8.3).

- In `:text`, every case, format and number conversion uses `Locale.ROOT` (or `Locale.US` where a format needs it). A detekt rule bans default-locale APIs: `String.format` without a locale, `lowercase()` without a locale, `NumberFormat.getInstance()`, and similar.
- CI runs the golden tests with the default locale set to `tr`, `bn` and `ar`. Output must match byte for byte.

### 4.5 Sentence breaking must not depend on the Android version [new]

The review chose `android.icu.text.BreakIterator`. That conflicts with two other decisions:

- `:text` is a pure JVM module, and `android.icu` does not exist on the JVM, so golden tests could not run the production breaker.
- `android.icu` is the ICU version built into each Android release. Different Android versions can segment the same text differently, which breaks I10 across devices and changes segment keys after an OS update.

**Decision for v1:** a small rule-based English sentence splitter written in `:text`, plus the abbreviation list. It is deterministic, tiny and fully covered by golden tests. For v2 multilingual support, bundle a pinned ICU4J version in `:text` instead of using the platform's ICU (it adds several MB to the APK; measure after R8).

The same concern applies, much more weakly, to `java.text.Normalizer` for NFKC: the platform's Unicode version only affects newly assigned characters. Acceptable; the cost of a mismatch is a cache miss, never wrong audio.

### 4.6 Engine-side splitting (v1 baseline, v1.1 polish)

Kokoro handles about 124 phonemes per inference run [doc, per review; exact limit E5]. If our unit is longer, the engine splits it at a point we don't control, and each fragment ends with a falling, "final" pitch.

- **v1:** split at about 100 phonemes estimated from character counts (step 7 above), so the engine rarely needs to split.
- **v1.1 polish:**
  - Detect engine-side splits (more than one chunk returned).
  - Trim the silence at fragment joins to 60 ms with a 5 ms crossfade.
  - End non-final fragments with a comma instead of a period, so intonation continues (listen-test in E5).

### 4.7 Golden tests

About 50 real PDFs (papers, books, reports, slides), each with a snapshot of the expected spoken text and anchors. Any change to the snapshots requires bumping `pipelineVersion`.

---

## 5. Synthesis and the scheduler

### 5.1 It is a throughput problem

A chatbot can only speak as fast as it thinks. A reader already has the whole document, so it can generate far ahead of the listener. With a big enough buffer, generation is never on the critical path, unless the phone generates more slowly than the user listens.

Definitions (all rates in seconds of rendered audio per second of wall-clock time):

- **R**: generation rate for one engine on this phone. Measured on every segment as `audioDuration / wallTimeSpent`, smoothed with an EWMA (`rEwma`).
- **C**: consumption rate, equal to the ExoPlayer playback speed, `userSpeed / renderBand` (§6).
- **R_hot = 0.7 × R_cool**: the rate assumed after sustained thermal throttling [assumption: 30% loss, to be replaced by E1's 20-minute numbers].

If R ≥ C, playback never stalls. If R < C, a stall is certain at some point, and the app can predict it:

| Quantity | Formula | Example: 30 min of rendered audio at the 1.0 band, user speed 2x (C = 2), R = 1.5 |
|---|---|---|
| Buffer needed before starting (in audio seconds) | `B = A × (1 − R/C)` | 1800 × 0.25 = **450 s** of audio |
| Wall-clock wait before starting | `D = A × (1/R − 1/C)` | 1800 × (0.667 − 0.5) = **300 s** |

where A is the remaining audio in the chapter. These follow from requiring that generation finishes no later than playback reaches the end.

### 5.2 One engine, one thread, one actor

- One `Synthesizer` instance at a time. Each Kokoro instance holds roughly 300 MB to 945 MB depending on build and delegate [doc, per review], so parallel instances cost memory and gain nothing.
- A single coroutine processes a `Channel<SynthCommand>` in order. Every request carries an **epoch** (incremented on every seek, speed band change or voice change) and a **priority**.
- **Cancel only under a lock.** `cancel()` runs only while holding a mutex, and only after checking `runningJobId == target`. Starting a job takes the same mutex. A late cancel can never hit the wrong job.
- **Stale results are harmless.** Keys are content-addressed (§8.3), so a result from an old epoch is correct audio for its key. It goes into the cache and is never played out of order.
- **[unverified]** Whether calling the MediaPipe `cancel()` when nothing is running affects the next call (E6). If it does, track an `active` flag and skip the cancel when idle.

**A GPU voice yields to touches (owner, 12 Dec 2026).** Kokoro runs on the GPU that draws the screen; while it makes a sentence, frames wait up to about a second. A finger down anywhere in the app cancels the sentence a GPU voice is making (it is made again, like a seek's stale work), and the loop starts no sentence until 2 s after the last touch (`TouchYield`, `QUIET_MS`). Voices on the CPU (`Synthesizer.usesGpu` false) ignore touches.

### 5.3 Priority queue

```
P0  seek target (the sentence the user tapped or dragged to)
P1  ahead window, in playback order
P2  background fill (rest of the chapter, only when the buffer policy allows)
```

When a seek arrives: increment the epoch, cancel the running job if it is not the target, put the target at P0, and refill from there. Never delete audio because of a seek; jumping back costs nothing.

### 5.4 Buffer policy

"Ahead" is measured in **listening seconds**: rendered audio ready after the playhead, divided by the playback speed. At 2x, 90 s of rendered audio is only 45 s of listening.

```kotlin
// Policy sketch, not production code
val ahead = store.readyListeningSecondsAhead(playhead)        // ready segments only
val target = when {
    charging && thermal <= LIGHT && !powerSave -> WHOLE_CHAPTER
    else -> max(90.0, predictedDeficitSeconds(remaining, rEwma, C) + 30.0)
}.let { thermalLadder.cap(it) }                                 // §12

when {
    ahead < LOW_WATERMARK            -> runUrgent()   // 20 s; pause page rendering and extraction
    ahead < target - HYSTERESIS      -> runNormal()   // HYSTERESIS = 30 s
    ahead >= target                  -> idle()        // stop: saves battery and heat
    else                             -> keepCurrentState()
}
```

All thresholds are [assumption] and tuned by E1 and E3. The gap between the start and stop thresholds makes synthesis run in bursts, which keeps heat down and lets the CPU idle between bursts.

**Wait once, then play with no gap (owner, 9 Dec 2026).** When the voice is slower than real time (R < C), the player does not stall after every sentence. When the sentence it needs is not made (at Play, or when the buffer runs dry: the sentence at the playhead is the one missing, `PreRoll.DRY_S`; a sentence the loader asks for early, with audio still ready before it, is not a reason to hold), it holds in BUFFERING (`Resolved.Wait`, like §12's EMERGENCY hold; I1 and I5 hold) until B = H(1 − R/C) listening seconds are ready, with H = 300 s (`BufferPolicy.PRE_ROLL_STRETCH_S`) and B capped by what is left of the book. Then it plays straight through. R is rEwma after 3 measured units, else R_cool; R is measured on the paced length, what plays, not the engine's raw length with its trimmed silence. The NORMAL target is at least B, so the scheduler builds the whole stretch, and at most 10 minutes of ready audio, playing or paused (`BufferPolicy.MAX_READY_S`, owner 13 Dec 2026); only the charging-and-cool whole-chapter fill has no limit. The hold also ends when the scheduler is idle with nothing more to make (SEVERE heat, STOP, a full store, the book made), so it can never wait for audio that is not coming. A unit given up on counts as silence, not a gap. PL6 shows the wait as (B − ahead)·C/R: "about N seconds" (rounded up to 5 s) below a minute, "about N minutes" from a minute on. Code: `PreRoll`, `PlaybackEngine.resolve`.

### 5.5 Audio format and pacing

- All engines produce **24 kHz mono PCM16 WAV** (48 KB per second of audio). Engines with another native rate are resampled in `:tts-api` before writing, so a mid-chapter engine change never forces ExoPlayer to reinitialize its audio sink. Phonon's native sample rate is [unverified].
- The model's own leading and trailing silence is trimmed, and our pauses are appended: about 250 ms after a sentence and 600 ms after a paragraph at 1x [assumption]. They are written at `nominal / renderBand` length, so the player's speed scales them the same way as speech.

### 5.6 Time to first audio

Target: under 1 s typical, under 1.5 s at p95.

- **Warm up early.** Create the engine when a document opens, not on play, and run one short dummy synthesis. Only if the RAM gate allows a neural engine (§11).
- **Set `cacheDirectory`** to `models/<sha>/cache/`, one per model version, so unpacked phonetic data and XNNPACK weight caches survive launches [doc] and can never be reused by another model version.
- **Tiny first chunk.** If the start sentence is not cached, synthesize only its first clause as its own segment and start playback, then continue at normal size. Content-addressed keys make this a normal segment.
- **Cache first.** A cached segment plays in milliseconds.

### 5.7 Watchdog and rebinding

- If a segment the player is waiting on has not arrived within `max(15 s, 3 × expected time)` while the synth host is alive and idle, re-request it. That covers a lost message.
- (v1.1) If `:synth` dies, rebind after 0.5 s, 2 s and 8 s. After 3 failures within 2 minutes, step down the engine ladder (§11) and tell the user. Already-buffered audio keeps playing throughout (I6).

---

## 6. Speed handling

### 6.1 Render bands

Generating at the user's exact speed makes 2x as cheap as 1x if the engine's cost scales with output length [unverified, E1]. But generated audio is locked to its speed, so changing speed would empty the buffer. The compromise is a small number of **render bands**:

```
ExoPlayer speed = userSpeed / renderBand(segment)
```

ExoPlayer's pitch-preserving time-stretch covers the difference.

| | Bands | Live 2x needs |
|---|---|---|
| v1 | 1.0 only | R_hot ≥ 2.0 |
| v1.1 | 1.0 and 1.5 | R_hot ≥ 1.33 |

Band choice: `renderBand = if (userSpeed >= 1.25) 1.5 else 1.0` [assumption]. At most 2 cached copies of any sentence exist per voice.

**[new]** The v1 single band makes 2x the hardest case. If E1 shows the cost of generation really does scale with output length, the 1.5 band is the cheapest way to make 2x live on mid-range phones, and should move into v1.

### 6.2 Changing speed

- **Within a band:** apply immediately with `setPlaybackParameters`. No regeneration, no debounce.
- **Crossing a band:** wait until the user releases the slider. Increment the epoch, synthesize the next sentence in the new band at P0, and switch at the next sentence boundary. Cost: at most one gap of about 120 ms at a sentence boundary (I7 allows 150 ms).
- ExoPlayer applies a new speed only after roughly 0.5 s of already-buffered audio has played [doc, per review]. That is why speed is one global value and is never reset per item in `onMediaItemTransition`.

### 6.3 Speed UI

The slider shows each voice's limit from its capability tier (§11), for example "Kokoro: live up to 1.4x". Speeds above that are shown as "Prepare-ahead" with the expected wait, or are disabled if the tier is Unavailable.

---

## 7. Waiting-placeholder playlist

This is the most important fix from the reviews. Without it, the most common bad review would be "it stops randomly when my screen is off".

### The failure it prevents

If the playlist only contains ready sentences and synthesis falls behind, ExoPlayer reaches its last item and goes to `STATE_ENDED`. Then:

1. ExoPlayer releases its wake lock, the CPU sleeps, and synthesis stops, so nothing new is ever appended.
2. Media3 eventually takes the service out of the foreground after an idle timeout (about 10 minutes) [doc, per review], and newer Android versions block a later restart from the background [doc, per review: Android 17].

The result is permanent silence while the lock screen still shows a play button.

### The design

- The ExoPlayer playlist always contains the **current unit plus the next 8**, whether they are ready or not [assumption: 8].
- A unit that is not ready is a **placeholder** `MediaItem` whose `AwaitingSegmentDataSource.open()` blocks until `SegmentStore` reports the segment `Ready`. Readiness comes from the index (the in-process event in v1, the AIDL `segmentReady` in v1.1), never from a file appearing on disk (I2).
- While it waits, the player sits in `STATE_BUFFERING`. With `setWakeMode(C.WAKE_MODE_LOCAL)` and `playWhenReady = true`, ExoPlayer keeps its wake lock in that state, and the foreground service stays legitimate.
- Media3's stuck-buffering detection must allow long waits. Confirmed in the pinned Media3 1.11.1: `ExoPlayer.Builder.setStuckBufferingDetectionTimeoutMs`, default 600 000 ms (10 minutes), after which a placeholder still waiting would end playback with an error. The player sets it to `Int.MAX_VALUE` (P4-08a).
- The window slides forward on every `onMediaItemTransition` and is rebuilt from the new position on seek.
- The UI shows the buffering state honestly: "Preparing audio · 12 s" using the deficit formula from §5.1.

### Cancellation latency [new]

A blocked `open()` must return promptly when ExoPlayer cancels the load (seek, stop, release); otherwise every seek waits for synthesis. Wait on a condition with a short timeout (for example 100 ms) and check a cancellation flag each time it wakes, plus react to `close()` from another thread. Verify Media3's cancellation path against the pinned version (E9). Proposed invariant I13 (§18).

### Fallback steps when generation can't keep up

1. **Buffer low:** synthesize urgently and pause other background work. The user notices nothing.
2. **Stall predicted:** before or during playback, show "Preparing audio · N s" while the buffer fills.
3. **Buffer empty anyway:** the placeholder holds the player at a sentence boundary in BUFFERING, it resumes automatically, and it never cuts a word.
3a. **The phone's voice cannot voice a unit** (3 failures; no engine below it) [new, owner 5 Dec 2026]: its placeholder plays a short silence instead, playback carries on, and E-TTS-04 shows once per session. The unit is not committed, so a later session tries it again.
4. **It keeps happening:** offer a one-tap switch, for example "Use the faster voice for smoother 2x playback?". Never switch voices automatically because of slowness. A sudden voice change mid-chapter is worse than a pause.

### Plan B for gaps

If E4 finds audible gaps between sentence items, replace the per-sentence playlist with one `MediaItem` per chapter whose custom `DataSource` serves the segment files as one continuous WAV stream, blocking at segment boundaries the same way. The `SessionPlayer` timeline (§9) hides the difference from media controls.

---

## 8. Segment store

### 8.1 Layout

```
noBackupFilesDir/
  segments/<docSha>/<segmentKey>.wav      // 24 kHz mono PCM16, final header sizes
  segments/<docSha>/<segmentKey>.json     // durationUs, crc32, unit boundaries inside the segment
  segments/<docSha>/<segmentKey>.tmp      // only while being written
  segindex.db                             // Room: key, docSha, size, lastAccess, state
```

LRU budget: 300 MB total [assumption]. The working set (playlist window plus pins) is about 3 minutes of audio, under 9 MB.

### 8.2 Atomic writes (I2)

1. The writer creates `<key>.tmp` in the **same directory** as the final file and writes the WAV header with the final sizes first (the sample count is known before writing).
2. `FileDescriptor.sync()`, then `Os.rename(tmp, final)`, which is atomic within one filesystem.
3. The index row is committed as `Ready`, and only then is `SegmentReady(key, durationUs, crc32)` emitted.
4. `AwaitingSegmentDataSource.open()` checks that the file length matches the header. On a mismatch it treats the segment as missing, re-requests it and keeps waiting.
5. On startup: delete leftover `*.tmp` files, delete files with no index row, and drop rows whose file is missing.

In v1.1 the writer is `:synth` and the index lives in the main process. Both run as the same app UID, so file access is not an issue.

### 8.3 Content-addressed keys

```
segmentKey = sha256(canonical(
    docSha, normalizedTextHash, voiceId, renderBand,
    modelFingerprint, pipelineVersion, renderVersion))
```

- Because the text itself is in the key, a segment can never be wrong, only unused. Changing the model, the text rules or the document creates new keys automatically; old files age out through the LRU.
- `canonical(...)` is a length-prefixed encoding, so field boundaries can't be ambiguous [new].
- **[new] `modelFingerprint` for the system voice** is the TTS engine's package name plus its `versionCode` plus the voice name. Google's TTS engine updates through Play; without this, an update would mix old and new audio mid-chapter.
- **[new] `renderVersion`** covers everything after the model that changes the bytes: the resampler, pause lengths, silence trimming and crossfade rules.
- `docSha` is not strictly needed for correctness, but it groups files per document for eviction and "clear this book's audio".

### 8.4 Pinning and eviction (I3)

`SegmentIndex` is the only code that deletes segment files. It keeps reference-counted pins:

| Pin reason | Released when |
|---|---|
| In the playlist window | It leaves the window |
| Within 60 s behind the playhead | The playhead moves more than 60 s past it |
| Open in a `DataSource` | `close()` is called (counted up in `open()`) |

LRU eviction only considers unpinned segments, oldest access first. An eviction fuzz test drives random pins, opens and evictions and asserts that nothing pinned is ever deleted.

### 8.5 Storage full

Before each write, check `StorageManager.getAllocatableBytes()`. If space is short, evict aggressively. If the working set still doesn't fit, hold playback in BUFFERING and show "Storage full", with a button to the system storage screen. Never crash.

---

## 9. SessionPlayer: the book-level timeline

### The problem

With one playlist item per sentence, every media surface (notification, lock screen, Bluetooth headset, Android Auto, watch) sees a 6-second track that changes every sentence, and the headset's Next button skips one sentence.

### The design

The `MediaSession` gets a `SessionPlayer`, a `ForwardingSimpleBasePlayer` around the ExoPlayer [doc, `@UnstableApi`]. The real playlist stays private to the engine.

- `getState()` reports **one item per chapter**. Chapters come from the PDF outline if it has one [unverified: androidx.pdf outline access, E8], otherwise parts of about 10 pages.
- **Position** is reported in 1x content time: the chapter offset of the current unit plus the position within it, multiplied by the unit's render band [new]. That way a band change never rescales the progress bar. The reported playback speed is the user's speed.
- `handleSeek` maps a chapter position to a unit and an offset.
- **Navigation controls** (settled in feature spec B1 F03):

  | Surface | Controls | How `SessionPlayer` implements them |
  |---|---|---|
  | In-app transport | Tap = previous/next sentence; long-press = previous/next paragraph | Direct calls into the engine, not through the session |
  | Headset, car (AVRCP, Android Auto), watch | Previous/next = back/forward 30 s (safer while driving) | `COMMAND_SEEK_TO_PREVIOUS`/`NEXT` and `COMMAND_SEEK_BACK`/`FORWARD` all map to ∓30 s in chapter time (`seekBackIncrement`/`seekForwardIncrement` = 30 000 ms) |
  | Media notification, expanded | Back 30, previous sentence, play/pause, next sentence, forward 30 | Back/forward slots use the standard seek commands above; the sentence buttons are custom `SessionCommand`s placed with media button preferences in the overflow slots |
  | Media notification, compact | Back 30, play/pause, forward 30 | Standard slots only |

  - A 30 s seek **snaps to the start of the unit containing the target** [new], so audio never starts mid-word; it lands in a placeholder (BUFFERING) if that unit isn't synthesized yet. This is still a user seek, so I4 allows the position to move backwards.
  - No chapter jump from buttons in v1. Chapters live in the Chapters sheet (v1.1).
  - How many custom buttons system media controls show varies by Android version and OEM [unverified]; the compact layout must work alone.

### Duration estimates (I4)

The total duration of a chapter is needed before most of its audio exists.

- For each voice and band, learn **seconds per estimated phoneme** from real segments (a running average), plus our known pause lengths.
- `chapterDuration = sum(real durations of finished units) + sum(estimates for the rest)`.
- **Position never goes backwards** except on a user seek. Offsets of units before the playhead are frozen once the playhead passes them; corrections only change durations after the playhead [new: this also covers a forward seek past units that were never synthesized].
- Publish duration changes at most every 10 s, and only when they change by more than 2%.
- **Dragging into audio that doesn't exist yet** maps the target time to a unit using the estimate, puts that unit at P0, and shows BUFFERING through a placeholder. Audio starts after about one unit's synthesis time.

### Sleep timer

- "End of chapter" stops at the chapter's real last unit, not at an estimated time.
- A duration timer finishes the current sentence, then pauses (with a short fade-out [assumption]).

### Resume and media resumption

- Position is saved as a PDF anchor (`page`, `charOffset`), not as a sentence number, on every unit change (debounced) and on pause, with an atomic write. If `pipelineVersion` changes, the text is re-segmented and the saved anchor snaps to the nearest unit.
- Implement `MediaSession.Callback.onPlaybackResumption` so system media controls can resume the last document after process death [new]. Resumption is always started by the user (I5).

---

## 10. Highlighting

- **Sentence-level highlighting is exact.** Each segment's JSON lists unit boundaries inside it. The current unit comes from the current item and `player.currentPosition`.
- **Drive it from `currentPosition`**, read once per frame with `withFrameNanos`. `currentPosition` already accounts for audio output latency, including Bluetooth [doc]. Never run a separate timer.
- **Word-level highlighting uses real timings when the engine gives them.** The sources disagree. The Kokoro Hugging Face card says the bundle returns `WordTimestamp` entries (`word`, `startChar`, `endChar`, `startSec`, `endSec`) on `AudioResult` and `AudioChunk` [src 12-02]. An earlier reading of the Android API reference found no timestamp field on `AudioChunk` [doc, per review]. Design for both:
  - If timestamps arrive, store them in the segment JSON, mapped to anchors through `startChar`/`endChar`, scaled for silence trimming and inserted pauses.
  - Otherwise (system voice, Phonon if it lacks them, or if E7 finds none), estimate word positions within a unit by syllable count with extra weight for punctuation. At 2x this is hard to tell from real timings.
  - The segment JSON records which source each timing came from. Word highlighting ships on by default only for engines where E7 confirms real timestamps.
- **On the original page:** map the unit's anchors to selection rectangles from androidx.pdf and draw an overlay.
- **In reflow mode:** the reflow view renders the speech units directly, so highlighting is an index lookup.

---

## 11. Engine ladder and capability tiers

### 11.1 The ladder

```
[ML Kit GenAI TTS via AICore, candidate]  →  Kokoro (GPU delegate only)  →  Phonon (CPU)  →  System voice
```

| Engine | Size | Notes |
|---|---|---|
| ML Kit GenAI TTS (AICore) | 0 MB in the APK; a system model on the NPU | **Candidate, not in v1 scope.** Announced 2026-11-10: about 100 ms to first audio, up to 50x real time, 8 voices, 21 locales, on supported phones [src 12-02]. If it holds up, it beats Kokoro wherever it exists. Constraints: it is a closed-source Google Play services dependency, so it can only ship in the `play` flavor and needs the GPLv3 section 7 exception (§2); its model version must feed `modelFingerprint` (§8.3); device coverage is unknown. Evaluate in E11. |
| Kokoro-82M | `kokoro_int8_gpu_fp16.litertlm` about 295 MB per the Hugging Face card [src 12-02]; an earlier review cited `kokoro_int8_gpu.litertlm` at about 351 MB [doc]. Pin the exact file and SHA when choosing | With the GPU delegate only the vocoder runs on the GPU; the acoustic stage stays on the CPU through XNNPACK [doc, per review]. Google's own benchmarks cover flagships only: Pixel 10 Pro CPU RTF 0.93, GPU RTF 0.50 [doc, per review]. GPU path tested on Adreno and PowerVR, not Mali [doc, per review]. The CPU-only build peaks around 930 MB of RAM [doc, per review]. |
| Phonon 31M, `phonon_int8.litertlm` | about 87 MB, INT8, Apache-2.0, en-US [doc] | Speed unknown [unverified, E1]. |
| System voice | 0 (already installed) | `TextToSpeech.synthesizeToFile`, resampled. Offline voices only: skip voices where `isNetworkConnectionRequired` is true [new]. Works before any download. |

RTF here is seconds of compute per second of audio, so R = 1 / RTF.

### 11.2 Capability gate

Checked in `EngineRegistry` before any MediaPipe class loads:

| Check | Result |
|---|---|
| `!Process.is64Bit()` | System voice only. MediaPipe ships `arm64-v8a` native code [doc]; many Android Go and budget phones run 32-bit userspace even on 64-bit chips. |
| Total RAM < 3 GB | Phonon or system voice only [assumption] |
| OpenGL ES < 3.1 | No Kokoro: it runs only on the GPU (owner, 8 Dec 2026); VO1 shows E-DL-05. A GPU start that still fails after the download marks Kokoro not compatible until the next app version and deletes its file |
| Crash marker count ≥ 2 for an engine | Skip that engine (§11.4) |

### 11.3 Capability tiers

On first run, and again after a model or app update, a benchmark of about 5 s per engine measures `R_cool` for each band. The live `rEwma` keeps refining it. For each (voice, render band, user speed):

```
C   = userSpeed / renderBand
ρ   = R_hot / C              with R_hot = 0.7 × R_cool
Live           ρ ≥ 1.0       no wait, ever
Prepare-ahead  0.5 ≤ ρ < 1   honest wait: D = A × (1/R − 1/C), shown as "ready in 2 min"
Unavailable    ρ < 0.5       not offered at this speed
```

Thresholds are [assumption] until E1. Default voice: the best-sounding engine that is **Live at 1.0x** on this phone. On phones where Kokoro fails, Phonon or the system voice is the default and Kokoro is opt-in. On a budget phone the realistic pitch is "Phonon for 2x, Kokoro studio voice for 1 to 1.4x".

**I8:** the speed slider never offers a Live speed that the phone measured as too slow.

In code (P5-04): `VoiceBenchmark` (`:tts-api`) measures R = audio seconds / wall seconds over the app's own short sentences, never starting a call that would not finish by its deadline at the pace seen so far. `VoiceBenchmarks` (`:app`) runs it at start and after each install for every natural voice whose rungs were not measured at this app and model version (`engines/benchmarked/`), and on "Test again" for any voice: each available rung of the voice, the 15 s of speaking shared equally between them, each engine started and warmed up first and off the clock (owner, 8 Dec 2026: on a budget phone Kokoro took about 9 s to start, which left it no time to speak); a rung that still gets no whole sentence logs `result=no_time`, R stored per band in `EngineCapability`, one `benchmark_result` line per rung. It waits while thermal status is SEVERE or worse, while a book plays and while the app is off screen; a hold that starts during a run stops it (no partial save) and it runs again later. The result is the voice's first measured rung: "Live" means Live at 1.0x. `DefaultVoice` picks the voice at play: the listener's choice (`defaultVoiceId`) wins, rungs above it passed over; with none, rungs not Live at 1.0x are passed over without a notice, an unmeasured voice counts as Live at 1.0x, and the phone's voice, the last rung, is always there.

### 11.4 Crash fingerprinting

- Before each native inference call, write a small marker file: `{engineId, startedAt}`. Delete it after the call returns.
- On process start, a marker that is still present means the last call crashed the process. Increment that engine's crash count.
- After 2 crashes, step down one rung (GPU → CPU first, which keeps the same voice).
- This works in v1 (single process, the app restarts) and in v1.1 (`:synth` restarts while buffered audio keeps playing).

### 11.5 When the ladder may switch voices

- **No GPU → CPU step** for Kokoro (owner, 8 Dec 2026: Kokoro on the CPU does not sound good). Kokoro's GPU engine stepping down is a voice change, to Phonon if installed, else the system voice, with the notice below.
- **Switching to a different voice** (Kokoro → Phonon → system) happens automatically **only** when the current engine cannot run at all (crash ladder or init failure), with a visible notice.
- **Slowness never switches voices automatically.** It only produces the one-tap offer from §7.
- Every engine writes the same WAV format, so falling back never changes the playback path.

**In code (P5-05).** A listener's choice (VO1, VO3 Make default, the F11 Switch snackbar) sets `defaultVoiceId` and sends the session command `SWITCH_VOICE` (own controllers only). `PlaybackEngine.switchVoice` renders the next sentence in the new voice, then hands over under the scheduler's lock on the player's thread: the units from that sentence on are re-keyed and the queued items replaced. It hands over only if the player has not reached that sentence and is not already reading into it (the last `HANDOVER_MARGIN_MS` of the current item, where replacing the next item resets the renderers); then it takes the boundary after, if the sentence between is made in the old voice. Any sentence from the current one on that is not made yet is re-keyed to the new voice too, since a segment is only ever made by the voice in its key. After `SWITCH_TRIES` (3) it hands over at the next boundary anyway. Removing a voice (F05, F09) first withholds it on the ladder (`EngineRegistry.withheld`, passed over with no notice), awaits this switch while the old voice can still make what it owes, then deletes the model files, the voice's segments and its capability rows (`SegmentIndex.removeVoices`).

### 11.6 Shipping 32-bit support on Play

Play decides which devices can install the app from the native libraries in the bundle. If the only native code is MediaPipe's `arm64-v8a`, Play never offers the app to 32-bit phones [doc, per review].

- Add a tiny JNI stub library built for **both** `armeabi-v7a` and `arm64-v8a` (plus `x86_64` for emulators and Chromebooks [new]), so the bundle covers every ABI.
- Confirm under "Supported ABIs" in Play Console's App Bundle Explorer.
- GitHub and F-Droid builds use `splits.abi`: one APK per ABI.

---

## 12. Thermal and battery handling

### Thermal ladder

From `PowerManager.addThermalStatusListener` (API 29+) and `getThermalHeadroom` (API 30+):

| Status | Scheduler behavior |
|---|---|
| NONE, LIGHT | Normal policy (§5.4). Whole-chapter fill allowed while charging. |
| MODERATE | No whole-chapter fill. Stop at the normal target. |
| SEVERE | Synthesize only enough to stay above the low watermark. |
| CRITICAL and above | Stop synthesis. Already-synthesized audio keeps playing. When it runs out, the placeholder holds the player in BUFFERING with "Cooling down…", and it resumes automatically once status is MODERATE or lower. |

Holding playback through a placeholder instead of calling `pause()` keeps the foreground service legitimate and means resuming never needs a `play()` from the background (I5).

**[new] Refinement:** the review said to hold back the next segment at CRITICAL even if it is ready. Playing an existing WAV costs almost nothing, so this draft keeps playing ready audio and only stops synthesis. At EMERGENCY or SHUTDOWN, also hold ready audio. Revisit if E1's soak shows playback alone keeps a phone at CRITICAL.

**[new] minSdk 28 gap:** API 28 has no thermal listener. On those phones, treat a sustained drop of `rEwma` below 70% of `R_cool` as throttling and apply the SEVERE rule.

### Battery

- Synthesis runs in bursts because of the gap between the start and stop thresholds; the CPU finishes and goes idle.
- Fill the whole chapter ahead only while charging and cool.
- Battery saver (`isPowerSaveMode`): smaller target (the 90 s floor), no chapter fill.
- Measure battery use per listening hour for each voice with `dumpsys batterystats` during E1, and publish the numbers in the README. If one voice is much heavier, label it ("Studio voice uses more battery").

### Other hard conditions

| Condition | Response |
|---|---|
| Screen off | Synthesis runs under the `mediaPlayback` foreground service; `setWakeMode(C.WAKE_MODE_LOCAL)` keeps the CPU awake while playing or buffering. |
| Low memory (`onTrimMemory`) | Release PDF page bitmaps first. Never release the TTS model during playback. |
| Competing app work | Page rendering and extraction run at low priority and are suspended during `runUrgent()`. |
| Process killed | Resume from the saved anchor and the disk cache. |
| Bluetooth latency | Highlighting uses `currentPosition` (§10). |

---

## 13. Storage and backup rules

Auto Backup allows each app about 25 MB per user [doc]. A model plus imported PDFs would exceed it, and then the data that matters (positions, library, settings) would not be backed up at all. Files in `cacheDir` can be deleted by the system at any time [doc].

| Data | Location | Backed up | Device transfer |
|---|---|---|---|
| Models | `noBackupFilesDir/models/<sha>/<originalFilename>` | No | No (downloaded again) |
| MediaPipe caches | `noBackupFilesDir/models/<sha>/cache/` | No | No |
| Imported PDFs | `noBackupFilesDir/library/<docSha>.pdf` | No | No [assumption: revisit if users ask] |
| Pasted text | `noBackupFilesDir/library/<docSha>.txt` | No | No: the same rule as imported PDFs (P4-04) |
| Segments and segment index | `noBackupFilesDir/segments/` | No | No |
| Extraction cache DB | `noBackupFilesDir/extract.db` [new] | No | No |
| Library + positions DB | default database dir; `noBackupFilesDir/db/` when "Keep library out of backups" is on | **Yes** by default (include `-wal` and `-shm`); No when the switch is on | Same as backup |
| Settings (DataStore) | `filesDir/datastore/` | **Yes** | Yes |
| Anything the app depends on | **never** `cacheDir` | n/a | n/a |

- `dataExtractionRules` (Android 12+) and `fullBackupContent` (older) both include **only** the library database and DataStore.
- **"Keep library out of backups"** (Settings ST1, off by default). Backup rules are static XML, so the switch works by moving the database, not by changing rules:
  - The move happens at the next app start, in `Application.onCreate()` of the main process **before Room opens the database** and before `PlaybackService` can start. `:synth` never opens this database.
  - Steps: checkpoint the WAL, copy the DB to `<target>.tmp`, fsync, rename, then delete the source. A small journal file (`db-move.json`, in `noBackupFilesDir`) records the step, so a crash mid-move resumes or rolls back on the next start, and the app never sees two live copies.
  - Turning the switch off moves it back the same way. With the switch on, the backup holds only settings, which still satisfies I9.
  - The setting itself lives in DataStore, so it is backed up and restored with the other settings.
- **After a restore,** the library lists books whose PDF file is missing. When the user re-imports the same file, its SHA matches and the saved position comes back.
- **I9:** no essential file lives in `cacheDir`, and backups contain only the database and settings.

### Importing documents

- **Import by copying.** Stream the file into `library/<docSha>.pdf`, computing the SHA-256 while copying. The hash is the document ID, so the same file is stored once (Downloads and WhatsApp copies merge) and a changed file is a new document.
- Share-intent permission grants are temporary, which is why copying is the default.
- **Files over 200 MB** [assumption]: offer "keep a link instead" with `takePersistableUriPermission`. This only works for files picked with `ACTION_OPEN_DOCUMENT`, not for share intents, and the UI says so.

---

## 14. Model download

The first-run download screen is where users form their first opinion of the app. The system voice works immediately, so the download is never a blocker.

### Flow

1. **Before:** show the size, default to Wi-Fi only, and check free space. **[new]** `DownloadManager` cannot write into `noBackupFilesDir`, so the file lands in app-specific external storage first and is then copied into internal storage. Peak space is about 2.1× the model size, not 1.1×.
2. **Download:** resumable, survives process death and network changes, with progress, pause and cancel.
3. **Verify:** SHA-256 against the value pinned in the app. A mismatch deletes the file and tries the next mirror.
4. **Install:** copy into `models/<sha>.tmp/`, hashing the bytes as they are written (so the file installed is the file checked, even if the external copy changes meanwhile), fsync, rename to `models/<sha>/`, delete the external copy. The job (`noBackupFilesDir/models/download.json`) survives process death; the next start resumes it. Keep the original filename, because MediaPipe identifies the model type from it [doc, per review].
5. **Benchmark** the new engine (§11.3) and offer it as the default if it is Live at 1.0x.

### Sources

| Flavor | Mechanism |
|---|---|
| `foss` (GitHub, F-Droid) | `DownloadManager`. Mirrors in order: a GitHub release asset you control, then Hugging Face. `DownloadManager` doesn't fall back by itself; `DownloadManagerSource` retries with the next mirror. Both hosts support range requests, which resume needs [unverified]. |
| `play` | Play Asset Delivery on-demand asset pack. The single-pack ceiling is 1.5 GB [doc], so the 351 MB Kokoro bundle fits. |

Both implement `ModelSource`, and CI builds and tests both flavors.

**No other request (P5-06).** Readlark's own processes make no network request at all: the download is made by the system's DownloadManager in its own process. Two walls keep it so, because a library can carry its own uploader: MediaPipe's native TTS library (`tasks-audio` 1.2.2) posts usage stats to `play.googleapis.com/log` through `java.net.HttpURLConnection`, with no switch (found by AT-06, 7 Dec 2026). First, `NoUrlConnections`, installed at the start of `ReadlarkApp.onCreate` in every process, gives every `http` or `https` URL a connection that fails before any DNS lookup or socket, as with no network. Second, the network security config trusts no certificate except the mirror hosts'. AT-06 (`scripts/check-network-silence.sh`) checks the result with the kernel's per-app byte counters.

---

## 15. Release channels

| Channel | Artifact | Model source | Signing |
|---|---|---|---|
| Google Play | AAB (Play splits per ABI) | Play Asset Delivery | Play App Signing with **your own uploaded app signing key** |
| GitHub Releases | One APK per ABI, plus a universal APK | DownloadManager | Same key |
| F-Droid | Reproducible build | DownloadManager | Same key: F-Droid verifies the reproducible build and ships your signature |

- A shared signing key lets users move between channels without "App not installed". The choice to upload your own key is made when the app is first enrolled in Play App Signing [doc]; decide it before the first Play upload.
- **[new] versionCode scheme.** Per-ABI APKs need distinct version codes on F-Droid. One scheme everywhere (P6-05, U34): `base × 10 + index`, where base comes from `readlark.versionName` (`major × 10000 + minor × 100 + patch`) and index is 0 for the universal APK, 1 to 4 for armeabi-v7a, arm64-v8a, x86 and x86_64, and 9 for the Play bundle, above every APK, so a GitHub or F-Droid listener moves to Play at the same version as an upgrade (owner, 12 Dec 2026). Code: `VersionScheme` in build-logic.
- **Release artifacts (P6-05).** `scripts/build-release.sh` builds the unsigned foss APKs and the play bundle from one tag into `dist/<version>/` with SHA-256 sums. The maintainer signs them on their own computer with `scripts/sign-release.sh` (A5 T-12: the key is never in the repository or in CI; owner, 12 Dec 2026). The build is reproducible: no dependency-info block, no VCS info, no build cache; `scripts/check-reproducible.sh` builds twice at different paths and compares every APK byte for byte.
- **[new] F-Droid acceptance risks:** the MediaPipe AAR contains prebuilt native code, and F-Droid requires building from source; the `play` flavor's Play libraries must not appear in the `foss` dependency graph at all; downloading models from Hugging Face may earn an anti-feature label. Ask on the F-Droid forum before building around it.
- **Launch assets:** README with a demo GIF recorded with the debug overlay on a cheap phone at 2x, an architecture diagram (§3), a Play listing, an F-Droid listing, and a blog post such as "Running Kokoro on Android with MediaPipe".

---

## 16. Diagnostics

The app is offline with no telemetry, so "never lags" cannot be checked in the wild unless users can share what happened.

### Local ring log

- Append-only, capped at 5 MB and 7 days.
- Records: stall start and end; R every minute; buffer seconds ahead; thermal status; engine and delegate; voice, user speed and band; crash-marker events; engine ladder steps; phone model, Android version, app version, ABI.
- **[new] Never records document text or file names**, only truncated hashes. A log someone posts on GitHub must not leak what they were reading.

### Share diagnostics

A button that opens the share sheet with the log attached and a pre-filled GitHub issue template. Nothing leaves the phone unless the user sends it.

### Debug overlay

Hidden behind a developer setting: current R, buffer ahead, thermal status, cache hit rate, current epoch. This is what the README GIF shows.

---

## 17. Accessibility and UI baseline

- Audio attributes: `USAGE_MEDIA` and `AUDIO_CONTENT_TYPE_SPEECH`, with `handleAudioFocus = true`, so TalkBack ducks the reading voice correctly.
- The highlighted sentence is **not** a live region; otherwise TalkBack would speak over the reading voice.
- Every control has a content description. The reading view is navigable by paragraph with TalkBack.
- Reflow mode respects system font scale; touch targets are at least 48 dp.
- Theme follows the system by default, with Light and Dark as overrides in Settings (PRD FR-SET-01, design ST1). Both themes ship in v1.
- **No runtime permission requests in v1.** On Android 13+, notifications for media sessions are exempt from the `POST_NOTIFICATIONS` runtime permission [doc, per design thread; confirm on Android 13 and the latest Android], file access goes through the system picker and share intents, and the model download needs only `INTERNET`.
- A test pass with TalkBack on, including TalkBack speaking during playback, is part of every release checklist.

---

## 18. Invariants and their tests

Every known failure path is a broken invariant, and every invariant has a test. This is what "bulletproof" means in practice.

| # | Invariant | Enforced by | From |
|---|---|---|---|
| **I1** | The player never reaches `STATE_ENDED` before the document ends. | Placeholder window (§7) plus a fake-synthesizer stall test: R = 0.6, 1.0, 3.0 and a sudden drop halfway. | v1 |
| **I2** | A partially written WAV is never opened. | Atomic rename, the ready event from the index, and the length check (§8.2). Test: a writer killed at random points, then open. | v1 |
| **I3** | A pinned segment is never deleted. | Reference-counted pins (§8.4) plus an eviction fuzz test. | v1 |
| **I4** | Reported position only moves backwards on a user seek. | Timeline model unit test: a 30-minute chapter at 2x with estimates 20% off in both directions, plus forward seeks into unsynthesized audio. | v1 |
| **I5** | There is never an automatic `play()` from the background. | Lint check that flags `play()` and `playWhenReady = true` outside user-command handlers, plus CI on an Android 17 emulator with strict background audio (`adb shell cmd audio set-enable-hardening throw` [doc, per review]). | v1 |
| **I6** | A `:synth` crash never interrupts buffered audio. | `kill -9` on `:synth` 50 times during playback. Pass: no BUFFERING period longer than the rebind time plus one unit. In v1 (single process) the equivalent is a synthesis exception never interrupting buffered audio. | v1.1 |
| **I7** | Engine and speed changes cause at most one gap of ≤150 ms, at a sentence boundary. | Capture played audio with `TeeAudioProcessor` and detect gaps. | v1 |
| **I8** | The speed slider never offers a Live speed that the phone measured as too slow. | Tier gate unit test plus a 20-minute soak per tier boundary. | v1 |
| **I9** | No essential file lives in `cacheDir`, and backups contain only the database and settings (only settings when "Keep library out of backups" is on). | Instrumented test that lists files by directory, plus `adb shell bmgr backupnow` and inspecting the backup set, with the switch off and on; a crash-injection test for the database move. | v1 |
| **I10** | `:text` output is byte-identical under any default locale. | Golden tests run with default locale `tr`, `bn` and `ar`. | v1 |
| **I11** | A PDF parse failure never interrupts playback. | Corpus of malformed and hostile PDFs loaded in the background during a playback soak. | v1 |
| *I12 (proposed)* [new] | Every input that changes the audio bytes changes the segment key. | Property test: changing any field of the key input (§8.3) changes the key; changing anything else doesn't. Review checklist item for every new render setting. | v1 |
| *I13 (proposed)* [new] | A waiting `open()` returns within 200 ms of cancellation. | Instrumented test: seek repeatedly while all placeholders are blocked; measure time from seek to the new item's load start. | v1 |

### Other required tests

- **Command race fuzz:** 1,000 random seek, speed and voice commands against a fake synthesizer with random delays. Pass: the correct audio always plays, nothing deadlocks, and the stale-work ratio is logged.
- **Document identity:** import through a share intent, force-stop, resume a day later; import the same file twice and get one entry; bump `pipelineVersion` and resume within one sentence of the saved place.
- **Large documents:** an 800-page PDF gives first audio in under 2 s on a mid-range phone.
- **Soak:** 60 minutes at 2x on a phone with about 4 GB of RAM, screen off. Target: 0 stalls per hour in a Live tier, time to first audio under 1.5 s at p95.

---

## 19. On-device experiments that decide the defaults

Run these on top of Google's MediaPipe TTS sample (`mediapipe-samples/examples/text_to_speech/android`) before writing production code. Phones: one budget Mali (about $200), one mid-range Adreno, one flagship. E1 and E3 decide the most and should run first.

**Spike plan:** about 6 days for E1–E4, E7 and E8, before any product code. The rest can follow during v1.

**Pivot rule:** if no neural voice reaches R ≥ 1.2 at the 1.0 band on the ~$200 phone after 20 minutes of sustained synthesis, reposition v1 around the system voice (and system engines such as Marmalade TTS), keep the neural engines opt-in, and lead with reading quality and reliability. **Applied (owner, 9 Dec 2026)** after the Phase 5 gate's phone run: on the R-budget phone (Dimensity 6080, Mali-G57) Kokoro on the GPU measured R_cool 0.43 and Phonon 0.84 to 0.93; the store copy (L1) leads with the phone's voice and reliability, and natural voices stay opt-in for phones that measure Live.

| # | Experiment | Method | Decides |
|---|---|---|---|
| **E1** | Throughput, throttling and battery | Kokoro GPU, Kokoro CPU, Phonon and the system voice at 1.0, 1.5 and 2.0 speaking rate. 20 minutes each to include throttling. Record R over time and mAh per listening hour. | Default voice per device class. Tier thresholds and the 0.7 throttle factor. Whether faster speech is cheaper to generate, and so whether the 1.5 band moves into v1. Whether Phonon ships in v1. |
| **E2** | GPU stability | 1,000 synthesis calls on Mali and PowerVR. Count crashes and noisy or garbled output. | GPU allow/deny list by GPU vendor. Whether `:synth` moves into v1. |
| **E3** | Placeholder playlist under platform pressure | 30 minutes, screen off, synthesis deliberately slower than playback. Force Doze (`adb shell dumpsys deviceidle force-idle`) and enable Android 17 strict background audio. | Whether §7 holds as designed, the stuck-buffering timeout, and the window size. |
| **E4** | Gapless playback | Capture played audio and compare it with the concatenated segment files at 1x and 2x, including items appended late. | Per-sentence playlist versus the concatenating `DataSource` (Plan B, §7). |
| **E5** | Phoneme limit and fragment intonation | Find the real per-call limit. Listen to fragments that end with a comma instead of a period. | The split threshold in §4.1, and the v1.1 polish. |
| **E6** | Cancel when idle | Call `cancel()` with nothing running, then synthesize. | Whether the actor needs an `active` flag. |
| **E7** | Word timestamps | Check whether `AudioResult`/`AudioChunk` carry `WordTimestamp` entries for Kokoro and Phonon on Android, and how accurate they are against the audio at 1.0 and 1.5 speaking rate. | Real versus estimated word highlighting, per engine. |
| **E8** [new] | androidx.pdf text geometry | Confirm per-line or per-glyph bounds, font size and outline (chapters) access, on minSdk 28 and on the latest Android. | Whether androidx.pdf is enough for Clean Reflow, or PdfBox-Android is needed. |
| **E9** [new] | Waiting `open()` cancellation | Measure seek latency while placeholders block (I13). | The wait loop's timeout and cancellation hook. |
| **E10** [new, v1.1] | `:synth` process importance | `dumpsys activity processes` with the screen off for 30 minutes. | Bind flags for `:synth`. |
| **E11** [src 12-02] | ML Kit GenAI TTS via AICore | On whichever test phones support it: availability check, time to first audio, R, voice quality, word timings, behavior with the screen off. | Whether it becomes the top rung in the `play` flavor, and in which release. |

Record every result in this document, with the device, Android version, app commit and raw numbers, and update the affected defaults.

---

## 20. Open questions and risks

### Unverified facts the design depends on

| Claim | Status | Resolved by |
|---|---|---|
| MediaPipe TTS task exists with `.litertlm` bundles for Kokoro-82M, PocketTTS 100M and Phonon 31M; announced Nov 10, 2026 | [doc, per review] | Re-check when pinning the dependency |
| `speakingRate` range and default 1.0 | [doc]; pages disagree: (0.0, 4.0] vs [0.1, 4.0] [src 12-02]. Only 1.0 and 1.5 are used, so either is fine | E1 |
| Kokoro bundle returns `WordTimestamp` | [src 12-02] (HF card says yes; earlier API-reference reading said no) | E7 |
| ML Kit GenAI TTS via AICore: speed, voices, device coverage | [src 12-02] | E11 |
| Generation cost scales with output length | [unverified] (LiteRT bucketing may cancel the saving) | E1 |
| MediaPipe `cancel()` is thread-safe and stops inference within milliseconds | [doc] | E6 |
| androidx.pdf `1.0.0-beta01`, minSdk 28 backport, `SandboxedPdfLoader` runs out of process | [doc] / [unverified] | E8, merged manifest |
| Media3 idle foreground timeout, stuck-buffering detection API | [doc, per review] / confirmed in Media3 1.11.1 source (§7, P4-08a) | E3 |
| Android 17 blocks background restarts; `set-enable-hardening` command | [doc, per review] | E3 |
| Kokoro bundle size (295 MB `int8_gpu_fp16` per HF card vs 351 MB `int8_gpu`) and RAM (300 to 945 MB) | [src 12-02] / [doc]; likely two different files | Download and measure |
| Kokoro phoneme limit about 124 per run | [doc, per review] | E5 |

### Open decisions

| Decision | Default in this draft | Decide when |
|---|---|---|
| minSdk | 28 (androidx.pdf backport floor; MediaPipe needs 26 [doc]) | Before the first commit |
| `GPL-3.0-only` or `-or-later` | `-or-later` | Before the first commit |
| GPLv3 section 7 exception for Play libraries | Add one | Before accepting outside contributions |
| Phonon in v1 | Yes if E1 shows Kokoro is not Live at 1.0x on budget phones | After E1 |
| 1.5 band in v1 | No, unless E1 shows cost scales with output length | After E1 |
| `:synth` in v1 | No, unless E2 shows Mali GPU crashes and CPU fallback isn't enough | After E2 |
| Word highlighting | On by default only for engines with confirmed real timestamps; estimated elsewhere | After E7 |
| ML Kit GenAI TTS as top rung (`play` flavor only) | Not in v1; evaluate | After E11 |

### Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Kokoro is too slow on budget phones | Studio voice is flagship-only | Tiers (§11.3), Phonon, honest "Prepare-ahead" |
| Clean reflow quality | Users judge the app by whether it reads footers aloud | Golden corpus (§4.7), E8 early, PdfBox fallback |
| androidx.pdf beta API churn | Rework in `:app` | `PdfTextSource` wrapper, pin the version |
| Scope is large for one developer | The repo never ships | v1 / v1.1 split (§1); v1.1 is behind v1 interfaces |
| F-Droid rejects the MediaPipe binary | No F-Droid listing | Ask early (§15); GitHub releases still work |
| 16 KB memory page size: Play requires app updates with native code to support 16 KB pages from 2027-02-01 [src 12-02] | Play updates blocked | Check the ELF segment alignment of MediaPipe's `.so` files and our JNI stub (`zipalign -c -P 16 -v 4` and `llvm-objdump -p`), and test on a 16 KB emulator image. If MediaPipe isn't aligned, raise it upstream early. |
| Name collision with existing store apps | Rename churn after launch | Pick the final name before the repo goes public; keep package and module names neutral until then |

---

## 21. Glossary

| Term | Meaning |
|---|---|
| **R** | Generation rate: seconds of audio produced per second of wall-clock time. R = 1 / RTF. |
| **RTF** | Real-time factor: seconds of compute per second of audio. |
| **C** | Consumption rate: ExoPlayer playback speed, `userSpeed / renderBand`. |
| **Render band** | The speaking rate audio is generated at (1.0, and 1.5 from v1.1). |
| **Speech unit** | The smallest piece of text synthesized in one call: a sentence or a clause of a long sentence. |
| **Segment** | One synthesized WAV file plus its JSON metadata. Usually one unit. |
| **Placeholder** | A playlist item whose data source waits until its segment is ready. |
| **Epoch** | A counter increased on every seek or speed band or voice change; results from older epochs are cached but never played out of order. |
| **Anchor** | `(page, charStart, charEnd)` in the extracted PDF text. |
| **Tier** | Live, Prepare-ahead or Unavailable, per voice, band and speed on this phone. |
