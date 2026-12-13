# Implementation plan

Audio Reader v1, written 2 Dec 2026 for building with Claude Code, one task at a time. Each task has an ID, the docs it builds from, and a **Done when** line that a reviewer can check without asking anyone. Run `/task <ID>` to start one.

**Budget:** about 240 hours (12 weeks at 20 hours a week) plus the 14-day closed test, per R2. Hours per phase are estimates [A]. The phase gate at the end of each phase must pass before the next phase starts, except Phase 0, which runs alongside Phases 1 to 3.

**Order (from the playbook):** 0 accounts and approvals, by hand and in parallel. 1 foundation. 2 navigation. 3 every screen by part code. 4 local data and on-device logic. 5 third-party integrations last. 6 hardening and release.

**What "third-party integrations" means here.** Audio Reader has no backend, no accounts, no billing and no analytics (A1 ADR 12, R4). So Phase 5 holds the only outside pieces: the MediaPipe neural voice engine, the model downloads (GitHub and Hugging Face mirrors, Play Asset Delivery) and outbound links. Until then the app runs end to end on the phone's own voice.

**Rules for every task**

- Read the docs listed in the task first. When docs disagree, follow the precedence table in `CLAUDE.md`.
- Write the tests named in the task first, or in the same change. A task is not done while any test it names is red.
- Keep each change small enough to review in 15 minutes. Split a task into subtasks if it grows.
- Update `docs/` in the same change when behaviour changes, and add a line to the decision log in `docs/context/PROJECT_CONTEXT.md`.
- Numbers marked [A] come from the device spike (P0-11). Keep them in one constant each, so the spike result is a one-line change.

| Phase | What | Hours [A] | Gate |
|---|---|---|---|
| 0 | Accounts, approvals, spike | 20 (spread) | Spike results recorded; Play account verified; closed-test testers recruited |
| 1 | Foundation | 30 | CI green; theme, components and debug menu match the design |
| 2 | Navigation | 10 | Every route reachable; process-death restore works |
| 3 | Every screen | 55 | 50 screen folders approved against light.webp and dark.webp |
| 4 | Local data and on-device logic | 75 | A PDF plays end to end with the phone voice, screen off, with resume |
| 5 | Third-party integrations | 25 | Neural voice downloads, verifies, benchmarks and plays |
| 6 | Hardening and release | 25 + 14-day test | Every B2 gate green; store review passed |

---

## Phase 0: Accounts and approvals (by hand, in parallel)

These need a person, take days to clear, or both. Start them on day one. None of them blocks Phase 1 code.

**P0-01 GitHub repository.** Create a public repository, add the GPL-3.0 licence from GitHub's picker, enable Actions, protect `main` (pull request and green checks required). Unzip this starter pack into it and commit.
Done when: the first commit is on `main`, branch protection is on, and `scripts/install-hooks.sh` has been run.

**P0-02 Google Play developer account.** Personal account, $25 one-time fee, identity verification. Note: new personal accounts must run a closed test with at least 12 testers for 14 days before production (check the current rule in L1).
Done when: the account is verified and the app's package name is reserved by creating the app entry.

**P0-03 Closed-test testers.** Recruit 15 or more testers (aim above 12 in case some drop out): friends, a commuter forum, r/androidapps. Collect their Google account emails in a private list, never in the repo.
Done when: 15 names are on the list and each has agreed to keep the app installed for 14 days.

**P0-04 Signing.** Generate the upload key on a personal machine, store it and its passwords in a password manager and one offline backup, enroll in Play App Signing. Publish the certificate SHA-256 fingerprint in the README (A5 AT-10). The same key signs GitHub and F-Droid builds (ADR 14).
Done when: the fingerprint is in `README.md` and the keystore exists in exactly two places, neither of them the repo or CI logs.

**P0-05 Cloud test lab.** Create the cloud test lab project on the free plan (no billing account). Create a service account for CI with the test lab role only. Put its key in GitHub Actions secrets as `CLOUD_TEST_LAB_SA_KEY`.
Done when: a sample instrumented test from Android's template runs on one real phone from a CI job.

**P0-06 F-Droid early question.** *Dropped (owner, 13 Dec 2026): no F-Droid release.* Open a request-for-packaging issue that asks whether MediaPipe's prebuilt native code is acceptable, and whether the `foss` flavor plan (no Play libraries) works (ADR 14, A1).
Done when: the issue link is in the decision log, with the answer once it arrives.

