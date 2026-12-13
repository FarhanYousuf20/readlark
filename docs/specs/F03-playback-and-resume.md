# F03 Playback, media controls and exact resume

**Purpose:** an hour of screen-off listening that never stops by itself and always resumes at the same sentence. **PRD:** FR-PLY-01, -02, -03, FR-RES-01 (FR-RES-02 is v1.1). **Architecture:** §7 placeholders, §9 SessionPlayer, I1, I4, I5. **Screens:** RD1, RD2, PL1, PL2, SY1–SY3.

## States

| State | Play button | Media session |
| --- | --- | --- |
| No book | Hidden (mini player hidden) | Inactive |
| Paused | Play | Paused, position at sentence start |
| Playing | Pause | Playing |
| Preparing | Pause + rim arc (F04) | Buffering, never Ended (I1) |
| Ended | Play, label "Finished"; Play restarts from page 1 after a confirm | Paused at end |
| Scan-only document | Disabled | Inactive |

## Rules

| Rule | Value |
| --- | --- |
| Control response | Every control acts within 200 ms (FR-PLY-01) |
| Skip | Back and forward 30 s, by audio time at the current speed; the seek snaps to the start of the sentence that holds the target, so audio never starts mid-word |
| Previous / next | Tap = previous / next sentence; long-press = previous / next paragraph. Previous within the first 2 s of a sentence goes to the sentence before |
| Headset and car buttons | Play/pause toggles; next = forward 30 s; previous = back 30 s (safer while driving than jumping chapters) |
| Media session timeline | One chapter at a time (outline chapter, else a 10-page part); title = book title, artist = chapter name, unless "Hide title on lock screen" is on (then "Readlark" and "Listening") |
| Notification | Media style: back 30, previous sentence, play/pause, next sentence, forward 30. Back and forward use the standard seek commands (30 s, same as the headset); previous and next sentence are custom session commands in the overflow slots. How many custom buttons show varies by Android version and maker, so the compact layout (back 30, play/pause, forward 30) must work on its own. Tapping opens RD1 at the current sentence |
| Position saving | On every sentence boundary and on pause, to library.db (`ReadingPosition` = docSha, unit index, char offset, pipelineVersion) |
| Resume | Always at the start of the saved sentence. After a text-rules update (`pipelineVersion` changed) within one sentence (FR-RES-01) |
| Audio focus | `AUDIO_CONTENT_TYPE_SPEECH`; pause on any focus loss; resume only after a transient loss if it was playing; never after a permanent loss |
| Becoming noisy | Headphones or Bluetooth disconnect pause playback (E-PLY-02) |
| No automatic play | No `play()` outside a user command (I5); opening the app or the Reader never starts audio |
| Notification permission | Never asked. The playback notification belongs to the media session, which Android 13+ exempts from POST\_NOTIFICATIONS (U3); controls show on the lock screen without a prompt |
| Foreground service | `mediaPlayback` type while playing or preparing; stops 10 min after pause \[A, per Media3 default\] |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Process death while playing | Service is foreground, so death is rare; if it happens, position from the last sentence boundary is kept; no auto-restart (I5) |
| Phone call | Pauses; does not resume after the call (permanent focus loss) |
| Navigation prompt | Pauses during the prompt, resumes after (transient loss) |
| Bluetooth reconnect | Does not auto-play; play button on the headset works |
| Rotation while playing | Audio unaffected; Reader keeps the highlighted sentence on screen |
| Duplicate taps on Play | Each tap toggles; the UI reflects the session state, not the tap count |
| Seek into text not yet extracted | Extraction of that page runs first; Preparing state until ready |
| Engine crash mid-sentence | Buffered audio keeps playing; ladder steps down (F05); E-TTS-01 once |
| The phone's voice fails one sentence 3 times (no voice below it) | That sentence is replaced by a short silence and playback carries on; E-TTS-04 once per session; Diagnostics counts it, without text (owner, 5 Dec 2026) |
| Playing past the extracted text | Sentences load in 10-page parts; at the end of a loaded part the player waits in Preparing until the next part's pages are extracted (I1) |
| Low storage | F09 rules; playback continues from memory for the current unit |
| Time zone change | No effect |

## Copy

- No permission screen: ON3 was retired in U3 because the media-session notification needs no permission on Android 13+.
- Ended: "Finished" and dialog "Start {title} again from the beginning?" Start again / Cancel
- Content descriptions: "Play", "Pause", "Back 30 seconds", "Forward 30 seconds", "Previous sentence", "Next sentence"

## Events

`first_audio`, `playback_stall`, `engine_fallback`.

## Acceptance tests

1. **F03-AT01** 60 minutes screen-off on each device in the matrix: 0 stops, 0 mid-word breaks (FR-PLY-02, spike E3).
2. **F03-AT02** Each control responds within 200 ms (instrumented).
3. **F03-AT03** Pause mid-sentence, kill the process, reopen and play: audio starts at the start of the same sentence (G3).
4. **F03-AT04** Reboot the phone, reopen: same as AT03.
5. **F03-AT05** Bump `pipelineVersion` in a debug build: resume lands within one sentence of the saved place.
6. **F03-AT06** Bluetooth headset: play/pause, next (+30 s), previous (−30 s) work; Android Auto shows the chapter as progress.
7. **F03-AT07** Unplug headphones while playing: playback pauses within 200 ms.
8. **F03-AT08** Lint and the strict background-audio emulator run find no automatic `play()` (I5).
9. **F03-AT09** "Hide title on lock screen" on: notification and lock screen show "Readlark" and "Listening", never the book title.
10. **F03-AT10** Fresh install on Android 13+ with app notifications never granted: press Play, lock the phone: media controls show on the lock screen and in the shade, and no permission prompt appears at any point.
