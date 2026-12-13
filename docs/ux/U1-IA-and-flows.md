# U1 Information architecture and flows

Dec 2, 2026

## Information architecture

The app has **one home (the Library) and one place where the work happens (the Reader)**. Everything else is a sheet over those two or a settings page. That keeps the core job to three taps and means a commuter never has to find their way back. Sources: R1 PRD, R3 stories US-01 to US-28, A2 system design, A4 error catalogue.

| Group | Screens (part code) | Purpose | PRD |
| --- | --- | --- | --- |
| Onboarding | ON1 Welcome, ON2 Natural voice offer (ON3 retired in U3: no permission prompt is needed) | Get to first audio fast; offer the better voice without blocking | FR-VOC-01, -02 |
| Library | LB1 Library, LB2 Import in progress (inline row), LB3 Paste text, LB4 Book actions sheet, LB5 Remove book confirm | Find, add and manage documents | FR-IMP-01..04, FR-LIB-01..02 |
| Reader and player | RD1 Reader, page view with sentence highlight; RD2 Reader, reflow view; PL1 Mini player (on Library); PL2 Player controls (in Reader); PL3 Speed sheet; PL4 Sleep timer sheet; PL5 Chapters sheet (v1.1); PL6 Waiting for audio state | Listen, follow along, control playback | FR-PLY-01..05, FR-HLT-01, FR-RDR-01..02, FR-SLP-01, FR-RES-01, FR-CHP-01 |
| Voices | VO1 Voices list with tiers, VO2 Voice download (progress, errors), VO3 Benchmark running | Choose and install voices honestly | FR-VOC-01..04 |
| Settings | ST1 Settings, ST2 Storage, ST3 Diagnostics, ST4 About, ST5 Licences | Theme, privacy switches, storage, help | FR-SET-01, FR-DIA-01, FR-ABT-01 |
| System surfaces (drawn by Android, specified by us) | SY1 Media notification, SY2 Lock screen, SY3 Bluetooth and Android Auto metadata, SY4 Share target entry | Control playback outside the app | FR-PLY-03, FR-IMP-02 |
| Shared states | SH1 Loading, SH2 Empty, SH3 Errors (snackbar, banner, dialog), SH4 Confirmations, SH5 Donation card (once, after 10 listening hours) | One look for every state across the app | A4 §4 |

Not in the IA on purpose: accounts, sign-in, upgrade or paywall screens (the app is free forever), stats or streaks (R1 tone rules), and a separate "Now playing" page (the Reader is the now-playing page).

## Navigation model

**A single stack with sheets, no bottom bar.** There are only two real destinations, and a bottom bar with two items wastes 80 dp of a commuter's screen.

- **Home = Library (LB1).** Top app bar: app name, Voices chip, Settings icon. An extended button "Add PDF" opens the system picker directly; "Paste text" sits in the top-bar overflow and in the empty state.
- **Reader (RD1/RD2)** is pushed on top of the Library. Its bottom area holds the player controls (PL2). Page view and reflow view are a two-option toggle in the top bar, not separate screens.
- **Mini player (PL1)** stays docked at the bottom of the Library while a book is loaded; tapping it opens the Reader at the current sentence.
- **Sheets** (modal bottom sheets): speed, sleep timer, chapters, book actions, voice picker. Sheets never stack: opening one closes the other.
- **Settings (ST1)** is pushed from the Library; Storage, Diagnostics, About and Licences are pushed from Settings. Voices (VO1) is reachable from the Library chip, the Reader's voice chip and Settings.
- **Back:** system back and predictive back everywhere. Back from the Reader returns to the Library and playback continues.
- **Deep links and intents:**

| Entry | Lands on |
| --- | --- |
| Launcher icon, first run | ON1 Welcome |
| Launcher icon, later | LB1 Library (mini player shows the last book, paused) |
| Share or "Open with" a PDF from another app | Import, then RD1 Reader of that book, ready to play |
| Tap on the media notification or lock screen | RD1 Reader of the playing book, scrolled to the current sentence |
| Bluetooth play press with the app closed (v1.1, FR-RES-02) | No screen; resumes the last book in the background |

