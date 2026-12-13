# D7 Go no-go memo

**Verdict: go, with changes (accepted by the owner on 2026-12-02 as "go, spike week first").** As a portfolio project this is a good bet: cheap, timely and a clear showcase of your strengths. As a business it isn't one, and it shouldn't pretend to be. The plan is only safe if a one-week device spike comes before any product code, because one unknown (voice speed on ordinary phones) can sink the core promise.

## The case for

- **Timing.** Google released open on-device voices on 10 Nov 2026; well-known apps still charge $99–$348 a year for natural voices (D2).
- **A real, large audience.** 58% of US adults have listened to an audiobook, and 84% value listening on the go (D1).
- **Competitors fail where you're strong.** Their top complaints are lost position, stopping in the background and surprise charges (D3). Background playback is your specialty.
- **Costs nothing to run.** $25 once, $0 a month, no abuse exposure (D5).
- **The repo is the product for your career.** A clean Kotlin, Media3 and MediaPipe codebase is rare and easy to show.

## The case against

- **The voice won't stay unique.** Marmalade TTS already gives existing reader apps a free Kokoro voice; Google could add the same voices to Reading mode or Play Books at any time.
- **It may not run well where most users are.** Kokoro needs 0.93 s of CPU per second of audio on a 2026 flagship; budget phones are unmeasured.
- **The chosen audience wants books, and books are often EPUB.** v1 reads only PDF and pasted text.
- **It earns roughly nothing directly.** Donations will likely stay under $50 a month (D6).
- **The design is big for one person.** 240 hours is realistic only if scope is frozen.

## Three biggest risks

| Risk | Mitigation | Owner and timing |
| --- | --- | --- |
| Neural voice too slow on mid-range phones | Spike E1 on three phones; capability tiers; Phonon and system voice as defaults where needed | Week 1, before product code |
| Screen-off playback killed (Android 17, OEMs) | Media3 MediaSessionService, waiting-placeholder playlist; spike E3 on Samsung and Xiaomi | Week 1 |
| The project ships but nobody notices | Publish the spike results as a write-up in week 2 as a reach test; README demo GIF; F-Droid + Play at launch | Week 2 and launch |

## What must be true

1. At least one neural voice runs at ≥ 1.2x real time at 1.0x speed on a \~$200 phone after 20 minutes of use.
2. Playback survives 60 minutes with the screen off on Samsung and Xiaomi phones.
3. Fewer than 40% of target listeners say their books are mainly EPUB, or EPUB moves into v1.
4. Book PDFs read cleanly: ≤ 1 audible error per 10 pages on 80% of a 30-file test set.
5. You're comfortable that the return is reputation and leads, not app revenue.

## Changes required before Phase 2

1. **Spike first.** Six working days on E1–E4, E7 and E8 using Google's sample app. Kill or pivot rule: if no neural voice passes condition 1, reposition as "the most reliable free reader with the system voice" or stop.
2. **Rename the app** before the repo or store listings go public ("Audio Reader" is taken and unsearchable).
3. **Run the 20-person survey (D4)** during the spike week; decide EPUB at the R2 scope gate.
4. **Lead with reliability, not the voice.** The pitch becomes "never stops, never loses your place, natural voice included".
5. **Money decided (2026-12-02): completely free, no paid plan, now or later.** An optional donation link is the only money touchpoint.
