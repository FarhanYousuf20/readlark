# Design system: Tide

Live version: https://claude.ai/artifact/LL4PRXAHYQJWgmMxmFfbtP . Tokens: `tokens/tokens.json` (source of truth), `tokens/tokens.css`, `tokens/components.css`. Android: `android/Theme.kt`.


## Content fundamentals

- **Voice:** plain, calm and honest. Say what is happening and what happens next: "Preparing audio, about 12 seconds." Never "Oops!", never exclamation marks.
- **Person:** "you" for the reader, "we" only for the app admitting a limit ("We couldn't open this PDF").
- **Case:** sentence case everywhere, including buttons and titles. Numbers as numerals with units: "351 MB", "1.4x", "2 h 10 min left".
- **No pressure:** the app is free forever. No streaks, badges, upsell or guilt. The one donation card appears once, after 10 listening hours, and is dismissed for good.
- **Never overstate:** show each voice's real live limit on this phone; never "unlimited", "instant" or "human".
- **Errors:** copy comes from the shared error catalogue (Phase 3, A4). Each message names the next step.
- Real examples: "Your PDFs, read aloud. Even with the screen off." · "This PDF has no text we can read. It looks like a scan." · "Cooling down… Audio continues by itself in a moment."

## Colour

- Grounds: `paper` for screens, `paper-raised` for cards, the current book row and sheets, `paper-sunken` for banners and resting chips.
- **Deep surfaces:** `deep` (dark teal) carries everything about listening: the Reader's floating player card, the mini player and the welcome hero. Text on it is `on-deep` (11:1); secondary text is `on-deep` at 85% (8.4:1). The card looks the same in both themes.
- Text: `ink` on every paper ground; `ink-muted` for meta lines and captions. Both pass 4.5:1 on all paper grounds in both themes.
- Actions: `primary` (deep teal; light teal in dark theme) with `on-primary` for the one main button; `outline` rings (3:1 or more) for secondary buttons, chips and radios.
- **Coral** belongs to listening: the play button (`play-bg` with a dark `play-icon`, never white), the scrubber and progress on `deep`, the waveform. Coral only sits on `deep` or dark grounds, where it reaches 4.3:1 or more. On light paper it is 2.6:1, so never use it there as text or a control edge. Book progress on light paper uses the darker `progress` (3.8:1 on its track).
- Letter covers: `cover-1` teal and `cover-4` slate with a white letter, `cover-2` coral and `cover-3` sand with a dark letter, used in turn.
- Status: `success` for Live, `warning` for Prepares ahead and scans, `danger` for destructive actions. Each always carries an icon and words. Success is a blue-green so it is not told apart from danger by red versus green alone.
- The spoken sentence: `highlight` with a 2 dp `highlight-edge` underline in reflow; `page-highlight` (#FFD5CC) on the PDF page. The PDF page itself is never re-coloured: in dark theme it is shown as dimmed paper (#E9E3D7) so scans and figures stay readable.
- Dark theme is not inverted light: grounds go to near-black teal, `primary` turns light teal, sheets drop shadows for a `rule` hairline.

## Type

- One bundled family: **Manrope** (SIL Open Font License 1.1), a geometric sans with open shapes that stays clear at small sizes and at 200% font scale. Files in `fonts/`: 400, 500, 600, 700, 800.
- Styles: `display` 31/36 ExtraBold, `title-lg` 24/30 ExtraBold, `title` 18/24 Bold, `body-lg` 18/28 (reflow default), `body` 16/24, `label` 14/20 Bold, `caption` 13/18, `tag` 13/18 SemiBold (status tags). Nothing readable below 13 sp.
- Headings use slight negative tracking (−0.6 px display, −0.3 px title-lg); body text is untracked.
- All sizes are sp and scale with the system font size up to 200%; layouts wrap rather than truncate except single-line titles in lists.
- Tabular numerals (`tnum`) in the interface so times and percentages align. Exception: chip values use proportional digits, except a value that ticks (the sleep timer chip), so the player card's four chips fit one row at 360 dp.

## Space, shape and elevation

- Spacing steps: `space-1` 4, `space-2` 8, `space-3` 12, `space-4` 16, `space-6` 24, `space-8` 32, `space-12` 48. Screen side margin `space-4`; floating cards sit 12 dp in; sheets and the welcome screen use `space-6`.
- Radii are generous: `radius-xs` 4 for the PDF page, `radius-sm` 8 for status tags, `radius-md` 12 for covers and chips, `radius-lg` 16 for buttons, `radius-card` 20 for rows, voice cards and banners, `radius-xl` 28 for the player card and mini player, `radius-sheet` 32 for sheet tops, `radius-full` for the play button, switch.
- Elevation is mostly colour, not shadow: the `deep` cards float by contrast alone. Only sheets (`shadow-sheet`) and the Add PDF button (`shadow-fab`) cast one.
- Layout: designed on a 360 x 760 dp phone (1 px = 1 dp). Content stretches to any width and centres in a `content-max` 600 dp column on tablets and foldables. Edge to edge, with system bar insets kept clear. In code, every screen's content sits in `ContentColumn` (`ui/components`), and every screen preview uses `@ScreenPreviews` (seven shapes, below).
- Touch targets: `target-min` 48 dp for everything tappable, including 36 dp chips padded out.

## Motion

- Standard: 200 ms, emphasized decelerate (cubic-bezier(0.05, 0.7, 0.1, 1)) for sheets and screen pushes; 150 ms standard easing for small state changes.
- The sentence highlight moves with a 120 ms crossfade, never a slide, and it is timed to the audio boundary, not the animation.
- Preparing state: a 1.2 s arc on the play button rim. The welcome waveform may breathe slowly (2 s); it is decoration only.
- Reduced motion (system "Remove animations"): every transition becomes an instant change or a 100 ms fade; the preparing arc and waveform are static; no auto-scrolling jumps, the reader scrolls only when the sentence leaves the screen.

## Iconography

- Material Symbols Rounded (Apache-2.0), weight 400, grade 0, optical size 24, outlined. 24 dp in app bars and lists, 26 dp for player controls, 20 dp in buttons, 18 dp in chips, 14 dp in tags.
- Player controls use the filled play and pause glyphs; everything else is outlined.
- The mockups draw these as simple inline strokes; the build uses the real symbol set. No emoji, no illustrations beyond the coral waveform.

The icon set (P1-05; taken from the mockups, decision log 2026-12-04). These are the only icons the app ships; each is in `third_party/material-symbols/` with its source and checksum. Not here: the Bluetooth, car and watch glyphs on SY3 (Android draws them), the preparing arc and the welcome waveform (drawn in code).

| Symbol | Style | Used for |
|---|---|---|
| `play_arrow` | filled | Play: mini player, player card, notification |
| `pause` | filled | Pause: mini player, player card; download pause |
| `arrow_back` | outlined | Back in every app bar |
| `more_vert` | outlined | More options (LB1, book rows) |
| `settings` | outlined | Settings (LB1 app bar) |
| `add` | outlined | Add a PDF (LB1, ON-U3-01) |
| `close` | outlined | Cancel import, dismiss (LB2, SH5) |
| `check` | outlined | Finished, selected, Live tag |
| `chevron_right` | outlined | Settings and About rows (ST1, ST4) |
| `search` | outlined | Search (ON-U3-02) |
| `edit` | outlined | Rename (LB4 book actions) |
| `delete` | outlined | Remove (LB4, LB5) |
| `share` | outlined | Share the diagnostics log (ST3) |
| `graphic_eq` | outlined | Voice chip, Now playing |
| `headphones` | outlined | Welcome (ON-U3-01) |
| `description` | outlined | Page view (Reader view switch) |
| `notes` | outlined | Text view (Reader view switch) |
| `skip_previous` | outlined | Previous sentence |
| `skip_next` | outlined | Next sentence |
| `replay_30` | outlined | Back 30 seconds |
| `forward_30` | outlined | Forward 30 seconds |
| `replay` | outlined | Play again from the start (PL2) |
| `bedtime` | outlined | Sleep timer chip |
| `format_list_bulleted` | outlined | Chapters chip |
| `download` | outlined | Voice download (VO1, VO2) |
| `schedule` | outlined | Prepares ahead tag, long wait |
| `thermostat` | outlined | Cooling down banner (SH3) |
| `error` | outlined | Warnings: scan pages, failed page |
| `info` | outlined | Explanations in banners, Unavailable tag |
| `folder` | outlined | Files (ON-U3-02, ST1 storage) |
| `content_paste` | outlined | Paste text (LB1 add menu) |
| `bookmark` | outlined | Keeps your place (ON-U3-01) |
| `lock` | outlined | Private, on-device (ON-U3-01, ST1, SH3) |
| `shield` | outlined | Hide title on lock screen (ST1) |
| `wifi` | outlined | Download on Wi-Fi only (ST1, VO2) |
| `favorite` | outlined | Support the project (ST1, ST4, SH5) |
| `code` | outlined | Source code (ST4) |
| `menu_book` | outlined | Licences (ST4) |

Launcher icon: adaptive, five rounded `coral` bars (the welcome waveform, simplified) on `deep`; the monochrome layer is the same bars in one colour for themed icons. No text.

## States, everywhere

- Pressed: 12% `ink` overlay (12% `on-deep` on deep cards). Focused: 2 dp solid `focus` ring, 2 dp offset. Disabled: `ink-disabled`, still focusable by TalkBack where it explains why.
- Loading: skeleton rows in `paper-sunken`, no spinners on lists. Empty: one line of copy and the next action as a button.

## Consuming this system

- Namespace `AudioReader`. Load `tokens.css`, then `components/bundle.css`. Set `data-theme="light"` or `"dark"` on the root or on a `.phone` frame.
- Components are plain HTML with classes: `.btn` (`.btn-primary`, `.btn-outline`, `.btn-text`), `.chip`, `.tag` (`.tag-live`, `.tag-ahead`), `.play` (`.play-sm`), `.ctrl`, `.row` (`.current`), `.cover` (`.c2`–`.c4`), `.progress`, `.player-card`, `.mini-player`, `.slider`, `.switch`, `.banner`, `.snackbar`, `.sheet`.
- For Android, `tokens.json` maps one to one onto a Compose `ColorScheme` plus an `ExtendedColors` holder for `deep`, `on-deep`, `coral`, `progress`, `page-highlight` and the cover colours.


# Components

An inline, non-modal explanation or warning inside a screen. `paper-sunken`, `radius-card`, an icon in `info` or `warning`, caption text in `ink`.

- Use for things that stay true while the user is on the screen (scan pages, tier explanation, notification permission denied).
- Optional single text action on the right; at font scale 130% and above it moves under the message, still on the right. Never dismissed automatically. In code: `Banner`.
- Kinds: `Info` (`info` icon), `Warning` (`error` icon in `warning`), `Success` (`check` in `success`, PL2's "Finished.").
- With a status tag in place of the icon (PL3: Live, Ahead, Unavailable), the tag and the words read as one. In code: `TagBanner`.
- As an offer (PL6 long wait): the `schedule` icon in `warning`, the question in bold, then a primary button and a quiet text button under it. TalkBack announces it politely when it appears; nothing changes until a tap. In the Reader it sits between the page and the player card, takes at most 60% of that space and scrolls inside it at large text, so the card always shows whole. In code: `OfferBanner`.

One document in the Library: colour-block letter cover (`cover-1` to `cover-4` in turn), title, one meta line, a 4 dp `progress` bar and the percent.

- Rounded `radius-card` row; the book that is playing sits on `paper-raised`.
- 72 dp minimum height; the whole row is one touch target that opens the Reader; long-press or the overflow opens Book actions.
- States: default, playing ("Playing" in the meta line), importing (F01's "Adding…" with a still, faded part-fill while the length is unknown; "Reading pages…" with a real fill of pages read; the LB2 mockup's "Copying file…" and "24 of 312" give way to F01's words; a Cancel import button, which TalkBack reads with the title: "Cancel import of The Quiet Engine"), finished (check icon), scan (`warning` line), failed (`danger` line and a Remove text button), file missing (F02: cover and title at 60% opacity, `MISSING_ROW_ALPHA`, with a `warning` "File not found" line at full strength; P4-05), pressed.
- Title one line with ellipsis; at 200% font scale it may wrap to two lines.
- At large font sizes (1.5x and up) the percent moves under the progress bar (F02), a failed row's action moves under its line, and the cover aligns with the title (LB1-font200), so the text keeps the row's width.
- Covers take `cover-1` to `cover-4` by list position; pasted text shows an icon on its cover colour.
- Consumer provides: title, meta line, cover, status, onClick, onLongClick. In code: `BookRow`, `BookCover`, `BookRowStatus`.

The shape of a book row while a list loads (SH1): a 48 x 60 cover block (`radius-md`) and two bars, 16 dp and 12 dp tall, 70% and 45% wide (`radius-sm`, 8 dp apart), all in `paper-sunken`.

- Same size and padding as the book row, so nothing moves when the books arrive; the first row sits on the current book's raised ground.
- Static: no shimmer (owner, 4 Dec 2026). Decorative: the list holding the rows carries one spoken label ("Loading your library").
- Three rows (F02), shown only when loading lasts over 150 ms (SH1). In code: `SkeletonRow`; the screen is `LoadingScreen` with `DelayedLoadingScreen` for the timing.

The top app bar (`.appbar`): below the status bar, at least 64 dp tall, the screen title in `title-lg` as its heading, 16 dp from the start edge, icon actions at the end 4 dp from the edge. The title wraps at large font sizes; the bar grows.

- With Back (SH2 and every inner screen): a 48 dp icon button with the `ink` arrow comes first and the bar's start padding drops to 4 dp, so the title starts 56 dp in.
- Icon actions are `TopBarIconButton`: a 24 dp `ink` icon, 48 dp touch area, a spoken label (Settings, More options).
- The Library's bar holds the voice chip, Settings and More options. Below 1.3x font scale the chip sits in the bar; above it, it moves into the overflow menu as "Voice: Natural" (LB1-font200).
- Overflow menu: a Material dropdown on `paper-raised` with `body` items: "Paste text", "Settings" (F02 Copy), plus the voice when the chip has moved in. In code: inside `LibraryTopBar`.
- Consumer provides: title, optional onBack and optional actions. In code: `AppTopBar`.

The Add PDF button (LB1): the only floating button. `primary` fill, `on-primary` icon and label, 56 dp tall, `radius-md`, 20 dp side padding, `shadow-fab` (light: `ink` at 18%; dark: black at 50%). It sits 16 dp from the end edge, 4 dp above the mini player, or 16 dp above the navigation bar without one. In code: `ExtendedFab`.

The Library list (LB1): "{n} documents · last read first" in muted `caption`, then the rows 12 dp in from the edges with a `rule` divider at 70% between them, 24 dp in. When it is due, the donation card comes first. A failed import has no row (F01): it is a snackbar or dialog only. In code: `BookList` in `LibraryScreen`.

The donation card (SH5, F10): shown once at the top of the Library, never again after any of its three ways out. `paper-raised` card, `radius-lg`, a 1 dp `rule` ring, 16 dp padding. A 40 dp `deep` tile (`radius-md`) with a coral heart, the title in `title` and the message in muted `caption`, a close button ("Dismiss for good") whose glyph lines up with the padding; then "Support the project" (outline) and "No thanks" (text), 8 dp apart. No badge, no colour alarm. The words say Readlark, never the working name. In code: `DonationCard`; the caller records that it was dismissed.

Buttons, 48 dp tall with `radius-lg` corners: primary (filled `primary`, text `on-primary`), outline (1.5 dp `outline` ring, text `ink`), text (underlined `ink`) and danger (filled `danger`, text `on-danger`). In code: `PrimaryButton`, `OutlineButton`, `TextLinkButton`, `DangerButton`.

- One primary button per screen or sheet. Outline for the second choice, text for a third or quiet action. Danger only on the button that confirms a destructive action (LB5).
- Label in `label` style (14 sp bold), sentence case, a verb first ("Add a PDF", "Download").
- Pressed: 12% `ink` overlay. Focused: 2 dp `focus` ring with 2 dp offset. Disabled: `ink-disabled` fill, no ring, still announced.
- Busy (LB3 "Saving", LB5 "Removing"): the button keeps its words, is disabled (a second tap does nothing), and shows a 20 dp progress ring where the icon goes (`busy = true` on `PrimaryButton`, `DangerButton`, `AppDialog`).
- Consumer provides: label, optional leading icon (20 dp, Material Symbols Rounded), onClick.
- Disabled text in `ink-disabled` is exempt from the contrast check (WCAG 1.4.3 inactive components); the screenshot tests exempt nothing else.

Text fields (LB3, ar.css `.field`): `radius-md`, a 1.5 dp `outline` ring that turns 2 dp `primary` when focused and 2 dp `warning` when in error; the label in `caption` inside the field's top (muted, or the ring's colour), then the text in `body`; padding 12 dp top and bottom, 16 dp sides.

- 4 dp between the label and the text; a multi-line field can fill the height it is given (the paste box).
- The placeholder shows while empty, in muted `body`; TalkBack reads the label and the placeholder as the field's name.
- The ring is drawn in a 2 dp frame outside the editable area, so the contrast check sees only the words.
- Error: the ring and label turn `warning` and the screen says why in words with an icon, under the field. In code: `AppTextField`.

Compact 36 dp controls that open a sheet: speed, voice, sleep timer, chapters. In code: `ValueChip`.

- 1 dp `outline` ring, `label` text in `ink`; selected chips fill with `primary`.
- Touch target is padded to `target-min` (48 dp) even though the visible chip is 36 dp.
- The chip shows the current value ("1.2x", "30:00"), not the setting's name; its content description says both ("Speed 1.2 times. Change speed").
- Also the Reader's "Back to the sentence" chip (F07, P4-10a): the same `ValueChip` with the `GraphicEq` icon, above the player card where snackbars sit, shown for 5 s after the listener scrolls the Text view away while playing. No mockup draws it; owner to review in the Reader.

Docked at the bottom of the Library whenever a book is loaded, as a floating `deep` card (`radius-xl`, 12 dp from the edges). Tap opens the Reader at the current sentence; the button plays or pauses.

- `deep` ground, `on-deep` text, a 3 dp coral progress line across the top, `play-sm` coral button.
- States: paused, playing, preparing, hidden (no book yet).
- Time left is an estimate (architecture I4); round to 5 minutes above one hour.
- The whole card opens the Reader; the play button is a separate control. Swiping it does nothing.
- Consumer provides: title, meta line (already worded), cover, progress 0–1, play state, onOpen, onPlayPause. In code: `MiniPlayer`.
- Meta line (PL1): "Page 128 · 2 h 10 min left" while loaded, the minutes rounding to 5 above an hour (`miniPlayerMeta`, `timeLeftText`); E-PLY-01's "Preparing audio, about 8 seconds" while preparing, with the arc on the play button's rim; "Finished" at the end (F03), with Play. Hidden when no book is loaded. The row is 77 dp as LB1 draws it (the PL1 board shows it at its 68 dp content height).
- Placement: docked at the bottom of the Library only, 12 dp (`space-3`) from the sides and above the navigation bar, as in the SH5 and LB1-font200 mockups (LB1-books alone draws the card running under the bar). It does not float over the list: the list ends above it, so the last row and any focused row stay in view (WCAG 2.4.11). Snackbars sit above it. In code: `MiniPlayerHost` (P2-04).

The strongest mark on every player surface: a coral disc (`play-bg`) with a dark glyph (`play-icon`), never white on coral.

- Sizes: `play-lg` 72 dp in the player card, `play-sm` 48 dp in the mini player.
- It always sits on `deep` (both themes) or a dark ground, where coral reaches 4.3:1 or more. Never place it on light paper (2.6:1).
- States: play, pause, preparing (pause glyph plus a slow 1.2 s arc on the rim; reduced motion shows a static arc from 3 to 6 o'clock), replay at the end of the book (`replay` glyph, "Play again from the start", PL2), disabled (scan-only book).
- The preparing arc is an `on-deep` stroke, a quarter turn long (94°), drawn just outside the rim. In code: `PlayButton`, sizes `Large` and `Small`.
- Content description changes with state: "Play", "Pause", "Preparing audio".
- Never move it between screens: same horizontal centre in the Reader, right edge in the mini player.

The Reader's player: a floating `deep` card with `radius-xl` corners, 12 dp in from the screen edges. It is the signature surface of Tide.

- Contents top to bottom: chapter scrubber (coral fill and thumb on a 25% `on-deep` track), times and chapter caption, the five transport controls with the 72 dp coral play button in the centre, then chips for speed, voice, sleep timer and chapters.
- Text and icons are `on-deep`; secondary text is `on-deep` at 85%. Chip edges are `on-deep` at 45% (3:1 or more on `deep`).
- Same card in both themes; only `deep` shifts slightly. Never put light-theme paper colours inside it.
- Previous and next move by sentence, and by paragraph on a long press (F03); 30 s skips sit either side of play. Transport controls are 56 dp round with 26 dp icons.
- Padding 16 dp top, 12 dp sides; the chips are centred 8 dp apart, the gaps close to 4 dp before the row wraps (it wraps at large font sizes). The chapter caption takes the middle of the times row and wraps.
- The scrubber seeks when the drag ends; TalkBack reads "Position in chapter" and the consumer's wording ("Chapter 4, 12 of 31 minutes").
- Consumer provides: position, its spoken form, the three times-row strings, play state, `PlayerActions` and the chips. In code: `PlayerCard`.

- The sleep timer chip shows the moon alone while off ("Sleep timer off" to TalkBack, F08), and goes back to off when a timer ends or the book ends (PL2).
- Status line (PL6, F04): an optional `caption` line in `on-deep` under the times ("Preparing audio, about 12 seconds", E-PLY-03's cooling down), 4 dp below them. In code: `PlayerCard(status = …)`.
- The chips' 48 dp touch areas reach 6 dp beyond the drawn 36 dp chip; the row's margins (8 dp above, 12 dp below) absorb them, so the card is as tall as RD1 draws it.

The PDF page (RD1): the page as the PDF draws it, never re-coloured (F07), 16 dp from the sides and 4 dp under the bar, in a `radius-xs` frame with a 1 dp `rule` ring and a soft shadow in light (0 2 8 at 12%). Dark theme multiplies the page by `page-dim` (#E9E3D7), so white paper reads as dimmed paper.

- The spoken sentence: `page-highlight` boxes from the sentence's anchors, as fractions of the page, drawn with "darken" so the ink stays on top. Fill only in page view; the underline belongs to the text view (F07). The boxes are read while drawing, so a new sentence redraws without recomposing. In code: `PageFrame`, `Modifier.pageHighlight(color) { boxes }`.
- A page that cannot be drawn shows `PageError` on blank paper in the page's own ink (`page-ink`, `page-ink-muted`): the page icon, the message in `caption` (at most 220 dp wide), an outline Try again. It scrolls when the page area is short.
- The Reader's bar: Back to library, the title (`label`, one line, a heading) over the location (muted `caption`), the Page and Text view switch, More options.

The text view (RD2): the cleaned text (exactly the spoken units, F07) in the app theme, 20 dp from the sides and 4 dp under the bar, above the player card so the card never covers the highlight.

- Chapter headings in `title` (a heading for TalkBack), 12 dp above the first paragraph; paragraphs in `body-lg` at the app's text size (14 to 32 sp, default 18), 16 dp apart. Line height is the size plus 10 sp, or plus half the size from 20 sp up (18/28, 24/36). The half-leading stays above the first line and below the last, as in CSS.
- The current sentence: `highlight` fill in a 4 dp rounded box from the font's ascent to its descent, 2 dp wider each side, with a 2 dp `highlight-edge` underline along its foot while playing (paused shows the fill only, F07 states).
- A tap on a sentence asks to read from it; the sentence under the finger shows the 12% pressed overlay. A long press marks the paragraph and offers Read from here and Copy; TalkBack reaches both as the paragraph's custom actions.
- A scanned page is a one-line divider, "Page 129 is a scan" in muted `caption` between `rule` hairlines; a scan-only book shows the E-IMP-04 empty state.
- In code: `ReaderTextView`; `ReaderScreen` shows it in Text view.

Modal bottom sheet for speed, sleep timer, chapters, voice picker and book actions.

- `paper-raised`, top corners `radius-sheet` (32), `shadow-sheet` (dark theme: a `rule` hairline), `scrim` behind, 32 x 4 dp drag handle in `outline`. Padding 24 dp at the sides.
- Opens at content height, max 90% of the screen; one sheet at a time.
- Back, swipe down or a tap on the scrim closes it. Focus moves to the sheet title on open and back to the chip on close.
- Title (`title`, a heading), optional caption, content, then a Close or Done text button on the right: the tap alternative to dragging.
- In code: `AppBottomSheet` (the window) and `SheetSurface` (the drawing); the caller passes the chip's `FocusRequester` to get focus back.
- Optional `leading` content sits beside the heading and caption, 14 dp away, centred (LB4: the book's cover); the content then starts 12 dp below. A list inside can run to the sheet's edges with `Modifier.sheetBleed()`.
- At font scale 130% and above, a sheet with two buttons stacks them at the right, the primary last.
- Optional `trailing` content sits at the heading's end on its baseline (RD2 "24 sp" in `title-lg`, PL3's speed). A `secondary` text button can sit on the left of the close button ("Reset to 18"), and `closeIsPrimary` makes the close button the sheet's primary button ("Done").

Action rows (LB4, `.li`): a 24 dp icon and a `body` label 16 dp apart, at least 56 dp tall, 16 dp side padding; the whole row is the button. The destructive one is `danger`, icon and words. In code: `ActionRow`. Detail rows (LB4 Details): a muted `caption` label over its `body` value, read as one item. In code: `DetailRow`.

Dialogs only when the user must act (SH3) or before a destructive step (LB5); confirmations are snackbars.

- `paper-raised` card, `radius-xl`, 24 dp padding, 24 dp from the screen edges (at most `content-max` wide); a soft shadow in light, a `rule` hairline in dark; `scrim` behind.
- Optional 24 dp icon in `primary`, the title (`title`, a heading), the message in muted `body`, then the buttons on the right: one action, or the action plus a text button ("Not now", "Cancel"). A destructive action uses the danger button.
- Never two at once; a newer one waits (`EventHost` queues them). "Not now" goes with the dialogs whose action leads somewhere (E-IMP-05, E-TTS-03, E-STO-02); the locked dialog (E-IMP-02) has OK only.
- Like any Android dialog the card is centred in the window; the SH3 mockup draws it at 210 dp from the top.
- In code: `AppDialog` (the window) and `DialogCard` (the drawing).
- A dialog may hold one field under its message (`content`), 16 dp below it; `confirmEnabled = false` greys the action while the field's value is not allowed (P4-05).

### Rename dialog (LB4 Rename)

No mockup (owner asked for it, 4 Dec 2026; F02 "Rename (1 to 120 chars)"). A dialog titled "Rename" with one single-line "Title" field prefilled with the book's title, then Cancel and Save. Save is off while the trimmed title is empty or over 120 characters; over the limit the field ring and LB3's "Too long by n characters" line (icon and words, `warning`, announced politely) show. The draft survives rotation and process death.

- In code: `RenameDialog` (window) and `RenameCard` (drawing); `isValidTitle`, `TITLE_MAX`. Debug codes LB4-rename and LB4-rename-over.

Short, temporary messages from the error catalogue (A4): `ink` ground, `paper` text, `radius-md`.

- Shows 6 s, or 10 s when it has an action; stays while TalkBack focus is on it.
- One at a time; a newer one replaces the older. A message with an error code shows at most once per app session (SH3; `SessionNotices`).
- 12 dp from the sides and 8 dp above the navigation bar or the mini player (SH3: bottom 24 px). With an action, the action's word ends 16 dp from the edge.
- Sits above the mini player and the player controls, never over them.
- With TalkBack on, the time is Android's recommended timeout for the user (ACCESSIBILITY.md); for a snackbar with an action that can be "until dismissed". Compose cannot see TalkBack focus itself, so this is how "stays while TalkBack focus is on it" is met.
- Text 14 sp, action a text button in `paper`; announced as a polite live region.
- In code: `AppSnackbarHost` with `AppSnackbarHostState.show(message, actionLabel)`; `AppSnackbar` is the drawing.

Speed from 0.5x to 3.0x in 0.1 steps, with a `success` marker at the voice's live limit on this phone.

- Track `rule`, fill and thumb `ink`, live-limit marker 2 x 32 dp in `success` plus a caption that states the number.
- Above the live limit, the caption changes to the prepare-ahead wording; nothing blocks the user.
- System voice: no marker, caption "Your phone's voice keeps up at any speed."
- Haptic tick at 1.0x; TalkBack adjusts by 0.1 per swipe and reads "1.2 times, live" (above the limit "1.5 times, prepares ahead"; system voice "2.0 times").
- Scale labels 0.5x to 3x under the track, hidden from TalkBack. In code: `SpeedSlider`; the caption and the Live tag are the screen's.

Speed sheet (PL3, F04): "1.2x" in `display` beside the heading; the speed slider; a `TagBanner` with F04's caption for the tier (the number in bold); presets 0.8, 1.0, 1.2, 1.4 and 1.8 as pills at their own width (they wrap at 320 dp); "Use for all books" and Done. Where a voice cannot keep up even ahead, the slider stops at the last prepare-ahead speed and the caption names the first speed that is too fast. In code: `SpeedSheet`, `SpeedContent`.

Text size slider (RD2): the same slider, 14 to 32 sp in 2 sp steps, labels 14, 18, 24 and 32 under it; TalkBack reads "Text size, 24 sp". In code: `TextSizeSlider`. Both sliders draw with `InkSlider`.

A settings row with a switch (ST1): optional 24 dp icon, title in `body`, optional caption, switch on the right; 56 dp minimum height.

- The whole row toggles and is one TalkBack item with the switch role; the switch itself is drawing only.
- Off: 2 dp `outline` ring and a small `outline` thumb. On: `primary` track, `on-primary` thumb.
- In code: `SwitchRow`.

Settings rows and section labels (ST1, F09):

- Section label (`.sec`): the group's name in `primary`, 13/18 Bold with 0.4 sp tracking, 20 dp above, 4 dp below, 16 dp from the edge; a heading. In code: `SectionLabel`, style `SectionTextStyle`.
- Navigation row (`.li`): a 24 dp icon, the title in `body` over an optional muted `caption`, then a muted chevron, or the current value in muted `label` for a row that opens a sheet (Default speed "1.2x"). At least 56 dp tall, 16 dp side padding; the whole row is the button. In code: `NavRow`.
- The text segmented switch (Theme) stacks its choices full width at font scale 130% and above.

Storage (ST2, F09): a card (`paper-raised`, `rule` ring, `radius-card`, 16 dp padding) with "Readlark uses" in muted `caption`, the total in `title-lg`, a 10 dp stacked bar (`primary` voice, `progress` cache, `cover-3` books, on `rule`; hidden from TalkBack) and the free space. Under it a row per kind: a 10 dp dot in the bar's colour, the name in `body` over the size in muted `caption`, and its text action (Remove or Download, Clear; Clear is disabled at "0 MB" and while clearing). MB with one decimal under 10 MB. In code: `StorageBar` and `LegendDot` (in `StoragePart.kt`), `StorageScreen`.

Diagnostics (ST3, F10): the intro in muted `body`; the log in a card (`paper-raised`, `rule` ring, `radius-card`, 4 dp top and bottom) with one row per entry, "{time} · {event}" in `body` over the key numbers in muted `caption`; a section label per day only when there is more than one day; the size and privacy line in muted `caption`; then Share diagnostics (primary, share icon, fills the row) beside the Clear text button, stacked at 130% text. No entries: the SH2 quiet empty state. In code: `DiagnosticsScreen`.

App mark: the 56 dp `coral` tile with 18 dp corners and the 30 dp waveform in `on-coral`; decorative, the name beside it says it. On ST4 it sits in a `deep` card (`radius-xl`, 20 dp padding, 16 dp gap) beside "Readlark" in `title` and "Version {x.y.z} · free and open source" in `caption`, both `on-deep`, the caption at 85%. SY1, SY2 and SY4 show the same mark, drawn by Android from the launcher icon. In code: `AppMark`, `AboutScreen` (in `AboutActions.kt`).

Licences (ST5, F10): one row per component, the name in `body` over the licence in muted `caption`, 16 dp side padding, the whole row opens the full text (no chevron, as drawn). The detail has the component in the app bar, the licence's name in muted `label`, then the full text in `caption`, scrollable and selectable. In code: `LicencesScreen`, `LicenceScreen` (in `LicenceEntry.kt`).

List row text keeps CSS half-leading (`TextStyle.untrimmed()`), so a title over a caption is 58 dp as drawn, not the 56 Compose gives by trimming: used by `NavRow`, `SwitchRow`, the storage, log and licence rows, and the reflow text.

First run (F11, U3):

- Welcome (ON1): a `deep` hero with 32 dp bottom corners (24 dp sides, 28 dp below): the headphones icon and "Readlark" in `label`, the waveform art, and the example sentence in a quote box (`on-deep` at 8%, `radius-card`, 16 dp padding, 15/23 text, the spoken part on `coral` in `on-coral`). Then the headline in `display`, the promise in muted `body`, three feature pills, and Add a PDF (primary, plus icon) over Try the sample (outline), 12 dp apart, 24 dp from the sides. The hero is decoration for TalkBack. In code: `WelcomeScreen` (in `WelcomeActions.kt`).
- Feature pill: a statement, not a button. 32 dp tall, `paper-sunken`, 10 dp corners, 12 dp side padding, a 16 dp icon 6 dp before 13 sp Bold words. In code: `FeaturePill`.
- Waveform art: the mockup's 34 still `coral` bars, 64 dp tall, stretched to the width; never animated. In code: `WaveformArt`.
- Natural voice offer (ON2): above the player, like PL6. `paper-raised`, `rule` ring, `radius-card`, 16 dp padding: the title in `title`, the size and offline line in muted `caption`, the live speed as a Live tag (or "Speed tested after download"), then Download on Wi-Fi (primary, fills the row) beside Not now; stacked at 130% text. Announced politely. In code: `FirstRunCardView` with `FirstRunCard.Offer`.
- Download strip (F11 step 7): a banner with the `download` icon in `info`, "Downloading natural voice" in `label`, the numbers in muted `caption`, the 4 dp bar, and Cancel; Cancel moves under the words at 130% text. In code: `FirstRunCard.Downloading`.
- Hint banner: a Banner can sit on `paper-raised` with a `rule` ring (`raised`), as the Ready hint does over the page.
- Reader snackbars appear just above the player card (the `snackbar` slot of `ReaderScreen`), never over the controls.

Segmented switches: one choice from two or three, always visible.

- Reader view switch (RD1, RD2): a 40 dp pill, 1 dp `outline` ring, two 48 dp icon segments (`description` Page view, `notes` Text view); each keeps a 48 x 48 dp touch area. In code: `IconSegmentedSwitch`.
- Text switch (ST1 Theme): 48 dp tall, `radius-lg`, 1 dp `outline` ring, segments share the width, `label` text. In code: `TextSegmentedSwitch`.
- The selected segment fills with `primary` and its content turns `on-primary`. TalkBack reads each segment's name and whether it is selected.

Preset pills (PL3 quick speeds, PL4 sleep timer): one tap instead of a drag (WCAG 2.5.7). Added 4 Dec 2026 from the PL3 and PL4 mockups.

- 48 dp tall, fully round, 1 dp `outline` ring, `label` text, 14 dp side padding, 8 dp apart in a wrapping row. Minimum width 56 dp for speeds (five fit one row) and 64 dp for timer pills. In code: `PresetPill` in a `PresetRow`.
- A choice (a speed, a timer length) fills with `primary` and its text turns `on-primary` when selected; filled against outlined is a change of shape, not colour alone. TalkBack reads it as selected, one choice per row. An action ("+ 5 min") is a plain button with no selected state.
- The mockups set the text at 15 px (PL3 weight 600, PL4 weight 700); the build uses the `label` token (14/20, 700), as chips do.

Sleep timer sheet (PL4, F08): off, the muted helper under the heading, then 15, 30, 45 and 60 min and End of chapter (the last one used filled), and Close. Running, the time left in `display` at the heading's end ("23:41"; from an hour, "1:05:00"), "Stops at 23:41 left of 30 min, at the end of a sentence.", then + 5 min, + 15 min and End of chapter, and Turn off beside a primary Done. To the end of a chapter, "Stops at the end of chapter 4", no pills, Turn off and Done; the Reader chip reads "End of ch.". In code: `SleepTimerSheet`.

Empty states (SH2): one line of copy plus the next action, if there is one.

- Quiet form (Diagnostics, Chapters): a 32 dp `ink-muted` icon over one centred `body` line, 8 dp apart (`gap:8px`; the mockup image shows about 14 dp because the browser leaves descender room under the inline icon). On a whole screen it centres in the space below the app bar, lifted 80 dp, with 32 dp side margins. In code: `EmptyScreen`.
- Welcome form (LB1 empty): a 64 dp `deep` tile with a 32 dp coral icon, a `title-lg` heading, a muted `body` line, then the actions stacked full width, 8 dp apart.
- In code: `EmptyState`; without a title it is the quiet form.

Voice cards (VO1, F05): one choice in the "Reading voice" radio group.

- `paper-raised` on a 1 dp `rule` ring, `radius-card`, 16 dp padding; a 24 dp radio (2 dp `outline` ring; selected: `primary` ring and 12 dp dot) 14 dp from the text; the name in `title`, a muted `caption` details line ("Studio-quality voice · 351 MB · installed").
- Under it, by state: the benchmark's tags ("Live up to 1.4x" and "Prepares ahead above", "Live at any speed", or "Prepares ahead at every speed"); an outline Download button; the reason it cannot run (a 16 dp `info` icon and E-DL-05, 6 dp apart); or "Paused after a problem" with Try again.
- The selected card has a 2 dp `primary` ring. Only installed voices can be chosen; an unsupported voice mutes its name and shows its radio at 40%.
- In code: `VoiceCard`, `VoiceReason`; the screen is `VoicesScreen`.

Voice download card (VO2, F05): `paper-raised` on a 1 dp `rule` ring, `radius-card`, 16 dp padding, 12 dp between parts. A 48 dp `deep` tile (`radius-lg`) with the coral `graphic_eq`, the state in `title` ("Downloading", "Waiting for Wi-Fi", "Paused at 144 MB", "Checking the file…", "Installing…", "Not enough space", "Couldn't download") over "Studio-quality voice · 351 MB · works offline". Then, by state: an 8 dp bar (`rule` track, `progress` fill) with "144 of 351 MB · 41%" and the time left 6 dp under it (they wrap at large text); a reason line (E-DL-02 with `wifi` in `info`; E-DL-01 and E-DL-04 in `danger`); the mobile data switch; and the buttons, the main one across the width (outline Pause or Resume; primary Open storage or Retry) with a text button at the end. Under the card while downloading on Wi-Fi, a muted note with the `wifi` icon. The same card carries the VO3 test: "Testing this voice on your phone…" with the bar and the seconds left; "Cooling down…" with the `thermostat` line while the phone is hot; then "Ready" with the benchmark's tags, F05's result line and Make default / Keep current (Done only when the voice prepares ahead at every speed). At font scale 130% and above the buttons stack, the text button under the main one at the end. In code: `VoiceDownloadScreen`.

Read-only status labels for capability tiers and file states.

- Live: `success` with a check icon. Prepares ahead: `warning` with a clock icon. Unavailable: `danger` with an info icon.
- Always icon plus words; colour is never the only signal.
- 24 dp tall, `tag` style (13 sp semibold), `radius-sm` corners, 1 dp ring in the same colour as the text.

The layout wrapper every screen's content sits in (`ContentColumn`, `ui/components`): full width on phones, capped at `content-max` 600 dp and centred on tablets and foldables.

- The outer box takes the full width (scrolling, insets and background go there); the column inside is capped.
- Screen margin `space-4` goes on the column, inside the 600 dp.
- Previews: `@ScreenPreviews` renders a screen in seven shapes: small phone 320 x 640, design size 360 x 760, large phone 480 x 1000, tablet landscape 1280 x 800, foldable unfolded 673 x 841, font 200% at 360 x 760, and dark at 360 x 760.
