# U3 Onboarding prototype

**Clickable prototype:** [Audio Reader onboarding prototype](https://claude.ai/artifact/9v37Gz6RMjo8LFBukkqQNb). Press Play on step 1 and tap through. Each step has a card beside it saying why it exists. Light and dark, Tide design.

**Result: onboarding is one screen and asks no questions.** From install to the first spoken word takes 3 taps: Add a PDF, pick the file, Play. The better voice is offered later, inside the Reader, after you have heard the phone voice for 60 seconds.

## The rule applied

Every step must change the plan or the experience, or it is removed. These were considered and removed:

| Considered | Why it was removed |
| --- | --- |
| Account or sign-in | Nothing is stored online; no account exists |
| Intro carousel (3 to 4 slides) | The welcome screen already says what the app does and the privacy promise in one screen |
| "What will you listen to?" question | The answer would not change any setting or screen |
| Choose a voice before starting | Asking before you have heard either voice is a guess; the offer comes after 60 s of listening instead |
| Choose a speed | 1.0x is right for a first listen; the speed chip is one tap away |
| Notification permission prompt (old ON3) | Media playback notifications are exempt from the Android 13+ notification permission ([Android docs](https://developer.android.com/develop/ui/compose/notifications/notification-permission)), so lock screen controls work without asking. The step changed nothing |
| Storage permission | Android's file picker gives access to the one file picked; no permission is needed |

**Permissions asked during onboarding: none.** The app's only permissions are install-time ones (internet for the voice download, foreground service for playback).

## The steps

| Step | Screen | Why it exists | What happens next | Edge cases |
| --- | --- | --- | --- | --- |
| 1 | ON1 Welcome | Says what the app does and that it is free, offline and private, before anything else | Add a PDF opens the picker; Try a sample opens a bundled sample in the Reader | Returning user never sees it again; process death returns to the Library |
| 2 | Android file picker | The only way to get a file in, with no storage permission | Picking a PDF starts the import | Cancel: empty Library with Add PDF, Paste text and Try a sample |
| 3 | LB2 First import | Shows honest progress, page by page | The Reader opens by itself when page 1 is ready (2 s budget per page) | No text on any page: E-IMP-04 in words, sample offered; locked or damaged file: E-IMP-02 or E-IMP-03 |
| 4 | RD1 Ready to play | The phone voice works with nothing to download. One hint, shown once: tap a sentence to start there | Play starts audio within 0.5 s at 1.0x | Hint never shown again after the first play |
| 5 | RD1 Listening, phone voice | First audio, 3 taps from install. Screen off keeps playing | After 60 s of listening the voice offer appears | Headphones removed: pause, no message |
| 6 | ON2 Natural voice offer | You can judge the better voice after hearing the current one. Inline card, never a pop-up. States size (351 MB), offline use and the live speed on this phone | Download on Wi-Fi, or Not now | Not shown on 32-bit phones or under 4 GB RAM. Not now hides it for good; Voices still has it |
| 7 | VO2 Downloading | Listening never stops for the download. Real numbers, Cancel always there | When verified and installed, step 8 | Wi-Fi lost: waits and resumes by itself (E-DL-02). Low space: E-DL-01 with the space needed. Hash fails: next mirror |
| 8 | Natural voice ready | You choose when to switch; it takes over at the next sentence boundary so no word is cut | Switch, or ignore it | Ignored: the phone voice carries on; switch any time in Voices |
| 9 | RD1 Listening, natural voice | Onboarding is over; the voice chip now says Natural | Nothing else is ever asked at start-up | Natural voice crashes later: E-TTS-01, falls back, audio continues |

## What this changed in U1

- ON3 (notification permission reason) is retired, and the F1 flow no longer has the permission branch.
- First run is 3 taps with no system prompt (was 3 taps plus one prompt).
- Settings no longer needs a "notifications denied" hint.

## Assumptions

- &#91;A\] The phone voice starts within 0.5 s on the reference budget phone (spike E7).
- &#91;A\] The 60 s delay before the voice offer is a first guess; the spike and the 20-person survey may move it.
