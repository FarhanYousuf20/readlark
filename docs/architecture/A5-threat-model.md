# A5 Threat model

Audio Reader has no server, no accounts and no telemetry, so the attack surface is small but real: it parses untrusted PDFs, downloads a large binary and runs native code on it, holds a release signing key, and exposes a media session to other apps. This tab lists what we protect, where an attacker can get in, the STRIDE threats, and the attack tests that must pass before launch.

## 1. Assets

| Asset | Why it matters | Where it lives |
| --- | --- | --- |
| What the user reads (PDF content, titles, reading history) | Private; can reveal health, legal, religious or work matters | Phone only: SAF URI grants, extract.db, library.db, segment cache |
| Integrity of the voice model file | It is a native-code input; a swapped file could crash or exploit the engine | `models/<sha>/` in internal storage |
| Release signing key (one key for Play, GitHub, F-Droid) | Whoever holds it can ship an update every user installs | Offline, password manager plus encrypted backup; never in CI secrets for v1 |
| GitHub account and model release assets | Source of the foss download and of the code | GitHub, 2FA |
| Play Console account | Store listing and updates | Google, 2FA |
| User trust | The whole positioning is "private, free, no tracking" | Store listings, privacy policy |

## 2. Entry points and trust boundaries

1. **Imported PDFs** from any app via the system file picker or a share intent. Untrusted input.
2. **Model download** from GitHub releases or Hugging Face over HTTPS (foss), or Play Asset Delivery (play). Untrusted until the SHA-256 matches.
3. **Exported Android components**: the MediaSessionService (needed for Bluetooth, Android Auto, lock screen), the share target activity, the launcher activity. Everything else is `exported=false`.
4. **Android backup** (cloud and device-to-device) of library.db and DataStore.
5. **Diagnostics share**: a file the user chooses to send.
6. **Build and supply chain**: Gradle dependencies, GitHub Actions, the MediaPipe native libraries.

## 3. STRIDE

| ID | STRIDE | Threat | Likelihood | Impact | Mitigation |
| --- | --- | --- | --- | --- | --- |
| T-01 | Tampering / Elevation | A crafted PDF exploits a parser bug | Medium | High | AndroidX PDF loads in a sandboxed process (verify the SandboxedPdfLoader claim in E8 \[A\]); PdfBox fallback runs in a separate `:pdf` process with a memory cap (built in P4-03b: `android:isolatedProcess`, file passed as a read-only descriptor, 256 MB cap, watchdog past 4 s per page); pages over the 2 s budget are skipped (§4.3); fuzz test (AT-01). |
| T-02 | Denial of service | A huge or decompression-bomb PDF hangs import or fills storage | Medium | Medium | Page-at-a-time extraction, per-page timeout, a 20,000-page and 500 MB file ceiling, extraction is cancellable. |
| T-03 | Tampering / Spoofing | A hacked mirror or a man-in-the-middle swaps the voice model | Low | High | HTTPS plus SHA-256 pinned inside the APK; the manifest is never downloaded (A4 §1); mismatch deletes the file. |
| T-04 | Tampering | Another app writes into the model or segment directory | Low | Medium | Internal storage only (`noBackupFilesDir`), not shared storage; the external DownloadManager copy is re-hashed after copying. |
| T-05 | Spoofing | Another app sends media commands to the session | Medium | Low | Accept commands only through Media3 MediaSession with the default controller checks; no custom commands accept file URIs or paths from callers. |
| T-06 | Information disclosure | Another app reads the extracted text or audio cache | Low | High | Internal storage only; no content provider is exported; FileProvider shares only the diagnostics file, only on user action. |
| T-07 | Information disclosure | Diagnostics posted publicly on GitHub reveal what the user reads | Medium | High | The log stores hashes, never text, titles, file names or paths (A4 §3, I-rule in §16 of the architecture); user sees the file before sending; test AT-05. |
| T-08 | Information disclosure | Cloud backup carries reading history to Google servers | Medium | Medium | Back up only library.db and DataStore; titles stay in backup, so the privacy policy and Data safety form say so; a setting excludes the library from backup \[A, decide in U4\]. |
| T-09 | Information disclosure | Media notification and lock screen show the book title | High | Low | Expected behaviour; a setting "Hide title on lock screen" uses a generic title. |
| T-10 | Tampering | A malicious dependency or GitHub Action enters the build | Low | High | Pin dependency versions and Gradle verification metadata (checksums); pin Actions by commit SHA; Dependabot alerts; F-Droid builds from source, which is a second independent check. |
| T-11 | Spoofing | Someone uploads a repackaged "Audio Reader" with malware | Medium | High | Publish the signing certificate fingerprint in the README and on the website; tell users to install only from Play, F-Droid or GitHub releases. |
| T-12 | Elevation | The signing key leaks | Low | Critical | Key never in the repo or in CI for v1 (manual release signing); Play App Signing holds the Play key with upload key separation \[A, confirm one-key plan still works with F-Droid reproducible builds\]. |
| T-13 | Repudiation | A user claims the app sent data off the phone | Low | Medium | No network code except the model download (checked by AT-06); the network security config allows only the two mirror hosts in the foss flavor. A library's own uploader is refused in-process before any lookup (`NoUrlConnections`, P5-06: MediaPipe's TTS library posts usage stats to Google; ARCHITECTURE §14). |
| T-14 | Denial of service | A model that crashes the engine every start traps the user | Medium | Medium | Crash markers step down the engine ladder (§11.4); the system voice always works. |

