# B1 Overview and error catalogue

Dec 2, 2026

## How to use these specs

One tab per MVP feature (R2 Must), written for Claude Code to build from without guessing. Each tab has: purpose and PRD IDs, a states table, a rules table with exact numbers, edge cases, copy, local diagnostics events, and numbered acceptance tests (`F03-AT05` = feature 3, test 5). B2 maps every acceptance test to a test type. \[A\] marks a number the device spike may change; the spec value stands until it does.

**When documents disagree, this order wins:**

| Rank | Source | Wins on |
| --- | --- | --- |
| 1 | Architecture invariants I1–I13 and A5 security rules | Data safety, privacy, threading, anything that could lose a place or leak a title |
| 2 | This B1 spec | Behaviour, numbers, states, copy |
| 3 | R1 PRD acceptance criteria | Anything B1 doesn't state |
| 4 | Design (U2–U5 images and specs) | Layout, spacing, colour, type, motion |
| 5 | R3 user stories | Intent, when everything above is silent |

Known disagreements, settled here:

- **Speed range.** PRD says 0.5x to 3.0x; design shows the same. Architecture renders only at 1.0 (1.5 from v1.1) and plays faster with ExoPlayer. B1 follows the PRD range and the architecture method.
- **Natural voice offer timing.** PRD implies download from Voices only; design (U1 F1) adds an inline offer after 60 s of first listening. Design wins: it does not block and it is the better first experience.
- **Lock screen title.** PRD says show the chapter on media controls; A5 T-09 adds a setting to hide the title. Both: default shows it, the setting hides it.
- **Library sort.** PRD: last read first. Design: same. No other sort in v1.
- **Next and previous.** PRD FR-PLY-01 and the first architecture draft said paragraph (double press for chapter). Settled 2 Dec 2026, architecture updated to match: in the app, tap = sentence and long-press = paragraph; headset, car and watch = 30 s back and forward (safer while driving); media notification = back 30, previous sentence, play/pause, next sentence, forward 30, with a compact view of back 30, play/pause, forward 30. A 30 s seek snaps to the start of the sentence that holds the target. No chapter jump from buttons in v1.
- **Theme default.** The first architecture draft made light the default; PRD FR-SET-01 and the design follow the system. B1 follows the system, with Light and Dark as overrides; architecture updated.
- **Backups.** Architecture §13 backs up the library database; ST1 adds "Keep library out of backups" (off by default), which moves the database out of the backup set at the next start (F09). Architecture updated.

## Rules every feature shares

Feature tabs list only what differs from these.

| Situation | Rule |
| --- | --- |
| Process death | All user state lives in Room or DataStore before the UI shows it as done. ViewModels restore from `SavedStateHandle` (screen, scroll, open sheet). Playback position is saved on every sentence boundary and on pause (goal G3). Playback never restarts by itself after process death (I5). |
| Rotation and resize | No state in Composables except transient animation. Sheets stay open across rotation. Layout reflows; 600 dp max content width. |
| Time zone or clock change | No feature depends on wall-clock time except "last read" labels and the sleep timer. Store timestamps as UTC epoch millis; the sleep timer counts with `elapsedRealtime`, so a clock change does not shorten or lengthen it. |
| Duplicate taps | Every action that starts work (import, download, remove, share) is idempotent or debounced for 600 ms; a second tap while busy does nothing. Play/pause toggles are never debounced. |
| Offline | Everything works offline except voice download (E-DL-02). No screen shows a generic "no internet" state. |
| Slow network | Only the voice download uses the network; see F05 retries and stall rules. |
| Server errors | There is no server. Third-party host errors map to E-DL-03 and E-DL-04. |
| Low storage | Check before every write larger than 1 MB: free space must stay above 200 MB after the write, else E-STO-01 (evict) or E-STO-02. |
| Permission denied | No runtime permission is asked in v1 (U3, 2026-12-02). The playback notification is a media-session notification, which Android 13+ exempts from POST\_NOTIFICATIONS, so lock screen and notification controls work without asking. The voice-download progress notification is not exempt: if the user has turned notifications off it appears only in Task Manager, and the in-app progress (VO2) stays the source of truth. Never declare a permission the app does not use. |
| Accessibility | Every control 48 dp; every icon has a content description; TalkBack order follows reading order; 200% font scale works without clipped text. |

## Shared error catalogue

The source of truth is Phase 3, tab A4 §4; it is repeated here so specs and tests can cite one place. The Kotlin `ErrorCode` enum follows this table. Every code is used by at least one feature tab and one test.