**P0-07 Model mirror.** Confirm the Kokoro-82M and Phonon licences allow redistribution (Apache-2.0 per the architecture). Upload the exact model files to a GitHub release in the repo as the second mirror. Record each file's size and SHA-256 in `docs/ARCHITECTURE.md` §14.
Done when: two mirrors serve byte-identical files whose SHA-256 values are in the docs.

**P0-08 Name and listing basics.** Run the L1 name check; reserve the name on GitHub and as the Play app title. Host the privacy policy (`docs/store/PRIVACY_POLICY.md`, from L1) on GitHub Pages at `https://<owner>.github.io/readlark/privacy/`, and set `readlark.githubOwner=<owner>` in `gradle.properties`: every in-app link comes from it, and release builds refuse to build until it is set (P5-06).
Done when: the name is final in the decision log and the privacy policy URL loads.

**P0-09 Donation link (optional).** Set up GitHub Sponsors (owner, 7 Dec 2026) for the same account as the repository; the app opens `https://github.com/sponsors/<owner>`. The app only opens this link; it never takes payments.
Done when: the URL is in `docs/specs/F10-diagnostics-about-donation.md` or the task is marked skipped.

**P0-10 Test corpus.** Collect the PDFs B2 needs, only with licences that allow sharing in a public repo (public domain books, CC-BY papers): about 50 for golden tests, a 312-page and an 800-page book, scans, a password PDF, broken files for fuzzing. Keep anything without a sharing licence out of git.
Done when: `testdata/README.md` lists every file with its source and licence, and the files are in `testdata/`.

**P0-11 Device spike (Phase 1 gate: "go, spike week first").** Run experiments E1 to E4, E7 and E8 from `docs/ARCHITECTURE.md` §19 on Google's MediaPipe TTS sample, on three cloud lab phones (budget Mali, mid-range Adreno, flagship). Then run the 20-person survey on EPUB.
Done when: the results table in §19 is filled in, every [A] value the spike settles is updated in the docs, R2 is frozen, and the decision log says what changed.

**Phase 0 gate:** P0-01, P0-02, P0-04, P0-05 and P0-11 done. The rest may finish during Phase 6.

---

## Phase 1: Foundation

Docs: `CLAUDE.md`, `docs/architecture/A1-tech-decisions.md`, `docs/ARCHITECTURE.md` §3, `design/README.md`, `design/DESIGN_SYSTEM.md`, `docs/TEST_STRATEGY.md` §1.

**P1-01 Project skeleton.** Create the Gradle project with every module from ARCHITECTURE §3 (`:app`, `:playback`, `:segments`, `:text`, `:tts-api`, `:tts-system`, `:tts-mediapipe`, `:models`, `:diagnostics`, plus `:testing`). Use one `gradle/libs.versions.toml` with exact versions, convention plugins in `build-logic/`, and Hilt.
- Subtasks: module folders and namespaces; convention plugins (android-library, jvm-library, compose, hilt); the licence boundary check (Apache-2.0 modules cannot depend on GPL modules); detekt with the default-locale ban in `:text`.
Done when: `./gradlew build` passes on a clean clone, the licence check fails a deliberate bad dependency, and detekt fails a deliberate `String.lowercase()` without a locale in `:text`.

**P1-02 CI.** GitHub Actions workflow for pull requests: build, unit tests, detekt, lint, Gradle dependency verification, and a pinned-Action check (A5 AT-09). Every Action pinned to a commit SHA.
Done when: a pull request shows these checks, and an unpinned Action or an unknown dependency checksum fails the build.

**P1-03 Theme.** Copy `design/android/Theme.kt` into `:app`, bundle the Manrope fonts from `design/fonts/`, wire light and dark schemes and the extended colours (`deep`, `coral`, `progress`, `on-danger` and the rest). Add a lint rule that fails on a hex colour literal outside the theme package.
Done when: a preview of a token swatch screen matches `design/tokens/tokens.json` value for value, and the hex lint rule fails a deliberate `Color(0xFF...)` in a screen.

**P1-04 Responsive tooling.** A `@ScreenPreviews` annotation that renders small phone (320 dp), the design size (360 x 760 dp), large phone, tablet landscape, foldable, font scale 2.0, and dark. A `ContentColumn` that caps content at 600 dp and centres it.
Done when: one sample screen renders in all seven previews with no clipped text.

