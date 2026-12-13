# A8 Reliability handbook

An offline app has no servers to go down, so "reliability" here means two things: playback on the phone never stops for reasons we could have prevented, and when an outside dependency fails (a file host, the store, an Android update), the developer finds out and fixes it quickly. There is one developer, so on-call is a weekly routine, not a pager.

## 1. Failure modes per dependency

| Dependency | How it fails | What the user sees | Built-in defence | How we find out |
| --- | --- | --- | --- | --- |
| MediaPipe TTS engine (Kokoro, Phonon) | Crash, GPU delegate crash, too slow on a phone, thermal throttle | Short switch to a lighter voice or the system voice (E-TTS-01, E-PLY-03) | Engine ladder and crash markers (§11), capability tiers, thermal ladder (§12) | Play vitals crash clusters; diagnostics shared in issues |
| System TTS | Missing, broken, or a vendor engine that ignores settings | E-TTS-03 | Detect at start; open TTS settings | Issues; Play reviews |
| AndroidX PDF / PdfBox | Crash on a file, wrong reading order, missing text | E-IMP-03 / E-IMP-04, or bad reading order | Sandboxed process, per-page timeout, fallback parser, golden corpus | Issues with sample files (users asked to attach a non-private sample) |
| Media3 / foreground service | Service killed, stuck buffering, notification gone | Playback stops in background | Placeholder playlist, watchdog and rebind (§5.7), resume from saved position | Play vitals ANR and "stopped" reports; E3 checks |
| GitHub release / Hugging Face mirror | Asset removed, rate-limited, slow | Download falls to the next mirror; E-DL-04 if all fail | Two mirrors, retries with backoff | Monthly check of release download counts; a scheduled CI job that does a HEAD request on each mirror weekly and opens an issue on failure |
| Play Asset Delivery | Pack not delivered, needs confirmation | Waiting state on the download screen | Map PAD states to E-DL errors; system voice works meanwhile | Play Console pre-launch report, vitals |
| Google Play policy | Update rejected, new target SDK deadline, 16 KB page rule | No updates reach users | Calendar of deadlines (L2), pre-launch report on every release | Play Console email; policy blog |
| F-Droid build | Build fails on F-Droid's server, binary rejected | foss users stuck on an old version | Reproducible build, ask early about MediaPipe | F-Droid build log; their monitor |
| New Android release | Background restrictions, foreground service rules change | Playback stops in background on new OS | Test on the beta OS in the cloud lab or emulator each spring | Android beta release notes; issues |
| Storage | Phone full | E-STO-01 / E-STO-02 | LRU eviction, space checks | Diagnostics |

## 2. Monitoring (no telemetry)

All signals come from places the user or the store already provides, so nothing is added to the app.

| Signal | Where | Healthy | Act when |
| --- | --- | --- | --- |
| User-perceived crash rate | Play Console Android vitals | under 0.5% | over 1.09% (Play's bad-behaviour threshold) or any rise after a release \[A\] |
| User-perceived ANR rate | Play Console vitals | under 0.2% | over 0.47% \[A\] |
| New crash clusters | Play vitals, by version and device | none new after a release | any new cluster with more than 5 users |
| Store rating and reviews | Play Console | 4.3 or more | a 1 to 2 star review mentioning "stops", "silent", "download" |
| GitHub issues labelled bug | GitHub | under 10 open | a bug reported by 3 or more people |
| Mirror health | Weekly CI job | both mirrors return 200 or 206 | any failure |
| Diagnostics shared | GitHub issues | stall count near zero in logs | any log showing more than 3 stalls an hour on a Live tier |
| Release download counts | GitHub releases | steady | sudden 10× jump (possible abuse or a re-download bug) |

## 3. On-call basics for one developer

- **Weekly triage, 30 minutes, same day each week:** Play vitals, new reviews, new issues, mirror job result. Label each issue bug, question or idea.
- **Severity:**
  - **S1** playback broken for many users, data loss, or a privacy leak. Respond the same day if possible; fix or halt rollout within 48 hours.
  - **S2** a feature broken for some phones or files. Fix in the next release.
  - **S3** cosmetic or rare. Backlog.
- **Release safety:** every Play release goes out as a staged rollout (L2). Halting a rollout is the first move for any S1 found after a release.
- **Away time:** if the developer is away for more than a week, pin a short note to the GitHub repo and do not start a rollout in the week before.
- **Bus factor:** keep the signing key recovery steps and the store account recovery codes in a password manager with an emergency contact.

## 4. Runbooks for five likely incidents

### R1. Crash spike after a release

1. Halt the staged rollout in Play Console (Release > Production > Halt).
2. Open the top crash cluster in vitals; note device models, Android versions and the stack trace.
3. If it is in the TTS engine, check whether crash markers stepped the ladder down; if they did not, that is the bug.
4. Reproduce on the cloud lab or an emulator with the same Android version.
5. Fix, add a test, release as a new version code with a 1% rollout, watch 48 hours, then resume.
6. Post a short note on the GitHub release page.

### R2. Voice pack download failing for everyone (foss)

1. Check the weekly mirror job and try both URLs from a browser.
2. If the GitHub asset is gone or throttled, re-upload it to the same tag (the SHA-256 must not change) or let Hugging Face carry the load.
3. If both are down, pin a GitHub issue explaining that the system voice still works and when the pack will be back.
4. If a mirror must change URL, ship an app update with the new mirror list (the list is pinned in the APK by design).

### R3. Background playback stops on a new Android version or a vendor phone

1. Ask reporters for diagnostics (stall and service events) and their phone model.
2. Check the architecture's E3 notes and the Android release notes for foreground service or background start changes.
3. Reproduce on the cloud lab image for that version.
4. Fix in `:playback`; add the device or OS case to the E3 regression run.
5. For vendor battery killers, add a help page and an in-app link to the vendor's "don't optimise" setting.

### R4. A PDF reads in the wrong order or reads headers and footers aloud

1. Ask for a sample that has nothing private in it, or a description of the layout.
2. Add the sample (or a synthetic copy) to the golden corpus.
3. Fix the text pipeline rule; golden tests must pass on all existing samples (I10).
4. Ship in the next normal release; this is S2 unless it affects most PDFs.

### R5. Privacy leak suspected (for example a log contains a title)

1. Treat as S1. Ask the reporter to delete the public file or issue, or hide it yourself if you can.
2. Confirm with AT-05 using the reporter's version.
3. Fix the logging, add the case to AT-05, release with a 100% rollout because the fix only removes data.
4. Add a plain note to the release notes and the privacy policy changelog saying what was logged and that nothing was ever sent automatically.

## 5. Reliability targets for v1

| Target | Measure | Source |
| --- | --- | --- |
| No avoidable stalls on a Live tier | 0 stalls in a 60-minute session on the reference budget phone | E4 and the I1 test |
| Background playback survives 2 hours with the screen off | Pass on Android 9, 12, 14 and the newest release | E3 |
| Crash-free users | 99.5% or better | Play vitals |
| Resume accuracy | Resumes within one sentence of where the user stopped, after process death | I-test in B2 |
