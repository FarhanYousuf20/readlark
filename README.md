# Readlark: PDF Read Aloud

Readlark is a free, open-source Android app that reads PDFs and pasted text aloud with an on-device voice. It highlights the sentence being read, keeps reading with the screen off, and always picks up at the sentence where you stopped.

Free forever. No ads, no account, no tracking.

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

Published here after task P0-04, so anyone can check a download:

```
SHA-256: (added in P0-04)
```

## Licence

Copyright 2026 The Readlark authors.

- The app: [GPL-3.0-or-later](LICENSE), with an additional permission under section 7 to link the Google Play client libraries in the `play` flavor only ([LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md)).
- The voice modules (`:tts-api`, `:tts-system`, `:tts-mediapipe`), the lint rules and the asset packs: [Apache-2.0](LICENSES/Apache-2.0.txt). They never depend on GPL code; the build checks this.
- The Manrope font: [SIL Open Font License 1.1](LICENSES/OFL-1.1.txt).
- Material Symbols icons: Apache-2.0 ([`third_party/material-symbols/`](third_party/material-symbols/)).
- The voice models: Apache-2.0, never inside the APK.

Each source file names its licence in an SPDX line at the top. [`gradle/module-licences.properties`](gradle/module-licences.properties) lists the licence of every module.
