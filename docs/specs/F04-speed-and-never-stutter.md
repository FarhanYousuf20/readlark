# F04 Speed and never-stutter waiting

**Purpose:** let people listen fast while never hearing a broken word, and be honest about what this phone can do. **PRD:** FR-PLY-04, FR-PLY-05. **Architecture:** §5.4 buffer policy, §6 speed, §7 placeholders, §11.3 tiers, §12 thermal, I1, I7, I8. **Screens:** PL3, PL6, RD1.

## States

| State | Shown as |
| --- | --- |
| Live | Playing; speed chip shows the value |
| Preparing (short) | PL6: "Preparing audio, about {s} seconds" under the controls; play button rim arc, from the Play tap on (also while the book and its voice load) until audio plays (owner, 12 Dec 2026) |
| Preparing (long, 3rd time in 10 min) | PL6 adds a one-tap offer: "Use the faster voice for smoother playback?" Switch / Not now |
| Cooling down | "Cooling down… Audio continues by itself in a moment." (E-PLY-03) |
| Speed sheet: within live limit | Live tag and caption with the limit |
| Speed sheet: above live limit | Prepares-ahead caption with expected wait |
| Speed sheet: unavailable speed | Slider stops at the last Prepare-ahead speed; caption explains |

## Rules

| Rule | Value |
| --- | --- |
| Range | 0.5x to 3.0x in 0.1 steps; presets 0.8, 1.0, 1.2, 1.4, 1.8 |
| Default | 1.0x; remembered per book (library.db `Document.speedTenths`, A3); "Use for all books" sets the default |
| Applying speed | ExoPlayer speed = userSpeed / renderBand; v1 renderBand is always 1.0 (1.5 from v1.1); within a band the change applies at once, heard within 0.5 s |
| Tier per voice and speed | C = userSpeed / renderBand; ρ = R\_hot / C with R\_hot = 0.7 × R\_cool. Live if ρ ≥ 1.0; Prepare-ahead if 0.5 ≤ ρ < 1; Unavailable if ρ < 0.5 \[A, E1\] |
| Live limit shown | The highest 0.1 step that is Live, e.g. "live up to 1.4x". The phone's voice is measured like any voice (owner, 5 Dec 2026: I8 outranks "no limit shown"); until it is measured, speeds above 1.0x show Prepares ahead |
| Expected wait | D = A × (1/R − 1/C), rounded up to 5 s below a minute, to whole minutes above |
| Buffer | Low watermark 20 listening seconds; hysteresis 30 s; target max(90 s, predicted deficit + 30 s); whole chapter while charging and cool \[A\] |
| Placeholder window | Current unit plus the next 8 in the playlist, ready or not (I1) |
| Never cut a word | A not-ready unit holds the player in BUFFERING at a sentence boundary; never ENDED before the document ends |
| Wait once (owner, 9 Dec 2026) | With R < C, a not-ready unit holds the player until enough is ready for 5 minutes with no gap (B = 300 s × (1 − R/C), capped by what is left), then it plays straight through; the hold ends early if synthesis stops (ARCHITECTURE §5.4) |
| Voice changes for slowness | Never automatic (§11.5); only the one-tap offer |
| Thermal | MODERATE: no whole-chapter fill; SEVERE: only keep above the low watermark; CRITICAL: stop synthesis, play what is ready, then Cooling down |
| Gap budget | A speed or voice change may cause at most one gap of 150 ms, at a sentence boundary (I7) |

## Edge cases

| Case | Behaviour |
| --- | --- |
| User drags the slider fast | Speed within a band applies live; no regeneration in v1 |
| Speed set above live limit, then phone heats | Wait estimate updates every 5 s; Cooling down if CRITICAL |
| Process death in Preparing | No auto-resume (I5); position kept |
| Rotation with the sheet open | Sheet stays, slider value kept |
| Battery saver on | Treated like MODERATE thermal: no whole-chapter fill |
| API 28 (no thermal listener) | rEwma below 70% of R\_cool for 60 s counts as SEVERE |
| Benchmark missing (first run, voice just installed) | Tiers show "Testing this voice…" until VO3 completes; speeds above 1.0 show Prepare-ahead meanwhile |

## Copy

- Live caption: "With the {voice} voice, this phone keeps up to {x}x live. Faster than that, audio is prepared ahead and may pause briefly between sentences."
- Above limit: "At {x}x, audio is prepared ahead. Expect short pauses at sentence ends, about {d} in total for this chapter."
- Unavailable: "{x}x is too fast for this voice on this phone. Try the {faster voice} voice."
- PL6: "Preparing audio, about {s} seconds"; from a minute on, "Preparing audio, about {m} minutes" (owner, 10 Dec 2026)
- Offer: "Use the faster voice for smoother playback?" Switch / Not now

## Events

`playback_stall`, `speed_change`.

## Acceptance tests

1. **F04-AT01** Fake synthesizer at R = 0.6, 1.0 and 3.0, and a drop halfway: no ENDED before the end, no cut word (I1).
2. **F04-AT02** Speed change within the band is heard within 0.5 s.
3. **F04-AT03** The slider never shows Live for a speed the benchmark measured as too slow (I8 unit test over tier boundaries).
4. **F04-AT04** Above the live limit the caption and wait estimate appear; at 3 stalls in 10 minutes the one-tap offer appears; the voice never changes without a tap.
5. **F04-AT05** Voice or band change: at most one gap of 150 ms or less, at a sentence boundary (I7, TeeAudioProcessor capture).
6. **F04-AT06** Simulated thermal CRITICAL: synthesis stops, ready audio plays, Cooling down shows, playback resumes by itself at MODERATE with no `play()` call (I5).
7. **F04-AT07** 60-minute soak at 2x on a 4 GB phone, screen off: 0 stalls per hour in a Live tier.
