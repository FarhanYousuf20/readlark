# A1 Tech decisions (ADRs)

Dec 2, 2026

Phase 3 condenses the reviewed architecture document (`docs/ARCHITECTURE.md`, the source of truth) into the playbook's A1–A8. Values the device tests would settle are marked *(A)*.

## Stack at a glance

Kotlin 2.5 · Jetpack Compose (Material 3) · MVVM with one-way data flow · Hilt 2.60 · Navigation Compose · Room + DataStore · Media3 (ExoPlayer, MediaSessionService) · AndroidX PDF · MediaPipe Tasks Audio (TTS) + Android TextToSpeech · DownloadManager / Play Asset Delivery · minSdk 28, targetSdk 36 · **no backend**.

Versions read from Maven Central on 2026-12-02: Kotlin 2.5.0, kotlinx-coroutines 1.11.0, Hilt 2.60.1, KSP 2.3.14, PdfBox-Android 2.0.27.0 (fallback only), detekt 1.23.8. Google's Maven (AndroidX, Media3, AGP, MediaPipe) was not reachable from here: pin exact versions at the first commit, and never use `latest.release`. Media3 is pinned at 1.11.1 (P4-08a, 5 Dec 2026; the version spike E3 and E4 ran on). MediaPipe `tasks-audio` is pinned at 1.2.2 (P5-01, 6 Dec 2026; the spike's version). Its usage logging (`com.google.android.datatransport`, Firebase encoders) is excluded from every configuration: it is telemetry and would add the INTERNET permission (A6). TTS never calls it, and of MediaPipe's native code the app ships only `libmediapipe_tasks_audio_jni.so` for arm64-v8a, the one library TTS loads.

Pinned at the first build (P1-01, 2026-12-04): AGP 9.5.3, Gradle 9.6.0 (daemon on JDK 21), Compose BOM 2026.02.01, core-ktx 1.19.1, lifecycle-runtime-ktx 2.11.1, activity-compose 1.13.0, JUnit 5.13.4, plus `kotlin-metadata-jvm` 2.5.0 on Hilt's processor path (decision log). P1-03 added Robolectric 4.17, org.json 20240303 (tests) and lint 32.5.3 (the lint that runs with AGP 9.5.3). P1-06 added Roborazzi 1.81.0 (with its ATF 4.1.1 accessibility check) for component and screen goldens. P4-14b added the AboutLibraries Gradle plugin 15.3.0 (`com.mikepenz.aboutlibraries.plugin.android`, Apache-2.0; build time only, no runtime library) for the Licences list (owner, 6 Dec 2026). The full list is `gradle/libs.versions.toml`.

## Architecture decision records

Each row is one ADR: context, options considered, decision and consequences.

