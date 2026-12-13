# A4 Contracts and errors

Audio Reader has **no server and no API of its own** (ADR-01, ADR-09). So this tab covers the three contracts that do exist: (1) the voice model manifest and the download contract with third-party file hosts, (2) the internal module interfaces that other modules may depend on, and (3) one shared error catalogue, with the words the user sees. Markers: \[A\] = assumption the device spike or first build must check.

## 1. Model manifest (bundled in the app)

The manifest is a JSON file compiled into the APK under `assets/models/manifest.json`. It is never fetched from the network, so a hacked mirror cannot change which file the app trusts (see A5, threat T-03).

```json
{
  "schema": 1,
  "models": [
    {
      "id": "kokoro-82m-v1",
      "engine": "mediapipe",
      "displayName": "Natural voice pack",
      "fileName": "<original upstream .litertlm name, kept as is>",
      "bytes": 368050176,
      "sha256": "<pinned at build time>",
      "licence": "Apache-2.0",
      "voices": ["<voice ids from the bundle>"],
      "minRamMb": 3000,
      "abis": ["arm64-v8a"],
      "mirrors": [
        "https://github.com/<owner>/<models-repo>/releases/download/v1/<file>",
        "https://huggingface.co/<owner>/<models-repo>/resolve/<commit>/<file>"
      ],
      "playAssetPack": "kokoro_pack"
    }
  ]
}
```

Rules:

