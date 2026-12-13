# R4 Metrics plan

The app has no telemetry, so every metric comes from sources that need no tracking: Play Console, GitHub, the local diagnostics log users choose to share, and your own soak tests. That costs some precision and keeps the privacy promise. Play Console metric names are *from memory*; confirm them when the account exists.

## North Star and inputs

**North Star: monthly active devices on Google Play** (devices that used the app in the last 30 days, from Play Console statistics). It rises only if people keep listening after the first try, which is the core value.

| Input metric | Source | Target at 90 days |
| --- | --- | --- |
| Store listing visitors → installers | Play Console acquisition | ≥ 30% *(A)* |
| Installs, all channels | Play Console, GitHub release downloads (API), F-Droid (no official per-app counts) | 5,000 (G4) |
| 30-day installer retention | Play Console | ≥ 25% *(A)* |
| GitHub stars | GitHub | 500 (G4) |
| Inbound job or freelance contacts | Your inbox | ≥ 3 (G6) |

## Guardrails

| Guardrail | Source | Threshold |
| --- | --- | --- |
| User-perceived crash rate | Android vitals | < 1.09% |
| User-perceived ANR rate | Android vitals | < 0.47% |
| Buffering pauses per listening hour | Soak test per release; shared diagnostics | ≤ 0.1 on Live configurations |
| Mid-word breaks | Soak test, audio capture | 0 |
| 1–2 star reviews mentioning "stops" or "lost my place" | Play reviews, read weekly | 0 per week |
| Running cost per user | Bills | $0 |
| Refund rate | n/a | Nothing is sold |

## Event taxonomy (local diagnostics only)

Written to the on-device log (≤ 5 MB, ≤ 7 days). Leaves the phone only through "Share diagnostics". No document text, titles or file names ever.

| Event | Trigger | Properties | PII check | Feeds |
| --- | --- | --- | --- | --- |
| `session_start` | Play pressed | voice, speed, tier, cached | None | Time to first audio |
| `first_audio` | First sample plays | ms | None | G2 |
| `playback_stall` | Buffering mid-document | duration\_ms, R, buffer\_s, thermal | None | Guardrail: pauses per hour |
| `stall_end` | Playback resumes | duration\_ms | None | Same |
| `engine_fallback` | Ladder steps down | from, to, reason | None | Reliability |
| `benchmark_result` | Benchmark ends | voice, band, R\_cool | Device model | Tier thresholds |
| `model_download` | Download ends | voice, bytes, result, ms | None | Download success |
| `resume` | Document reopened | delta\_sentences | None | G3 |
| `process_restart` | Service recreated | reason | None | Reliability |

## Funnels and cohorts

- **Acquisition funnel (Play Console):** listing visit → install → 30-day retained.
- **Activation funnel (closed test only):** install → first play → voice downloaded → 60 minutes listened. Measured from diagnostics the 12+ testers share at the end of the test, plus a 5-minute call with 5 of them.
- **Retention cohorts (D1, D7, D30):** Play Console installer retention by install week, where available *(A)*. No in-app cohorts.

## Weekly dashboard (15 minutes, Mondays)

1. Play Console: active devices, installs, uninstalls, rating, Android vitals.
2. Reviews: read every new one; tag "stops", "lost place", "voice", "PDF text".
3. GitHub: stars, traffic, release downloads, new issues with diagnostics attached.
4. Latest soak-test result for the current release.

## Consent

No consent banner is needed because nothing is collected (GDPR, UK GDPR, CCPA). If opt-in telemetry is ever added, it must be off by default, explained in one screen, and change the Play Data safety form first.
