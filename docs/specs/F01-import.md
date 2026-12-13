# F01 Import a PDF or pasted text

**Purpose:** get a document into the library and ready to play in under 2 seconds plus copy time. **PRD:** FR-IMP-01, -02, -03, -04. **Stories:** the import stories in R3. **Screens:** LB1, LB2, LB3, SY4, RD1.

## States

| State | Shown as | Next |
| --- | --- | --- |
| Idle | Add PDF button | Picking |
| Picking | System file picker (`OpenDocument`, `application/pdf`) | Copying, or Idle on cancel |
| Copying grant | LB2 row "Adding…" with indeterminate bar | Reading pages |
| Reading pages | LB2 row "Reading pages…"; first 4 pages extracted | Ready, Scan-only, Failed |
| Ready | Reader opens at page 1, Play focused | (F03) |
| Scan-only | Row and Reader banner E-IMP-04; Play disabled | Remove or keep |
| Failed | E-IMP-01 / -02 / -03; row removed | Idle |
| Paste: editing | LB3 text field, character count | Saving |
| Paste: saving | Save button shows progress | Ready |

## Rules

| Rule | Value |
| --- | --- |
| Accepted types | `application/pdf` via picker, share (`ACTION_SEND`) and open with (`ACTION_VIEW`); other types E-IMP-01 |
| File access | Always copy, hashing while copying, into `noBackupFilesDir/library/<docSha>.pdf` (A3, ARCHITECTURE §13; owner, 4 Dec 2026). No persisted URI grant is kept for shares or Open with: their grants are temporary, and a copy survives the original being moved or deleted. The copy counts against the storage check |
| Document identity | `docSha` = SHA-256 of the file bytes; the same file twice gives one library entry and opens it |
| Size limits | Up to 500 MB and 20,000 pages (A5 T-02); larger: E-IMP-03 with "too large" variant \[A\] |
| Ready threshold | Ready when the first 4 pages are extracted; the rest extracts in the background, current page + 3 ahead first (NFR-PERF-04) |
| Per-page timeout | About 2 s and 200,000 characters per page (architecture §4.3) \[A\]; a page over budget is marked failed, skipped and logged |
| Scan detection | A page is a scan when it has drawn content and fewer than 10 extracted characters; a document is scan-only when no page in the first 20 has text |
| Title | PDF metadata Title if 3 to 120 chars, else the file name without extension |
| Paste limit | 500,000 characters; above that the Save button is disabled and the count turns `warning` with "Too long by {n} characters" |
| Paste title | First line, trimmed to 60 characters; editable later (rename) |

## Edge cases

| Case | Behaviour |
| --- | --- |
| Process death while reading pages | Extraction is a WorkManager job keyed by docSha; it resumes; the row shows "Reading pages…" again |
| Rotation during picker or paste | Picker result delivered after rotation; paste text kept in SavedStateHandle |
| Duplicate taps on Add PDF | Second tap ignored while the picker is open |
| Same file shared twice | Opens the existing book at its saved position; snackbar "Already in your library" |
| Share from an app that revokes the URI | No effect: the book is already a copy (F01-AT03) |
| Low storage during fallback copy | E-STO-02; nothing half-written left behind |
| Password PDF | E-IMP-02; nothing stored |
| Mixed PDF (some scan pages) | Imports; scan pages are skipped in playback with a one-line notice in the Reader |
| Offline | No effect |
| Permission denied | No runtime permission needed (picker grants access) |

## Copy

- Row: "Adding…", "Reading pages…"
- Snackbar: "Already in your library"
- Paste screen title "Paste text", field hint "Paste or type text to listen to", button "Save and listen", counter "{n} of 500,000 characters"
- Errors: E-IMP-01 to -04 (Overview)

## Events

`import_result` (Overview).

## Acceptance tests

1. **F01-AT01** Pick a 312-page text PDF: the Reader opens within 2 s plus copy time on the reference phone, Play focused.
2. **F01-AT02** Pick the same file again: no second entry; it opens at the saved position with "Already in your library".
3. **F01-AT03** Share a PDF from another app, force-stop, wait 24 h (clock moved on emulator), reopen: the book opens and plays.
4. **F01-AT04** Paste 500,000 characters: saves in 2 s or less and plays. 500,001: Save disabled with the over-limit message.
5. **F01-AT05** Import a scan-only PDF: row and Reader show E-IMP-04, Play disabled, book kept.
6. **F01-AT06** Import a password PDF: E-IMP-02 dialog, no library row.
7. **F01-AT07** Share a .docx: E-IMP-01 snackbar, nothing stored.
8. **F01-AT08** Kill the process while "Reading pages…": on restart extraction resumes and the book becomes Ready without a second row.
9. **F01-AT09** An 800-page PDF: first audio in 2 s or less after Play (NFR-PERF-04).
10. **F01-AT10** The fuzz corpus (A5 AT-01) never crashes the main process.
