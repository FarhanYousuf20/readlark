# F02 Library

**Purpose:** find any document and its progress at a glance, and remove it with everything it cached. **PRD:** FR-LIB-01, FR-LIB-02. **Screens:** LB1, LB4, LB5, PL1.

## States

| State | Shown as |
| --- | --- |
| Loading | 3 skeleton rows (SH1), shown only if loading lasts over 150 ms, so the usual fast local query never shows them |
| Empty | SH2 card: "Add a PDF to start listening." with Add PDF, Paste text, Try the sample |
| List | Rows sorted by last opened, newest first |
| Row: playing | Meta line starts "Playing" |
| Row: importing | LB2 state from F01 |
| Row: finished | Check icon, 100% |
| Row: scan-only | `warning` line E-IMP-04 |
| Row: file missing | Row dimmed, "File not found" line; tap shows E-IMP-05 |
| Removing | Row fades out; snackbar "Removed. {n} MB freed." |

## Rules

| Rule | Value |
| --- | --- |
| Sort | `lastOpenedAt` desc; a never-opened import sorts by `addedAt` |
| Progress | percent = units before current unit / total units, rounded down; finished = position in the last unit and playback ended |
| Meta line | "{state} · {pages} pages · {relative date}"; pasted text shows characters instead of pages; relative date: today, yesterday, {n} days ago up to 6, then date (d MMM) |
| Book actions (LB4) | Rename (1 to 120 chars), Details (pages, size, voice cache size, added date), Remove |
| Remove (LB5) | Confirm dialog "Remove {title}? Its listening cache ({n} MB) is deleted too. The PDF file itself stays on your phone." Buttons Remove (`danger`), Cancel |
| What remove deletes | A6 §4: library row, position, extracted pages and units, all segments for the docSha (pins released first), persisted URI grant |
| Time to free space | 5 s or less (FR-LIB-02) |
| No undo | Remove is final; the PDF remains in the user's files so re-adding is cheap |
| Mini player | Shown when any book has a position; hidden when the library is empty |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Remove the book that is playing | Playback stops, mini player hides, then delete |
| Process death during remove | Delete runs as a WorkManager job; on restart the row stays hidden and the job finishes |
| Duplicate taps on Remove | Second tap ignored |
| File moved or deleted by another app | Detected on open: E-IMP-05 with Choose file; picking the same bytes (same docSha) restores the book with its position |
| 500 books | List stays at 60 fps (LazyColumn, stable keys) |
| 200% font | Titles wrap to two lines; percent moves under the progress bar |
| Rotation | Scroll position kept |

## Copy

Empty state, meta lines, remove dialog and snackbar as above. Overflow menu: "Paste text", "Settings".

## Events

`cache_evict` with reason `remove_book`.

## Acceptance tests

1. **F02-AT01** Open book B then A: A is first, B second.
2. **F02-AT02** Remove a book with 120 MB of cache: storage drops by about 120 MB within 5 s, and no file or row for its docSha remains (A6 deletion test).
3. **F02-AT03** Remove the playing book: playback stops, mini player hides, no crash.
4. **F02-AT04** Delete the PDF in the Files app, tap the row: E-IMP-05; pick the same file: position restored.
5. **F02-AT05** Empty library shows the empty state with three actions, each working.
6. **F02-AT06** Kill the process mid-remove: after restart the book is gone and storage is freed.
7. **F02-AT07** 500 sample books scroll without dropped frames over 1% (NFR-PERF-02).
