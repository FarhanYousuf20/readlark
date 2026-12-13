# F05 Voices: system voice, download, benchmark, gate

**Purpose:** play with no download on day one, then offer a natural voice honestly sized and tested on this phone. **PRD:** FR-VOC-01, -02, -03, -04. **Architecture:** §11 ladder and tiers, §14 download, A4 §1–2 manifest and download contract. **Screens:** ON2, VO1, VO2, VO3, voice picker sheet.

## States

| State | Shown as |
| --- | --- |
| System voice only | VO1 lists Phone voice (selected) and Natural with size and Download |
| Unsupported phone | Natural row hidden from ON2; in VO1 shown with E-DL-05 text, no button |
| Waiting for Wi-Fi | VO2 E-DL-02 with "Allow mobile data" switch |
| Downloading | "{done} of {total} MB", progress bar, Cancel (no Pause: the system's downloaders cannot pause; owner, 7 Dec 2026) |
| Paused | Only when the system pauses it (no network): "Paused at {done} MB", Cancel; it resumes by itself |
| Verifying | "Checking the file…" |
| Installing | "Installing…" |
| Testing (VO3) | "Testing this voice on your phone…" up to 15 s |
| Installed, Live | Live tag "Live up to {x}x"; offered as default if Live at 1.0x |
| Installed, Prepare-ahead only | Warning tag; not made default |
| Failed | E-DL-01, -03, -04 with Retry |
| Engine fell back | E-TTS-01 snackbar; VO1 row shows "Paused after a problem" with Try again |

## Rules

| Rule | Value |
| --- | --- |
| First run | System voice works immediately, offline (FR-VOC-01); only offline system voices are used (`isNetworkConnectionRequired` false) |
| Gate | Natural voices offered only on arm64-v8a with at least 3 GB RAM \[A\]. Kokoro runs only on the GPU (owner, 8 Dec 2026: on the CPU it does not sound good): it also needs OpenGL ES 3.1 or newer, checked before the download; if its GPU engine still fails to start after the download, VO3 shows E-DL-05, the file is deleted, and Kokoro is not offered again until the next app version |
| Download size shown | From the bundled manifest: Kokoro 295 MB (`kokoro_int8_gpu_fp16.litertlm`, 294,750,530 bytes, pinned in P5-01; GPU only); Phonon 87 MB (87,205,888 bytes), offered only if E1 shows it is needed |
| Space check | Free space at least 2.1 × size + 200 MB, else E-DL-01 with the exact MB |
| Network | Wi-Fi only by default; "Allow mobile data" switch on VO2 |
| Download contract | A4 §2: HTTPS, range resume, 3 tries per mirror with 5 s, 30 s, 2 min backoff, 120 s stall = next mirror, SHA-256 pinned in the APK |
| Play flavor | Play Asset Delivery on-demand pack; same verify and install steps |
| Benchmark | About 5 s per engine and band, 15 s total of speaking; each engine starts and warms up first, off the clock, while VO3 says "Starting the voice…" (owner, 8 Dec 2026); runs after install and after a model or app update; result stored in segindex.db. It runs while the phone voice reads; while a natural voice reads it waits, and VO3 says "Testing starts when you pause listening." (owner, 7 Dec 2026) |
| Default voice | Best-sounding engine that is Live at 1.0x; the user's explicit choice always wins afterwards |
| Ladder | Kokoro GPU → Phonon → System; no Kokoro CPU rung (owner, 8 Dec 2026: on the CPU it does not sound good). A voice change happens only when an engine cannot run (crash or init failure), with E-TTS-01 or E-TTS-02 |
| Crash markers | A crash during synthesis writes a marker; two in a row on the same engine step the ladder down (E-TTS-02) until the next app or model update or the user taps Try again |
| Remove | Settings › Storage or VO1 overflow: deletes the model folder, its capability rows and segments; falls back to the next voice |
| ON2 offer | Inline card in the Reader after 60 s of listening on the first book, once; dismiss hides it for good |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Process death during download | DownloadManager or PAD continues; on return VO2 shows the true progress |
| Network drops | Paused by the system; resumes when back; stall rule moves to next mirror after 120 s of no progress |
| Wi-Fi to mobile data | Pauses unless mobile data is allowed |
| Duplicate taps on Download | Ignored while a job exists for that model |
| Storage fills during download | Job fails; partial files deleted; E-DL-01 |
| Hash mismatch | Delete, next mirror; last mirror E-DL-03 |
| No system TTS installed | E-TTS-03 at first play with "Open settings"; Natural voice still downloadable |
| Rotation on VO2 | Progress continues; UI rebinds |
| Time zone change | No effect |
| App update with new model hash | Old model kept until the new one installs, then removed; benchmark re-runs |

## Copy

- ON2 card: "Want a more natural voice? It's a one-time {size} MB download and works offline. Best on Wi-Fi." Download / Not now
- VO2: "{done} of {total} MB", "Checking the file…", "Installing…", "Testing this voice on your phone…"
- Result Live: "Ready. This phone keeps up to {x}x live with this voice." Make default / Keep current
- Result Prepare-ahead: "Ready. On this phone this voice prepares audio ahead, so you may hear short pauses."
- Errors E-DL-01 to -05, E-TTS-01 to -03 (Overview)

## Events

`model_download`, `benchmark_result`, `engine_fallback`.

## Acceptance tests

1. **F05-AT01** Fresh install, airplane mode: a PDF plays with the phone voice (FR-VOC-01).
2. **F05-AT02** 32-bit or 2 GB RAM emulator: ON2 never appears; VO1 shows E-DL-05 text and no Download button.
3. **F05-AT03** Kill the app at 40% download: progress continues; the file installs and verifies.
4. **F05-AT04** Local mirror serves a file with one flipped byte: deleted, next mirror used, E-DL-03 only after the last mirror (A5 AT-03).
5. **F05-AT05** Free space below 2.1 × size + 200 MB: E-DL-01 with the right MB, no download starts.
6. **F05-AT06** Benchmark completes in 15 s or less of speaking (each engine's start and warm-up not counted (owner, 8 Dec 2026)) and stores tiers for each band.
7. **F05-AT07** Inject two synthesis crashes: ladder steps down once, E-TTS-02 appears with Details, audio already buffered keeps playing.
8. **F05-AT08** Start the app 50 times with the model installed: zero new downloads (A7 abuse test).
9. **F05-AT09** Remove the voice: storage drops by its size; playback continues on the next voice.
