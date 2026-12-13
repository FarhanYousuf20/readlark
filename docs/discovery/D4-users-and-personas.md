# D4 Users and personas

Four personas, built from D1–D3 evidence; they are hypotheses until 10–20 interviews confirm them. The primary persona is the daily commuter on a mid-range phone, because she tests every risky assumption at once: speed on modest hardware, screen-off reliability and format needs.

## Personas

|  | Priya, daily commuter (primary) | Marcus, driver and audiobook regular | Elena, night listener | Tom, Android developer |
| --- | --- | --- | --- | --- |
| Context | 27, Bengaluru, 75 min of metro a day; Redmi or Galaxy A phone, 6 GB, Android 14 | 41, Ohio, 50 min driving a day; Pixel 8; Libby and Audible user | 34, London; listens in bed with a sleep timer; mild dyslexia; Galaxy A54 | 29, Berlin; evaluates the repo, maybe contributes |
| Goal | Get through non-fiction and work PDFs on the commute | Hear books and reports that have no audiobook | Fall asleep to a book and wake up knowing where she stopped | Learn how to ship on-device TTS in a real app |
| Frustrations | Ads and robotic voice in @Voice; playback stops on her phone with the screen off | Charged after a Speechify trial; cloud voices need signal in rural stretches | Apps lose her place after the timer; bright screens at night | Samples are toys; no reference for background playback + MediaPipe |
| Tech level | Medium: installs apps, won't touch battery settings | Low-medium | Medium | High |
| Willingness to pay | $0; maybe a one-time $2–3 | Distrusts subscriptions; would donate or pay \~$10 once | Low | $0 (pays in stars, issues, PRs) |
| What wins them | Natural voice that keeps going at 1.5x for an hour, offline | Car and Bluetooth controls that work, no account, no charge | Sleep timer, dark theme, exact resume | Clean modules, tests, a write-up |

## Jobs to be done

1. When I start my commute, I want my PDF playing within seconds, so I use the whole ride.
2. When my screen is off, I want playback to keep going until I stop it, so I never pull out my phone.
3. When I come back later, I want to resume at the exact sentence, so I don't re-listen or miss parts.
4. When I'm short on time, I want to listen faster without the voice garbling, so I finish more.
5. When the PDF has headers, footers and page numbers, I want them skipped, so the reading flows like a book.
6. When I fall asleep, I want playback to stop at a sentence end and remember where.
7. When I have no signal, I want the good voice to still work.
8. (Developer) When I add TTS to my app, I want a working reference, so I don't rediscover the pitfalls.

## Priya's current journey

The journey breaks at step 5: the moment the screen goes off. That is where Audio Reader has to be strongest.

| Step | What she does today | Pain | Audio Reader's answer |
| --- | --- | --- | --- |
| 1. Gets a PDF | Downloads a book or report from WhatsApp, email or a website | File lands in Downloads with a cryptic name | Share-to-app and "Open with" import; title from PDF metadata |
| 2. Opens it in a reader | Opens @Voice, waits through an ad | Ads before the first word | No ads, ever |
| 3. Starts listening | Taps play; robotic voice reads the running header and page number | Sounds like a machine; hears "Page 47" every page | Natural voice; headers, footers and page numbers removed |
| 4. Speeds up | Sets 1.5x | System voice slurs; highlight drifts | Generated at the chosen speed band; highlight driven by real timings |
| 5. Screen off on the metro | Pockets the phone | Playback stops after a few minutes on some phones | Media3 foreground service, waiting placeholders, battery-optimisation guidance on first long session |
| 6. Gets off the train | Pauses from earbuds | Sometimes the pause doesn't register | Full MediaSession: earbuds, lock screen, car |
| 7. Resumes in the evening | Reopens the app | Starts from the page top or the wrong place | Resume at the exact sentence, saved on every sentence |

## Interview script (10 questions, 20–30 minutes)

For 10–20 people who listen to audio on a commute or drive at least 3 days a week. Ask about the past, not hypotheticals.

1. Walk me through your last commute. What did you listen to, and how did you start it?
2. What did you want to listen to recently but couldn't, because no audio version existed?
3. Where do those texts usually live: PDF, EPUB, web pages, Kindle, something else? Roughly what share each?
4. Have you ever had a document read aloud by an app? Which one, and what made you stop or keep going?
5. Tell me about a time playback stopped or lost your place. What did you do?
6. What speed do you listen at? Has a voice ever become hard to follow at that speed?
7. How often are you without signal while listening?
8. Have you paid for a reading or audiobook app? What made it worth it, or what made you cancel?
9. How do you control playback while moving: earbuds, car, watch, lock screen?
10. If you could change one thing about listening to documents, what would it be?

## Survey (5 questions, for 20+ respondents)

1. How many days a week do you listen to spoken audio while commuting or driving? (0 / 1–2 / 3–4 / 5+)
2. What format is most of the text you'd like to listen to? (PDF / EPUB / web articles / Kindle / other)
3. Which voice do you prefer? Play three 20-second clips: system voice, Phonon, Kokoro. (A / B / C / no preference)
4. Would you download a 90–300 MB voice once to get the voice you picked? (Yes on Wi-Fi / Yes anytime / No)
5. What has made you stop using a read-aloud app? (Robotic voice / ads / cost / stopped in background / lost my place / other)

## Answers that would change the plan

| If we hear | Then |
| --- | --- |
| EPUB is the main format for 40%+ (survey Q2, interview Q3) | Move EPUB into v1; it's cheaper to extract than PDF |
| Fewer than 7 in 10 prefer a neural voice (Q3) | Make the system voice the default and the download optional; reconsider the pitch |
| More than 30% refuse a 90–300 MB download (Q4) | Default to Phonon (\~87 MB) or the system voice; Kokoro only on request |
| Kindle or web articles dominate | Primary user is wrong for a PDF app; revisit D1 before Phase 2 |
| "Stopped in background" or "lost my place" lead Q5 | Confirms reliability as the headline; keep the current architecture priorities |
| Most listen at 1.0–1.25x | Drop the second speed band from v1 entirely |