**P1-05 Icons.** Collect every icon the screens use (DESIGN_SYSTEM.md lists them) as vector drawables from Material Symbols Rounded; adaptive and monochrome launcher icons.
Done when: an icon gallery preview shows every icon named in DESIGN_SYSTEM.md, and the launcher icon passes on a themed-icon home screen.

**P1-06 Components.** Build every component in DESIGN_SYSTEM.md in `:app/ui/components`: buttons (filled, tonal, text, danger), chips with 48 dp touch area, segmented view switch, book row, mini player, player card, preparing arc, banners, snackbar host (with the TalkBack timeout rule from ACCESSIBILITY.md), dialogs, bottom sheets, empty state, switch row (whole row toggles).
Done when: each component has a Roborazzi test in light, dark and font 2.0, the accessibility checks pass, and a person has ticked each in `design/APPROVALS.md`.

**P1-07 Test kit.** `:testing` module with `FakeSynthesizer` (real-time factor R, delays, crashes), `FakeClock`, `FakeSegmentStore`, `FakePdfSource`, sample books and a `NetworkGuard` test rule (TEST_STRATEGY §6).
Done when: a sample test uses each fake, and `NetworkGuard` fails a test that opens a socket.

**P1-08 Fake data and debug demo menu.** A debug-only drawer (absent from release builds) that opens any screen in any state by its code (for example `RD1-preparing`), and toggles: fake synthesizer speed, thermal state, 32-bit or low-RAM gate, a `pipelineVersion` bump, and the clock.
Done when: every screen code in `design/README.md` is listed in the menu (screens not built yet show a placeholder), and a release build contains none of the menu's classes (checked by a dex scan in CI).

**P1-09 Screenshot pipeline.** Roborazzi setup, the compare-to-design script (SSIM against `design/screens/<code>/light.webp` and `dark.webp`, side-by-side image) and `design/APPROVALS.md` (TEST_STRATEGY §4).
Done when: running the script on the token swatch screen writes a side-by-side image and an SSIM score.

**Phase 1 gate:** CI green on `main`; P1-03 and P1-06 approved against the design.

---

## Phase 2: Navigation

Docs: `docs/ux/U1-IA-and-flows.md`, `docs/specs/00-overview-and-errors.md` (shared rules), A1 ADR 05.

**P2-01 Routes.** Type-safe Navigation Compose routes for Onboarding, Library, Paste, Reader(bookId), Voices, Settings, Storage, Diagnostics, About, Licences, and the sheets (book actions, speed, sleep timer, text size, remove confirm).
Done when: the debug menu opens every route, and a UI test walks every route and back.

**P2-02 Intents.** `ACTION_VIEW` and `ACTION_SEND` for PDFs open the Reader (through import); `text/plain` shares open Paste. Shared PDFs are copied into the library, not kept as URI grants (owner, 4 Dec 2026). Split: 02a intent handling and the copy, 02b the `:e2e` test APK.
Done when: F11-AT09 and F01-AT03 pass with fake import, and an unsupported type shows E-IMP-01.

**P2-03 Back and process death.** Predictive back; sheets close before screens; every screen restores from `SavedStateHandle` (screen, scroll, open sheet).
Done when: a UI test kills the process on each route and returns to the same place and scroll.

**P2-04 Mini player host.** The mini player docked on the Library (U1, U4, PL1 and the LB1 mockup; owner, 4 Dec 2026: not on Settings), with the list ending above it so focus is never hidden (ACCESSIBILITY.md, 2.4.11).
Done when: with a fake playing state the mini player shows on the right routes only, and the last list row can scroll fully above it.

**Phase 2 gate:** P2-01 to P2-04 done; the process-death test is green on API 28 and 36 emulators.

---

## Phase 3: Every screen, by part code

Docs: `design/screens/<code>/spec.md` and the images, `docs/ux/U4-all-screens.md`, the feature spec named in each row, `docs/specs/00-overview-and-errors.md` for copy.

**How to build each screen** (also in `CLAUDE.md` and `/screen`): read the spec and the feature tab, open both images, build with components and tokens only, feed it fake state through its ViewModel's `UiState`, then run the screenshot comparison and get the approval. Real data arrives in Phase 4 without changing the screen.

