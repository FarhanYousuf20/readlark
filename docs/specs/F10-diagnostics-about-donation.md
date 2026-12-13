# F10 Diagnostics, About and donation

**Purpose:** let users report problems with real data without any telemetry, show every licence, and offer one optional, guilt-free donation. **PRD:** FR-DIA-01, FR-ABT-01, NFR-PRV-01; free-vs-paid rule (D6). **Architecture:** §16 diagnostics, A5 privacy rules. **Screens:** ST3 Diagnostics, ST4 About, ST5 Licences, SH5 donation card.

## States

| Screen | States |
| --- | --- |
| ST3 Diagnostics | Empty ("Nothing logged in the last 7 days."); has entries (newest first, grouped by day); sharing; cleared |
| ST4 About | Default |
| ST5 Licences | List; one licence's full text |
| SH5 Donation card | Not yet eligible; shown; dismissed for good |

## Rules

| Rule | Value |
| --- | --- |
| Ring log | Append-only, at most 5 MB and 7 days, oldest dropped first (FR-DIA-01); lives in `noBackupFilesDir/diag/` (A3; decision log 4 Dec 2026) |
| What it records | The events in the Overview table, plus stall start and end, R each minute, buffer seconds ahead, thermal status, engine and delegate, voice, speed and band, crash markers, engine ladder steps, phone model, Android version, app version, ABI (§16) |
| What it never records | Document text, titles, file names, paths, URIs or any user-typed text. Documents appear only as the first 8 characters of their SHA-256 |
| Screen view | ST3 shows a readable summary of the last 7 days: time, event in plain words, and key numbers |
| Share | "Share diagnostics" writes a .txt (the log plus a header with app version, phone model, Android version) to a cache file and opens the system share sheet. A pre-filled GitHub issue link is included in the text. Nothing is sent by the app itself |
| Clear | Deletes the log at once; snackbar "Diagnostics cleared" |
| About | App name, version, "Free and open source"; rows: Source code (GPLv3, opens the repository in the browser), Privacy policy (browser), Licences (ST5), Support the project (browser, donation page) |
| Link addresses | All from one GitHub owner (`readlark.githubOwner`, P0-08; owner, 7 Dec 2026): Source code `github.com/<owner>/readlark`; the issue link in shared diagnostics `…/issues/new?template=bug_report.yml`; Privacy policy `<owner>.github.io/readlark/privacy/`; donation page GitHub Sponsors `github.com/sponsors/<owner>`. Until it is set they are placeholders on `.invalid` and release builds refuse to build |
| Links | Open in the default browser with `ACTION_VIEW`. No web view in the app. Without a browser: snackbar "No browser found to open this link." |
| Licences | Generated at build time from dependency metadata plus a hand-kept list for models and fonts: Kokoro-82M, Phonon \[A\], MediaPipe, Media3, AndroidX PDF, PdfBox-Android, Manrope (OFL 1.1), Material Symbols. Every entry opens its full text |
| Donation card | Shown once, at the top of the Library, after 10 hours of total listening. Never during the first 5 seconds after app start, never in the Reader, never while the F04 preparing state is showing. "Support the project" opens the donation page in the browser; "No thanks" or the close button hide it for good. Either way it never comes back |
| Money | The app has no in-app purchase, no ads, no paid tier (D6). The donation link is the only money touchpoint |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Log full | Oldest entries dropped; never blocks playback or the UI |
| Share sheet cancelled | Nothing happens; the temporary file is deleted on next start |
| Crash loop | Crash markers are written before the process dies, so the next start's log shows them |
| Listening hours reached while the app is in the background | Card appears on the next Library visit, not as a notification |
| Clear app data | Donation card state resets (acceptable; it may show once more) |
| F-Droid build | Same donation link; F-Droid's own donation field points to the same page |

## Copy

- ST3 intro: "A private log kept on this phone for 7 days. Nothing is sent unless you share it."
- ST3 footer: "Shared logs never contain book text, titles or file names."
- Buttons: "Share diagnostics", "Clear"
- ST4 version line: "Version {x.y.z} · free and open source"
- Donation card: title "10 hours of listening"; body "Readlark is free, with no ads and no tracking. If it helps you, you can support the project. It stays free either way." Buttons "Support the project", "No thanks"

## Events

`error_shown`. Opening About, Licences or the donation page is not logged.

## Acceptance tests

1. **F10-AT01** Run the 20-PDF corpus with real titles, then grep the shared log for every title, file name and a 40-character sample of each book's text: zero matches (NFR-PRV-01).
2. **F10-AT02** Write 6 MB of events: log stays at or under 5 MB; entries older than 7 days are gone.
3. **F10-AT03** With a network monitor attached, open every F10 screen and share diagnostics: the app makes no network request.
4. **F10-AT04** Licences list contains every runtime dependency found by the license plugin plus the hand-kept model and font entries; build fails if one is missing.
5. **F10-AT05** Donation card: not shown at 9 h 59 min; shown at 10 h on the next Library visit; dismissed: never shown again across 20 restarts.
6. **F10-AT06** Donation card is never shown in the Reader or during the preparing state.
7. **F10-AT07** All links open in the browser; with no browser installed the snackbar shows.
8. **F10-AT08** TalkBack and 200% font on ST3, ST4, ST5 and the card: all readable, all controls named.