| Code | When | Copy | Surface | Used in |
| --- | --- | --- | --- | --- |
| E-IMP-01 | File is not a PDF | "This file isn't a PDF, so it can't be read aloud." | Snackbar | F01 |
| E-IMP-02 | Password-protected PDF | "This PDF is locked with a password. Unlock it in another app, then add it again." | Dialog | F01 |
| E-IMP-03 | Damaged PDF | "We couldn't open this PDF. It may be damaged." | Snackbar with Try again | F01 |
| E-IMP-04 | No text layer | "This PDF has no text we can read. It looks like a scan." | Banner on the book and row | F01, F07 |
| E-IMP-05 | File permission lost | "We lost access to this file. Please choose it again." | Dialog with Choose file | F02 |
| E-DL-01 | Not enough space | "You need about {n} MB free to download this voice." | Inline, Open storage | F05 |
| E-DL-02 | Waiting for network | "Waiting for Wi-Fi. You can allow mobile data instead." | Inline, toggle | F05 |
| E-DL-03 | File failed the check | "The download was damaged. Trying again." / last mirror: "The voice couldn't be downloaded. Please try later." | Inline, Retry | F05 |
| E-DL-04 | All mirrors failed | "The voice couldn't be downloaded. Please try later." | Inline, Retry | F05 |
| E-DL-05 | Phone can't run the voice (the §11.2 gate; for Kokoro also no OpenGL ES 3.1, or its GPU engine failed to start after the download: owner, 8 Dec 2026) | "This voice needs a newer phone. Your phone's built-in voice will keep working." | Inline | F05 |
| E-TTS-01 | Engine failed to start | "The natural voice stopped working, so we switched to your phone's voice." | Snackbar, once per session | F03, F05 |
| E-TTS-02 | Engine crashed twice | Same as E-TTS-01, with Details (opens Diagnostics) | Snackbar | F03, F10 |
| E-TTS-04 | The phone's voice failed one sentence 3 times | "One sentence couldn't be read aloud and was skipped." | Snackbar, once per session | F03 |
| E-TTS-03 | No system TTS | "Your phone has no text-to-speech voice. Install one to listen." | Dialog, Open settings | F05, F11 |
| E-PLY-01 | Generation behind | "Preparing audio, about {s} seconds" (from a minute on: "Preparing audio, about {m} minutes") | Player status (PL6) | F04 |
| E-PLY-02 | Focus lost or headphones out | No message; pause | None | F03 |
| E-PLY-03 | Phone too hot, synthesis paused | "Cooling down… Audio continues by itself in a moment." | Player status (PL6) | F04 |
| E-STO-01 | Cache evicted to keep playing | "Storage is full. Older listening cache was cleared to keep playing." | Snackbar, once per session | F09 |
| E-STO-02 | Out of space | "Your phone is out of space. Free some space to keep listening." | Dialog, Open storage | F09 |
| E-SYS-01 | Unexpected error | "Something went wrong. Your place in the book is saved." | Snackbar, Details | all |

## Local diagnostics events

There is no analytics SDK and no telemetry (R4, A6). These events go only to the on-device ring log (5 MB, 7 days) and leave the phone only when the user taps Share diagnostics. No event carries document text, titles, file names or paths; documents appear as an 8-character hash.

| Event | Properties | Feature |
| --- | --- | --- |
| `import_result` | source (picker, share, paste), pages, has\_text\_ratio, ms, error\_code | F01 |
| `first_audio` | ms, cache\_hit, voice, band | F03 |
| `playback_stall` | duration\_ms, voice, speed, R, buffer\_s, thermal | F04 |
| `speed_change` | from, to, tier\_after | F04 |
| `engine_fallback` | from, to, reason | F05 |
| `model_download` | voice, bytes, result, ms, mirror\_index | F05 |
| `benchmark_result` | voice, R per band, result (measured, no\_time, failed), ms, speak\_ms (time on the 15 s clock, owner 8 Dec 2026), ram\_mb, device\_model | F05 |
| `error_caught` | area (app\_start, playback\_service, book, player, now\_playing, import, downloads, benchmark, host\_writes, position\_save, diagnostics\_share), error (the exception's class only, never its message) | Crash and ANR audit, 9 Dec 2026 |
| `extraction_waiting` | minutes (a load still waiting for its pages' text, asked for again each minute) | Crash and ANR audit, 9 Dec 2026 |
| `sleep_timer` | minutes or end\_of\_chapter, ended\_by (timer, user) | F08 |
| `cache_evict` | freed\_mb, reason | F09 |
| `error_shown` | code, surface | all |

## Feature index

Eleven tabs cover every R2 Must. PRD IDs and architecture sections are at the top of each tab. Screen codes are the U1 list; images and specs are in the U4 canvas and the U5 handoff pack.

| Tab | Feature | Main screens |
| --- | --- | --- |
| F01 | Import PDF and pasted text | LB2, LB3, SY4 |
| F02 | Library | LB1, LB4, LB5 |
| F03 | Playback, media controls and exact resume | RD1, RD2, PL1, PL2, SY1 to SY3 |
| F04 | Speed and never stutter | PL3, PL6, SH3 cooling down |
| F05 | Voices, download and benchmark | VO1 to VO3, ON2 |
| F06 | Text cleanup | RD2 (its output) |
| F07 | Reader and sentence highlighting | RD1, RD2 |
| F08 | Sleep timer | PL4 |
| F09 | Settings and storage | ST1, ST2 |
| F10 | Diagnostics, About and donation | ST3, ST4, ST5, SH5 |
| F11 | First run | ON1, ON2, LB2, RD1 |

Not in v1: FR-CHP-01 chapters sheet (PL5, v1.1), FR-RES-02 resume from media controls after the app was killed (v1.1), FR-PRN-01 pronunciation fixes (P2).