**Done when (every screen):** Stage 1 match approved for light and dark in `design/APPROVALS.md`; Roborazzi goldens recorded at the design size, 320 dp and font 2.0; accessibility checks pass; every state in the spec's States list is reachable from the debug menu; all copy matches the error catalogue and spec.

Build the shared states first, because every other screen uses them.

| Task | Screen folders | Screen | Feature spec |
|---|---|---|---|
| P3-01 | `SH1-loading` | SH1 Loading | F01 to F11 (shared) |
| P3-02 | `SH2-empty` | SH2 Empty states | F01 to F11 (shared) |
| P3-03 | `SH3-snackbars`, `SH3-dialogs`, `SH3-banners` | SH3 Snackbars, dialogs and banners | F01 to F11 (shared) |
| P3-04 | `SH4-confirm` | SH4 Confirmation with undo (no Undo on remove: build without the mockup's Undo button, decision 4 Dec 2026) | F01 to F11 (shared) |
| P3-05 | `SH5-donation` | SH5 Donation card (once) | F01 to F11 (shared) |
| P3-06 | `LB1-empty`, `LB1-books`, `LB1-font200` | LB1 Library | F02 |
| P3-07 | `LB2-importing` | LB2 Import in progress and failed | F01 |
| P3-08 | `LB3-paste`, `LB3-over` | LB3 Paste text | F01 |
| P3-09 | `LB4-actions` | LB4 Book actions sheet | F02 |
| P3-10 | `LB5-remove` | LB5 Remove book confirm | F02 |
| P3-11 | `RD1-playing`, `RD1-preparing`, `RD1-scan`, `RD1-error` | RD1 Reader, page view | F07, F03 |
| P3-12 | `RD2-reflow`, `RD2-textsize` | RD2 Reader, text view | F07 |
| P3-13 | `PL1-states` | PL1 Mini player states | F03 |
| P3-14 | `PL2-finished` | PL2 Player, end of book | F03 |
| P3-15 | `PL3-live`, `PL3-ahead`, `PL3-phonevoice` | PL3 Speed sheet | F04 |
| P3-16 | `PL4-off`, `PL4-running` | PL4 Sleep timer sheet | F08 |
| P3-17 | `PL5-chapters` | PL5 Chapters sheet | Not in v1 (FR-CHP-01 is v1.1): skip, keep the folder for later |
| P3-18 | `PL6-long` | PL6 Long wait with offer | F04 |
| P3-19 | `VO1-installed`, `VO1-unsupported` | VO1 Voices | F05 |
| P3-20 | `VO2-downloading`, `VO2-wifi`, `VO2-space`, `VO2-failed` | VO2 Voice download | F05 |
| P3-21 | `VO3-running`, `VO3-result` | VO3 Benchmark | F05 |
| P3-22 | `ST1-settings` | ST1 Settings | F09 |
| P3-23 | `ST2-storage` | ST2 Storage | F09 |
| P3-24 | `ST3-diagnostics` | ST3 Diagnostics | F10 |
| P3-25 | `ST4-about` | ST4 About | F10 |
| P3-26 | `ST5-licences` | ST5 Licences | F10 |
| P3-27 | `ON-U3-01`, `ON-U3-03`, `ON-U3-04`, `ON-U3-05`, `ON-U3-06`, `ON-U3-07`, `ON-U3-08`, `ON-U3-09` | Onboarding (U3 flow). `ON-U3-02` is Android's own file picker, so it is not built | F11, U3 |

**Phase 3 gate:** all 50 app-drawn v1 screen folders approved (56 minus PL5, which is v1.1, ON-U3-02, which is Android's file picker, and SY1 to SY4, which Android draws and P4-08 checks).

---

## Phase 4: Local data and on-device logic

Docs: `docs/ARCHITECTURE.md` §4 to §13 and §18, `docs/architecture/A3-data-model.md`, the feature specs F01 to F11, `docs/TEST_STRATEGY.md` §2, §3, §7.

**P4-01 Databases and settings.** Room: library and positions (backed up), segment index and extraction cache (not backed up); DataStore for settings. Export schemas. Backup rules per I9.
Done when: M1 baseline migration test and AT-07 pass; I9 instrumented directory test passes.

**P4-02 Text pipeline (`:text`).** Clean, dehyphenate, normalize, segment, anchors; rule-based sentence splitter with the abbreviation list; golden tests (ARCHITECTURE §4).
Done when: U01 to U08 and F06-AT01 to AT08 pass, including the `tr`, `bn` and `ar` locale runs.

**P4-03 PDF text source.** `PdfTextSource` over AndroidX PDF: incremental extraction (current page plus 3 first), per-page budget, failure isolation, scan detection.
Done when: F01-AT05, F01-AT08 and F06-AT08 pass, and the 800-page book gives first text in under 2 s on the emulator.

**P4-03b PDF text on older phones (owner, 4 Dec 2026).** androidx.pdf gives no page text below Android 12 with SDK extension 13, so `DevicePdfTextSource` routes those phones to PdfBox-Android in the isolated `:pdf` process (A5 T-01).
Done when: PdfExtractionTest passes through both readers on API 28 and API 36, and PdfProcessTest shows the isolated `:pdf` process.

**P4-04 Import.** Picker, share, paste; content hash identity; copy into app storage; E-IMP errors; space checks.
Done when: F01-AT02, AT04, AT06, AT07 and U27, U28 pass.

**P4-05 Library.** Order, remove (rows and files for the docSha), missing file handling.
Done when: F02-AT01 to AT06 pass.

**P4-06 Segment store (`:segments`).** Atomic writes, content-addressed keys, pins, LRU at 300 MB, free-space checks.
Done when: U09 to U12, I2, I3 and I12 tests pass.

**P4-07 Phone voice (`:tts-api`, `:tts-system`).** `Synthesizer` interface, engine registry, WAV writer, resampler to 24 kHz mono, system TTS wrapper, E-TTS-03 when no engine exists.
Done when: U25 passes and F05-AT01 plays a PDF in airplane mode on the emulator.

**P4-08 Playback (`:playback`).** Scheduler with priorities, `AwaitingSegmentDataSource` and the waiting-placeholder playlist, `SessionPlayer` and the timeline, `PlaybackService` with Media3, audio focus, noisy handling, the notification layout (SY1 to SY3) and the share sheet entry (SY4).
Done when: U13 to U17, I1, I4, I5, I13, the command race fuzz, UF4 to UF7 and F03-AT03 to AT10 pass, and SY1 to SY4 are checked against their images.

**P4-09 Speed and tiers.** Render bands, speed changes inside a band, the tier gate (phone voice tiers for now), stall counter, Prepares-ahead caption and wait estimate.
Done when: U20, U22, U24, F04-AT01 to AT05 pass.

**P4-10 Reader and highlighting.** Page view with the highlight overlay driven from `currentPosition` once per frame, Text view from the same speech units, tap to read, scroll-away chip, render failure handling.
Done when: F07-AT03 to AT06, AT08 to AT10 pass on the emulator; F07-AT01 and AT07 are queued for the cloud lab.

**P4-11 Sleep timer.** Presets, end of chapter, +15 min, fade, monotonic clock.
Done when: U18, U19 and F08-AT01 to AT08 pass.

**P4-12 Thermal and battery.** Thermal ladder, Cooling down state, low battery behaviour (ARCHITECTURE §12).
Done when: F04-AT06 passes with simulated thermal states.

**P4-13 Settings and storage.** Theme, Hide title, cache size and clear, "Keep library out of backups" with the database move at next start (WAL checkpoint, copy, fsync, rename, delete, journal).
Done when: F09-AT01 to AT08 and M4 pass.

**P4-14 Diagnostics, About, licences, donation card.** Ring log (5 MB, 7 days, no book data), Share diagnostics, licences from the licence plugin plus model and font entries, donation card rule.
Done when: F10-AT01 to AT08 pass (links open a placeholder URL until P5-06).

**P4-15 First run.** ON1, empty Library, ON2 timing rule (offer only; the download is wired in P5-05).
Done when: F11-AT01 to AT05, AT07 and AT09 pass.

**Phase 4 gate:** on a cloud lab phone, a 312-page PDF plays for 60 minutes with the screen off on the phone voice, with 0 stops, and resumes at the same sentence after a process kill (F03-AT01, AT03). All Phase 4 tests green in CI.

---

## Phase 5: Third-party integrations, last

Docs: `docs/ARCHITECTURE.md` §11, §14, §15, `docs/specs/F05-voices.md`, `docs/architecture/A5-threat-model.md`.

**P5-01 Neural voices (`:tts-mediapipe`).** MediaPipe TTS wrapper for Kokoro and Phonon, arm64 only, never class-loaded unless `Process.is64Bit()`; crash fingerprinting and the engine ladder.
Done when: U21, U23 and F05-AT07 pass, and one sentence renders on an arm64 cloud lab phone.

**P5-02 Model download, `foss` flavor.** `DownloadManagerSource` with the two mirrors, resumable download, SHA-256 check, Wi-Fi only setting, space check, E-DL errors.
Done when: U26, F05-AT03 to AT05, AT08 and A5 AT-03 pass against the local test server.

**P5-03 Model delivery, `play` flavor.** `AssetPackSource` with Play Asset Delivery, same verification.
Done when: the fake asset pack manager test passes and an internal-track install delivers and verifies the model.

**P5-04 Benchmark and tiers.** Per-voice benchmark (15 s or less) that stores tiers per band; default voice choice (ARCHITECTURE §11.3).
Done when: F05-AT06 and F04-AT03 pass on the cloud lab phones, and I8's 20-minute soak passes per tier boundary.

**P5-05 Voice flows.** VO1 to VO3 and ON2 wired to the real download and benchmark; switch at the next sentence boundary.
Done when: F05-AT02, AT09, F11-AT04 to AT06 and UF10 pass.

**P5-06 Outbound links.** Source code, issue template with diagnostics, donation link, privacy policy. No other network use.
Done when: F10-AT07 and A5 AT-06 pass.

**Not built, by decision:** sign-in, accounts, payments, ads, analytics or crash-reporting SDKs, cloud voices. Any task that adds one needs a decision log entry first.

**Phase 5 gate:** the neural voice downloads, verifies, benchmarks and plays on R-budget and R-mid; AT-01 to AT09 pass.

---

## Phase 6: Hardening and release

Docs: `docs/TEST_STRATEGY.md` §8 to §11, `docs/architecture/A8-reliability-handbook.md`, the L1 store kit and L2 launch plan (`docs/launch/`).

**P6-01 Performance.** Baseline profile, R8, startup work moved off the main thread, APK size check.
Done when: every budget in TEST_STRATEGY §9 passes on R-budget and R-mid.
Split (9 Dec 2026): **a** R8 and resource shrinking for release, and the APK size check; **b** a macrobenchmark and baseline-profile module with the startup and frame-timing benchmarks; **c** startup work off the main thread; **d** instrumented timers for first audio, large-file first audio and control response. Measured on the owner's phone as R-budget, R-mid not run; highlight sync (A2DP capture) and battery (mid-range, 60 min) wait for the cloud lab and the release checklist (owner).

**P6-02 Soaks and device matrix.** Full soaks and the release device list (TEST_STRATEGY §10).
Done when: F03-AT01, F04-AT07, F09-AT09 and the I11 soak pass on every R-profile phone.

**P6-03 Platform compliance.** targetSdk 36, 16 KB page size (E-16k), strict background audio (E-strict), foreground service type declaration.
Done when: those emulator profiles pass and Play's pre-launch report shows no warnings in these areas.

**P6-04 Accessibility on devices.** The five device checks in `design/ACCESSIBILITY.md`.
Done when: all five are ticked in the release issue.

**P6-05 Release builds.** Signing from CI secrets, per-ABI APKs for GitHub, AAB for Play, reproducible build, versionCode scheme `base x 10 + abiIndex`.
Done when: the APKs and the AAB build from one tag and the build reproduces byte for byte (no F-Droid, owner 13 Dec 2026).
Signing (owner, 12 Dec 2026): by hand on the maintainer's computer (`scripts/sign-release.sh`), not from CI secrets, as A5 T-12 requires; the build makes unsigned artifacts.

**P6-06 Store kit.** Listing, screenshots, data safety ("no data collected"), content rating, privacy policy, from L1.
Done when: every item on the L1 checklist is ticked.

**P6-07 Closed test.** 12 or more testers for 14 days on the closed track; fix every P0 bug they find.
Done when: 14 days have passed with 12 or more opted-in testers, no P0 bug is open, and Play allows production access.

**P6-08 Launch.** Run the pre-release manual checklist (TEST_STRATEGY §11), then follow L2.
Done when: v1.0.0 is live on Play and GitHub Releases, with the same version and fingerprint (no F-Droid, owner 13 Dec 2026).

---

## Traceability

Every acceptance test in `docs/specs/` appears in a task's Done when line or in its feature's task. `/spec-check <F-number>` lists any acceptance test that no task or test file mentions.
