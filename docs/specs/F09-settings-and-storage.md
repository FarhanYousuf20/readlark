# F09 Settings and storage

**Purpose:** a short settings screen with honest storage numbers, and storage rules that never stop playback or lose a place. **PRD:** FR-SET-01, NFR-SIZE-01, NFR-SIZE-02, NFR-REL-01, NFR-PRV-01. **Architecture:** §8.4 cache and pins, §13 storage and backup, I3, I9. **Screens:** ST1 Settings, ST2 Storage, SH3 storage snackbar and dialog.

## Settings (ST1)

| Group | Setting | Values | Default | Stored in |
| --- | --- | --- | --- | --- |
| Listening | Voice | Opens Voices (F05) | Best Live voice from the benchmark, else Phone voice | DataStore |
| Listening | Default speed | 0.5x to 3.0x (opens the speed sheet) | 1.0x | DataStore |
| Appearance | Theme | System, Light, Dark | System (FR-SET-01) | DataStore |
| Privacy | Hide title on lock screen | On, Off | Off | DataStore |
| Privacy | Keep library out of backups | On, Off | Off | DataStore |
| Privacy | Download voices on mobile data | On, Off | Off | DataStore |
| More | Storage | Opens ST2 |  |  |
| More | Diagnostics | Opens ST3 (F10) |  |  |
| More | About | Opens ST4 (F10) |  |  |

Text view font size lives in the Reader (F07), not here. There is no account, no analytics switch and no notification setting, because none of those exist.

## Rules

| Rule | Value |
| --- | --- |
| Apply | Every change applies at once, without restart. Theme change recomposes in place; the playing audio is untouched |
| Default speed | Applies to books opened for the first time; a book keeps its own last speed after that |
| Hide title | Changes media session metadata immediately: title "Readlark", artist "Listening", no artwork; also on Bluetooth, car and watch (F03, A5 T-09) |
| Keep library out of backups | Takes effect at the next app start: in `Application.onCreate`, before Room opens, the library database moves between the default database dir and `noBackupFilesDir` (WAL checkpoint, copy, fsync, rename, delete, with a journal file so a crash mid-move recovers). On: the backup holds only settings. Off: exactly §13 |
| Mobile data | Allows voice downloads on metered networks; otherwise Wi-Fi only (F05) |
| Storage numbers | ST2 shows total, then natural voice, listening cache and books, each in MB with one decimal under 10 MB; free space on the phone below the bar |
| Clear listening cache | Deletes every unpinned segment (I3); the segments of the playing book's next 90 s are pinned and stay. Confirmation is a snackbar, no dialog (rebuildable data) |
| Remove voice | Dialog first; if that voice is playing, switch to the phone voice at the next sentence boundary (I7), then delete |
| Cache size | LRU, at most 300 MB (NFR-SIZE-02); evict oldest unpinned first |
| Free-space rule | Before every write over 1 MB, free space must stay above 200 MB after the write. If not: evict cache to make room and show E-STO-01 once per session; if eviction cannot make room, pause at the next sentence end and show E-STO-02 |
| Where files live | Models, PDFs, segments and the extraction DB in `noBackupFilesDir`; library DB and DataStore in their default dirs (§13). Nothing essential in `cacheDir` (I9) |
| Backups | `dataExtractionRules` and `fullBackupContent` include only the library DB and DataStore (unless the switch above moves the DB out) |
| After a restore | Books without their PDF are listed dimmed with "File not found" (F02, decision log 4 Dec 2026); re-importing the same file matches its SHA and restores the place |

## Edge cases

| Case | Behaviour |
| --- | --- |
| System clears app cache | Nothing breaks: no essential file is in `cacheDir` |
| Storage fills during playback | Current unit plays from memory; next write follows the free-space rule; never a mid-word stop |
| Clear cache while preparing | Pinned segments stay; preparing continues |
| Remove the only natural voice while the voice setting points to it | Setting falls back to Phone voice |
| Theme change with a sheet open | Sheet stays open (shared rotation rule) |
| Backup switch toggled twice before restart | Only the final state applies at the next start |
| Crash during the database move | Next start finds the journal and finishes or rolls back the move; no data lost |
| Device transfer to a new phone | Settings and (by default) library come across; voices download again |

## Copy

- ST2 header: "Audio Reader uses {n} MB"; free line "{n} GB free on this phone"
- Cache helper: "Clearing the cache never loses your place. The book you are listening to keeps its next 90 seconds."
- Cache cleared snackbar: "Listening cache cleared. {n} MB freed."
- Remove voice dialog: "Remove the natural voice? This frees {n} MB. Your phone's voice will be used instead." Remove / Cancel
- Backup switch helper: "Books and places are not copied to Google backup. Applies the next time the app starts."
- Missing PDF after restore: F02's "File not found" row (decision log 4 Dec 2026).

## Events

`cache_evict` (freed\_mb, reason: user, low\_space, lru), `error_shown`.

## Acceptance tests

1. **F09-AT01** Theme System/Light/Dark switches instantly on every screen with no restart and no audio gap; both themes pass the U5 contrast script (FR-SET-01).
2. **F09-AT02** Fill the disk to 150 MB free during playback: cache evicted, E-STO-01 once, no audible break.
3. **F09-AT03** Fill the disk so eviction can't help: playback pauses at a sentence end and E-STO-02 shows; place saved.
4. **F09-AT04** Clear cache while playing: playback continues for at least 90 s with no BUFFERING (I3).
5. **F09-AT05** `adb shell bmgr backupnow` with the backup switch off: backup set holds only the library DB and DataStore; on (after restart): only DataStore (I9).
6. **F09-AT06** Kill the process at random points of the database move 50 times: every next start opens the library intact.
7. **F09-AT07** Restore onto a clean phone: books listed as missing; re-import the same PDF: place restored to the same sentence.
8. **F09-AT08** Hide title on: notification, lock screen and a Bluetooth head unit show "Readlark" and "Listening".
9. **F09-AT09** Cache never exceeds 300 MB in a 10-hour listening soak across 5 books.
