# R3 User stories and flows

28 stories in 5 epics cover every Must requirement in R2, including the unhappy paths (marked ⚠). Each links to its PRD ID.

## Epic 1: Get a document in

| ID | Story | Acceptance (Given / When / Then) | PRD |
| --- | --- | --- | --- |
| US-01 | As a commuter, I want to open a PDF from my files, so I can listen to it | Given a PDF in Downloads, when I pick it, then it appears at the top of the library within 2 s plus copy time | FR-IMP-01, FR-LIB-01 |
| US-02 | As a commuter, I want to share a PDF from WhatsApp into the app, so I don't hunt for the file | Given a PDF shared from WhatsApp, when I force-stop the app and reopen it the next day, then the document still opens | FR-IMP-02 |
| US-03 | As a reader, I want to paste text, so I can listen to an article or email | Given 20,000 characters on the clipboard, when I tap Paste, then a new document plays like a PDF | FR-IMP-03 |
| US-04 ⚠ | Same file twice | Given a PDF already in the library, when I import it again, then I see the existing entry and my position, not a duplicate | FR-IMP-01 |
| US-05 ⚠ | Scanned PDF | Given an image-only page, when playback reaches it, then it is skipped and a notice says "This page is a scan, so it can't be read aloud yet" | FR-IMP-04 |
| US-06 ⚠ | Storage full during import | Given < 2× the file size free, when I import, then I see "Not enough space: free up 140 MB" and nothing half-copied remains | FR-IMP-01 |
| US-07 ⚠ | Broken or password-protected PDF | Given a corrupt or encrypted file, when I import it, then I see "This PDF can't be opened" and the app keeps working | FR-IMP-01 |
| US-08 ⚠ | Empty library | Given no documents, when I open the app, then I see one clear action: "Open a PDF" and a smaller "Paste text" | FR-LIB-01 |

## Epic 2: Listen

| ID | Story | Acceptance | PRD |
| --- | --- | --- | --- |
| US-09 | As a commuter, I want playback to start fast, so I use my whole ride | Given a document opened before, when I tap play, then audio starts ≤ 1.5 s (p95) | FR-PLY-01, NFR-PERF-03 |
| US-10 | As a commuter, I want to pocket my phone and keep listening | Given playback, when the screen is off for 60 minutes, then playback never stops on its own | FR-PLY-02 |
| US-11 | As a driver, I want headset and car buttons to work | Given a Bluetooth headset or Android Auto, when I press next, then it jumps to the next paragraph | FR-PLY-03 |
| US-12 | As a fast listener, I want 1.5x without garbling | Given a voice that's live up to 1.4x, when I pick 1.5x, then the slider shows "Prepare-ahead" with a wait time, never a stutter | FR-PLY-04, FR-PLY-05 |
| US-13 ⚠ | Generation falls behind | Given the buffer runs out, when the current sentence ends, then playback waits at the boundary with "Preparing audio" and resumes on its own | FR-PLY-05 |
| US-14 ⚠ | Phone overheats | Given thermal status critical, when the next sentence is due, then playback holds with "Cooling down" and resumes when the phone cools | FR-PLY-05 |
| US-15 ⚠ | Notification permission denied (Android 13+) | Given I denied notifications, when I play, then playback still works and a one-line note explains lock-screen controls need the permission | FR-PLY-03 |
| US-16 ⚠ | App process killed mid-chapter | Given playback, when Android kills the app, then reopening resumes at the same sentence | FR-RES-01 |

## Epic 3: Voices

