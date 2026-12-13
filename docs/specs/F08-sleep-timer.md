# F08 Sleep timer

**Purpose:** fall asleep or arrive at your stop without losing your place. **PRD:** FR-SLP-01. **Architecture:** §9 sleep timer, I5. **Screens:** PL4 (off, running), player chip on RD1 and SY2.

## States

| State | Player chip | Sheet (PL4) |
| --- | --- | --- |
| Off | Moon icon, "Sleep timer off" (content description) | Presets 15, 30, 45, 60 min and End of chapter; Close |
| Running, duration | Moon icon plus time left "29:41", updated each second | Big time left; +5 min, +15 min, End of chapter; Turn off; Done |
| Running, end of chapter | Moon icon plus "End of ch." | "Stops at the end of chapter {n}"; Turn off |
| Fading | Chip unchanged | Not shown |
| Finished | Chip returns to off | Not shown; playback paused |

## Rules

| Rule | Value |
| --- | --- |
| Presets | 15, 30, 45, 60 minutes and End of chapter (FR-SLP-01). No custom entry in v1 |
| Counting | Counts listening time with `SystemClock.elapsedRealtime`; a clock or time zone change has no effect |
| Pausing | Pausing the book pauses the timer; playing again continues it. The timer is about listening, not wall time |
| End of a duration | When time runs out, finish the current sentence, then fade over 2 s \[A\] and pause (§9) |
| End of chapter | Stops at the chapter's real last unit, not an estimated time (§9); same 2 s fade |
| Extend | +5 and +15 min add to the time left; the maximum is 3 hours |
| Position | Saved at the stop point, so resume starts at the next sentence |
| Where it lives | In `:playback` next to the session, so it keeps working with the app closed and the screen off; it survives the activity, not process death |
| Process death | The timer is lost with the process; playback is stopped anyway, so nothing plays on. Not restored on restart |
| Media controls | Playing from the lock screen or a headset after the timer fired starts normally with no timer |
| Remembered choice | The sheet highlights the last preset used; the timer itself never starts by itself |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Timer ends during the F04 preparing state | Stops at once (no sentence is playing); position stays at the waiting sentence |
| Timer ends during a phone call (already paused) | Timer is paused with playback, so it cannot end during a call |
| End of chapter chosen on the last chapter | Stops at the end of the book (F03 ended state) |
| Book has no outline | End of chapter = end of the current 10-page part |
| User changes book while the timer runs | Timer is cleared |
| User seeks while End of chapter is set | Target follows the new chapter |
| Speed changes while running | Duration timer is in real listening minutes, unaffected |

## Copy

- Sheet title: "Sleep timer"; helper: "Stops at the end of a sentence with a 2 s fade. Your place is saved."
- Running helper: "Stops at {mm:ss} left of {n} min, at the end of a sentence."
- Content descriptions: "Sleep timer off", "Sleep timer, {n} minutes left", "Sleep timer, end of chapter"

## Events

`sleep_timer` (minutes or end\_of\_chapter, ended\_by: timer or user).

## Acceptance tests

1. **F08-AT01** 15 min timer at 1.0x: playback pauses between 15:00 and 15:00 + one sentence, at a sentence end, with a 2 s fade (audio capture).
2. **F08-AT02** End of chapter: pauses after the chapter's last unit; position saved at the next chapter's first sentence.
3. **F08-AT03** Pause for 10 min in the middle of a 30 min timer: it still has the same time left when playback resumes.
4. **F08-AT04** Change the system clock and time zone while running: time left is unaffected.
5. **F08-AT05** Screen off, app swiped away from Recents while playing: the timer still fires.
6. **F08-AT06** After the timer fires, nothing plays until the user presses play (I5 lint plus a 10 min idle check).
7. **F08-AT07** +15 min on a timer with 2 min left: 17 min left; capped at 3 h.
8. **F08-AT08** TalkBack reads the chip value and each preset; the sheet works at 200% font.
