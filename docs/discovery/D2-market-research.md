# D2 Market research

The read-aloud app market is real and growing about 13% a year, but it is priced at $99–$348 a year for natural voices; no well-known app offers a free, offline, natural voice on Android. That gap is Audio Reader's opening, but small open-source projects started closing it in November 2026. As of 2026-12-02; category = Android apps that read documents and e-books aloud, markets = English-speaking.

## Market size

The research firms disagree by 2.5x on the total and mostly measure enterprise speech (call centres, cars), so the bottom-up user numbers below matter more than the headline.

| Level | Size | Method and source |
| --- | --- | --- |
| TAM: global text-to-speech market, 2026 | $1.72B to $4.36B | Analyst reports: [GMI](https://www.gminsights.com/industry-analysis/text-to-speech-market) $1.72B, [Mordor](https://www.mordorintelligence.com/industry-reports/text-to-speech-market) $4.36B, [Polaris](https://www.polarismarketresearch.com/industry-analysis/text-to-speech-market) $4.37B. Mostly B2B. |
| SAM: consumer read-aloud apps, revenue | About $30M+ a year from mobile stores for the leader alone | Speechify earned $2.5M net in May 2025 from the App Store and Google Play ([Appfigures](https://appfigures.com/resources/insights/20250711/amp?f=3)); ×12 = $30M. Others don't publish revenue. *Estimate.* |
| SAM: Android users of read-aloud apps | 25M+ installs | Sum of Play install floors of dedicated TTS readers: Speechify 10M+, @Voice 10M+, ElevenReader 1M+, Reading mode 1M+, plus smaller apps (D3). Installs, not active users. *Lower bound.* |
| SOM: Audio Reader, year 1 | 10,000–30,000 installs, 1,000–3,000 GitHub stars | *Assumption:* a free, well-presented open-source app across Play, F-Droid and GitHub with one launch post. Under 0.1% of the SAM. Revisit after the r/androiddev test (D1 #6). |

## Growth

- Text-to-speech grows 12.7%–14.0% a year to 2031–2035; on-device ("edge-embedded") TTS grows faster, 14.1%–15.3% ([Mordor](https://www.mordorintelligence.com/industry-reports/text-to-speech-market), [GMI](https://www.gminsights.com/industry-analysis/text-to-speech-market)).
- Neural voices already hold 67% of the market and grow 15% a year ([Mordor](https://www.mordorintelligence.com/industry-reports/text-to-speech-market)).
- Listening is growing: US audiobook sales rose 9% to $2.43B in 2025, and adults who have listened rose from 51% to 58% in a year ([APA via Infodocket](https://www.infodocket.com/2026/06/05/audio-publishers-association-reports-audiobook-sales-jump-9-to-2-43-billion/), [SSRS](https://ssrs.com/insights/audiobook-reach-hits-new-high/)).

## Top 10 Android apps that read aloud

Sorted by Play installs. Only Speechify's revenue is public; the rest is unknown. Play listings read 2026-12-02.

| App | Installs | Rating | Voice | Price | Ads |
| --- | --- | --- | --- | --- | --- |
| [Google Play Books](https://play.google.com/store/apps/details?id=com.google.android.apps.books) | 1B+ | 4.7 | Read-aloud on e-books, few voice and speed options | Free (sells books) | No |
| [ReadEra](https://play.google.com/store/apps/details?id=org.readera) | 50M+ | 4.9 | TTS on PDF/EPUB | Free; a review cites a one-time premium under $15 | No |
| [Speechify](https://speechify.com/pricing/) | 10M+ | 4.1 | Own cloud neural voices | $139/yr or $29/mo; free tier 10 standard voices, 1.5x cap. \~$2.5M/month net (May 2025) | No |
| [@Voice Aloud Reader](https://play.google.com/store/apps/details?id=com.hyperionics.avar) | 10M+ | 4.4 | System TTS | Free + one-time Premium | Yes |
| [Moon+ Reader](https://play.google.com/store/apps/details?id=com.flyersoft.moonreader) | 10M+ | 3.5 | System TTS, Pro only | IAP | Yes |
| [Librera](https://play.google.com/store/apps/details?id=com.foobnix.pdf.reader) | 10M+ | 4.0 | System TTS | Free | Yes |
| [ElevenReader](https://elevenreader.io/pricing) | 1M+ | 4.5 | ElevenLabs cloud voices | Free 10 h/month; Ultra $11/mo or $99/yr | Not labelled |
| [Google Reading mode](https://play.google.com/store/apps/details?id=com.google.android.accessibility.reader) | 1M+ | 3.2 | System TTS, on-device | Free | No |
| [AudioPDF](https://play.google.com/store/apps/details?id=com.readpdf) | 50K+ | 4.8 | System TTS, offline | Free | No |
| [Readify AI](https://play.google.com/store/apps/details?id=com.readin.app) | 10K+ | 4.8 | 100+ AI voices, cloning | Free, optional sign-in | No (per listing) |

NaturalReader and T2S are also large but their pages could not be read; they go into D3 if needed.

## Pricing ranges

- **Natural (neural) voices: $99–$348 a year.** ElevenReader $99/yr; Speechify $139/yr or $29/month ($348/yr).
- **System voices: free with ads, or a one-time unlock** (@Voice, Moon+, ReadEra).
- **Free natural voices:** only from tiny open-source projects. Speechify's free tier uses standard voices capped at 1.5x; ElevenReader's free tier caps at 10 hours a month and needs a connection. Free on-device neural voices exist only in very new, small projects: Marmalade TTS (F-Droid, GPLv3, a system voice engine with Kokoro and PocketTTS, 11 Nov 2026), Aloud (React Native, 0 GitHub stars) and DocReader (50+ installs).

## Regulation that affects this category

| Rule | What it means for Audio Reader |
| --- | --- |
| [European Accessibility Act](https://commission.europa.eu/strategy-and-policy/policies/justice-and-fundamental-rights/disability/european-accessibility-act-eaa_en) covers e-books and e-book software | Applies in the EU from 28 June 2025 *(date from memory; verify in D5)*. A read-aloud app is an accessibility aid, so TalkBack support and contrast must be solid. A free open-source app from a solo developer may fall under the micro-enterprise exemption *(lawyer question)*. |
| GDPR, UK GDPR, CCPA | Almost no exposure: no account, no server, no analytics. Diagnostics leave the phone only when the user shares them. |
| Copyright | The app reads files the user already has and never redistributes them or the generated audio. Avoid a "share as MP3" feature in v1. |
| Model licences | Kokoro and Phonon are Apache-2.0; PocketTTS is CC BY 4.0 and needs Kyutai attribution ([MediaPipe TTS](https://developers.google.com/edge/mediapipe/solutions/audio/text_to_speech)). |

## Platform trends, next 12 months

| Date | Change | Impact |
| --- | --- | --- |
| In force since 31 Aug 2026 | New apps and updates must target API 36 ([Play](https://support.google.com/googleplay/android-developer/answer/11926878)) | targetSdk 36 at launch; expect API 37 in Aug 2027 *(not yet announced)* |
| 1 Feb 2027 | Updates with native code must support 16 KB memory pages ([Android](https://developer.android.com/guide/practices/page-sizes)) | MediaPipe ships native libraries: check they are 16 KB aligned before launch |
| Android 17, now | Background audio hardening: audio and audio-focus calls fail silently without a visible activity or a non-short foreground service; apps targeting 37 need while-in-use capability ([Android](https://developer.android.com/about/versions/17/changes/bg-audio)) | Use Media3 MediaSessionService and never start playback from the background. Already a rule in the architecture doc. |
| Since 2023 | New personal Play accounts need a closed test with 12 testers for 14 days ([Play](https://support.google.com/googleplay/android-developer/answer/14151465)) | Recruit 12+ testers about 3 weeks before launch |
| 10 Nov 2026 | On-device neural TTS: MediaPipe (Kokoro, PocketTTS, Phonon) and ML Kit GenAI TTS through AICore, up to 50x real time on supported phones ([Google](https://developers.googleblog.com/on-device-speech-recognition-and-text-to-speech-in-google-ai-edge-gallery/)) | The enabler for this app, and a threat: Google may put the same voices into Reading mode or Play Books |

## Three openings a solo developer can win

1. **Free, offline, natural voice.** Every natural voice from a known brand costs $99+ a year or needs a connection. The free on-device alternatives are weeks old with almost no users. The window is open but short: Marmalade TTS already lets @Voice or Librera speak with Kokoro, so the voice alone won't stay unique. It has to come with opening 2.
2. **Screen-off reliability for long sessions.** Users of the big apps complain about losing their place (Librera: "lost my place 20+ times today"), stopping in the background (Reading mode, T2S on Samsung) and pauses in PDFs (Speechify). Commuters care about this first, and it's the strength of the reviewed playback design.
3. **The open-source reference for on-device TTS.** Android developers have no good example of MediaPipe TTS in a real app. An Apache-2.0 TTS module plus a write-up earns stars and reputation, which is the project's actual goal.
