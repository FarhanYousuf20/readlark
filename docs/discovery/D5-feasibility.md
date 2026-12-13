# D5 Feasibility

**Verdict: feasible, with one technical unknown to settle first.** Every v1 feature can be built with today's APIs at $0 a month. The open risk is whether a neural voice keeps up on mid-range phones for an hour; a one-week spike (E1, E3) answers it before any product code. Rename the app before launch: "Audio Reader" is already used by several store apps.

## Summary

| Area | Rating | Why |
| --- | --- | --- |
| Technical | Amber | APIs exist for everything; Kokoro speed on mid-range and Mali GPUs is unproven; AndroidX PDF is beta |
| Legal and policy | Green (amber on the name) | Offline, no data collected, Apache-2.0 models; name collides with existing store apps |
| Financial | Green | $25 one-time; $0 a month at any user count |
| Operational | Amber | v1 is about 240 hours for one person; the design is large, so scope discipline decides the date |

## 1. Technical

| Hard part | Why it's hard | Spike (from the architecture doc, §19) | Time |
| --- | --- | --- | --- |
| Speed on mid-range phones | Kokoro needs 0.93 s of CPU per second of audio on a Pixel 10 Pro; GPU results exist only for Adreno and PowerVR ([model card](https://huggingface.co/litert-community/Kokoro-82M)) | E1: Kokoro GPU/CPU, Phonon and system voice, 1.0/1.5/2.0, 20 minutes each, on a budget Mali, a mid Adreno and a flagship | 2 days |
| Screen-off playback | Android 17 silently fails audio calls without a visible activity or a proper foreground service ([Android](https://developer.android.com/about/versions/17/changes/bg-audio)); OEMs kill background apps | E3: 30-minute screen-off run with slow synthesis, forced Doze and strict audio mode; add a Samsung and a Xiaomi | 1 day |
| GPU stability | Driver crashes on untested GPUs kill the process | E2: 1,000 synthesis calls on Mali and PowerVR | 0.5 day |
| Gapless sentence playback | One playlist item per sentence may leave audible gaps | E4: compare captured output with concatenated files | 0.5 day |
| Clean reflow from PDFs | AndroidX PDF (1.0.0-beta01) gives text and positions, not structure; headers, footers and columns must be inferred | E8: confirm per-line bounds and outline access; PdfBox-Android as fallback | 1 day |
| Word highlighting | Timestamps appear on the Kokoro card but are unverified on Android | E7 | 0.5 day |
| Model download | 87–295 MB, must resume and verify | DownloadManager + SHA-256; Play Asset Delivery packs allow 1.5 GB | Build-time |
| 16 KB pages | Updates with native code must support 16 KB pages from 1 Feb 2027 ([Android](https://developer.android.com/guide/practices/page-sizes)) | Check MediaPipe `.so` alignment with `zipalign -c -P 16` | 1 hour |
| 32-bit phones | MediaPipe TTS is arm64-v8a only, minSdk 26 ([MediaPipe Android](https://developers.google.com/edge/mediapipe/solutions/audio/text_to_speech/android)) | None: those phones get the system voice | — |

Total spike: about 6 working days, on top of Google's sample app.

## 2. Legal and policy

| Topic | Finding | Rating |
| --- | --- | --- |
| Play policies | Needs the `mediaPlayback` foreground service type plus its permission, and the Play Console foreground-service declaration ([Android](https://developer.android.com/develop/background-work/services/fgs/service-types#media)). targetSdk 36 required since 31 Aug 2026 ([Play](https://support.google.com/googleplay/android-developer/answer/11926878)). New personal account: closed test with 12 testers for 14 days ([Play](https://support.google.com/googleplay/android-developer/answer/14151465)). | Green |
| Data protection (GDPR, UK GDPR, CCPA) | No account, no server, no analytics; the PDF and audio never leave the phone. Data safety form: "no data collected". Diagnostics are shared only by the user through the share sheet. | Green |
| Age rules | General audience, no user-generated content shared with others, no ads: rated Everyone. Not designed for children, so not in Families. | Green |
| Accessibility law | The EU Accessibility Act covers e-books and their software ([EC](https://commission.europa.eu/strategy-and-policy/policies/justice-and-fundamental-rights/disability/european-accessibility-act-eaa_en)); applies from 28 June 2025 and exempts micro-enterprises providing services *(both from memory, verify)*. Meet WCAG 2.2 AA anyway (U5). | Green |
| Health, finance, children rules | Not applicable. | Green |
| Model licences | Kokoro-82M and Phonon: Apache-2.0. PocketTTS: CC BY 4.0 with attribution ([MediaPipe TTS](https://developers.google.com/edge/mediapipe/solutions/audio/text_to_speech)). Kokoro's bundled lexicons: Apache-2.0, BSD, MIT. All compatible with GPLv3. | Green |
| Code licence | GPLv3 app with an Apache-2.0 TTS module works. A Google Play services dependency (ML Kit GenAI TTS) would need a GPLv3 section 7 exception and the `play` flavor only. | Green |
| Name and trademark | "Audio Reader" is generic and already used: "Text To Speech – Audio Reader" and "AudioReader: AI Text To Speech" on the App Store ([1](https://apps.apple.com/us/app/id1621275140), [2](https://apps.apple.com/us/app/audioreader-ai-text-to-speech/id6737531829)). Too generic to protect or to find in search. | **Amber: pick a distinctive name before the repo goes public (L1)** |
| Copyright of content | Users read their own files; the app never shares the text or generated audio. No MP3 export in v1. | Green |

## 3. Financial

| Item | Cost |
| --- | --- |
| Google Play developer account | $25 one-time |
| Servers, APIs, databases | $0: none exist |
| Model hosting | $0: GitHub release assets (2 GB per file limit *(from memory)*) and Hugging Face as mirror; Play Asset Delivery on Play |
| F-Droid listing | $0 |
| Domain for a project page | Optional, about $12 a year *(estimate)* |
| **Running cost per 1,000 users** | **$0** |
| **Worst case if abused** | **$0 to us.** Nothing is metered. Download abuse would hit GitHub or Hugging Face bandwidth, not a bill we pay. |

Break-even: there is no cash cost to recover. The real cost is time, about 240 hours to v1 (below), paid back in portfolio value (D6).

## 4. Operational

| Block | Estimate |
| --- | --- |
| Spikes E1–E8 | 6 days (about 40 h) |
| Text pipeline with golden tests | 50 h |
| Synthesis scheduler, placeholder playlist, segment store | 60 h |
| SessionPlayer, resume, sleep timer, media controls | 30 h |
| UI: library, reader with highlighting, reflow, settings, model download | 40 h |
| Hardening, release builds, store listings | 20 h |
| **Total** | **about 240 h: 12 weeks at 20 h a week** |

Maintenance after launch: about 2–4 h a week for issues, Android releases and model updates *(estimate)*. The risk is scope: the architecture already defers `:synth`, the second speed band and fragment polish to v1.1, and that discipline must hold.

## Blockers and mitigations

| Blocker | Mitigation |
| --- | --- |
| Kokoro too slow on mid-range phones | Phonon or system voice as default there, Kokoro opt-in with an honest speed label (capability tiers) |
| Background playback killed by OEMs | Media3 MediaSessionService, waiting placeholders, a one-time battery-optimisation prompt with the reason first |
| AndroidX PDF lacks the geometry reflow needs | PdfBox-Android fallback for extraction only |
| Name conflict | Rename before the public repo and store listings |
| Solo bandwidth | Freeze v1 scope at the R2 gate; anything new goes to v1.1 |
