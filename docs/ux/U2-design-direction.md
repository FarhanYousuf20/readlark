# U2 Design direction and design system

**Direction: Tide. Approved by the owner on 2026-12-02.** Cool paper, deep teal and one coral accent that belongs only to listening. The player lives on a floating deep-teal card, so the thing you came for is always the most obvious object on screen. It should feel modern, polished and confident, while staying calm enough for hours of listening. Three directions were shown (Lamplight, Tide, Pulse) on the same five screens in light and dark; Tide was chosen.

- Design system, rebuilt for Tide (tokens, Manrope, 11 components with states, brand book): [Audio Reader Design System](https://claude.ai/artifact/LL4PRXAHYQJWgmMxmFfbtP)
- Chosen: [Tide key screens](https://claude.ai/artifact/4H6nMaJWo128VBSZQcjP15), five screens in light and dark, 360 × 760 dp
- Not chosen, kept for reference: [Lamplight](https://claude.ai/artifact/KhheDvvrtPzE4rus4FHJJQ) (warm paper, Literata serif) and [Pulse](https://claude.ai/artifact/8rCFKtk4emn9f9mLAqsRZG) (black and lime, Bricolage Grotesque)

## What competitors' screens get wrong

From the D3 competitor review and its user complaints, re-read for UI only.

| App | What users dislike in the UI | What we do instead |
| --- | --- | --- |
| Speechify | Upsell screens before the first listen; premium voices shown then locked; busy home with many tiles | No paywall exists. First screen has two buttons. Every voice shown is usable |
| ElevenReader | Sign-in before use; dark, glossy look that is hard to read in daylight | No account. A true light theme tuned for daylight on a train platform |
| @Voice Aloud Reader | Dozens of tiny controls and settings; dated, crowded player | Five big controls, the rest behind four chips |
| Voice Aloud Reader, ReadEra | Ads over the player; place lost after the app is killed | No ads. The mini player always shows where you stopped |
| Most TTS readers | Highlight jumps or lags the voice; colour-only highlight | Sentence highlight tied to the audio boundary, with an underline as well as colour |

## Why it looks like this (behavioural reasons)

1. **Calm lowers the cost of starting.** Commuters open the app standing, one-handed, in a hurry. One strong action per screen (Add a PDF, Play) on a quiet ground means the next step is obvious in under a second.
2. **Honesty builds trust in a voice.** The speed sheet and Voices screen say exactly what this phone can do live. People forgive a short pause they were told about; they uninstall over one they weren't.
3. **The accent marks listening, not alerts.** Coral only appears on the play button, the scrubber, progress and the spoken sentence, so the eye learns that coral means "listening". Warnings use separate colours with words and icons.
4. **One place for the player.** The deep-teal card holds every playback control in the Reader and the mini player in the Library. The same shape in both places tells people where to look without reading.
5. **Thumb reach.** Player controls and chips sit in the bottom 300 dp; the play button is 72 dp and centred.
6. **Clear at a glance and at 200%.** Manrope is an open, geometric sans that stays legible at 13 sp and at the largest system font size, and one bundled family keeps the APK small. Colour-block letter covers let people find a book by colour before they read its title.

## Design system summary

| Part | Decision |
| --- | --- |
| Colour roles | `paper`, `paper-raised`, `paper-sunken`, `ink`, `ink-muted`, `outline`, `primary` (deep teal), `deep` + `on-deep` (player surfaces), `coral`, `play-bg` + `play-icon`, `progress`, `highlight` + `highlight-edge`, `page-highlight`, `cover-1` to `cover-4`, `focus`, `success`, `warning`, `danger`; light and dark |
| Contrast | Checked by script: every text pair 4.5:1 or more in both themes; control borders and focus ring 3:1 or more; `on-deep` on `deep` 11:1. Coral sits only on `deep` or dark grounds (4.3:1 or more); on light paper it is 2.6:1, so book progress there uses the darker `progress` (3.8:1 on its track) |
| Type | Manrope only (OFL 1.1): display 31, title-lg 24, title 18, body-lg 18, body 16, label 14, caption 13 sp; ExtraBold headings with slight negative tracking; nothing readable below 13 sp |
| Spacing | 4, 8, 12, 16, 24, 32, 48 dp; side margin 16; floating cards 12 dp in; touch targets 48 dp |
| Radius | 4 PDF page, 12 covers and chips, 16 buttons and banners, 20 rows and cards, 28 player card and mini player, 32 sheet tops, full for play button and tags |
| Elevation | Colour first: the deep cards float by contrast; shadows only on sheets and the Add PDF button; dark theme uses hairlines |
| Motion | 200 ms emphasized decelerate for sheets and screens; 120 ms highlight crossfade; reduced motion = instant or 100 ms fade |
| Icons | Material Symbols Rounded, outlined, weight 400 |
| Copy voice | Plain, calm, honest; sentence case; no exclamation marks; next step in every error |
| Components | Button, PlayButton, PlayerCard, Chip, Tag, BookRow, MiniPlayer, SpeedSlider, Banner, Snackbar, Sheet, each with states |
| Layout | Drawn at 360 × 760 dp (1 px = 1 dp); stretches to any width; centred 600 dp column on tablets |

## The five key screens

| Code | Screen | What it proves |
| --- | --- | --- |
| ON1 | Welcome | Value and privacy in one screen; first audio is 3 taps away |
| LB1 | Library with mini player | Resume in 2 taps; scan files flagged in words |
| RD1 | Reader, page view, playing | The highlight on the real page; five big controls; chips for the rest |
| PL3 | Speed sheet | The live limit shown honestly, nothing blocked |
| VO1 | Voices | Capability tiers per voice on this phone |