Repudiation has little to protect in an app with no accounts and no transactions; T-13 is the only case that matters.

## 4. Attack tests that must pass before launch

| ID | Test | Pass condition |
| --- | --- | --- |
| AT-01 | Fuzz the import path with a corpus of malformed PDFs (mutated real files plus known bad samples) for 1 hour in CI | No crash in the main process; every file ends in text, E-IMP-03 or E-IMP-04 within the 2 s page budget |
| AT-02 | Import a 2 GB file, a 50,000-page file and a zip bomb renamed to .pdf | App stays responsive; import refuses or completes; free space never drops below 200 MB because of us |
| AT-03 | Serve a model with one flipped byte from a local mirror, and one with the right size but wrong hash | Install refused, file deleted, next mirror tried, E-DL-03 shown |
| AT-04 | `adb shell dumpsys package` plus a scan of the merged manifest | Only the launcher activity, share target and MediaSessionService are exported; no exported provider; two named system-only exceptions are allowed: `androidx.profileinstaller.ProfileInstallReceiver` (guarded by `DUMP`) and `androidx.media3.session.BluetoothValidationActivity` (guarded by `BLUETOOTH_PRIVILEGED`), which no other app can reach (owner, 5 Dec 2026). The `play` flavor only adds Play Asset Delivery's `com.google.android.play.core.assetpacks.AssetPackExtractionService` (exported without a permission; the library checks that the caller's uid belongs to the Play Store, `com.android.vending`) and `SessionStateBroadcastReceiver` (guarded by `INSTALL_PACKAGES`) (owner, 7 Dec 2026); `foss` has neither. Any other exported component fails |
| AT-05 | Import a PDF titled with a known marker string, listen for 10 minutes, export diagnostics, grep the file | Marker string, file name and path appear nowhere in the log |
| AT-06 | Run 30 minutes of normal use with the network monitored (proxy or `tcpdump` on emulator; in code, P5-06: the kernel's per-app counters for Readlark's uid, `scripts/check-network-silence.sh`) | No connection except model download hosts during a download; zero connections otherwise |
| AT-07 | Check the backup rules with `adb shell bmgr backupnow` and inspect the archive | Only library.db and DataStore are present; no extract.db, segments or models |
| AT-08 | Send media commands from a second test app via MediaController | Play, pause, seek, skip work; no command can open a file or change settings |
| AT-09 | Gradle dependency verification and Action pin lint in CI | Build fails on an unknown checksum or an unpinned Action |
| AT-10 | Release checklist audit | Signing key absent from the repo and CI; certificate fingerprint published |

AT-01 to AT-09 are automated in CI or a scripted emulator run (B2). AT-10 is a manual step in the L1 release checklist. A failure in any of them blocks the release.