- **Tablets and foldables:** content column centred at a maximum of 600 dp; no two-pane layout in v1 (R2 Won't).

## User flows

Six flows cover every story in R3. There is no upgrade flow because nothing is paid; its slot is taken by the one-time donation card. Error codes refer to the A4 catalogue.

### F1. First run and onboarding

```mermaid
flowchart TD
  A[Install and open] --> B[ON1 Welcome: what it does, privacy line]
  B -->|Add a PDF| C[System file picker]
  B -->|Try the sample| D[RD1 Reader with bundled sample]
  C -->|file chosen| E[Import, LB2 row]
  C -->|cancelled| L[LB1 Library, empty state]
  E -->|page 1 ready| F[RD1 Reader, ready to play with system voice]
  D --> I[Play: audio starts, media notification shows]
  F --> I
  I --> J{Phone can run natural voice?}
  J -->|yes, after first 60 s of listening| K[ON2 Natural voice offer, inline card]
  J -->|no: 32-bit or low RAM| M[Nothing shown; system voice stays]
  K -->|Download on Wi-Fi| N[VO2 Download while listening]
  K -->|Not now| O[Card hidden; Voices still reachable]
  N -->|ready| P[Snackbar: switch at next sentence]
```

The natural-voice offer comes **after** the user hears the system voice, so they can judge the difference and are never blocked by a 351 MB download.

### F2. Core job: add a PDF and listen

```mermaid
flowchart TD
  A[LB1 Library] -->|Add PDF| B[System file picker]
  S[Another app: Share or Open with] --> C
  B -->|pick| C[Import: copy grant, read first pages]
  C -->|text found| D[RD1 Reader at page 1, Play focused]
  C -->|no text on any page| E[E-IMP-04 banner, book kept, Play disabled]
  C -->|locked or damaged| F[E-IMP-02 dialog or E-IMP-03 snackbar]
  D -->|Play| G{Segment ready?}
  G -->|yes| H[Audio, sentence highlighted]
  G -->|no| I[PL6 Preparing audio, about N s]
  I --> H
  H -->|screen off, other apps| J[Media notification and lock screen]
  H -->|tap a sentence| G
```

### F3. Come back and resume

```mermaid
flowchart LR
  A[Open app] --> B[LB1 with mini player: last book, paused at saved sentence]
  B -->|Play on mini player| C[Audio from the same sentence]
  B -->|tap mini player| D[RD1 at the current sentence]
  N[Notification or Bluetooth play] --> C
```

### F4. Adjust while listening (speed, sleep, voice)

```mermaid
flowchart TD
  A[RD1 playing] --> B[PL3 Speed sheet]
  B -->|within live limit| C[Speed heard within 0.5 s]
  B -->|above live limit| D[Label: Prepares ahead at this speed; may pause at sentence ends]
  A --> E[PL4 Sleep timer] --> F[Stops at sentence end, 2 s fade, position saved]
  A --> G[Voice chip] --> H[Voice picker sheet: tiers shown] -->|pick| I[Continues from next sentence in new voice]
```

### F5. Voice download and benchmark

```mermaid
flowchart TD
  A[VO1 Voices] --> B{Enough space? 2.1x size + 200 MB}
  B -->|no| C[E-DL-01 inline, link to storage]
  B -->|yes| D{On Wi-Fi or mobile data allowed?}
  D -->|no| E[E-DL-02 Waiting for Wi-Fi]
  D -->|yes| F[VO2 Downloading, pause and cancel]
  F -->|hash OK| G[VO3 Benchmark, max 15 s]
  F -->|hash bad, mirrors left| F
  F -->|all mirrors failed| H[E-DL-03 or E-DL-04 with Retry]
  G -->|Live at 1.0x| I[Offer as default]
  G -->|Prepare-ahead only| J[Installed, labelled honestly, not default]
```

### F6. Errors and recovery while listening

```mermaid
flowchart TD
  A[Playing with natural voice] -->|engine crash| B[E-TTS-01 snackbar once; ladder steps down; audio continues]
  A -->|phone hot| C[E-PLY-03 Cooling down: holds at a sentence end, resumes by itself]
  A -->|storage full| D{Unpinned cache to evict?}
  D -->|yes| E[E-STO-01, keeps playing]
  D -->|no| F[E-STO-02 dialog, pause at sentence end]
  A -->|file permission lost on reopen| G[E-IMP-05 Choose it again]
  A -->|headphones removed| H[Pause, no message]
```

### Empty states

| Where | Empty state |
| --- | --- |
| Library, no books | Illustration-free card: "Add a PDF to start listening." Buttons: Add PDF, Paste text, Try the sample |
| Reader, page with no text | "This page is a scan, so it can't be read aloud yet." Playback skips it |
| Voices, only system voice | System voice row plus the natural voice row with its size and a Download button |
| Diagnostics, empty log | "Nothing logged in the last 7 days." |
| Chapters, PDF without outline (v1.1) | Parts of 10 pages each, labelled "Pages 1–10" |

## Taps for the core job

The core job is "start hearing a new PDF". It now takes **3 taps** from the Library and **3 from another app**, which meets R1 goal G2 (3 taps or fewer).

| Path | Before cutting | After cutting | What was cut |
| --- | --- | --- | --- |
| From the Library | 5: Add, choose "PDF" in a menu, pick file, open book, Play | **3:** Add PDF, pick file, Play | The add menu (Add PDF opens the picker directly; Paste moved to overflow) and the open-book step (import lands in the Reader) |
| From another app | 4: Share, app, open book, Play | **3:** Share, app icon, Play | Import lands in the Reader |
| Resume tomorrow | 3: open app, open book, Play | **2:** open app, Play on the mini player | Mini player on the Library |
| First ever run | 4: Add a PDF, pick file, Play, allow notifications | **3**, no system prompt | Onboarding is one screen; the notification prompt (media notifications are exempt on Android 13+); the voice offer comes later, inline |

We did not cut the Play tap by auto-playing after import. Sudden audio on a train is worse than one tap.

## Screen list with states

33 codes in all: 24 app screens and sheets, 4 system surfaces and 5 shared states. "Free vs paid" does not apply anywhere. Every screen is designed in light and dark, at 360 × 760 dp, and centres at 600 dp on wider screens.

| Code | Screen | States |
| --- | --- | --- |
| ON1 | Welcome | Default; returning after process death (skips to Library) |
| ON2 | Natural voice offer (inline card in Reader) | Offered; downloading (progress); hidden; not offered (unsupported phone) |
| ON3 | Retired in U3 (was: notification permission reason) | None. Media playback notifications are exempt from the Android 13+ notification permission, so the step changed nothing and was removed |
| LB1 | Library | Empty; one book; many books (sorted by last read); importing row; book with scan banner; mini player docked; 200% font |
| LB2 | Import in progress (row) | Copying; reading pages; done; failed (E-IMP-01..03) |
| LB3 | Paste text | Empty field; text pasted (character count); over 500,000 characters (limit message); saving |
| LB4 | Book actions sheet | Default (Rename, Details, Remove) |
| LB5 | Remove book confirm | Default; removing (frees N MB) |
| RD1 | Reader, page view | Ready (paused); playing with sentence highlight; preparing (PL6); scan page; loading page; error loading page; zoomed |
| RD2 | Reader, reflow view | Playing with highlight; paused; font 14 to 32 sp; tap-to-read target pressed |
| PL1 | Mini player | Paused; playing; preparing; no book (hidden) |
| PL2 | Player controls | Paused; playing; preparing; at start of book; at end of book ("Finished") |
| PL3 | Speed sheet | Within live limit; above live limit (prepare-ahead label); system voice (no limit shown) |
| PL4 | Sleep timer sheet | Off; running (time left); end of chapter chosen; fading |
| PL5 | Chapters sheet (v1.1) | From outline; generated 10-page parts; current chapter marked |
| PL6 | Preparing audio | Short wait (about N s); long wait with "Use a faster voice" action |
| VO1 | Voices | System only; natural voice available; installed Live; installed Prepare-ahead; unsupported phone; default marked |
| VO2 | Voice download | Waiting for Wi-Fi; downloading (MB of MB); paused; verifying; installing; failed (E-DL-01..05) |
| VO3 | Benchmark | Running (max 15 s); result Live; result Prepare-ahead |
| ST1 | Settings | Default |
| ST2 | Storage | Cache size; clearing; nothing to clear; voice pack size with Remove |
| ST3 | Diagnostics | Empty; has log (size, days); sharing; cleared |
| ST4 | About | Default (version, source, privacy policy, donation link) |
| ST5 | Licences | List; licence detail |
| SY1–SY3 | Notification, lock screen, Bluetooth and car metadata | Playing; paused; preparing; title hidden setting on |
| SY4 | Share target | Accepts PDF; rejects other types (E-IMP-01) |
| SH1–SH5 | Shared states | Loading skeleton; empty; snackbar, banner, dialog; confirmation; donation card (once) |

### Sample data used on every screen

| Item | Value |
| --- | --- |
| Book 1 (playing) | "The Quiet Engine", 312 pages, 41% listened, last read today |
| Book 2 | "Field Notes on Rivers", 88 pages, 100%, last read 3 days ago |
| Book 3 | "Quarterly report Q3" (pasted text), 12,400 characters, 0% |
| Book 4 (scan) | "Scanned contract", 6 pages, no text |
| Current sentence | "The engine did not roar; it hummed, and the hum carried the whole valley." |
| Voices | Phone voice (system), Natural voice (351 MB, Live up to 1.4x on this phone) |
| Speed | 1.2x; sleep timer 30 min |
