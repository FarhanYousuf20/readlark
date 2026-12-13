# Contributing to Readlark

Thank you for helping. Bug reports, ideas and pull requests are all welcome.

## Reporting a bug

Open an issue with:

- what you did, what you expected, and what happened;
- your phone model and Android version;
- the voice you used (phone voice, Kokoro or Phonon).

If you can, attach the diagnostics log: Settings › Diagnostics › Share. It holds no titles, file names or text from your documents. **Do not attach a document you do not have the right to share.**

For a security problem, do not open an issue: see [SECURITY.md](SECURITY.md).

## Before you write code

For anything bigger than a small fix, open an issue first, so we can agree on the approach before you spend time on it.

Read these first:

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), especially the invariants I1 to I13 in §18;
- the feature spec your change touches, in [`docs/specs/`](docs/specs/);
- the decision log in [`docs/context/PROJECT_CONTEXT.md`](docs/context/PROJECT_CONTEXT.md), before you change a rule.

## Rules every change keeps

1. **No automatic playback.** Never call `play()` or set `playWhenReady = true` outside a handler of the listener's own tap. A lint rule enforces this.
2. **The player never reaches its end before the document does.**
3. **No book data leaves the phone or enters logs.** Titles, file names, paths and text never go into the diagnostics log, crash messages or analytics. No analytics, crash-reporting or advertising library may be added.
4. **Network only for voice downloads,** from the pinned hosts, with SHA-256 checks.
5. **No secrets in the repository.** The app needs none.
6. **No runtime permission prompts.**
7. **Free forever:** no billing, paywalls, trials, ads or sign-in.
8. **`:text` output is the same under any default locale:** no default-locale string functions there.
9. **The Apache-2.0 modules (`:tts-*`) never depend on GPL modules.** The build checks this.
10. **Pin every dependency exactly:** no `+`, `latest.release` or floating tags.
11. **Never weaken a test to make it pass.**

## Making a change

1. Fork the repository and create a branch.
2. Write the test first where you can, then the code.
3. Run the checks for what you changed:

   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew detekt lint
   ./gradlew verifyRoborazziDebug       # if you changed anything on screen
   ./gradlew connectedDebugAndroidTest  # if you changed playback, storage or import
   ```

4. Install the pre-commit hook once (`scripts/install-hooks.sh`). It blocks commits that contain keys, passwords or keystores.
5. Open a pull request. Say what it changes, why, and how you checked it.

Every library the build downloads is checked against `gradle/verification-metadata.xml`. If you add or update a dependency, record its checksums and include the file in your pull request:

```bash
./gradlew --write-verification-metadata sha256 --refresh-dependencies testDebugUnitTest lint :app:assembleFossRelease
```

Check that the new entries come from the official repositories before you commit them.

New files start with an SPDX line: `// SPDX-License-Identifier: GPL-3.0-or-later`, or `Apache-2.0` in the `:tts-*` modules.

## Screens

Screens follow the designs in [`design/screens/`](design/screens/) and the tokens in [`design/DESIGN_SYSTEM.md`](design/DESIGN_SYSTEM.md). Every text is a string resource. Every tappable thing has a 48 × 48 dp touch area. The full accessibility rules are in [`design/ACCESSIBILITY.md`](design/ACCESSIBILITY.md).

## Licence of contributions

By sending a contribution, you agree that it is licensed under the licence of the files it changes: GPL-3.0-or-later for the app, Apache-2.0 for the `:tts-*` modules, the lint rules and the asset packs.
