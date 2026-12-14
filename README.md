# Readlark: PDF Read Aloud

Readlark is a free, open-source Android app that reads PDFs and pasted text aloud with an on-device voice. It highlights the sentence being read, keeps reading with the screen off, and always picks up at the sentence where you stopped.

Free forever. No ads, no account, no tracking.

**Status:** test release 0.9.0. **[Download the APK](https://github.com/FarhanYousuf20/readlark/releases/latest)** from GitHub Releases; coming soon to Google Play. You can also build it from source (see [Building](#building)).

### Demo

The natural voice reading the bundled sample book on a budget phone, offline. Turn the sound on 🔊

https://github.com/user-attachments/assets/f531adbf-62aa-47ef-9dce-b65cfccece19

<p align="center">
  <img src="docs/images/library.png" width="200" alt="The library: books with reading progress and a mini player">
  <img src="docs/images/reader-page.png" width="200" alt="The PDF page with the sentence being read highlighted">
  <img src="docs/images/reader-text.png" width="200" alt="The clean text view, with the sentence being read highlighted">
  <img src="docs/images/reader-dark.png" width="200" alt="The reader in dark mode">
</p>

## How it works

Everything happens on the phone: no server, no account, no cloud voice.

- **Neural voice on the phone.** The natural voice is Kokoro-82M, running on the phone's GPU through Google's MediaPipe. A slower phone waits once, then reads for minutes without a gap, instead of pausing after every sentence.
- **Playback that never stops by itself.** Media3 ExoPlayer plays a playlist of sentences. Any sentence not ready yet is a placeholder that waits for its audio, so the player never reaches the end before the book does, with the screen off for hours.
- **The sentence highlighted on the real page.** The text keeps a link from every spoken character back to its place on the PDF page, through clean-up that drops headers, footers and page numbers, joins broken words and reads numbers and abbreviations properly.
- **Private by design.** The app makes no network request except a voice download you ask for, checked against a pinned SHA-256. Every other connection is refused at start-up, a library's hidden usage upload included.
- **Tested.** JVM unit tests, screenshot tests in light, dark, narrow and double font size, end-to-end tests on emulators, a text corpus checked byte for byte on the JVM and on Android, reproducible release builds, and checksum-verified dependencies.

Built with Kotlin, Jetpack Compose (Material 3), Hilt, Room, Media3 and MediaPipe. More in [How it is built](#how-it-is-built).

## What it does

- Reads PDFs and pasted text aloud, offline. Your documents never leave your phone.
- Keeps reading with the screen off, for hours, without stopping by itself.
- Highlights each sentence on the real PDF page, or in a clean, resizable text view.
- Skips running headers, footers and page numbers.
- Speed from 0.5x to 3x, a sleep timer, and headset, car and lock-screen controls.
- Starts with the phone's own voice. On phones that can run them, optional natural-sounding voices (Kokoro, Phonon) download once and run entirely on the phone.

## Privacy

Readlark collects no data. There is no analytics, crash-reporting or advertising code, and none may be added. The only network use is downloading a voice you asked for, from pinned hosts, checked against a SHA-256. A local diagnostics log stays on the phone unless you share it, and it never holds titles, file names or text. The full policy is in [`docs/store/`](docs/store/).

## Building

You need the current stable Android Studio (or JDK 21) and the Android SDK with API 36. No secrets are needed to build or run.

```bash
./gradlew assembleFossDebug          # the build for GitHub: no Google Play code
./gradlew testDebugUnitTest          # unit tests (JVM)
./gradlew detekt lint                # static checks, including the no-auto-play rule
./gradlew verifyRoborazziDebug       # screenshot tests
./gradlew connectedDebugAndroidTest  # device tests, on a running emulator
```

There are two flavors:

- **`foss`** (GitHub Releases, and anyone building from source) contains no Google Play or Google Play services code. The build fails if any appears. Voices download at first use.
- **`play`** gets voices from on-demand Play asset packs. The models are never committed; the build copies them in and refuses any file whose size or SHA-256 differs from `models/src/main/assets/models/manifest.json`:

  ```bash
  ./gradlew :app:bundlePlayRelease -Preadlark.modelsDir=<folder holding kokoro_int8_gpu_fp16.litertlm and phonon_int8.litertlm>
  ```

## How it is built

Kotlin, Jetpack Compose with Material 3, Hilt, Room, DataStore, Media3 ExoPlayer with a `MediaSessionService`, AndroidX PDF, MediaPipe TTS and Android `TextToSpeech`. minSdk 28, targetSdk 36.

The design is documented in [`docs/`](docs/): the architecture and its invariants ([`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)), the feature specs ([`docs/specs/`](docs/specs/)), the test strategy, and a decision log ([`docs/context/PROJECT_CONTEXT.md`](docs/context/PROJECT_CONTEXT.md)). The screen designs and design system are in [`design/`](design/).

## Contributing

Bug reports, ideas and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md). To report a security problem, see [SECURITY.md](SECURITY.md).

## Release signing fingerprint

Every Readlark APK on GitHub, and the app on Google Play, is signed with this certificate (`CN=Readlark`). Check a download before installing it:

```
SHA-256: FC:E1:0F:59:A6:74:DE:71:58:77:01:E6:19:E2:C4:F1:DC:02:87:A2:66:49:4B:60:29:F3:0E:4F:02:62:76:19
```

```bash
apksigner verify --print-certs readlark-0.9.0.apk   # "certificate SHA-256 digest" must match, without the colons
```

Install Readlark only from Google Play or this repository's Releases.

## Licence

Copyright 2026 The Readlark authors.

- The app: [GPL-3.0-or-later](LICENSE), with an additional permission under section 7 to link the Google Play client libraries in the `play` flavor only ([LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md)).
- The voice modules (`:tts-api`, `:tts-system`, `:tts-mediapipe`), the lint rules and the asset packs: [Apache-2.0](LICENSES/Apache-2.0.txt). They never depend on GPL code; the build checks this.
- The Manrope font: [SIL Open Font License 1.1](LICENSES/OFL-1.1.txt).
- Material Symbols icons: Apache-2.0 ([`third_party/material-symbols/`](third_party/material-symbols/)).
- The voice models: Apache-2.0, never inside the APK.

Each source file names its licence in an SPDX line at the top. [`gradle/module-licences.properties`](gradle/module-licences.properties) lists the licence of every module.