| ID | Story | Acceptance | PRD |
| --- | --- | --- | --- |
| US-17 | As a first-time user, I want to listen before downloading anything | Given no network on first launch, when I open a PDF and tap play, then the system voice reads it | FR-VOC-01 |
| US-18 | As a listener, I want a natural voice, so long sessions are pleasant | Given Wi-Fi, when I tap "Get the natural voice (295 MB)", then it downloads with progress, verifies, and becomes the default if it's live at 1.0x | FR-VOC-02, FR-VOC-03 |
| US-19 ⚠ | Download interrupted | Given 60% downloaded, when the network drops or the app is killed, then it resumes from 60% later | FR-VOC-02 |
| US-20 ⚠ | Download host down | Given GitHub fails, when downloading, then the app tries the mirror; if both fail, "Couldn't download the voice. The system voice still works." | FR-VOC-02 |
| US-21 ⚠ | Phone too weak | Given a 32-bit or < 3 GB RAM phone, when I open Voices, then neural voices aren't offered and the system voice is explained as the best fit | FR-VOC-04 |

## Epic 4: Read along

| ID | Story | Acceptance | PRD |
| --- | --- | --- | --- |
| US-22 | As a reader, I want to see the sentence being read on the page | Given playback, when the sentence changes, then the highlight moves within one frame, over Bluetooth too | FR-HLT-01 |
| US-23 | As a reader, I want a clean reflow view | Given reflow mode, when I change font size, then the text reflows and the current sentence stays in view | FR-RDR-01 |
| US-24 | As a reader, I want to tap a sentence to start there | Given reflow or page view, when I tap a sentence, then reading starts there ≤ 1.5 s on cached audio | FR-RDR-02 |
| US-25 | As a listener, I don't want to hear page numbers and headers | Given a book PDF, when it plays, then running headers, footers and page numbers are not spoken | FR-TXT-01 |

## Epic 5: Resume, sleep and settings

| ID | Story | Acceptance | PRD |
| --- | --- | --- | --- |
| US-26 | As a night listener, I want a sleep timer | Given a 30-minute timer, when it ends, then playback fades out at a sentence end and the position is saved | FR-SLP-01 |
| US-27 | As a user, I want to delete a document and its audio | Given a document, when I delete it, then the file and its cached audio are gone within 5 s | FR-LIB-02 |
| US-28 | As a user who hit a problem, I want to report it | Given Settings › Share diagnostics, when I tap it, then the share sheet opens with the log and a GitHub issue template; nothing is sent automatically | FR-DIA-01 |

## Main user flows

The paid "upgrade" flow in the playbook becomes the voice download, since nothing is sold.

**First launch** (target: listening within 3 taps, no account, no quiz)

1. App opens on an empty library with "Open a PDF" and "Paste text".
2. User picks a PDF; it opens on its first page.
3. User taps play; the system voice starts immediately.
4. Android 13+: the notification permission is asked at this moment, with the reason first ("to show controls on your lock screen").
5. A small banner offers the natural voice: "Want a more natural voice? 295 MB, works offline." It never blocks playback.

**Core job: listen on the commute**

1. Open the app; the last document is on top with its progress.
2. Tap it; it resumes at the saved sentence.
3. Tap play (or press play on the earbuds); audio within 1.5 s.
4. Screen off; control from earbuds or lock screen for up to hours.
5. Pause on arrival; position saved at the sentence.

**Voice download (the "upgrade")**

1. Settings › Voices, or the banner from first launch.
2. Card shows the voice, size, free space and a sample clip.
3. Tap Download; progress continues in the background and survives app restarts.
4. When verified, a 5–15 s benchmark runs; the result shows as "Live up to 1.4x on this phone".
5. If live at 1.0x, it becomes the default; the switch happens at the next document or sentence boundary, never mid-chapter.

**Settings**

1. Theme (system, light, dark).
2. Voices: default voice, downloads, per-voice speed limit.
3. Playback: default speed, skip interval, sleep-timer default.
4. Reading: highlight on page or reflow by default; font size.
5. Storage: cached audio size and "Clear cached audio".
6. Diagnostics: view and share the log.
7. About: licences, source code, donate.

**Data deletion**

1. Library: long-press a document › Delete; removes the PDF copy, its cached audio and its position.
2. Settings › Storage › Clear cached audio; regenerates when needed.
3. Settings › Voices › Remove voice; falls back to the next voice on the ladder.
4. Uninstalling removes everything; nothing exists off the phone, so no account or web deletion flow is needed.
