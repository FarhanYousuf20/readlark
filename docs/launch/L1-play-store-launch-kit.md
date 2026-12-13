# Audio Reader: L1 Play Store launch kit

Dec 2, 2026

## 1. Summary

This kit gets Audio Reader through Google Play review on the first try, and covers GitHub and F-Droid too. Rules were checked against Google's own pages on 2 Dec 2026 (sources in section 12). Run it alongside Phases 1 to 5 of the build, because the account steps take days and the closed test takes 14.

**The short version.** The app is about as simple as Play reviews get: no data collected, no ads, no purchases, no accounts, no sensitive permissions. The only declaration that needs real work is the foreground service for background audio, which needs a short screen-recorded video. The slowest part is the closed test: 12 testers opted in for 14 days in a row before production unlocks.

**Do these first (Phase 0 of the plan)**

1. Create the personal developer account and verify identity (P0-02).
2. Recruit 15 testers now (P0-03). The 14 days only start when 12 are opted in on a build.
3. Run the trademark search for Readlark and fix the package name (section 6) before making the store entry, because the package name can never change.
4. Host the privacy policy (section 9) on GitHub Pages.

**Dates that matter**

| Date | What | Effect on us |
| --- | --- | --- |
| 31 Aug 2026 (passed) | New apps and updates must target Android 16, API 36 | Our targetSdk is 36 already (NFR-SDK-01) |
| 30 Sep 2026 (passed) | Android developer verification enforced in Brazil, Indonesia, Singapore, Thailand | Play apps are covered by the Play account; see section 5 for GitHub and F-Droid |
| 1 Feb 2027 | Play blocks updates that do not support 16 KB memory pages | We support 16 KB from the first build (E-16k emulator, P6-03) |
| 2027, date not announced | Developer verification goes global | Register the package and signing key for GitHub and F-Droid builds (section 5) |
| About Aug 2027 \[A\] | Likely next target API step (API 37), following Google's yearly pattern | Plan an update in summer 2027 |
| Launch: about mid-March 2027 \[A\] | 12 weeks part-time from the spike, plus the 14-day closed test | Start recruiting testers in December |

## 2. Account and testing rules

**Account type: personal.** An organization account needs a D-U-N-S number and a registered business, which a solo open-source project does not have. Personal accounts cost $25 once and need identity verification. Use a project email address (not your personal one) as the public developer contact, because Play shows it on the listing.

**The closed-test rule.** Personal accounts created after 13 November 2023 must run a closed test before production unlocks:

| Rule | Detail |
| --- | --- |
| Testers | At least 12 |
| Duration | Opted in for at least 14 days in a row |
| Track | Closed testing |
| What does not count | A tester who opts out before day 14. A tester who opts out and back in restarts their own 14 days |
| Then | Dashboard > Apply for production. Three parts: about your closed test, about your app, about your production readiness. Review usually takes 7 days or less |

**How to pass it without stress**

