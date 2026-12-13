# U5 Accessibility review and handoff

**Handoff pack:** audio-reader-design-handoff.zip, in the project files under audio-reader-handoff (5 MB; also unzipped beside it). It holds all 56 screens and states (one folder each with light and dark images at 2x, a spec and the mockup source), tokens.json and the CSS tokens, a generated Compose Theme.kt, the Manrope fonts, DESIGN\_SYSTEM.md, ACCESSIBILITY.md and a README index.

**Result:** the designs meet WCAG 2.2 AA as far as mockups can show. The review found and fixed 3 contrast failures and 1 missing heading, and added one token (on-danger). Five checks need real phones and join the spike and cloud test lab runs.

## Accessibility review (WCAG 2.2 AA)

Target: **WCAG 2.2 level AA**, applied to a native Android app as the W3C "WCAG2ICT" guidance describes, plus Android's own rules (48 dp targets, TalkBack, font scale). Reviewed 2 Dec 2026 on all 56 screens and states (U3 onboarding and U4), in light and dark.

### How it was checked

| Check | How | Result |
| --- | --- | --- |
| Text contrast (1.4.3) | Script over every visible text element on 112 renders, against its real background, including opacity | All readable text passes 4.5:1 (3:1 for large text). 3 failures found and fixed (below). 2 remaining hits are expected: a disabled Save button (exempt) and the lock screen, where the checker cannot see the wallpaper gradient (white on deep teal, checked by hand). |
| Non-text contrast (1.4.11) | Token pairs, measured in U2 | `outline` is 3:1 or more on every paper ground. Coral is 4.3:1 or more on `deep` and dark grounds and is never used on light paper; light-theme progress uses `progress` (3.8:1 on its track). |
| Names (4.1.2) | Script: every button, link, input and switch | 0 controls without a name. Every icon-only button carries a label, which becomes `contentDescription`. |
| Headings (1.3.1, 2.4.6) | Script: one heading per screen | The Reader title was not a heading; fixed. System surfaces (notification, lock screen, share sheet) are drawn by Android. |
| Target size (2.5.8) | Script: size of every control | All controls are 24 dp or more, so AA passes. Against our own 48 dp rule, chips (36), segmented buttons and text buttons (40), and switches (52 x 32) are drawn smaller; the build must pad their touch area to 48 dp (see rules). |
| Text resize (1.4.4, 1.4.10) | LB1 drawn at 200% font size | Titles wrap instead of truncating, the voice chip moves into the overflow menu, rows grow. Needs the device check below on every screen. |
| Colour alone (1.4.1) | Review of every state | Live and Prepares ahead tags, errors, the scan warning and the current chapter all carry an icon and words. The spoken sentence has a 2 dp underline as well as the fill. |
| Motion (2.3.3, 2.2.2) | Review of motion spec | All motion is under 5 s or user-started. With "Remove animations" on, the preparing arc and the waveform are static and the highlight changes without a fade. |
| Dragging (2.5.7, new in 2.2) | Review | Every drag has a tap alternative: speed has preset buttons, the scrubber has 30 s back and forward, sheets have a Done or Close button. |
| Focus not hidden (2.4.11, new in 2.2) | Review | The floating mini player and the FAB could cover a focused row. The list gets bottom padding equal to their height, and focus scrolls the row into view above them. |
| Accessible sign-in (3.3.8), redundant entry (3.3.7) | Review | Not applicable: no accounts, no forms beyond Paste text. |
| Consistent help (3.2.6) | Review | Diagnostics and About are always in the same place in Settings. |

### Fixes made in this review

1. Dark theme danger button: white text on `danger` (#F7A49A) was 1.96:1. Added the token `on-danger` (#FFFFFF light, 6.6:1; #2A0A06 dark, 9.4:1). Added to tokens.json, tokens.css and Theme.kt (`onError`).
2. Notification shade mockup, dark: the neighbouring "Messages" card was light-on-light (1.92:1). Fixed the mockup.
3. File picker mockup, dark: the "Recent" caption was grey on dark (2.72:1). Fixed the mockup.
4. Reader title is now a heading, so TalkBack users can jump to it.

### Rules the build must keep

**Touch and layout**

- Every tappable thing has a 48 x 48 dp touch area. Material 3 components do this by default (`minimumInteractiveComponentSize`); keep it on custom chips, the segmented view switch and the player controls.
- A switch row is one toggle: put `Modifier.toggleable(role = Role.Switch)` on the whole row and give the `Switch` no click handler of its own, so the label is part of the target and is read with the state.
- All text in sp, no fixed heights on anything that holds text, `maxLines = 1` only on list titles (with ellipsis). Test at font scale 2.0 and the largest display size.
- Works in portrait and landscape; content centres in a 600 dp column on wide screens.

**TalkBack**

- Book row: one focus stop that reads "The Quiet Engine, playing, 41 percent, opened today". Long-press actions (Rename, Details, Remove) are also custom actions.
- Player card: play button reads "Play" or "Pause" (state, not icon). Scrubber is a slider with 30 s steps and reads time left. Speed and sleep chips read their value ("Speed 1.2 times", "Sleep timer, 30 minutes left").
- The preparing status ("Preparing audio, about 12 seconds") is a polite live region announced once when it appears, not each second.
- The sentence highlight is not announced: the book audio is already speaking it. TalkBack speech ducks the book audio (audio focus), it does not pause it.
- Snackbars are announced politely. When TalkBack is on, a snackbar with an action stays for the time `AccessibilityManager.getRecommendedTimeoutMillis()` returns, so it can be reached.
- Each screen title is marked `semantics { heading() }`. Sheet titles too.
- Text view (RD2): the reflowed text is real text, so TalkBack and Select to Speak can read it; tap-to-read is also a custom action "Read from here".
- Decorative things (covers' letters, waveform, page thumbnails) are hidden from TalkBack.

**Colour and theme**

- Use only token colours; never hard-code hex in a screen. Dynamic colour (Material You) stays off because wallpaper colours are not contrast-checked against coral and deep.
- Follow the system dark theme by default; the in-app choice overrides it.
- High-contrast text (system setting) must still work: do not draw text into bitmaps.

**Motion**

- Read `Settings.Global.ANIMATOR_DURATION_SCALE`; when it is 0, use instant changes or a 100 ms fade, no arc spin, no waveform, no auto-scroll jumps.

### Still to check on real phones \[A\]

These need devices, so they join the spike and the cloud test lab runs (Phase 2 plan):

1. Full TalkBack walk-through of the U3 flow and the Reader, on Android 9 and Android 15.
2. Switch Access and a hardware keyboard: every control reachable, visible 2 dp focus ring.
3. Font scale 2.0 plus the largest display size on a 360 dp wide phone: every screen, nothing clipped.
4. Colour correction and colour inversion: tags and highlight still distinguishable.
5. Accessibility Scanner on every screen, zero issues.
