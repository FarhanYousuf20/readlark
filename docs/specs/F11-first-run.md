# F11 First run

**Purpose:** first audio in 3 taps after install, with no questions, no account and no permission prompt. **PRD:** FR-VOC-01, NFR-PERF-01, NFR-PERF-03, FR-IMP-01. **Architecture:** §11 engine ladder (system voice works first), §14 model download, I5. **Design:** U3 prototype (9 steps). **Screens:** ON1 Welcome, Android file picker, LB2 first import, RD1, ON2 natural voice offer, VO2.

## States

| Step | What the user sees | Exit |
| --- | --- | --- |
| 1 ON1 Welcome | What the app does and the privacy promise; "Add a PDF" and "Try the sample" | Add a PDF opens the picker; Try the sample opens the sample book |
| 2 File picker | Android's own picker (`ACTION_OPEN_DOCUMENT`, PDF only) | Pick: import starts. Cancel: empty Library (LB1 empty) |
| 3 First import | The new book row with page progress | Reader opens by itself when page 1 is ready |
| 4 Ready | Reader at page 1, paused; one-time hint "Tap any sentence to start from there" | Play or tap a sentence |
| 5 Listening, phone voice | Playing with the system voice | After 60 s of listening: step 6 |
| 6 ON2 offer | Inline card under the player: natural voice, size, offline, live speed | Download: step 7. Not now: hidden for good; Voices still offers it |
| 7 Downloading | Progress in MB in the card; listening continues | Done: step 8 |
| 8 Ready to switch | After the install's benchmark, and only if it found the voice Live at 1.0x on this phone (owner, 8 Dec 2026): snackbar "Natural voice is ready. It takes over at the next sentence." with Switch. Not Live: no snackbar; the book stays on the phone voice and Voices shows the voice with its Prepare-ahead tag | Switch: natural voice from the next sentence. Ignore: stays on phone voice |
| 9 Listening, natural voice | Voice chip shows Natural | First run is over |

## Rules

| Rule | Value |
| --- | --- |
| Questions | None. No account, intro carousel, voice choice, speed choice or theme choice at start |
| Permissions | No runtime permission is requested at any point (shared rule; the media-session notification is exempt on Android 13+) |
| First-run flag | `firstRunDone` in DataStore, set when the listener leaves ON1 by either button, or when a book first opens (a share on a fresh install). ON1 shows only while there is no book and the flag is off; after that an empty library shows LB1 empty (owner, 6 Dec 2026: so a cancelled picker never brings ON1 back, F11-AT03) |
| Taps to audio | Add a PDF, pick the file, Play: 3 taps. With the sample: Try the sample, Play: 2 taps |
| Reader opens | Automatically when page 1 is extracted (2 s budget per page, F01); the rest of the book loads while listening |
| Voice before download | System TTS works with no network (FR-VOC-01). If no system TTS exists: E-TTS-03 dialog with Open settings |
| Hint | "Tap any sentence to start from there" shows once, under the app bar, and hides after the first tap or play |
| Offer timing | ON2 appears only after 60 s of actual listening in the first session, inline under the player, never as a dialog. Not shown on 32-bit phones or under 3 GB RAM \[A\] (E-DL-05 gate, ARCHITECTURE §11.2; one constant shared with F05) |
| Offer content | Voice name, size in MB, "works offline", and the live speed limit if a benchmark already exists, else "Speed tested after download" |
| Download | Wi-Fi only unless the mobile data setting is on; follows F05 (resumable, SHA-256, mirrors) |
| Switch | Only by the user tapping Switch (or later in Voices); takes over at the next sentence boundary (I7). Offered only for a voice Live at 1.0x on this phone, as F05 makes only such a voice the default (owner, 8 Dec 2026) |
| Sample book | Bundled "The Quiet Engine": 6 pages, about 7 KB, text original to this project and dedicated to the public domain (CC0) (owner, 4 Dec 2026); added like any book and removable |
| Cold start | Library or ON1 visible within 1.0 s on a Pixel 6a-class phone, 2.0 s on a \~$200 phone (NFR-PERF-01) |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Picker cancelled | Empty Library with Add a PDF, Paste text and Try the sample |
| First PDF is a scan | Row shows E-IMP-04 in words; a "Try the sample" button is offered in the banner |
| First PDF is locked or damaged | E-IMP-02 dialog or E-IMP-03 snackbar; stays on the Library |
| App opened from a share intent on first run | Skips ON1; imports the shared file; Reader opens when page 1 is ready; first-run flag set |
| User leaves during the first import | Import continues; next open shows the Library with the book |
| Offline on first run | Everything works; ON2 offer still appears and the download waits for Wi-Fi (E-DL-02) |
| Process killed during the download | Download resumes (F05); the offer card shows progress again |
| Screen reader on | ON1 reads as heading, promise, two buttons; the hint is announced once politely |

## Copy

- ON1 headline: "Your PDFs, read aloud. Even with the screen off." Sub: "Natural voices that run on your phone. Free, with no account and no ads." Tags: "Offline", "Exact resume", "Private". Buttons: "Add a PDF", "Try the sample"
- Ready (step 4) status: "Tap play to start." Hint: "Tap any sentence to start from there. It keeps playing with the screen off."
- ON2: title "Try the natural voice"; body "Sounds closer to a person reading. One {size} MB download, then it works offline."; live line "Live up to {x}x on this phone" (or "Speed tested after download"). Buttons: "Download on Wi-Fi", "Not now"
- Snackbar: "Natural voice is ready. It takes over at the next sentence." Action: "Switch"

## Events

`import_result` (source picker, share or sample), `first_audio`, `model_download`.

## Acceptance tests

1. **F11-AT01** Fresh install, no network: Add a PDF, pick a text PDF, Play: audio within the NFR-PERF-03 budget; exactly 3 taps.
2. **F11-AT02** Fresh install on Android 13, 14, 15: no permission dialog at any step (UI Automator watches for the permission controller).
3. **F11-AT03** Cancel the picker: empty Library with three actions; restart: still no ON1.
4. **F11-AT04** ON2 does not appear before 60 s of listening, appears after, and never as a dialog; Not now hides it for good.
5. **F11-AT05** 32-bit build or a 2 GB RAM emulator: ON2 never appears.
6. **F11-AT06** Download during listening: no audible gap; Switch takes effect at the next sentence boundary (I7 gap ≤150 ms). On a phone where the benchmark finds the voice not Live at 1.0x, no Switch is offered and the phone voice reads on (owner, 8 Dec 2026).
7. **F11-AT07** First file is a scan: E-IMP-04 copy and the Try the sample action appear.
8. **F11-AT08** Cold start meets NFR-PERF-01 on both reference phones (Macrobenchmark).
9. **F11-AT09** Share a PDF into a fresh install: ON1 skipped, Reader opens on the shared book.
