# U4 All screens

**Design canvas:** [Audio Reader all screens](https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ). It has one page per part of the app (Library, Reader, Player, Voices, Settings, System surfaces, Shared states). Each page shows every screen in light on top and dark below, with a spec card under each light screen. Onboarding (ON1, ON2) is the [U3 prototype](https://claude.ai/artifact/9v37Gz6RMjo8LFBukkqQNb).

**Coverage:** 47 screens and states, each in light and dark (94 boards), every screen in the U1 list except onboarding, which U3 covers. All use the Tide design system and the same sample data. 360 x 760 dp, 1 px = 1 dp.

**How to read a spec card:** *What* says why the screen exists and what it does. *States* lists every state the build must handle. *Edge cases* lists the rules that are easy to get wrong. Error copy comes from the shared error catalogue (A4); architecture rules are cited by section.

**Checks done:** every screen was rendered in light and dark at 360 x 760 and checked for clipping and overflow. Settings (ST1) is taller than one screen and scrolls; the canvas shows its first 760 dp. Contrast pairs were checked in U2; the full WCAG 2.2 AA review is U5.

## LB Library

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| LB1 | Library, empty | Library with no books. Shown after the welcome if the picker was cancelled, or after the last book is removed. | Empty only; the voice chip is hidden until there is something to play. | Try the sample adds a bundled 6-page public-domain sample, which can be removed like any book. |
| LB1 | Library, four books, mini player | Home. Books sorted by last read. The current book sits on a raised row; the mini player floats at the bottom. | One book; many books; importing row (LB2); scan row (warning in words); mini player paused, playing or preparing. | Long titles end with an ellipsis on one line. Tap a row opens the Reader at the saved sentence; long-press opens LB4. |
| LB1 | Library at 200% font size | The same Library with the system font at 200% (Android 14 non-linear scaling, so large text grows less than small text). | Titles wrap to two lines instead of truncating; the voice chip moves into the overflow menu; rows grow taller. | Nothing is clipped; the list scrolls. Touch targets stay 48 dp or more. |
| LB2 | Import in progress and failed | Imports run inline as rows, never as a blocking screen. Several can run at once (one at a time on disk, others queued). | Copying (indeterminate); reading pages (n of N); done (row becomes a normal book); failed E-IMP-03 (row stays with Remove, snackbar with Try again). | E-IMP-01 not a PDF: snackbar, no row. E-IMP-02 locked: dialog (see SH). App killed mid-import: row resumes at the last finished page on next open. |
| LB3 | Paste text | Paste any text and listen to it like a book. Reached from the Library overflow and the empty state. | Empty (Save disabled, hint "Paste or type text"); text pasted (character count); over the limit (LB3 over); saving. | Title defaults to the first 6 words. Back with unsaved text asks "Discard this text?". Text is cleaned with the same F06 pipeline as PDFs. |
| LB3 | Paste text, over the limit | Same screen when the pasted text is over 500,000 characters. | Error in words and colour and icon; Save disabled and explained by the message (TalkBack reads it). | The limit keeps the text index under about 2 MB and import under 2 s. |
| LB4 | Book actions sheet | Long-press a book or its overflow. Three actions only. | Default. Details opens a sheet with file name, size, pages, text found on n of N pages, date added. | Rename keeps the position; the file is never renamed on disk. |
| LB5 | Remove book confirm | Confirms a destructive action. Danger colour plus the verb on the button. | Default; removing (button shows progress); done (snackbar "Removed The Quiet Engine", no action). | Removing the playing book stops playback first. Removing a book is final, with no Undo (F02; owner, 4 Dec 2026). The PDF stays in the user's files, so adding it again is cheap. |

## RD Reader

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| RD1 | Reader, page view, playing | The Reader in page view, playing. The spoken sentence is highlighted on the real PDF page; the page scrolls only when the sentence leaves the screen. | Ready (paused); playing; preparing (next); scan page; page load error; zoomed (pinch, 1x to 4x). | Tap a sentence: playback jumps there. Long-press: paragraph. The highlight is drawn from currentPosition, never from a timer. |
| RD1 | Reader, preparing audio | PL6 short wait: the next sentence is not ready yet (E-PLY-01). | Arc turns on the play button rim; a status line gives the honest wait in seconds, updated each second. | Reduced motion: static arc. Under 1 s: no message, to avoid flicker. Never shown in the middle of a word. |
| RD1 | Reader, scanned page | A page with no text layer inside an otherwise readable book. | Banner in words with a warning icon; audio continues on the next page with text. | Whole book is a scan: E-IMP-04 on the row and Play disabled with the reason. |
| RD1 | Reader, page could not be shown | The page image failed to render (out of memory or a renderer error). Text and audio come from the index, so playback goes on (I11). | Inline message on the page area with Try again; switching to Text view always works. | Three failures in a row: suggest Text view in the message. |
| RD2 | Reader, text view, playing | Text view: the cleaned text (F06) in the app theme, for small screens and night reading. | Playing with highlight; paused; font 14 to 32 sp; tap-to-read pressed. | Headers, footers and page numbers are removed; hyphens joined. Highlight uses colour plus a 2 dp underline. |
| RD2 | Reader, text size sheet | Text view font size, from the overflow menu. Live preview behind the sheet. | 14 to 32 sp in 2 sp steps; default 18. | Saved per app, not per book. System font scale multiplies it. |

## PL Player

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| PL1 | Mini player states | Docked on the Library while a book is loaded. Tap the card: Reader at the current sentence. Tap the button: play or pause. | Paused; playing; preparing (arc on the rim); finished; hidden when no book. | Time left rounds to 5 min above 1 h. Swipe down on the card does nothing (no accidental stop). |
| PL2 | Player, end of book | The last sentence has been spoken (the only time ENDED is allowed, I1). | Play button becomes Play again from the start; position kept at the end. | Sleep timer still running at the end: it is cleared. Next sentence at the end does nothing. |
| PL3 | Speed sheet, within live limit | Speed 0.5x to 3.0x. The live limit for this voice on this phone is marked on the track. | Within the live limit (Live tag); above it (next); phone voice (no limit shown). | Speed applies within 0.5 s. Nothing is ever blocked: above the limit audio is prepared ahead. |
| PL3 | Speed sheet, above live limit | The user chose a speed above what the phone can make live. | Prepares ahead tag with clock icon and words; the expected first wait D in seconds. | Wait shown only when D is over 2 s. Prepared audio is kept, so going back below the limit is instant. |
| PL3 | Speed sheet, phone voice | Same sheet when the phone voice is in use. | No live marker on the track; one-line Live note. | Pitch is kept at every speed. |
| PL4 | Sleep timer sheet | Sleep timer, off. | Off; running; end of chapter chosen; fading (last 2 s). | Counts with elapsedRealtime, so clock or time zone changes do not affect it. Survives the app being closed. |
| PL4 | Sleep timer running | Timer running. The chip on the player shows time left. | Running; extend by 5 or 15 min; turn off. | Shaking the phone does nothing (no hidden gestures). |
| PL5 | Chapters sheet (v1.1) | Chapters from the PDF outline (v1.1). Without an outline: 10-page parts labelled "Pages 1–10". | Current chapter marked with colour, a raised fill and an icon with a label. | Opens scrolled to the current chapter. Tap jumps to the chapter start sentence. |
| PL6 | Long wait with offer | Repeated or long stalls (over 15 s, or 3 stalls in 10 min). A one-tap offer, never an automatic switch (architecture 11.5). | Offer; accepted (phone voice until the buffer is 90 s ahead, then back automatically); dismissed (not offered again this session). | E-PLY-03 Cooling down uses the same slot with its own copy (see SH). |

## VO Voices

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| VO1 | Voices, natural installed | Voices tested on this phone, with honest live speeds. | Phone voice only; natural available; installed Live; installed Prepare-ahead only; unsupported phone; default marked. | Test again re-runs the 15 s benchmark (VO3). |
| VO1 | Voices, unsupported phone | E-DL-05: the phone cannot run the natural voice (32-bit or under 4 GB RAM). | Natural shown but disabled, with the reason in words. | No download button at all, so nothing can fail later. |
| VO2 | Voice download in progress | VO2 while downloading. Also reachable from the ON2 offer. | Waiting for Wi-Fi; downloading; paused (by the system only; Cancel is the one button, owner 7 Dec 2026); verifying; installing; failed (E-DL-01..05). | 3 tries per mirror (5 s, 30 s, 2 min); a 120 s stall moves to the next mirror; SHA-256 checked before install. |
| VO2 | Voice download, waiting for Wi-Fi | E-DL-02: no Wi-Fi and mobile data not allowed. | Waiting; resumes by itself when Wi-Fi returns; toggle allows mobile data for this download only. | Shows the size (351 MB) before the toggle, so the data cost is clear. |
| VO2 | Voice download, not enough space | E-DL-01: the space check (2.1 × 351 MB + 200 MB ≈ 940 MB) failed before starting. | Message with both numbers; Open storage goes to ST2. | Checked again when the user returns; the download starts by itself if space is now enough. |
| VO2 | Voice download failed | E-DL-04: every mirror failed or stalled (or E-DL-03 on the last mirror). | Retry starts again from mirror 1; Details opens Diagnostics. | Partial files are deleted; nothing half-installed is ever used. |
| VO3 | Benchmark running | Runs once after install and on Test again. At most 15 s of speaking, with the screen on; each engine starts first. | Starting the voice (owner, 8 Dec 2026); Running; result Live up to n.nx; result Prepare-ahead only. | Phone hot (thermal SEVERE or worse): waits and says so. A natural voice reading: waits, "Testing starts when you pause listening." (owner, 7 Dec 2026). R is measured cool and stored as R\_hot = 0.7 × R\_cool. |
| VO3 | Benchmark result | Result card; the honest live limit in one line. | Live (offered as default); Prepare-ahead only (installed, not default, explained). | Never says unlimited, instant or human. |

## ST Settings

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| ST1 | Settings | All settings on one screen, grouped. No account, no analytics switch (there is nothing to switch off). | Default; theme System, Light or Dark; switches off by default. | Theme applies instantly without restarting. Hide title also hides it from Bluetooth and car screens (SY3). |
| ST2 | Storage | What the app stores, with the action for each. | Default; clearing; nothing to clear (Clear disabled with "0 MB"); voice removed (Natural row offers Download). | Pinned segments for the playing book are never cleared (I3). Removing the voice while it plays switches to the phone voice at the next sentence. |
| ST3 | Diagnostics | The local ring log (5 MB, 7 days). The only way data leaves the phone is this Share button. | Empty ("Nothing logged in the last 7 days."); has log; sharing (system share sheet with a .txt); cleared. | Documents appear only as an 8-character hash. |
| ST4 | About | Version, source, privacy policy, licences and the optional donation link. | Default. | Links open in the browser; the app has no web view. |
| ST5 | Licences | Every third-party component and its licence, generated at build time. | List; licence detail (full text, scrollable). | The Phonon model licence must be confirmed before release (L1 checklist). |

## SY System surfaces

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| SY1 | Media notification | Media notification in the shade. No permission needed on Android 13+ (media-session exemption). | Playing; paused; preparing (subtitle "Preparing audio"); title hidden setting on (title "Readlark", subtitle "Listening"). | Outer buttons are back and forward 30 s (same as the headset); inner buttons are previous and next sentence. Compact view: back 30, play/pause, forward 30. |
| SY2 | Lock screen | Lock screen controls from the same MediaSession. | Title shown (default) or hidden (setting, drawn here). | Never auto-plays from the lock screen after process death (I5): the button shows Play until pressed. |
| SY3 | Bluetooth, car and watch metadata | Spec card for surfaces we do not draw. One timeline item per chapter, so devices see a chapter, not a 6-second sentence. | Playing; paused; preparing; title hidden. | Headset next and previous jump 30 s (F03). |
| SY4 | Share target | Share or Open with a PDF from another app. | Accepts PDF; any other type: E-IMP-01 snackbar. | Shared while a book plays: import runs, the playing book keeps playing, and the Reader opens the new book paused. |

## SH Shared states

| Code | Screen | What | States | Edge cases |
| --- | --- | --- | --- | --- |
| SH1 | Loading | Three skeleton rows (F02) while the database opens (usually under 300 ms, so often never seen). | Shown only after 150 ms, to avoid a flash. | No spinners on lists. Static, no shimmer (owner, 4 Dec 2026). |
| SH2 | Empty states | Every empty state is one line of copy plus the next action, if there is one. | Library (LB1 empty); Diagnostics (here); Chapters without outline (10-page parts). | No illustrations. |
| SH3 | Snackbars | E-TTS-01/02, E-STO-01 and E-SYS-01, stacked here only to show them together; only one shows at a time. | Snackbar stays 6 s, or 10 s with an action; TalkBack announces it politely. | Each code at most once per session. |
| SH3 | Error dialogs | Dialogs only when the user must act: E-IMP-02 locked (here), E-IMP-05 Choose it again, E-TTS-03 Open settings, E-STO-02 Open storage. | One action, or the action plus Not now. | Never two dialogs at once; the newer one waits. |
| SH3 | Banners and Cooling down | E-PLY-03: thermal CRITICAL. Synthesis stops; buffered audio plays out, then playback holds at a sentence end and resumes by itself. | Banner in the Reader; mini player subtitle "Cooling down…". | Never switches voice for heat (architecture 11.5). |
| SH4 | Confirmation with undo | Confirmations are snackbars; dialogs only before destructive steps (LB5). Removing a book is final, with no Undo (F02; owner, 4 Dec 2026). | Removed (no action); cache cleared; voice removed. | The mockup still draws an Undo button on "Removed"; it is not built. |
| SH5 | Donation card (once) | Shown once, after 10 listening hours, at the top of the Library. Never again after dismiss or tap. | Shown; dismissed (gone for good). | Never shown during playback start or in the Reader. No badges, no reminders. |