| ADR | Context | Options considered | Decision | Consequences |
| --- | --- | --- | --- | --- |
| 01 Language | Solo Android developer; portfolio value | Kotlin, Java, Flutter, React Native | **Kotlin** | Native APIs (Media3, MediaPipe) with no bridge; competitor Aloud's WebView extraction shows the cost of a cross-platform layer |
| 02 UI toolkit | Reader, highlight overlay, settings | Compose, Views | **Jetpack Compose + Material 3** | Modern showcase; PDF page view wraps AndroidX PDF's view where needed |
| 03 Pattern | Long-lived playback state shared by UI, notification and car | MVVM + UDF, MVI, MVP | **MVVM with one-way data flow**; `StateFlow` from ViewModels; playback state owned by `PlaybackService`, observed through `MediaController` | One source of truth for playback; UI survives process death |
| 04 DI | 10 modules, two processes in v1.1 | Hilt, Koin, manual | **Hilt** | Compile-time checks; minimal graph in `:synth` (v1.1) |
| 05 Navigation | 6–8 screens, one deep link (open a PDF) | Navigation Compose, custom | **Navigation Compose** with type-safe routes | Simple; deep links from share intents. P2-01: routes are `@Serializable` types in `:app/navigation` (Navigation Compose 2.10.2); sheets and the LB5 dialog are typed `SheetRoute`s held in the opening screen's saved state, not back-stack destinations, because Navigation Compose has no Material 3 bottom-sheet destination and sheets never stack (U1) |
| 06 Local storage | Library, positions, segment index, extraction cache, settings | Room, SQLDelight, files | **Room** (3 databases: library/positions backed up, segment index and extraction cache not) + **DataStore** for settings | Clear backup boundary (A3) |
| 07 Background work | Synthesis must run with the screen off during playback | WorkManager, foreground service, JobScheduler | **`mediaPlayback` foreground service** via Media3 `MediaSessionService`; WorkManager only for cache cleanup and for jobs that must finish after process death: PDF extraction (F01) and book removal (F02) (P4-03, decision log 4 Dec 2026) | Allowed by Android 17 background-audio rules; never starts playback from the background |
| 08 Media | Gapless sentence playback, speed, media controls | Media3 ExoPlayer, AudioTrack loop | **Media3 ExoPlayer** with a waiting-placeholder playlist and a chapter-level `SessionPlayer` | Audio focus, Bluetooth, lock screen for free; pin Media3 because `ForwardingSimpleBasePlayer` is `@UnstableApi` |
| 09 PDF | Text with positions, rendering, sandboxing | AndroidX PDF, PdfBox-Android, MuPDF, pdf.js | **AndroidX PDF** (1.0.0-beta01, minSdk 28) behind our `PdfTextSource`; PdfBox-Android only if E8 fails | MuPDF rejected (AGPL); beta API churn contained by the wrapper |
| 10 TTS | Natural offline voice, fallback | MediaPipe TTS, sherpa-onnx, ONNX Runtime + Kokoro, system TTS, cloud | **MediaPipe TTS** (Kokoro, Phonon) + **system TTS**, behind `Synthesizer` | Google-maintained runtime; arm64 only; ML Kit GenAI TTS evaluated later (Play flavor only) |
| 11 SDK levels | AndroidX PDF floor 28, MediaPipe 26, Play requires target 36 | 26, 28, 29 | **minSdk 28, targetSdk 36** | Drops Android 8.x; no thermal listener on 28 (fallback via R drop) |
| 12 Backend | Offline, private, $0 budget | Small server for config/telemetry, none | **No backend.** Models from GitHub releases + Hugging Face mirror, or Play Asset Delivery | No secrets, no servers, no ops; no remote kill switch (A8 explains the trade-off) |
| 13 Processes | TTS native crashes must not stop audio | 1, 2 or 3 processes | **1 process in v1, `:synth` in v1.1** behind `SynthHost` | Moves to v1 if E2 shows Mali GPU crashes |
| 14 Distribution | Reach and trust | Play only, Play + F-Droid + GitHub | **Play (AAB, PAD), GitHub (APK per ABI)**, one signing key; no F-Droid (owner, 13 Dec 2026) | Users can switch channels; F-Droid may object to MediaPipe's prebuilt native code (ask early) |
| 15 Licence | Discourage ad-stuffed clones; reusable TTS wrapper | Apache-2.0, GPLv3, mixed | **GPLv3-or-later app; Apache-2.0 `:tts-*` modules**; GPLv3 section 7 exception for Play libraries | Gradle check stops Apache modules from depending on GPL ones |
| 16 Interface contracts, first versions (P1-07) | The `:testing` fakes need the A4 §3 interfaces before Phase 4 | Sketch only, define now | **Defined now, minimal:** `Synthesizer` + `SynthResult` (`:tts-api`), `SegmentStore` + key, state and pin types (`:segments`), `PdfTextSource` (`:text`). `PdfTextSource.open` takes a `java.net.URI` so `:text` stays free of Android; pages are lines with bounds in points and an optional font size, matching A3 `lineGeometry` and the E8 quick run (androidx.pdf: line bounds, no font size, no outline) | Works with either PDF library the full E8 run picks; time uses `java.time.Clock` for wall time and Kotlin `TimeSource` for elapsed time, so no clock interface module is needed |

## Modules and dependency rules

`:app` → `:playback`, `:text`, `:models`, `:diagnostics`, `:tts-system`, `:tts-mediapipe` (the app wires each engine into `:tts-api`'s `EngineRegistry`, P4-07 and P5-01) · `:playback` → `:segments`, `:tts-api`, `:text` · `:segments` → `:tts-api` · `:tts-mediapipe`, `:tts-system` → `:tts-api` · `:synth-service` (v1.1) → `:tts-api`, `:segments`.

- `:text` is pure Kotlin/JVM: no Android imports, so golden tests run on the JVM.
- Apache-2.0 modules never depend on GPL modules (build check in `build-logic`).
- `:tts-mediapipe` is never class-loaded unless `Process.is64Bit()` on arm64-v8a: its provider checks before `create()` touches a MediaPipe class.
- One `libs.versions.toml`; convention plugins in `build-logic/`; detekt bans default-locale APIs in `:text`.
