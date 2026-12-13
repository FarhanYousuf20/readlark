# B2 Test strategy

Dec 2, 2026

## 1. Scope and principles

This strategy covers the v1 app described in the Architecture and the [B1 feature specs](https://claude.ai/artifact/FXxa3RH3vLeEkKCpYdoMbf). It has one job: prove the four promises the app makes to a commuter. Audio never stops by itself, the place is never lost, nothing leaves the phone, and every screen looks like the design.

**Principles**

- **Every invariant has a test, and every acceptance test has a home.** Each of the 13 invariants (I1 to I13, architecture §18) has a named test (table at the end of section 2), and all 96 B1 acceptance tests are mapped in section 12. A spec change without a mapped test is not done.
- **Fakes, not mocks.** `FakeSynthesizer` (configurable real-time factor R, delays, crashes), `FakeClock`, `FakeSegmentStore` and `FakePdfSource` live in a shared `:testing` module. Mocking libraries are allowed only for Android framework edges.
- **Most tests run on the JVM.** `:text`, the timeline, the scheduler rules, the tier gate and the sleep timer are pure Kotlin. They run in seconds on every commit.
- **Device truth comes from the cloud test lab.** The owner has no Android phone, so instrumented and soak tests run on emulators in CI and on real phones in the cloud test lab (decided 2 Dec 2026). Numbers marked \[A\] may change after the device spike (E1 to E4); the spec value stands until then.
- **No server, no accounts, no analytics.** There are no backend tests to write (section 6). Privacy is tested instead: no network outside model downloads, no book text in logs.

**Test pyramid and where each layer runs**

| Layer | Share of tests | Tools | Runs on | When |
| --- | --- | --- | --- | --- |
| Unit (domain rules) | about 65% | JUnit 5, Kotest property tests, kotlinx-coroutines-test | JVM | Every commit, under 2 min |
| ViewModel | about 10% | JUnit, Turbine, coroutines-test, fakes | JVM | Every commit |
| Screenshot | about 8% (56 screens x 2 themes, plus font 200%) | Roborazzi on Robolectric, Compose previews | JVM | Every pull request |
| UI and flow | about 10% | Compose UI test, UI Automator, Media3 test utils | Emulator (API 28, 34, 36) in GitHub Actions | Every pull request |
| Migration and storage | about 3% | Room MigrationTestHelper, instrumented file tests | Emulator | Every pull request |
| Attack and privacy | about 2% | Fuzz corpus, network monitor, `bmgr`, `dumpsys` | Emulator plus CI jobs | Nightly and before release |
| Performance and soak | about 2% | Macrobenchmark, TeeAudioProcessor capture, 60-minute soaks | Cloud test lab real phones | Nightly (short) and before release (full) |

**Cost.** Everything above fits $0 a month: GitHub Actions is free for public repositories, and the cloud test lab's free daily quota covers the nightly short runs \[A: confirm the current free quota before Phase 6\]. Full soaks run only before a release.

## 2. Unit tests for domain logic

Every rule below gets its own named test class. Boundaries are tested on both sides (for example 500,000 and 500,001 characters). Where a rule has an input space, it gets a property test with at least 1,000 generated cases.

| # | Module | Rule under test | Source | Kind |
| --- | --- | --- | --- | --- |
| U01 | `:text` | Sentence splitter: abbreviations (Dr., e.g., U.S.), decimals, ellipses, quotes and initials never end a sentence | Arch §4.5 | Golden + table |
| U02 | `:text` | Dehyphenation: join a broken word unless the joined form is not a word and the hyphenated form is ("infor-"+"mation" joins, "self-"+"aware" keeps the hyphen) | F06 | Table |
| U03 | `:text` | Header, footer and page-number removal by repeated-line detection across pages | F06, FR-TXT-01 | Golden |
| U04 | `:text` | Links and reference marks: URLs speak as "link", bracketed numbers \[12\] are dropped | F06 | Table |
| U05 | `:text` | No SpeechUnit is longer than 124 estimated phonemes; long sentences split at the best clause boundary | F06 | Property |
| U06 | `:text` | Output is byte-identical under default locale `tr`, `bn`, `ar` and `en` (I10) | Arch §4.4 | Golden x 4 locales |
| U07 | `:text` | A malformed page yields an error for that page only; other pages extract (I11) | F06 | Table |
| U08 | `:text` | Per-page budget: a page over about 2 s or 200k characters is marked failed and skipped \[A\] | Arch §4.3 | Table |
| U09 | `:segments` | Segment key changes when any key input changes (text, voice, model fingerprint, band, pipelineVersion) and not otherwise (I12) | Arch §8.3 | Property |
| U10 | `:segments` | A pinned segment is never evicted; LRU evicts oldest unpinned first; total stays at or under 300 MB (I3) | Arch §8.4, NFR-SIZE-02 | Property (eviction fuzz) |
| U11 | `:segments` | A partially written file is never reported ready; length check on open (I2) | Arch §8.2 | Table + fault injection |
| U12 | `:segments` | Free-space check before every write: if less than 200 MB would stay free after it (F09), evict the oldest unpinned segments (E-STO-01); if even all of them would not make room, evict nothing, pause and raise E-STO-02 | F09 | Table |
| U13 | `:playback` | Timeline: reported position only moves backwards on a user seek, with estimates 20% off both ways at 2x (I4) | Arch §9 | Property |
| U14 | `:playback` | Placeholder window keeps the player out of ENDED before the document ends at R = 0.6, 1.0, 3.0 and a drop halfway (I1) | Arch §7 | Scenario with FakeSynthesizer |
| U15 | `:playback` | Scheduler priority: current sentence, then lookahead, then prepare-ahead; stale work cancelled after a seek | Arch §5.3 | Scenario |
| U16 | `:playback` | Navigation: in-app tap = sentence, long-press = paragraph; headset, car and watch = ±30 s; 30 s seeks snap to the start of the sentence they land in | F03 | Table |
| U17 | `:playback` | Resume lands at the start of the saved sentence; after a pipelineVersion bump, within one sentence (anchor remap) | F03, G3 | Table |
| U18 | `:playback` | Sleep timer: fires at the first sentence end at or after the deadline, 2 s fade; time counts only while playing; +15 min adds and caps at 3 h; monotonic clock only, so clock and time-zone changes do nothing | F08 | Table with FakeClock |
| U19 | `:playback` | End-of-chapter timer stops after the chapter's last unit and saves the next chapter's first sentence | F08 | Table |
| U20 | `:playback` | Stall counter: 3 stalls in 10 minutes raises the one-tap offer; the voice never changes without a tap | F04 | Table with FakeClock |
| U21 | `:tts-api` | Capability gate: not 64-bit or under the RAM threshold means system voice only; ON2 and Download never offered | Arch §11.2, F05, F11 | Table |
| U22 | `:tts-api` | Tier gate: the slider never marks a speed Live that the benchmark measured too slow (I8) | Arch §11.3 | Property over tier boundaries |
| U23 | `:tts-api` | Engine ladder: two synthesis crashes step down once; buffered audio is untouched | Arch §11.4 | Scenario |
| U24 | `:tts-api` | Render band selection for a speed; a change inside the band is a player speed change only | Arch §6 | Table |
| U25 | `:tts-api` | WAV writer and resampler: 24 kHz mono header correct; resample round-trip error under a fixed bound | Arch §5.5 | Golden |
| U26 | `:models` | Download needs free space of 2.1 x size + 200 MB; SHA-256 mismatch deletes the file and tries the next mirror; E-DL-03 after the last | F05 | Table |
| U27 | `:app` domain | Import identity: same content hash = same book, no second row, "Already in your library" | F01 | Table |
| U28 | `:app` domain | Paste limit: 500,000 characters saves; 500,001 disables Save with the over-limit message | F01 | Boundary |
| U29 | `:app` domain | Library order: most recently opened first; removing a book removes every row and file for its docSha | F02 | Table |
| U30 | `:app` domain | Theme resolution: System follows the OS, Light and Dark override | F09 | Table |
| U31 | `:app` domain | Donation card: shown from 10 h of listening on the next Library visit, never in the Reader or while preparing, never again once dismissed | F10 | Boundary (9 h 59 min, 10 h) |
| U32 | `:diagnostics` | Ring log: at most 5 MB, entries older than 7 days dropped, book titles, file names and text never written | F10, NFR-PRV-01 | Table + property (random titles never appear) |
| U33 | `:app` domain | ON2 (voice offer) only after 60 s of listening, never as a dialog; Not now hides it for good | F11 | Table |
| U34 | build | versionCode scheme `base x 10 + abiIndex` is the same on every channel and always increases | Arch §15 | Table |

**Invariant coverage**

| Invariant | Primary test | Layer |
| --- | --- | --- |
| I1 never ENDED early | U14 with FakeSynthesizer | Unit |
| I2 no partial WAV opened | U11, writer killed at random points | Unit + instrumented |
| I3 pinned segment never deleted | U10 eviction fuzz; F09-AT04 | Unit + UI |
| I4 position never jumps back by itself | U13 | Unit (property) |
| I5 no automatic `play()` | Lint rule plus E-strict emulator run | Build check |
| I6 synth crash never interrupts buffered audio | v1: U23 (synthesis exception). v1.1: `kill -9` on `:synth` 50 times | Unit, then instrumented |
| I7 one gap of 150 ms or less at a sentence end | TeeAudioProcessor capture in UF8 | UI |
| I8 never offer a Live speed that is too slow | U22 plus 20-minute soak per tier boundary | Unit + soak |
| I9 backup and cacheDir rules | AT-07 and M4 | Attack + migration |
| I10 locale-independent text output | U06 | Unit (golden) |
| I11 parse failure never stops playback | U07 plus malformed corpus during a playback soak | Unit + soak |
| I12 every audio input changes the key | U09 | Unit (property) |
| I13 waiting `open()` returns within 200 ms of cancel | Instrumented: repeated seeks with all placeholders blocked, measure seek to load start | Instrumented |

**Other required tests from architecture §18.** Command race fuzz: 1,000 random seek, speed and voice commands against FakeSynthesizer with random delays; the right audio always plays, nothing deadlocks, and the stale-work ratio is logged. Runs nightly on the JVM.

## 3. ViewModel tests

Each ViewModel exposes one `StateFlow<UiState>` and takes user events as functions. Tests drive it with fakes and read the state with Turbine. Every ViewModel test class covers the same six checks, then its own states.

**The six checks for every ViewModel**

1. **Every state in the B1 states table is reachable** and renders the right UiState (one test per row).
2. **Process death:** state rebuilt from `SavedStateHandle` plus the database matches the state before death.
3. **Duplicate taps:** two identical events within 600 ms cause one action (one import, one download, one remove); play/pause is never debounced (B1 shared rules).
4. **Error mapping:** each failure from a fake maps to the exact error code in the B1 error catalogue (E-IMP, E-DL, E-TTS, E-STO) and its copy key.
5. **Cancellation:** leaving the screen cancels its work; no state is emitted after `onCleared`.
6. **No blocking calls on Main:** tests run with `StandardTestDispatcher` and fail on any real I/O.

**Per ViewModel**

| ViewModel | Screens | Specific checks |
| --- | --- | --- |
| `LibraryViewModel` | LB1, LB4, LB5, SH5 | Order by last opened; remove the playing book stops playback; donation card rule; empty state with three actions |
| `ImportViewModel` | LB2, LB3 | Duplicate import shows "Already in your library"; paste limit boundary; scan-only and password PDFs map to E-IMP-04 and E-IMP-02 |
| `ReaderViewModel` | RD1, RD2 | Page and Text view keep the same sentence; scroll-away chip appears after manual scroll and returns on tap; render failure shows inline error while audio continues |
| `PlayerViewModel` | PL1 to PL6, mini player | Play button label follows state; preparing estimate is announced once; Live, Prepares ahead and Phone voice tags follow the tier gate; speed presets |
| `SleepTimerViewModel` | PL4 | Presets, +15 min cap, end of chapter, cancel; time left survives process death |
| `VoicesViewModel` | VO1 to VO3, ON2 | Unsupported phone shows E-DL-05 and no Download; space check; Wi-Fi only; benchmark result stored per band |
| `SettingsViewModel` | ST1, ST2 | Theme switch; clear cache keeps pinned audio; "Keep library out of backups" schedules the move for next start; Hide title |
| `DiagnosticsViewModel` | ST3 | Shared file has no book data; size and age limits |
| `OnboardingViewModel` | ON-U3 | One screen, no permission prompt; share intent skips ON1; cancel picker goes to empty Library |

The media session itself is not a ViewModel. It is tested through `MediaController` in the UI layer (section 5) and through Media3's `TestPlayerRunHelper` for player state.

## 4. Screenshot tests against the design images

The design handoff has 56 screen folders, each with `light.webp`, `dark.webp`, `spec.md` and `screen.html` (`design/screens/<code>/` in the starter pack). Screenshot tests check the app against those images in two stages, because a Compose render and an HTML mockup will never match pixel for pixel.

**Stage 1: design match (once per screen, when it is built)**

- Each screen gets a Roborazzi test that renders it with fake data that matches the mockup (same titles, times and percentages), at 360 x 760 dp (the size of the design images), in light and dark.
- A script places the render next to the design image and computes a perceptual difference (SSIM). It also overlays an 8 dp grid.
- Pass: SSIM 0.90 or more \[A: tune after the first three screens\], and a person looks at the side-by-side and ticks it. The tick is a line in `design/APPROVALS.md` with the screen code and date.
- Typical misses it catches: wrong token colour, wrong spacing step, missing icon, text style off by one step.
- Tool (P1-09): `scripts/compare-to-design.sh <code>` runs `DesignCompareTest` (Robolectric render at 2x, SSIM on luma with a 7 x 7 window) and writes the side-by-side to `app/build/design-compare/<code>/`. The threshold lives in `DesignCompare.SSIM_THRESHOLD`. Stage 2 goldens use `shootScreen` and go to `app/src/testDebug/screenshots/screens/`.

**Stage 2: regression (every pull request after that)**

- The approved render becomes the golden image. Any later change over 0.5% of pixels fails the build until someone re-records on purpose.
- Each screen is also recorded at font scale 2.0 and at the smallest width (320 dp), so clipping shows up in review.

**What is covered where**

| Screens | How |
| --- | --- |
| LB, RD, PL, VO, ST, SH, ON (50 folders; PL5 is v1.1 and ON-U3-02 is Android's own file picker) | Roborazzi on the JVM, both stages |
| RD1 and RD2 with a real PDF page | Instrumented screenshot on the emulator, because the PDF renderer needs the device. The highlight-to-page contrast of at least 1.3:1 in dark theme is measured here (F07-AT10) |
| SY1 to SY4 (notification, lock screen, metadata, share sheet) | Drawn by Android, so they cannot match the mockup exactly. UI Automator captures them on the emulator at API 28, 34 and 36; a person checks content and order of buttons against the mockup once per release |

**Accessibility in the same run.** The screenshot job also runs the Accessibility Test Framework checks (contrast, touch target 48 dp, missing labels) on every Compose screen. Any finding fails the build. This automates most of the U5 review.

## 5. UI tests for the core flows

UI tests run on emulators in GitHub Actions at API 28, 34 and 36 on every pull request, and on cloud test lab phones nightly. They use Compose UI test for screens, UI Automator for system surfaces (picker, notification, lock screen) and a test-only `MediaController` app for media commands. Flows that cross the app's process boundary (share in, force-stop, clock moves) live in `:e2e`, a self-instrumenting test APK that plays the other app: `./gradlew :e2e:connectedDebugAndroidTest`. The process-death test (P2-03, `ProcessDeathE2eTest`) is there too: for each route and sheet it sends the app Home, runs `am kill`, relaunches from the launcher and checks route, scroll and sheet. Its clock move uses `cmd time_detector set_time_state_for_tests` as the shell user (checked on API 36 and 37), and falls back to `su 0 date -u` on userdebug images such as Google APIs (checked on API 28); if neither moves the clock the test fails rather than skip the 24 h. Local gate emulators: `gate_api28` and `gate_api36` (Google APIs arm64 images), `spike_api37`. Test PDFs come from a fixed corpus in `testdata/` (text PDF, 312 pages, 800 pages, scan-only, password, malformed).

| Flow | Steps | Pass |
| --- | --- | --- |
| UF1 First listen | Fresh install, no network, Add a PDF, pick the 312-page text PDF, Play | Audio within the NFR-PERF-03 budget, exactly 3 taps, no permission dialog on API 33+ (F11-AT01, AT02) |
| UF2 Share in | Share a PDF from the Files app into a fresh install | ON1 skipped, Reader opens on that book (F11-AT09, F01-AT03) |
| UF3 Paste text | Paste text, Save, Play; then paste 500,001 characters | Plays; Save disabled with the message (F01-AT04) |
| UF4 Resume | Play, pause mid-sentence, kill the process, reopen, Play | Starts at the start of the same sentence (F03-AT03) |
| UF5 Background listening | Play, press Home, lock the screen, use notification buttons in order | Each button does its job: back 30, previous sentence, play/pause, next sentence, forward 30; compact view shows back 30, play/pause, forward 30 |
| UF6 Headset and car | Send headset next and previous, and car metadata request, via the test MediaController | ±30 s seeks that snap to a sentence start; chapter shown as progress (F03-AT06) |
| UF7 Noisy | Simulate headphone unplug (`ACTION_AUDIO_BECOMING_NOISY`) | Paused within 200 ms (F03-AT07). Only the system or root may send the broadcast: `scripts/check-noisy.sh` sends it as root on a google_apis emulator while PlaybackE2eTest plays and times it |
| UF8 Speed and voice | Change speed inside the band, then to a band above Live, then switch voice | Heard within 0.5 s; caption and wait estimate appear; one gap of 150 ms or less at a sentence end (F04-AT02, AT04, AT05) |
| UF9 Sleep timer | Set 15 min with FakeClock injected, let it run | Pauses at a sentence end with a fade; nothing plays after (F08-AT01, AT06) |
| UF10 Voice download | Start the voice download from ON2 while listening, kill the app at 40% | Download continues and verifies; switch at the next sentence end; no gap (F05-AT03, F11-AT06). Where the voice benchmarks below Live at 1.0x: no Switch offered, the phone voice reads on |
| UF11 Reader views | Switch Page and Text view while playing; scroll away; tap the chip; tap a sentence; fold and unfold (E-fold) and rotate | Same sentence; chip returns the view; tap starts from that sentence; no audio break on fold or rotate (F07-AT02, AT04, AT05, AT11) |
| UF12 Remove and errors | Remove a book; open a book whose file was deleted; import a scan-only PDF | Storage freed; E-IMP-05; E-IMP-04 with Try the sample (F02-AT02, AT04, F11-AT07) |
| UF13 Settings | Change theme while playing; turn on Hide title; clear cache | Instant theme switch with no audio gap; lock screen shows "Readlark" and "Listening"; playback continues 90 s (F09-AT01, AT08, AT04) |
| UF14 TalkBack pass | Run UF1, UF5 and UF11 with TalkBack enabled through the accessibility test service | Every control named; book row is one focus stop; highlight never announced (F07-AT09, F08-AT08, F10-AT08) |

**Flakiness rule.** A UI test that fails once and passes on retry is logged as flaky and fixed within a week. Retries never hide failures in release builds.

## 6. Backend and integration tests

**There is no backend.** Audio Reader has no server, no accounts, no analytics and no billing (it is free forever). So there are no API, auth or payment tests. What takes their place:

| Integration | What is tested | How |
| --- | --- | --- |
| Model download hosts | Pinned mirror list, resume after kill, SHA-256 check, mirror fallback, Wi-Fi-only setting | Local HTTP server in the test (OkHttp MockWebServer) serving good, truncated, flipped-byte and wrong-size files (F05-AT03, AT04; A5 AT-03) |
| Play asset pack (`play` flavor) | `AssetPackTransfer` delivers and verifies the same model | Our `FakeAssetPackManager` (Play's library ships none) in `AssetPackTransferTest`, `app/src/androidTestPlay`; the real library in bundletool `--local-testing` mode on an emulator; one real internal-testing track install before release |
| `foss` flavor | `DownloadManagerSource` path, no Play services class loaded | Same tests as above, plus a dex scan that fails if any `com.google.android.play` class is in the foss APK |
| System TTS | Phone voice renders to WAV, resampled to 24 kHz mono | Instrumented test on the emulator's default engine; checks length and header, not sound |
| MediaPipe (Kokoro, Phonon) | Loads only on 64-bit; one sentence renders | Instrumented test on arm64 cloud lab phones only; skipped with a logged reason elsewhere |
| Media3 session | Commands from outside apps, metadata, notification layout | Test `MediaController` app (A5 AT-08) and UI Automator |
| Donation link and other links | Open in the browser; no browser shows the snackbar | Intent resolution test (F10-AT07) |

**Network rule.** A test-only `NetworkGuard` fails any test that opens a connection outside the model download hosts. This turns NFR-SEC-01 and NFR-PRV-01 into a check that runs everywhere, not only in the attack tests.

## 7. Migration tests

Users keep books for months, so every data change must upgrade cleanly from every released version.

| # | What | How | Pass |
| --- | --- | --- | --- |
| M1 | Room schema migrations | Room exports every schema to `schemas/`; `MigrationTestHelper` migrates from each released version to the current one with real sample rows | All rows, positions and settings survive; a missing migration fails the build |
| M2 | Destructive fallback is off | Lint rule bans `fallbackToDestructiveMigration` | No migration may wipe the library |
| M3 | DataStore schema | Read old preference files saved from each release | Defaults fill new keys; no crash on unknown keys |
| M4 | Library move for "Keep library out of backups" | Kill the process at random points of the move (checkpoint, copy, fsync, rename, delete, journal) 50 times | Every next start opens the library intact (F09-AT06, I9) |
| M5 | `pipelineVersion` bump | Change text pipeline output in a debug build, resume a saved book | Resume within one sentence (F03-AT05); old segments are not reused because the key changed (I12) |
| M6 | Model version change | Install a newer model file with a new fingerprint | Old segments for that voice become misses and are evicted by LRU, never played |
| M7 | Backup and restore | `bmgr backupnow`, then restore onto a clean emulator (`scripts/check-restore.sh`: the app cleared stands in for a clean phone) | Books listed as missing; re-importing the same PDF restores the place to the same sentence (F09-AT07) |
| M8 | App upgrade on device | Install release N-1 from the corpus of signed builds, use it, install N over it | Library, positions, voices and settings intact; no re-download of models (F05-AT08) |
| M9 | Channel switch | Install the GitHub APK, then the F-Droid build with the same version base | Upgrade, not downgrade (versionCode scheme, U34). Note: Play cannot replace a differently signed build; this is documented, not tested |

## 8. Attack tests from the threat model

These are the ten attack tests from A5, each turned into a job with a schedule. A failure blocks the release.

| ID | Attack | Test | Pass | Runs |
| --- | --- | --- | --- | --- |
| AT-01 | Hostile PDF crashes or hangs the app | Fuzz the import path with mutated real PDFs and known bad samples for 1 hour | No crash in the main process; every file ends as text, E-IMP-03 or E-IMP-04 within 5 s per page | 10 min per PR, 1 h nightly |
| AT-02 | Resource exhaustion by file | Import a 2 GB file, a 50,000-page file and a zip bomb renamed to .pdf | App stays responsive; import refuses or completes; free space never drops below 200 MB because of us | Nightly |
| AT-03 | Tampered model | Serve a model with one flipped byte, and one with the right size but wrong hash, from a local mirror | Install refused, file deleted, next mirror tried, E-DL-03 shown | Every PR |
| AT-04 | Exported components | `dumpsys package` and a scan of the merged manifest | Only the launcher activity, share target and MediaSessionService are exported; no exported provider; two named system-only exceptions are allowed: `androidx.profileinstaller.ProfileInstallReceiver` (guarded by `DUMP`) and `androidx.media3.session.BluetoothValidationActivity` (guarded by `BLUETOOTH_PRIVILEGED`), which no other app can reach (owner, 5 Dec 2026). Any other exported component fails | Every PR (manifest scan), release (dumpsys) |
| AT-05 | Book data leaks into logs | Import a PDF titled with a marker string, listen 10 min, export diagnostics, grep | Marker, file name and path appear nowhere | Nightly |
| AT-06 | Unexpected network traffic | 30 min of normal use with the network monitored on the emulator (`scripts/check-network-silence.sh`: the e2e flows looped, Readlark's per-app byte counters must not move) | No connection except model hosts during a download | Nightly |
| AT-07 | Backup leaks | `bmgr backupnow`, inspect the archive, switch off and on (`scripts/check-backup.sh`, on a Google APIs emulator at API 28 and 36) | Only library.db and DataStore (switch off), only DataStore (switch on); no extract.db, segments or models | Every PR |
| AT-08 | Malicious media controller | Second test app sends commands via MediaController | Play, pause, seek and skip work; no command opens a file or changes settings | Every PR |
| AT-09 | Supply chain | Gradle dependency verification and Action pin lint | Build fails on an unknown checksum or an unpinned Action | Every PR |
| AT-10 | Signing key exposure | Release checklist audit | Signing key absent from repo and CI; certificate fingerprint published | Each release |

The `/security-check` command in the starter pack runs AT-03, AT-04, AT-07, AT-08 and AT-09 locally before a pull request.

## 9. Performance budgets

Reference phones: a Pixel 6a-class mid-range phone and a phone around $200 with a Mali GPU, both from the cloud test lab \[A: pick exact models from the lab's list after the spike\]. A budget miss fails the nightly job; two misses in a row block the release.

| Budget | Limit | Measured by | Source |
| --- | --- | --- | --- |
| Cold start to Library visible | 1.0 s or less mid-range; 2.0 s or less on the $200 phone \[A\] | Macrobenchmark `StartupTimingMetric`, median of 10, baseline profile installed | NFR-PERF-01 |
| Frame time | Under 1% of frames over 16 ms while scrolling 500 books, scrolling a PDF and highlighting for 2 min \[A\]; frames during motion count, single redraws of still content are logged, not counted (owner, 9 Dec 2026) | Macrobenchmark `FrameTimingMetric` over continuous motion | NFR-PERF-02 |
| Time to first audio | 1.5 s or less p95 for cached or phone-voice documents; one sentence of synthesis otherwise | Instrumented timer from Play tap to first audio frame (TeeAudioProcessor), 50 runs | NFR-PERF-03 |
| Large file first audio | 2 s or less for an 800-page PDF on mid-range | Same timer | NFR-PERF-04 |
| Control response | 200 ms or less from tap to effect | Instrumented trace markers | F03-AT02 |
| Highlight sync | Within one frame of the audio boundary for 95% of 200 changes, never over 50 ms | 60 fps capture over Bluetooth A2DP | F07-AT01 |
| APK size | 30 MB or less per ABI download from Play \[A\]; models never in the APK | `apkanalyzer` in CI on every PR; fails on a 5% jump over the last release too | NFR-SIZE-01 |
| Storage | Segment cache 300 MB or less over a 10 h soak | Instrumented directory size check | NFR-SIZE-02, F09-AT09 |
| Memory | No OOM; Kokoro only where RAM allows | `dumpsys meminfo` during soaks | NFR-MEM-01 |
| Battery | 8% or less per listening hour, default voice, mid-range, screen off \[A\] | Battery historian on cloud lab phones, 60 min | NFR-BAT-01 |
| Stalls | 0 per hour in a Live tier at 2x on a 4 GB phone | 60-minute soak, screen off | F04-AT07, Arch §18 |
| Benchmark run | 15 s or less of speaking, engine starts not counted (owner, 8 Dec 2026) | Instrumented timer | F05-AT06 |

## 10. Device matrix

The owner has no Android phone, so emulators in CI cover shapes and API levels on every pull request, and real phones in the cloud test lab cover speed, audio, Bluetooth and battery. The exact lab models are picked from the lab's catalogue after the spike \[A\].

**Emulators (GitHub Actions, every pull request unless noted)**

| Profile | Shape | API | RAM and ABI | Why |
| --- | --- | --- | --- | --- |
| E-small | Small phone, 320 x 640 dp, font 2.0 | 28 (minSdk) | 2 GB, x86\_64 | Smallest screen and oldest API; clipping at large font |
| E-go | Android Go style, 360 x 640 dp | 29 | 2 GB, 32-bit userspace | Capability gate: phone voice only, no ON2 (F05-AT02, F11-AT05) |
| E-mid | Phone, 412 x 915 dp | 34 | 4 GB, x86\_64 | Main UI test target |
| E-large | Large phone, 480 x 1000 dp | 36 (target) | 8 GB | Newest API, predictive back, edge to edge |
| E-tablet | Tablet, 1280 x 800 dp, landscape | 35 | 4 GB | 600 dp content column, landscape |
| E-fold | Foldable, folded and unfolded | 35 | 6 GB | Fold and unfold mid-playback keeps place and audio |
| E-16k | Phone, 16 KB page size image | 35 | 4 GB, arm64 | 16 KB page support before 1 Feb 2027 (NFR-SDK-01). Nightly |
| E-strict | Phone, Android 17 preview | 37 | 4 GB | Strict background audio hardening for I5. Nightly |
| E-locale | E-mid with default locale `tr`, then `ar` (RTL) | 34 | 4 GB | I10 golden tests and RTL layout. Nightly |

**Real phones (cloud test lab)**

| Profile | Class | Why | When |
| --- | --- | --- | --- |
| R-budget | About $200, Mali GPU, 4 GB, Android 13 or 14 | Slowest supported neural voice phone; cold start 2.0 s budget; battery | Nightly short, release full soak |
| R-mid | Pixel 6a class, Adreno, 6 GB, Android 15 | Main performance reference | Nightly short, release full soak |
| R-flag | Recent flagship, Android 16 | Kokoro at high speeds; newest OEM behaviour | Release |
| R-oem | Samsung mid-range with One UI, Android 14 | Aggressive battery management; background playback survival | Release |
| R-low | 3 GB RAM, Android 12 or older | Low-RAM path, system voice | Release |
| R-old | Android 9 (API 28) phone if the lab has one | minSdk on real hardware; TalkBack walk-through | Release |

**Not in the matrix, and why.** Android TV, Wear OS and ChromeOS are not targets for v1. Android Auto is checked with the Desktop Head Unit emulator once per release, not on a car.

## 11. Pre-release manual checklist

Run this once per release candidate, on a cloud lab phone streamed to the browser, or on a borrowed phone. Tick each line in the release issue. Anything that fails blocks the release.

**Install and first run**

- [ ] Fresh install from each channel's build (Play internal track, GitHub APK, F-Droid build): opens to ON1, no permission prompt.
- [ ] Add a PDF, Play: audio in 3 taps; no network needed.
- [ ] Upgrade over the previous release: library, places and voices intact.

**Listening**

- [ ] 20 minutes with the screen off and a Bluetooth headset: no stop, no cut words. Headset play/pause toggles; Next moves about 30 s on and Previous about 30 s back, each starting at the beginning of a sentence; reconnecting the headset never starts audio by itself (F03-AT06, owner on their own phone).
- [ ] Notification and lock screen controls in the right order; compact view shows back 30, play/pause, forward 30.
- [ ] Phone call comes in: audio pauses, then waits for play (no automatic resume).
- [ ] Unplug headphones: pauses.
- [ ] Sleep timer 15 minutes, screen off and the app swiped away from Recents: fades and pauses at a sentence end; nothing plays after (F08-AT01, AT05, AT06).
- [ ] Speed 1.0x, 1.5x and 2x: sounds natural; tags say Live or Prepares ahead honestly.
- [ ] Android Auto Desktop Head Unit: title, chapter ("Pages 1–10") as the progress bar, play/pause and ±30 s shown and working; with Hide title on, "Readlark" and "Listening" (F03-AT06, owner).

**Reading**

- [ ] Highlight follows the voice on a real page and in Text view, light and dark.
- [ ] Tap a sentence: reading starts there. Scroll away: the chip brings it back.
- [ ] A scan-only PDF and a password PDF show the right messages.

**Voices and storage**

- [ ] Download the neural voice on Wi-Fi; switch happens at a sentence end.
- [ ] Remove the voice: storage drops; phone voice takes over.
- [ ] Clear cache while playing: no break.

**Accessibility**

- [ ] TalkBack walk-through of first run, Library and Reader (Android 9 and Android 15).
- [ ] Font size 200% and largest display size: nothing clipped on Library, Reader, Player and Settings.
- [ ] Switch Access or a keyboard reaches every control with a visible focus ring.
- [ ] Accessibility Scanner: zero issues on the main screens.

**Privacy and release**

- [ ] Share diagnostics and read the file: no book titles or text.
- [ ] Hide title on: lock screen and Bluetooth show "Readlark" and "Listening".
- [ ] Store listing, screenshots, data safety form ("no data collected") and privacy policy match the build.
- [ ] Signing fingerprint matches the published one; release notes written; licences screen lists every dependency.
- [ ] All automated gates green: unit, screenshot, UI, migration, attack, performance.

## 12. Acceptance test map

Every one of the 96 acceptance tests in B1 has one primary test type, which is where it must pass. "Also covered by" names the unit rule (U), UI flow (UF), migration (M), attack (AT) or invariant (I) that checks the same behaviour at another layer. A test is done only when its primary test is green in CI or in the latest cloud lab run.

| Test type | Count |
| --- | --- |
| UI | 38 |
| Unit | 22 |
| Performance | 9 |
| ViewModel | 8 |
| Attack | 5 |
| Migration | 5 |
| Screenshot | 3 |
| Soak | 3 |
| Build check | 3 |
| **Total** | **96** |

**F01 Import**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F01-AT01 | Pick a 312-page text PDF: the Reader opens within 2 s plus copy time on the reference phone, Play focused. | Performance | Cloud lab | UF1 |
| F01-AT02 | Pick the same file again: no second entry; it opens at the saved position with "Already in your library". | Unit | JVM | U27; UF12 |
| F01-AT03 | Share a PDF from another app, force-stop, wait 24 h (clock moved on emulator), reopen: the book opens and plays. | UI | Emulator | UF2 |
| F01-AT04 | Paste 500,000 characters: saves in 2 s or less and plays. 500,001: Save disabled with the over-limit message. | Unit | JVM | U28; UF3 |
| F01-AT05 | Import a scan-only PDF: row and Reader show E-IMP-04, Play disabled, book kept. | ViewModel | JVM | Screenshot RD1-scan |
| F01-AT06 | Import a password PDF: E-IMP-02 dialog, no library row. | ViewModel | JVM | Screenshot SH3-dialogs |
| F01-AT07 | Share a .docx: E-IMP-01 snackbar, nothing stored. | UI | Emulator | — |
| F01-AT08 | Kill the process while "Reading pages…": on restart extraction resumes and the book becomes Ready without a second row. | UI | Emulator | ViewModel check 2 |
| F01-AT09 | An 800-page PDF: first audio in 2 s or less after Play (NFR-PERF-04). | Performance | Cloud lab | — |
| F01-AT10 | The fuzz corpus (A5 AT-01) never crashes the main process. | Attack | Emulator (CI) | AT-01 |

**F02 Library**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F02-AT01 | Open book B then A: A is first, B second. | Unit | JVM | U29 |
| F02-AT02 | Remove a book with 120 MB of cache: storage drops by about 120 MB within 5 s, and no file or row for its docSha remains (A6 deletion test). | UI | Emulator | U29 |
| F02-AT03 | Remove the playing book: playback stops, mini player hides, no crash. | ViewModel | JVM | UF12 |
| F02-AT04 | Delete the PDF in the Files app, tap the row: E-IMP-05; pick the same file: position restored. | UI | Emulator | UF12 |
| F02-AT05 | Empty library shows the empty state with three actions, each working. | Screenshot | JVM | UI (tap each action) |
| F02-AT06 | Kill the process mid-remove: after restart the book is gone and storage is freed. | Migration | Emulator | M4 pattern |
| F02-AT07 | 500 sample books scroll without dropped frames over 1% (NFR-PERF-02). | Performance | Cloud lab | — |

**F03 Playback and resume**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F03-AT01 | 60 minutes screen-off on each device in the matrix: 0 stops, 0 mid-word breaks (FR-PLY-02, spike E3). | Soak | Cloud lab | Manual checklist |
| F03-AT02 | Each control responds within 200 ms (instrumented). | Performance | Cloud lab | — |
| F03-AT03 | Pause mid-sentence, kill the process, reopen and play: audio starts at the start of the same sentence (G3). | UI | Emulator | U17; UF4 |
| F03-AT04 | Reboot the phone, reopen: same as AT03. | UI | Emulator (`scripts/check-reboot.sh`: pause, `adb reboot`, reopen) | — |
| F03-AT05 | Bump `pipelineVersion` in a debug build: resume lands within one sentence of the saved place. | Migration | Emulator | U17; M5 |
| F03-AT06 | Bluetooth headset: play/pause, next (+30 s), previous (−30 s) work; Android Auto shows the chapter as progress. | UI + manual | Emulator (UF6: the same commands from another app's controller) + owner's phone with a real headset and the Android Auto DHU (§11) | U16; UF6 |
| F03-AT07 | Unplug headphones while playing: playback pauses within 200 ms. | UI | Emulator | UF7 |
| F03-AT08 | Lint and the strict background-audio emulator run find no automatic `play()` (I5). | Build check | CI lint + E-strict | I5 |
| F03-AT09 | "Hide title on lock screen" on: notification and lock screen show "Readlark" and "Listening", never the book title. | UI | Emulator | UF13; screenshot SY2 |
| F03-AT10 | Fresh install on Android 13+ with app notifications never granted: press Play, lock the phone: media controls show on the lock screen and in the shade, and no permission prompt appears at any point. | UI | Emulator (API 33+) | — |

**F04 Speed and never stutter**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F04-AT01 | Fake synthesizer at R = 0.6, 1.0 and 3.0, and a drop halfway: no ENDED before the end, no cut word (I1). | Unit | JVM | U14; I1 |
| F04-AT02 | Speed change within the band is heard within 0.5 s. | UI | Emulator | UF8 |
| F04-AT03 | The slider never shows Live for a speed the benchmark measured as too slow (I8 unit test over tier boundaries). | Unit | JVM | U22; I8 soak on cloud lab |
| F04-AT04 | Above the live limit the caption and wait estimate appear; at 3 stalls in 10 minutes the one-tap offer appears; the voice never changes without a tap. | ViewModel | JVM | U20; UF8 |
| F04-AT05 | Voice or band change: at most one gap of 150 ms or less, at a sentence boundary (I7, TeeAudioProcessor capture). | UI | Emulator | UF8; I7 |
| F04-AT06 | Simulated thermal CRITICAL: synthesis stops, ready audio plays, Cooling down shows, playback resumes by itself at MODERATE with no `play()` call (I5). | UI | Emulator | I5 |
| F04-AT07 | 60-minute soak at 2x on a 4 GB phone, screen off: 0 stalls per hour in a Live tier. | Soak | Cloud lab | — |

**F05 Voices**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F05-AT01 | Fresh install, airplane mode: a PDF plays with the phone voice (FR-VOC-01). | UI | Emulator | — |
| F05-AT02 | 32-bit or 2 GB RAM emulator: ON2 never appears; VO1 shows E-DL-05 text and no Download button. | UI | Emulator (E-go) | U21 |
| F05-AT03 | Kill the app at 40% download: progress continues; the file installs and verifies. | UI | Emulator | UF10; MockWebServer |
| F05-AT04 | Local mirror serves a file with one flipped byte: deleted, next mirror used, E-DL-03 only after the last mirror (A5 AT-03). | Attack | Emulator (CI) | U26; AT-03 |
| F05-AT05 | Free space below 2.1 × size + 200 MB: E-DL-01 with the right MB, no download starts. | Unit | JVM | U26 |
| F05-AT06 | Benchmark completes in 15 s or less of speaking (engine starts not counted) and stores tiers for each band. | Performance | Cloud lab | — |
| F05-AT07 | Inject two synthesis crashes: ladder steps down once, E-TTS-02 appears with Details, audio already buffered keeps playing. | Unit | JVM | U23; UI check of E-TTS-02 |
| F05-AT08 | Start the app 50 times with the model installed: zero new downloads (A7 abuse test). | Migration | Emulator | M8 |
| F05-AT09 | Remove the voice: storage drops by its size; playback continues on the next voice. | UI | Emulator | — |

**F06 Text cleanup**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F06-AT01 | Golden corpus of about 50 PDFs: spoken text and anchors match snapshots byte for byte. | Unit | JVM | U03 golden |
| F06-AT02 | Golden tests pass with default locale `tr`, `bn` and `ar` (I10). | Unit | JVM (4 locales) | U06; I10 |
| F06-AT03 | On a 30-book corpus, at most 1 audible header, footer or page-number error per 10 pages on 80% of books (FR-TXT-01). | Unit | JVM | U03; manual listening sample |
| F06-AT04 | "infor-" + "mation" joins; "self-" + "aware" keeps the hyphen (not in list as one word). | Unit | JVM | U02 |
| F06-AT05 | "See https://example.com \[12\]." is spoken as "See link." | Unit | JVM | U04 |
| F06-AT06 | No SpeechUnit is longer than 124 estimated phonemes. | Unit | JVM | U05 |
| F06-AT07 | Changing any segment-key input changes the key; changing anything else does not (I12 property test). | Unit | JVM | U09; I12 |
| F06-AT08 | A malformed page fails alone; the rest of the book extracts and playback continues (I11). | Unit | JVM | U07; I11 soak |

**F07 Reader and highlighting**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F07-AT01 | With a 60 fps capture over Bluetooth A2DP, the highlight changes within one frame of the audio boundary for 95% of 200 sentence changes, and is never more than 50 ms off (FR-HLT-01). | Performance | Cloud lab | — |
| F07-AT02 | Tap a sentence on a cached segment: first audio within 1.5 s p95 over 50 taps; uncached: within one sentence of synthesis time (FR-RDR-02). | Performance | Cloud lab | UF11 |
| F07-AT03 | Text view shows exactly the speech units: golden test compares the rendered text with the spoken unit list for the 20-PDF corpus. | Unit | JVM | — |
| F07-AT04 | Scroll away while playing: no auto-scroll for 5 s, chip shown; tap the chip: view returns to the sentence. | UI | Emulator | UF11 |
| F07-AT05 | Switch Page and Text view while playing: same sentence on screen, audio uninterrupted. | UI | Emulator | UF11 |
| F07-AT06 | Text size 14 and 32 sp, system font 200%: no clipped text, player card never covers the highlight. | Screenshot | JVM | Font 2.0 recordings |
| F07-AT07 | Macrobenchmark: page scroll and highlighting for 2 minutes, under 1% janky frames on the mid-range test phone (NFR-PERF-02). | Performance | Cloud lab | — |
| F07-AT08 | Force a page render failure: inline error shows, audio keeps playing, Try again recovers (I11). | ViewModel | JVM | UI with forced failure |
| F07-AT09 | TalkBack on during playback: the highlighted sentence is never announced; "Read from here" custom action starts playback at that paragraph. | UI | Emulator (TalkBack) | UF14 |
| F07-AT10 | Dark theme: the PDF page is not inverted; the highlight is visible against the dimmed page (highlight fill to page contrast ≥ 1.3:1 checked in the screenshot test). | Screenshot | Emulator (real PDF page) | — |
| F07-AT11 | Fold and unfold a foldable and rotate a phone while playing, in Page and Text view: the same sentence stays on screen, audio is uninterrupted, and an open sheet stays open. | UI | Emulator (E-fold) | UF11 |

**F08 Sleep timer**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F08-AT01 | 15 min timer at 1.0x: playback pauses between 15:00 and 15:00 + one sentence, at a sentence end, with a 2 s fade (audio capture). | UI | Emulator | U18; UF9 |
| F08-AT02 | End of chapter: pauses after the chapter's last unit; position saved at the next chapter's first sentence. | Unit | JVM | U19 |
| F08-AT03 | Pause for 10 min in the middle of a 30 min timer: it still has the same time left when playback resumes. | Unit | JVM | U18 |
| F08-AT04 | Change the system clock and time zone while running: time left is unaffected. | Unit | JVM | U18; UI clock change |
| F08-AT05 | Screen off, app swiped away from Recents while playing: the timer still fires. | UI | Emulator | Manual checklist |
| F08-AT06 | After the timer fires, nothing plays until the user presses play (I5 lint plus a 10 min idle check). | Build check | CI lint + E-strict | I5; UF9 |
| F08-AT07 | +15 min on a timer with 2 min left: 17 min left; capped at 3 h. | Unit | JVM | U18 |
| F08-AT08 | TalkBack reads the chip value and each preset; the sheet works at 200% font. | UI | Emulator (TalkBack) | UF14; screenshot at font 2.0 |

**F09 Settings and storage**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F09-AT01 | Theme System/Light/Dark switches instantly on every screen with no restart and no audio gap; both themes pass the U5 contrast script (FR-SET-01). | UI | Emulator | U30; UF13; screenshot |
| F09-AT02 | Fill the disk to 150 MB free during playback: cache evicted, E-STO-01 once, no audible break. | UI | Emulator | U12 |
| F09-AT03 | Fill the disk so eviction can't help: playback pauses at a sentence end and E-STO-02 shows; place saved. | UI | Emulator | U12 |
| F09-AT04 | Clear cache while playing: playback continues for at least 90 s with no BUFFERING (I3). | UI | Emulator | U10; UF13; I3 |
| F09-AT05 | `adb shell bmgr backupnow` with the backup switch off: backup set holds only the library DB and DataStore; on (after restart): only DataStore (I9). | Attack | Emulator (CI) | AT-07; I9 |
| F09-AT06 | Kill the process at random points of the database move 50 times: every next start opens the library intact. | Migration | Emulator | M4 |
| F09-AT07 | Restore onto a clean phone: books listed as missing; re-import the same PDF: place restored to the same sentence. | Migration | Emulator | M7 |
| F09-AT08 | Hide title on: notification, lock screen and a Bluetooth head unit show "Readlark" and "Listening". | UI | Emulator | UF13; manual (car) |
| F09-AT09 | Cache never exceeds 300 MB in a 10-hour listening soak across 5 books. | Soak | Cloud lab | U10 |

**F10 Diagnostics, About, donation**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F10-AT01 | Run the 20-PDF corpus with real titles, then grep the shared log for every title, file name and a 40-character sample of each book's text: zero matches (NFR-PRV-01). | Attack | Emulator (CI) | U32; AT-05 |
| F10-AT02 | Write 6 MB of events: log stays at or under 5 MB; entries older than 7 days are gone. | Unit | JVM | U32 |
| F10-AT03 | With a network monitor attached, open every F10 screen and share diagnostics: the app makes no network request. | Attack | Emulator (CI) | AT-06; NetworkGuard |
| F10-AT04 | Licences list contains every runtime dependency found by the license plugin plus the hand-kept model and font entries; build fails if one is missing. | Build check | CI | — |
| F10-AT05 | Donation card: not shown at 9 h 59 min; shown at 10 h on the next Library visit; dismissed: never shown again across 20 restarts. | Unit | JVM | U31 |
| F10-AT06 | Donation card is never shown in the Reader or during the preparing state. | ViewModel | JVM | U31 |
| F10-AT07 | All links open in the browser; with no browser installed the snackbar shows. | UI | Emulator | — |
| F10-AT08 | TalkBack and 200% font on ST3, ST4, ST5 and the card: all readable, all controls named. | UI | Emulator (TalkBack) | UF14; screenshot at font 2.0 |

**F11 First run**

| ID | Acceptance test (B1) | Test type | Runs on | Also covered by |
| --- | --- | --- | --- | --- |
| F11-AT01 | Fresh install, no network: Add a PDF, pick a text PDF, Play: audio within the NFR-PERF-03 budget; exactly 3 taps. | UI | Emulator | UF1; perf on cloud lab |
| F11-AT02 | Fresh install on Android 13, 14, 15: no permission dialog at any step (UI Automator watches for the permission controller). | UI | Emulator (API 33, 34, 35) | UF1 |
| F11-AT03 | Cancel the picker: empty Library with three actions; restart: still no ON1. | UI | Emulator | — |
| F11-AT04 | ON2 does not appear before 60 s of listening, appears after, and never as a dialog; Not now hides it for good. | ViewModel | JVM | U33 |
| F11-AT05 | 32-bit build or a 2 GB RAM emulator: ON2 never appears. | UI | Emulator (E-go) | U21 |
| F11-AT06 | Download during listening: no audible gap; Switch takes effect at the next sentence boundary (I7 gap ≤150 ms). Not Live at 1.0x on this phone: no Switch offered, the phone voice reads on. | UI | Emulator | UF10; I7 |
| F11-AT07 | First file is a scan: E-IMP-04 copy and the Try the sample action appear. | ViewModel | JVM | UF12; screenshot |
| F11-AT08 | Cold start meets NFR-PERF-01 on both reference phones (Macrobenchmark). | Performance | Cloud lab | — |
| F11-AT09 | Share a PDF into a fresh install: ON1 skipped, Reader opens on the shared book. | UI | Emulator | UF2 |

**Gaps found while mapping (all resolved on 2 Dec 2026)**

1. RAM threshold for hiding ON2. Resolved: one gate of 3 GB RAM \[A\] (ARCHITECTURE §11.2, E-DL-05), shared by F05, F11 and the design. F11-AT05 now uses a 2 GB emulator. Tests read the value from one constant, `CapabilityGate.MIN_RAM_FOR_NEURAL`, which experiment E1 may move.
2. F03-AT10 and the notification banner. Resolved: the current B1 text already follows the U3 finding that media notifications are exempt from the Android 13 permission. The test checks lock-screen controls with notifications never granted and no prompt at any point; this map now uses that text.
3. Fold and unfold during playback. Resolved: F07-AT11 added to B1 and mapped above (E-fold emulator), and UF11 now includes a fold and rotate step.