- Recruit 15, not 12, so two drop-outs do not reset the clock (P0-03).
- Ship the closed-test build only when the app is ready to use daily (end of Phase 5), so testers actually listen and you have something to report in the form.
- Give testers one simple ask: "Listen to one PDF on your commute at least 3 times over the two weeks, then tell me what annoyed you."
- Keep a log of what testers reported and what you changed. The production application asks for exactly this.
- Push at least 2 updates during the test with fixes from tester feedback. A test where nothing changed is a common reason for a rejected application \[A, from developer reports, not Google's page\].
- Collect tester feedback through a private form or email. Do not ask testers to post reviews; closed-test feedback is private.

**Timeline.** Internal testing (just you) during Phases 4 and 5, closed test at the end of Phase 5, production application on day 15, then the staged rollout in L2.

## 3. Technical requirements

| Requirement | Rule now | Our build | Checked by |
| --- | --- | --- | --- |
| Target API | New apps and updates target Android 16 (API 36) since 31 Aug 2026; the extension window to 1 Nov 2026 is closed | targetSdk 36, minSdk 28 | CI lint, P6-03 |
| 16 KB memory pages | Apps targeting Android 15+ must support 16 KB pages on 64-bit devices; updates without it are blocked from 1 Feb 2027 | MediaPipe and any other native libraries aligned to 16 KB; AGP packaging with uncompressed, aligned `.so` files | E-16k emulator nightly; Play Console's App bundle explorer shows 16 KB status |
| 64-bit | 64-bit native code required where native code ships | `arm64-v8a` for neural voices; `armeabi-v7a` and x86 builds carry no MediaPipe and use the phone voice (ARCHITECTURE §11.6) | Bundle explorer |
| Format | Android App Bundle (AAB) for new apps on Play | AAB for Play; per-ABI APKs for GitHub and F-Droid | P6-05 |
| Play App Signing | Required for AAB | Upload key held by you; Play holds the app key. Publish both fingerprints | P0-04 |
| Download size | AAB base under Play's download limit; large files go in asset packs | App under 30 MB per ABI (NFR-SIZE-01); voice models in an on-demand asset pack in the `play` flavor, never in the base | `apkanalyzer` in CI; check Play's current asset pack limits at P5-03 \[A\] |
| Foreground service type | Apps targeting Android 14+ must declare each foreground service type in the manifest and in Play Console | `mediaPlayback` only | Section 4 |
| Background audio rules | Playback may not start from the background | Invariant I5, lint rule, strict-audio emulator | B2 F03-AT08 |

**Next platform step.** Google raises the target API every year. The next step (API 37) is not announced yet; expect it around August 2027 \[A\] and plan an update for it.

## 4. Policy declarations

All of these live in Play Console under **Monitor and improve > App content** (or **Policy > App content**). Answers match A6 Privacy and compliance.

**Permissions in the manifest**

| Permission | Why | Runtime prompt? | Play declaration? |
| --- | --- | --- | --- |
| `INTERNET` | Voice model download only | No | No |
| `ACCESS_NETWORK_STATE` | "Download on Wi-Fi only" setting | No | No |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep reading with the screen off | No | Yes, foreground service (below) |
| `WAKE_LOCK` | Media3 keeps the CPU awake during playback | No | No |
| `POST_NOTIFICATIONS` | Not declared (security audit, 13 Dec 2026): never requested in v1 (U3); the playback notification is a media notification and is exempt, and the voice download's progress shows in the app and through the system's DownloadManager | No | No |

No storage, photo, location, contacts, accessibility service, `QUERY_ALL_PACKAGES` or exact-alarm permission. Add `tools:node="remove"` for `com.google.android.gms.permission.AD_ID` in case a library adds it (A6, checked in CI).

**Declarations**

| Declaration | Answer | Notes |
| --- | --- | --- |
| Foreground service | Type: media playback. Description: "Reads the user's PDF aloud with the screen off, started by the user tapping Play." Impact if deferred: "Audio stops mid-sentence and the listener loses their place." Use case: media playback | Needs a video link: a 20 to 30 s screen recording, unlisted on YouTube, showing a user opening a PDF, tapping Play, locking the screen, audio continuing, and the lock-screen controls. Playback must be visibly user-started |
| Data safety | No data collected. No data shared. | Model downloads send no user data. "Share diagnostics" is a user-started share-sheet action to an app the user picks, which Play does not count as collection \[A, confirm wording in the form's help text\] |
| Ads | No, the app contains no ads | Also no ad SDK in any dependency |
| App access | All functionality available without special access | No login. Say the neural voice is an optional download |
| Target audience and content | Ages 16 to 17 and 18 and over | Keeps the app out of the Families program, which has extra rules. Store listing has nothing that appeals mainly to children |
| Content rating | IARC questionnaire, section 10 | Expected: Everyone, PEGI 3 \[A\] |
| News app | No |  |
| Health apps | No health features |  |
| Financial features | None | The donation link opens a web page outside the app; no in-app payments |
| Government app | No |  |
| AI-generated content | Out of scope, in our reading | Google lists chatbots, AI image generators and apps that make recordings of real people as in scope. Reading the user's own text in a stock voice generates no new content. Never market a voice as sounding like a real person. Revisit if a voice-cloning or summary feature is ever added |
| Advertising ID | Does not use it |  |
| Account deletion | Not applicable | No accounts |
| Executable code download | Not applicable | Voice models are data files verified by SHA-256; no code is downloaded or loaded at run time |

**Payments.** The donation link (GitHub Sponsors or similar) opens in the browser and unlocks nothing. That keeps it outside Play's payments policy, which covers in-app purchases of digital goods \[A: re-read the Payments policy at P6-06\].

## 5. Distribution outside Play: GitHub and F-Droid

Android now asks that apps on certified phones come from a verified developer, even when they are not installed from Play.

| Fact | Detail |
| --- | --- |
| Announced | 25 Aug 2025 |
| Enforced since | 30 Sep 2026 in Brazil, Indonesia, Singapore and Thailand, for apps from seven participating stores (Play, Samsung, Xiaomi and others) |
| Not yet covered | Direct APK downloads and other stores, including GitHub and F-Droid |
| Global | Planned for 2027; no date announced as of 2 Dec 2026 |
| Full-distribution account | $25 and identity verification; you register your package names and signing keys |
| Free limited tier | For students and hobbyists, up to 20 devices; too small for a public app |
| User escape hatch | A one-time advanced setting with a 24-hour wait lets users install unverified apps; `adb` installs still work |
| F-Droid's position | Opposed (open letter, 24 Feb 2026); its future under the policy is not settled |

**What to do**

1. Your Play developer account is already a verified identity. When the global rollout opens registration, register the package name and the one signing key used for Play, GitHub and F-Droid (A1 ADR 14 already uses one key) \[A: check whether the Play account covers this or needs a separate step\].
2. Make the F-Droid build reproducible (P6-05). F-Droid can then ship the APK signed with your key, so one registered key covers every channel. If F-Droid signs with its own key instead, that key must also be registered.
3. Ask F-Droid about this in the same early issue as MediaPipe's native code (P0-06).
4. Say plainly on the GitHub release page which signing fingerprint to expect.

This does not block v1: GitHub and F-Droid installs keep working until the global date, and Play installs are unaffected.

## 6. App name check

"Audio Reader" has always been the working name (R1). It is a poor store name: it is a generic description, which is hard to protect as a trademark, it does not stand out in search, and it collides with existing apps such as "AudioReader AI: Text to Speech" on the App Store.

| Candidate | Store and web search, 2 Dec 2026 | Verdict |
| --- | --- | --- |
| Audio Reader | Several "AudioReader" text-to-speech apps; many "PDF Audio Reader" style titles | Avoid as the name; keep the words in the subtitle for search |
| Lectern | Two existing Android apps: "Lectern: Read Books/PDFs Aloud" and "Lectern: EPUB & PDF Reader", plus a GitHub project with the same idea | Taken |
| PageCast | "PageCast: RSS to Podcast" on the App Store | Too close |
| Tidewell | "Tidewell: Tide Times & Chart" on the App Store | Taken |
| **Readlark** | No app, store developer or product with this exact name found on Google Play, the App Store or the web. Nearest: Readlax, Readlab, Readlyst (different words) | **Chosen (3 Dec 2026)** |

**Why Readlark.** A lark sings early, the commuter's hour. It is short, easy to say aloud (it will be spoken by voice assistants and friends), and distinctive. The domain and GitHub organisation are to be checked at P0-08.

**Store title (30 characters max):** `Readlark: PDF Read Aloud` (24 characters). The words after the colon carry the search terms people type.

**Before you commit to any name (P0-08)**

- Search the trademark databases by hand: USPTO, EUIPO and WIPO's Global Brand Database, classes 9 (software) and 41 (education and entertainment). A web search is not a trademark search \[A\].
- Check the name on Google Play in the US, UK and India store fronts, F-Droid, and GitHub.
- Check the `.app` or `.org` domain and the GitHub organisation name.
- Choose the package name once, for example `app.readlark` or `io.github.<you>.readlark`. It can never change on Play.

Readlark was chosen on 3 Dec 2026, and this kit uses it throughout. The hand trademark search below is still to do.

## 7. Store listing copy (English)

Language: English (United States) as the default listing. Add English (United Kingdom) and English (India) as copies of the same text, since India, the US and the UK are the expected largest audiences (Project Context). Every claim below is something the app does in v1; no "best", "#1" or "human" claims (A6).

| Field | Limit | Text | Length |
| --- | --- | --- | --- |
| App name | 30 | Readlark: PDF Read Aloud | 24 |
| Short description | 80 | Listen to your PDFs, even with the screen off. Offline, no ads, free forever. | 77 |
| Full description | 4,000 | Below | 2,328 |

**Full description**

> Readlark reads your PDFs aloud with your phone's own voice, right on your phone. Put your phone in your pocket, lock the screen, and keep listening on the bus, the train or the walk home. When you come back, it starts at the exact sentence where you stopped.
>
> Free forever. No ads. No account. No tracking.
>
> WHY LISTENERS USE IT • Keeps reading with the screen off, for hours, without stopping by itself • Picks up at the same sentence, even after a restart • Highlights each sentence on the real PDF page, or in a clean, resizable text view • Skips running headers, footers and page numbers, so you hear the book, not the layout • Works offline. Your documents never leave your phone
>
> LISTEN YOUR WAY • Speed from 0.5x to 3x. Readlark tells you honestly which speeds your phone can voice live and which need a few seconds to prepare • Sleep timer that fades out at the end of a sentence, or at the end of the chapter • Headset, car and lock-screen controls: 30 seconds back and forward, play and pause • Tap any sentence to start reading from there • Light and dark themes that follow your phone
>
> VOICES Readlark starts with your phone's own voice, so you can listen the moment you open a PDF. On phones that can run it, you can download an optional natural-sounding voice (a one-time download, on Wi-Fi by default). It runs entirely on your phone. Readlark measures your phone first and only offers what will play smoothly.
>
> YOUR DOCUMENTS • Open a PDF from your files, share one from email or chat, or paste text • Scanned PDFs without a text layer are detected and explained, not read as silence • Remove a book and its audio is gone from your phone
>
> PRIVATE BY DESIGN Readlark collects no data. There is no account, no analytics and no advertising. The only time it uses the internet is to download a voice you asked for. A local diagnostics log stays on your phone unless you choose to share it.
>
> OPEN SOURCE Readlark is free and open-source software (GPL-3.0). The code is on GitHub, where you can report problems, suggest features or check exactly what the app does. If it helps you, you can support development with an optional donation; nothing in the app is locked.
>
> Good to know • English only for now • Reads PDFs and pasted text. EPUB and web pages are not supported yet • Scanned, image-only pages cannot be read aloud yet

**Search terms.** Play has no keyword field; it reads the title, short description and full description. The copy above already uses each of these phrases naturally, once or twice, which is enough. Repeating them more reads as keyword stuffing, which Play's metadata policy forbids.

| Priority | Phrase | Where it appears |
| --- | --- | --- |
| 1 | PDF read aloud, read PDF aloud | Title, description |
| 1 | PDF reader with voice, listen to PDF | Short and full description |
| 2 | text to speech, read aloud offline | Full description (pivot, owner 9 Dec 2026: the natural voice is no longer a headline phrase) |
| 2 | offline, no ads, free | Short and full description |
| 3 | audiobook from PDF, read along, sleep timer | Full description |

Check the copy against the final build at P6-06: any feature that slips from v1 comes out of the description.

## 8. Screenshots, feature graphic, icon and category

**Phone screenshots.** Eight, portrait, 1080 x 2400 px (taken from the real app on the R-mid phone at the end of Phase 5, not from the mockups). Each has a caption band at the top in Manrope 800 on `deep` teal, with the screen below. The first three carry the message on their own, because most people never swipe further.

| # | Screen | Theme | Caption | What must be visible |
| --- | --- | --- | --- | --- |
| 1 | RD1 Reader, playing | Light | Your PDFs, read aloud | A real page with the coral-underlined sentence, the player card |
| 2 | SY2 Lock screen | Dark | Keeps reading with the screen off | Lock-screen media controls, book title (use a public-domain book) |
| 3 | LB1 Library | Light | Right where you left off | Four books with progress, mini player |
| 4 | PL3 Speed sheet, live | Light | Up to 3x, honestly labelled | Speed slider with the Live and Prepares ahead tags |
| 5 | RD2 Text view | Dark | Follow along, sentence by sentence | Reflowed text at a large size with the highlight |
| 6 | PL4 Sleep timer running | Dark | Falls asleep when you do | Timer chip and presets |
| 7 | VO1 Voices | Light | Voices tested on your phone | Phone voice and the natural voice with its size and its honest tag |
| 8 | ST1 Settings | Light | No ads. No account. Free forever. | Settings list showing Hide title, backups, Diagnostics |

Rules: use only public-domain book titles and pages in screenshots (for example Project Gutenberg books); no device frames with brand logos; no claims in captions that the description does not back up. Tablet screenshots (7-inch and 10-inch) are optional; add two from E-tablet if time allows, since tablet users see them first.

**Feature graphic (1024 x 500 px, PNG or JPEG).** Deep teal ground (`deep` token). On the left, the Readlark wordmark in Manrope 800, white, with the line "Your PDFs, read aloud" beneath in coral. On the right, a single PDF page drawn flat with one sentence underlined in coral, and a soft waveform leaving the page. No phone frame, no screenshots, no other text. Keep the wordmark and line inside the central safe area, because Play crops the edges in some placements. Check it at 50% size: the name must still be readable.

**App icon (512 x 512 px, 32-bit PNG).** The adaptive launcher icon from P1-05 on a deep teal background, with a monochrome version for themed icons. No text in the icon.

**Category and details**

| Field | Value | Why |
| --- | --- | --- |
| App or game | App |  |
| Category | Books & Reference | The primary user listens to books and long documents; competitors that read documents aloud sit here or in Productivity. Books & Reference is less crowded \[A\] |
| Tags | Choose up to five that fit, such as text to speech, audiobooks, PDF reader, accessibility \[A: pick from Play's list in the Console\] |  |
| Contact email | A project address, for example readlark@your-domain | Shown publicly |
| Website | The GitHub Pages site | Hosts the privacy policy too |
| Privacy policy URL | The GitHub Pages privacy page (section 9): `https://<owner>.github.io/readlark/privacy/`, the address About opens (P5-06) | Required for every app |

## 9. Privacy policy and terms

Play requires a privacy policy URL for every app, and the policy must match the Data safety answers. Publish the text below on GitHub Pages (it is also in the starter pack as `docs/store/PRIVACY_POLICY.md`), link it in the Play listing and in the app's About screen, and fill the three bracketed fields.

**Checklist**

- [ ] Hosted at a stable public URL that is not a PDF and needs no login.
- [ ] Names the app and the developer, and gives a contact email.
- [ ] Matches the Data safety form (no data collected or shared) and the permissions in the manifest.
- [ ] Linked from Play Console, the store listing website, and About in the app (ST4).
- [ ] Effective date filled; old versions kept in the repository's history.
- [ ] Terms of use: not required by Play for this app. The GPL-3.0 licence already states there is no warranty, and the About screen shows it. Add a short "Provided as is, with no warranty" line under the licence in About.
- [ ] Open-source licences screen (ST5) lists every dependency, the Manrope font (OFL 1.1) and the voice models (Apache-2.0).

**Policy text**

> ### Readlark privacy policy
>
> Effective date: \[launch date\]. Applies to Readlark for Android from Google Play, GitHub and F-Droid.
>
> **In short: Readlark does not collect, store on any server, or share any personal data. Everything stays on your phone.**
>
> **What the app keeps, and where.** Readlark keeps the following only on your phone, in the app's private storage: copies of the PDFs you open and the text you paste, so they still open if the original moves; your library (book titles, reading positions and when you last opened each book); generated audio for the parts of a book you listen to (a cache of up to 300 MB, cleared automatically); your settings, such as theme, speed and sleep timer; a diagnostics log of technical events, which never contains book titles, file names or text, keeps at most 5 MB and deletes entries older than 7 days; and voice files you choose to download. We (the developer) cannot see any of it. There are no accounts, no analytics, no advertising, no crash-reporting service and no advertising ID.
>
> **When the app uses the internet.** Only to download a voice you asked for, from the app's GitHub releases page, from Hugging Face, or (in the Google Play version) from Google Play. These downloads send no information about you or your documents; the servers see an ordinary download request, as for any file. Readlark makes no other network connections. Links in the About screen open in your browser, which has its own privacy policy.
>
> **When you choose to share something.** "Share diagnostics" opens Android's share sheet with the diagnostics log. Nothing is sent unless you pick an app and send it yourself. If you send it to us, we use it only to fix the problem you reported and delete it when the issue is closed.
>
> **Backups.** Android may back up the app's library database and settings to your Google account if you have backup turned on. Your documents, audio and voices are never backed up. In Settings you can turn on "Keep library out of backups" so only settings are backed up.
>
> **Permissions.** Internet and network state: download a voice you asked for and respect "Wi-Fi only". Foreground service (media playback) and wake lock: keep reading aloud with the screen off. Notifications: show voice download progress on Android 13 and later; the app never asks for it, and the playback controls work without it. Readlark does not ask for access to your files, photos, contacts, location, microphone or camera. You choose each document with Android's file picker.
>
> **Deleting your data.** Remove a book to delete its copy, position and audio. Remove a voice in Voices. Uninstalling Readlark deletes everything it stored on your phone. Nothing exists anywhere else, so there is nothing else to request.
>
> **Children.** Readlark is not directed at children under 13 and collects no data from anyone.
>
> **Changes.** If this policy changes, the new version will be posted at this address with a new effective date, and noted in the release notes. A change that adds any data collection would be explained in the app before it takes effect.
>
> **Contact.** \[project email\] · Source code and issues: \[GitHub URL\]

## 10. Content rating answers (IARC questionnaire)

Play Console > App content > Content rating. The questionnaire wording changes from time to time, so read each question; the answers below follow from what the app does \[A\].

| Question area | Answer | Reason |
| --- | --- | --- |
| Category | Reference, news or educational (if offered), otherwise utility or productivity | It reads the user's own documents |
| Violence, blood, fear | No | The app ships no content of its own |
| Sexual content, nudity | No | Same |
| Crude humour, profanity | No | The sample document is a public-domain text checked for this |
| Controlled substances (drugs, alcohol, tobacco) | No |  |
| Gambling or simulated gambling | No |  |
| Can users interact or exchange content with each other? | No | No chat, no sharing between users |
| Does the app share the user's location with others? | No | No location access |
| Can users buy digital goods? | No | Donations happen on a web page and unlock nothing |
| Is it a web browser or search engine, or does it offer unrestricted internet access? | No | Links open the user's own browser |
| Does the app contain user-generated content? | No | Users only listen to their own files; nothing is published |

**Expected ratings:** Everyone (ESRB), PEGI 3, USK 0, IARC 3+ \[A\]. A user's own PDF can contain anything, but that is the user's content on their own device, as with any PDF reader.

**The bundled sample** ("Try the sample" in F11) must be public domain and suitable for all ages, for example the opening chapter of a classic novel from Project Gutenberg with the licence header removed.

## 11. Pre-submission checklist

Tick every line before sending the first production release for review. Lines marked P-numbers are tasks in `docs/IMPLEMENTATION_PLAN.md`.

**Account and test**

- [ ] Personal account verified; developer name and public contact email set (P0-02).
- [ ] App name and package name final; trademark and store checks done (P0-08, section 6).
- [ ] Closed test: 12 or more testers opted in for 14 consecutive days, feedback log kept, at least 2 updates shipped during the test (P6-07).
- [ ] Production access application submitted with the feedback log.

**Build**

- [ ] AAB signed with the upload key; Play App Signing on; fingerprints published (P0-04, P6-05).
- [ ] targetSdk 36; 16 KB support shown in the App bundle explorer; 64-bit native code (section 3).
- [ ] Voice models in an on-demand asset pack, not in the base module (P5-03).
- [ ] Pre-launch report: no crashes, no accessibility errors, no security warnings.
- [ ] Merged manifest: only the permissions in section 4, no `AD_ID`, only the launcher, share target and media service exported (A5 AT-04).
- [ ] Version name and code follow the scheme; release notes written.

**App content**

- [ ] Privacy policy URL live and matching the app (section 9).
- [ ] Data safety: no data collected, no data shared.
- [ ] Ads: none. App access: no restrictions. Target audience: 16 to 17 and 18+.
- [ ] Content rating questionnaire submitted (section 10).
- [ ] Foreground service declaration for media playback with the video link (section 4).
- [ ] News, health, financial, government: all answered "no".

**Store listing**

- [ ] Title, short and full description pasted from section 7 and re-checked against the build.
- [ ] 8 phone screenshots with captions; feature graphic; 512 px icon (section 8).
- [ ] Category Books & Reference; tags chosen; contact email and website set.
- [ ] English (US) default, English (UK) and English (India) listings copied.

**Release**

- [ ] B2 pre-release manual checklist done on a real phone (TEST\_STRATEGY §11).
- [ ] Staged rollout plan from L2 ready (first stage 5%), with the stop rules.
- [ ] GitHub release and F-Droid submission prepared with the same version and fingerprint (section 5).

## 12. Sources and open questions

**Sources (read 2 Dec 2026)**

- [Target API level requirements for Google Play apps](https://developer.android.com/google/play/requirements/target-sdk)
- [App testing requirements for new personal developer accounts](https://support.google.com/googleplay/android-developer/answer/14151465)
- [Support 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)
- [Foreground service and full-screen intent requirements](https://support.google.com/googleplay/android-developer/answer/13392821)
- [Understanding Google Play's AI-Generated Content policy](https://support.google.com/googleplay/android-developer/answer/14094294)
- [Google didn't ban Android sideloading: what changed Sept. 30](https://android.gadgethacks.com/news/google-android-sideloading-restrictions-sept-30-explained/) (secondary source, updated 26 Oct 2026) and [Keep Android Open](https://en.wikipedia.org/wiki/Keep_Android_Open)
- Name checks: [Lectern on Android](https://chrome-stats.com/d/dev.nexlytech.Lectern), [Lectern: EPUB & PDF Reader](https://chrome-stats.com/d/nl.hofstack.lectern), [PageCast](https://apps.apple.com/us/app/-/id6757996869), [Tidewell](https://apps.apple.com/app/id6788731790), [AudioReader AI](https://apps.apple.com/us/app/audioreader-ai-text-to-speech/id6737531829)
- From memory, to confirm in the Console: listing field limits (30, 80, 4,000 characters), feature graphic size (1024 x 500), icon size (512 x 512), screenshot count (2 to 8 per device type), questionnaire wording.

**Open questions**

1. **App name.** Readlark was chosen on 3 Dec 2026. Still to do: the hand trademark search and the package name (section 6, P0-08).
2. **Does the Play developer account cover developer verification for GitHub and F-Droid builds,** or is a separate registration needed once the global rollout opens? Check when Google publishes the 2027 date.
3. **F-Droid's answer** on MediaPipe's prebuilt native code and on verification (P0-06).
4. **Voice model size** for the listing and the download screen: about 300 to 350 MB depending on the build chosen after the spike (E1).
5. **Category:** Books & Reference is recommended; Productivity is the alternative if early installs come mostly from students and work documents.
