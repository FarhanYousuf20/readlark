# D1 Idea brief

Dec 2, 2026

Audio Reader turns any PDF or pasted text into a free, offline, natural-sounding audiobook for people who listen while commuting, doing chores or falling asleep. Primary user: commuters and book listeners (chosen 2026-12-02).

## Problem and who has it

Listeners have far more text they want to hear than audio that exists for it, and today's options make them pick between a robotic voice, ads, or a $140-a-year cloud subscription.

- **The audience is large and growing.** 157 million Americans (58% of adults) have listened to an audiobook, up from 51% a year earlier ([SSRS/Edison, Jun 2026](https://ssrs.com/insights/audiobooks-provide-convenience-and-time-away-from-screens/); [SSRS, Jan 2026](https://ssrs.com/insights/audiobook-reach-hits-new-high/)).
- **They listen to free their eyes and hands.** Ever-listeners value multitasking (86%), listening on the go (84%) and a break from screens (70%) ([APA 2026 survey via Infodocket](https://www.infodocket.com/2026/06/05/audio-publishers-association-reports-audiobook-sales-jump-9-to-2-43-billion/)).
- **Most text has no audio version.** About 750,000 audiobook titles are active ([same source](https://www.infodocket.com/2026/06/05/audio-publishers-association-reports-audiobook-sales-jump-9-to-2-43-billion/)), a small slice of the books, reports, manuals and public-domain PDFs people own.
- **Current tools fail on the listening session itself.** Speechify reviewers report PDFs read out of order and "arbitrary pauses"; ElevenReader reviewers report heavy battery drain and no offline use; Google Reading mode (3.2 stars) "stops working in the background"; @Voice Aloud Reader (10M+ installs) uses robotic system voices and shows ads ([Play listings, checked 2026-12-02](https://play.google.com/store/apps/details?id=com.cliffweitzman.speechify2)). Details in D3.

## Core job and the moment they open the app

**Job:** "Turn this document into something I can listen to for an hour without touching my phone, and pick up exactly where I stopped."

**Moments:** putting in earbuds at the station or starting the car; starting a chore; lying in bed with a sleep timer. The app is opened for under 10 seconds, then the screen goes off. Everything that matters happens with the screen off: steady playback, lock-screen and headset controls, and a saved position.

## Value proposition and why now

**Any PDF becomes a natural-sounding audiobook on your phone: free, offline, private, and it never loses your place.**

Why now: until November 2026 a natural voice meant a cloud subscription. On 10 Nov 2026 Google shipped open on-device voices for the MediaPipe Text-to-Speech task: Kokoro-82M (295 MB, Apache-2.0), PocketTTS and Phonon 31M (about 87 MB, English) ([Google blog](https://developers.googleblog.com/on-device-speech-recognition-and-text-to-speech-in-google-ai-edge-gallery/); [MediaPipe TTS overview](https://developers.google.com/edge/mediapipe/solutions/audio/text_to_speech)). Kokoro runs at 0.12 to 0.93 seconds of compute per second of audio on 2026 flagships ([model card](https://huggingface.co/litert-community/Kokoro-82M)). Almost no apps use it yet, so the first polished open-source one gets the attention.

## Riskiest assumptions, ranked

Rank = how likely it is to be wrong times how much of the plan it breaks.

| # | Assumption | If wrong | Cheapest test | Pass condition |
| --- | --- | --- | --- | --- |
| 1 | A neural voice keeps up with real time on a mid-range phone for a full hour | The headline feature only works on flagships | 3-phone benchmark on Google's sample app, 20-minute runs, Kokoro GPU/CPU and Phonon at 1.0x and 1.5x (2–3 days) | Phonon ≥ 1.2x real time on a \~$200 Mali phone after 20 minutes |
| 2 | Book listeners will accept PDF and pasted text without EPUB | The chosen primary user can't load most of their books | 5-question survey of 20 commuters (D4) plus a count of formats in their libraries | Under 40% say EPUB is their main format; otherwise move EPUB into v1 |
| 3 | Background playback survives OEM battery killers for 60+ minutes | "It stops when my screen is off" becomes the top review | 60-minute screen-off soak on a Samsung and a Xiaomi phone with the placeholder playlist | 0 stops in 3 runs per phone |
| 4 | Text extraction from real book PDFs is clean enough to listen to | Page numbers, headers and broken words make long sessions unbearable | Run 30 real book PDFs through the text pipeline and count wrong reads per 10 pages | ≤ 1 audible error per 10 pages on 80% of files |
| 5 | Users prefer the neural voice enough to download 87–295 MB | The download is skipped and the app looks like @Voice | Blind listening test: system voice vs Phonon vs Kokoro, 10 people, 2-minute clip | ≥ 7 of 10 prefer a neural voice and say they'd wait for the download |
| 6 | An open-source release gets noticed (the portfolio goal) | Months of work with no reach | Post the benchmark results as a write-up on r/androiddev before building the app | ≥ 50 upvotes or ≥ 20 repo stars in a week |

Note on #2: EPUB is structured HTML, so extracting it is easier than PDF reflow. If the survey says EPUB matters, it costs less than it looks.

## Open questions

- Should EPUB move into v1 now that book listeners are the primary user? Decide after the D4 survey or at the R2 scope gate.
- New source check: the Kokoro model card lists word timestamps (`WordTimestamp` with start and end seconds). Word highlighting may not need estimating; verify on a device.
