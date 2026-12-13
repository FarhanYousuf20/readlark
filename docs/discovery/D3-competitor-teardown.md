# D3 Competitor teardown

Big apps split into two camps: free but robotic (system voices, often ads) and natural but paid and online ($99–$348 a year). Users of both complain most about losing their place, stopping in the background and surprise charges, not about features. Play listings and pricing pages read 2026-12-02; tap counts are estimates until the apps are installed and timed.

## Seven competitors

| App | Price and paywall | Free vs paid | Voice and likely tech | Est. taps to start listening | Standout UX | Rating |
| --- | --- | --- | --- | --- | --- | --- |
| [Speechify](https://speechify.com/pricing/) | $139/yr or $29/mo; paywall after onboarding quiz *(est.)* | Free: 10 standard voices, 5 files, 1.5x max. Paid: 1,000+ voices, 4.5x, scan, AI summaries | Own cloud neural TTS, streamed | 4–5 after a long first-run quiz *(est.)* | Celebrity voices, photo-to-audio, 4.5x | 4.1 Play (281K), 4.7 Trustpilot (7,261) |
| [ElevenReader](https://elevenreader.io/pricing) | $99/yr or $11/mo, 3-day trial on annual | Free: 10 h/month online. Paid: unlimited, 150 h offline downloads | ElevenLabs cloud voices | 3–4 *(est.)* | 1,000+ voices, pronunciation dictionary, voice design | 4.5 (68.8K) |
| [@Voice Aloud Reader](https://play.google.com/store/apps/details?id=com.hyperionics.avar) | Free with ads; one-time Premium removes them | Everything core is free | Native Android + system TextToSpeech | 3 *(est.)* | Reads PDF, EPUB, web; exports MP3; per-character voices | 4.4 (137K) |
| [ReadEra](https://play.google.com/store/apps/details?id=org.readera) | Free, no ads; premium under $15 per a review | Read-aloud free; some highlight colours paid | Native reader + system TTS | 4 *(est.)* | Best-rated reader (4.9), offline, every format | 4.9 (1.59M) |
| [Google Reading mode](https://play.google.com/store/apps/details?id=com.google.android.accessibility.reader) | Free | All free | Google accessibility service, on-device system TTS | 2 from any screen *(est.)* | Works over any app's text | 3.2 (6.07K) |
| [Marmalade TTS](https://f-droid.org/packages/app.marmalade.tts/) | Free, GPLv3 | All free | System TTS engine: built-in voice + downloadable Kokoro and PocketTTS | n/a (an engine other apps use) | Gives any reader app a neural voice | F-Droid, no ratings |
| [Aloud](https://github.com/temdah/Aloud) | Free, open source | All free | React Native, Supertonic via ONNX Runtime, PDF.js in a hidden WebView | 3 after a 263–398 MB download *(est.)* | Tap a sentence to start there; on-device voice | 0 GitHub stars |

## Top complaints, with sources

| App | Complaint | Source |
| --- | --- | --- |
| Speechify | "charged me €170 for their yearly subscription without my approval" (1 Nov 2026) | [Trustpilot](https://www.trustpilot.com/review/speechify.com) |
| Speechify | "They advertise this app as being free… it is not free to use" (30 Oct 2026) | [Trustpilot](https://www.trustpilot.com/review/speechify.com) |
| Speechify | Kindle reading skips large portions and reads out of order (Aug 2025, 857 helpful votes); PDFs pause arbitrarily | [Play](https://play.google.com/store/apps/details?id=com.cliffweitzman.speechify2) |
| ElevenReader | Heavy battery drain; doesn't work offline (May 2025); pronunciation edits had no effect (May 2026) | [Play](https://play.google.com/store/apps/details?id=io.elevenlabs.readerapp) |
| @Voice | Fake close buttons on ads open other apps (2025); odd pronunciations (2026) | [Play](https://play.google.com/store/apps/details?id=com.hyperionics.avar) |
| Librera | "lost my place 20+ times today alone" (Nov 2025) | [Play](https://play.google.com/store/apps/details?id=com.foobnix.pdf.reader) |
| Google Reading mode | Stops working in the background (Sep 2026); lost reading position when switching apps (Aug 2026) | [Play](https://play.google.com/store/apps/details?id=com.google.android.accessibility.reader) |
| T2S | Samsung update stopped background running; highlight "out of sync" at 1.2x (Feb 2024) | [Play](https://play.google.com/store/apps/details?id=hesoft.T2S) |
| Moon+ Reader | "unskippable full screen ads" (Jul 2026); read-aloud is Pro-only | [Play](https://play.google.com/store/apps/details?id=com.flyersoft.moonreader) |

Reddit threads were not reachable from here; the interview script in D4 covers the same ground with real users.

## Feature comparison

Yes / No / Paid / ? (not confirmed). Audio Reader column = the v1 plan.

| Feature | Speechify | ElevenReader | @Voice | ReadEra | Reading mode | Aloud | **Audio Reader v1** |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Natural (neural) voice | Paid | Yes (10 h free) | No\* | No\* | No | Yes | Yes |
| Natural voice offline | ? | Paid | No\* | No\* | No | Yes | Yes |
| Free, no ads | No | Partly | No (ads) | Yes | Yes | Yes | Yes |
| PDF | Yes | Yes | Yes | Yes | On-screen text | Yes | Yes |
| EPUB | ? | Yes | Yes | Yes | No | No | No (open question) |
| Highlight on the original page | ? | ? | No | ? | No | No (reflow) | Yes |
| Skips headers, footers, page numbers | ? | ? | Partly | ? | ? | ? | Yes |
| Sleep timer and resume | ? | ? | Yes | Yes | No (loses place) | Resume only | Yes |
| Max speed | 4.5x | 4.0x | System | System | ? | ? | 3.0x (tiered per voice) |
| Open source | No | No | No | No | No | Yes | Yes |

\*With Marmalade TTS installed, @Voice and ReadEra can use an offline Kokoro voice.

## Ten most common reasons users quit

1. Charged after a "free" download or trial (Speechify, Trustpilot).
2. Loses the reading position (Librera, Reading mode).
3. Stops when the screen is off or the app is in the background (Reading mode, T2S on Samsung).
4. Robotic system voice (every system-TTS app).
5. Ads, especially full-screen or fake close buttons (@Voice, Moon+).
6. Reads out of order or skips text (Speechify Kindle import).
7. Odd pauses inside PDFs (Speechify).
8. Battery drain (ElevenReader, T2S).
9. Needs a connection for the good voice (ElevenReader).
10. Mispronunciations that can't be fixed, and highlight out of sync at higher speed (@Voice, ElevenReader, T2S).

Seven of the ten are reliability and trust problems, not missing features.

## Positioning map

&#91;embedded content: positioning map · voice quality × cost to the listener\]

The big apps sit in the two left-hand or the bottom-right zones. The free-and-natural corner holds only projects a few weeks old.

## Our differentiation

**The free, offline, natural-voice reader that never loses your place or stops when the screen goes off.**

## What we must NOT copy

- A paywall or trial after a "free" download (Speechify's top complaint). No paid features at all in v1.
- Ads of any kind, and above all full-screen or fake-close ads (@Voice, Moon+).
- A long onboarding quiz before the first sentence plays. Target: first audio within 3 taps of opening a PDF.
- A cloud dependency for the good voice (ElevenReader).
- Feature sprawl: celebrity voices, AI summaries, voice cloning, translation. They don't help a commuter finish a chapter.
- A hidden WebView for PDF extraction (Aloud); use native AndroidX PDF so position mapping stays exact.

## Open questions

- Install the top five and time onboarding and taps to first audio (about 1 hour) to replace the estimates above.
- Marmalade TTS shows that a free Kokoro voice inside existing readers is weeks away from being common. Audio Reader's lasting edge has to be reliability, resume and PDF cleanup, not the voice.