- `sha256`, `bytes` and `fileName` are required. A model with no pinned hash is never offered.
- Mirrors point at an immutable tag or commit, never at `main` or `latest`.
- A new model or a new model version ships only with a new app release. That is the versioning scheme: `schema` changes only when the JSON shape changes, and the app refuses a schema it does not know.
- Pinned in P5-01 (`models/src/main/assets/models/manifest.json`): `kokoro-82m-v1` is `kokoro_int8_gpu_fp16.litertlm` (294,750,530 bytes) and `phonon-31m-v1` is `phonon_int8.litertlm` (87,205,888 bytes), each at a Hugging Face commit. The second mirror (the project's own GitHub release) is added when that release exists (P5-02).

## 2. Download contract (foss flavor)

| Item | Contract |
| --- | --- |
| Transport | HTTPS only. Cleartext is blocked by the network security config. No custom certificate pinning (hosts rotate certs); integrity comes from the SHA-256 check. |
| Requests | Plain GET, no cookies, no auth header, no app identifiers. User-Agent is the platform default from DownloadManager. |
| Hosts | The network security config trusts certificates only for `huggingface.co`, `hf.co` (with subdomains: the CDN it redirects to), `github.com` and `githubusercontent.com` (with subdomains: release assets). DownloadManager applies the app's config: with Hugging Face left out, it refuses the download ("Trust anchor for certification path not found", API 36, 7 Dec 2026). Debug builds also allow plain HTTP to 127.0.0.1, the device tests' local mirror. |
| Polling | The app looks at the download only while it is visible or its playback service is in the foreground. A cached process must not call the downloads provider: on API 36 the provider was frozen with it and the call never returned. DownloadManager carries on regardless; the install follows when the app is active again (F05: "on return VO2 shows the true progress"). |
| Resume | Byte-range requests. If a host answers 200 instead of 206, the partial file is thrown away and the download restarts from zero. Both hosts are expected to support ranges \[A\]. |
| Network | Wi-Fi only by default; the user can allow mobile data on the download screen. |
| Timeouts | Handled by DownloadManager. The app treats no progress for 120 s as a stall and moves to the next mirror. |
| Retries | Per mirror: 3 tries with backoff of 5 s, 30 s, 2 min. Then the next mirror. After the last mirror: error E-DL-04. |
| Space check | Before starting: free space at least 2.1 × bytes + 200 MB headroom, else E-DL-01. |
| Verify | SHA-256 of the full file. Mismatch: delete, log, try next mirror; after the last mirror E-DL-03. |
| Install | Copy to `models/<sha>.tmp/`, fsync, rename to `models/<sha>/`, delete the external copy. A crash at any step leaves either no model or a whole model (I2). |
| Cancel | Removes the DownloadManager job and every partial file. |

**Play flavor:** Play Asset Delivery on-demand pack `kokoro_pack`. Play handles transport, resume and integrity; the app still checks bytes and SHA-256 after the fetch completes, then installs the same way. Play-specific states (waiting for Wi-Fi, user confirmation needed) map to the errors below.

## 3. Internal interface contracts

These are the only cross-module interfaces. Anything not listed is internal to its module. Changing one of these needs an ADR note in A1.

| Interface | Owner module | Callers | Contract |
| --- | --- | --- | --- |
| `PdfTextSource` | `:text` | `:app` (import) | `open(uri)` returns pages lazily. Never throws on a bad page: returns an empty page with a reason. Locked or corrupt files fail at open with E-IMP-02 or E-IMP-03. |
| `TextPipeline` | `:text` | `:playback` | Pure function from page text to a SpeechUnit list. Same input gives the same output on every Android version (I10). |
| `Synthesizer` | `:tts-*` | `:segments` scheduler | One instance per engine, one thread. `synthesize` writes 24 kHz mono PCM to `out` and returns Ok(durationMs) or Failed(code). Must honour coroutine cancellation within one unit. |
| `SynthHost` | `:segments` (v1), `:synth-service` (v1.1) | `:playback` | `submit` is fire-and-forget; results arrive on `events`. `cancelEpochsBefore(e)` drops queued work from older seeks. |
| `SegmentStore` | `:segments` | `:playback`, synth | `commit` is atomic (I2). `awaitReady` suspends and never blocks a thread. Pinned keys are never evicted (I3). |
| `ModelSource` | `:models` | `:app` (download screen) | `start(model)`, `progress` flow, `cancel()`. Two implementations: DownloadManagerSource and PlayAssetSource. |
| `EngineCapabilityRepo` | `:models` | `:playback`, settings | Returns the tier (Live, Prepare-ahead, Unavailable) per voice and band, from the benchmark stored in segindex.db. |
| `DiagnosticsLog` | `:diagnostics` | all | `log(event)` into a local ring buffer. Never writes document text, file names or paths (A6). |

## 4. Shared error catalogue

One list for code, specs, tests and UI copy. Codes are stable strings; the UI looks up copy by code, so wording can change without touching logic. Tone: plain, no blame, always a next step. "Shown as" is the default surface; B1 specs may refine it.

| Code | When | What the user sees | Shown as | Recovery |
| --- | --- | --- | --- | --- |
| E-IMP-01 | File is not a PDF | "This file isn't a PDF, so it can't be read aloud." | Snackbar | None |
| E-IMP-02 | PDF is password protected | "This PDF is locked with a password. Unlock it in another app, then add it again." | Dialog | Link to help |
| E-IMP-03 | PDF is damaged or can't be opened | "We couldn't open this PDF. It may be damaged." | Snackbar | Try again |
| E-IMP-04 | No text layer (scanned) | "This PDF has no text we can read. It looks like a scan." | Banner on the book | None in v1 (OCR is v2) |
| E-IMP-05 | File permission lost | "We lost access to this file. Please choose it again." | Dialog | Re-pick file |
| E-DL-01 | Not enough space for the voice pack | "You need about {n} MB free to download this voice." | Inline on download screen | Open storage settings |
| E-DL-02 | No network, or Wi-Fi only is blocking | "Waiting for Wi-Fi. You can allow mobile data instead." | Inline | Toggle mobile data |
| E-DL-03 | Downloaded file failed the check | "The download was damaged. Trying again." If every mirror fails: "The voice couldn't be downloaded. Please try later." | Inline | Retry |
| E-DL-04 | All mirrors failed or stalled | "The voice couldn't be downloaded. Please try later." | Inline | Retry |
| E-DL-05 | Device can't run this voice (ABI, RAM) | "This voice needs a newer phone. Your phone's built-in voice will keep working." | Inline | Use system voice |
| E-TTS-01 | Engine failed to start | "The natural voice stopped working, so we switched to your phone's voice." | Snackbar once | Ladder step down (§11) |
| E-TTS-02 | Engine crashed twice in a row | Same as E-TTS-01, plus a Share diagnostics button | Snackbar | Share diagnostics |
| E-TTS-03 | No system TTS installed | "Your phone has no text-to-speech voice. Install one to listen." | Dialog | Open TTS settings |
| E-PLY-01 | Generation can't keep up | "Preparing the next part…" on the waiting placeholder | Player status | Wait, or lower the speed band |
| E-PLY-02 | Audio focus lost or output removed | No message. Playback pauses (system behaviour). | None | Press play |
| E-PLY-03 | Phone too hot: synthesis paused at thermal CRITICAL (§12); the voice never changes for heat or slowness (§11.5) | "Cooling down… Audio continues by itself in a moment." | Snackbar once | Automatic |
| E-STO-01 | Storage full while caching audio | "Storage is full. Older listening cache was cleared to keep playing." | Snackbar once | Automatic LRU eviction |
| E-STO-02 | Storage full and nothing left to evict | "Your phone is out of space. Free some space to keep listening." | Dialog | Open storage settings |
| E-SYS-01 | Unexpected error | "Something went wrong. Your place in the book is saved." | Snackbar | Share diagnostics |

Rules for the catalogue:

- Every code appears in at least one test (B2) and one feature spec (B1).
- The diagnostics log records the code, never the message text or document details.
- New codes are added here first. This doc is the source of truth; the Kotlin ErrorCode enum follows it.
