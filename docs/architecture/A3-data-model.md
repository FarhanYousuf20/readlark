# A3 Data model

All data is local. The phone is the only source of truth, split into three Room databases and one DataStore so that only what matters (library, positions, settings) is backed up, and everything large or rebuildable is not. There is no server storage.

## Where each store lives

| Store | Location | Backed up | If lost |
| --- | --- | --- | --- |
| `library.db` (Room) | default database dir | Yes | User loses library and positions |
| Settings (DataStore) | `filesDir/datastore/` | Yes | Defaults return |
| `extract.db` (Room) | `noBackupFilesDir/` | No | Rebuilt from the PDF |
| `segindex.db` (Room) + WAV/JSON segments | `noBackupFilesDir/segments/` | No | Audio regenerated |
| Imported PDFs | `noBackupFilesDir/library/<docSha>.pdf` | No | User re-imports; SHA match restores position |
| Pasted text | `noBackupFilesDir/library/<docSha>.txt` (P4-04) | No | User pastes it again; the same text has the same docSha |
| Models | `noBackupFilesDir/models/<sha>/` | No | Downloaded again |
| Engine benchmarks, crash markers | `noBackupFilesDir/engines/` (`markers/<engine>`: a call in flight; `crashes/<engine>`: version and crashes in a row; `benchmarked/<engine>`: the app and model version last benchmarked, so an update measures again; engine ids, versions and counts only, never text). The benchmark's scratch audio is in `cacheDir/benchmark/` and deleted after each call | No | Benchmark reruns |
| Diagnostics ring log | `noBackupFilesDir/diag/` | No | Lost; that's fine |

## library.db (backed up)

| Entity | Field | Type | Notes |
| --- | --- | --- | --- |
| **Document** | `docSha` | TEXT, PK | SHA-256 hex of the PDF bytes, or of NFKC UTF-8 text for pastes |
|  | `title` | TEXT | From PDF metadata, else file name. **Personal data** (may reveal what the user reads) |
|  | `sourceType` | TEXT enum | `PDF`, `PASTE` (`EPUB` reserved) |
|  | `pageCount` | INTEGER |  |
|  | `byteSize` | INTEGER | bytes |
|  | `fileState` | TEXT enum | `PRESENT`, `MISSING` (after restore), `LINKED` (> 200 MB, persistable URI) |
|  | `linkedUri` | TEXT, nullable | Only for `LINKED` |
|  | `importedAt`, `lastOpenedAt` | INTEGER | UTC epoch ms; index on `lastOpenedAt DESC` for the library list |
|  | `speedTenths` | INTEGER, nullable | F04 speed remembered per book (5–30); null = the app default `speedTenths` in Settings. Added in library.db version 2 (P4-09, owner 5 Dec 2026) |
|  | `readingMode` | TEXT enum, nullable | F07 Page or Text view remembered per book (`PAGE`, `REFLOW`); null = the app setting `readingMode`. Added in library.db version 3 (P4-10, owner 5 Dec 2026) |
| **ReadingPosition** | `docSha` | TEXT, PK, FK → Document (cascade delete) | One per document |
|  | `page`, `charOffset` | INTEGER | The PDF anchor; survives text-rule changes |
|  | `pipelineVersion` | INTEGER | Version used when saved; a mismatch triggers snap-to-nearest-unit |
|  | `progressPermille` | INTEGER 0–1000 | For the library progress bar |
|  | `updatedAt` | INTEGER | UTC epoch ms. **Personal data** (reading habits) |

## extract.db (cache, not backed up)

| Entity | Key | Fields |
| --- | --- | --- |
| **ExtractedPage** | (`docSha`, `pipelineVersion`, `page`) | `status` (`OK`, `SCANNED`, `FAILED`), `text`, `lineGeometry` (BLOB) |
| **SpeechUnit** | (`docSha`, `pipelineVersion`, `unitIndex`) | `text`, `anchors` (JSON: page, charStart, charEnd), `paragraphId`, `chapterIndex`, `pauseAfter` (`SENTENCE`, `PARAGRAPH`), `estPhonemes` |
| **Chapter** | (`docSha`, `pipelineVersion`, `index`) | `title`, `firstUnit`, `lastUnit`, `source` (`OUTLINE`, `PAGES`) |

## segindex.db (cache, not backed up)

| Entity | Key | Fields |
| --- | --- | --- |
| **Segment** | `segmentKey` (SHA-256 of length-prefixed docSha, textHash, voiceId, renderBand, modelFingerprint, pipelineVersion, renderVersion) | `docSha` (index), `voiceId`, `renderBandTenths`, `state` (`PENDING`, `READY`), `sizeBytes`, `durationUs`, `crc32`, `timingSource` (`ENGINE`, `ESTIMATED`), `lastAccessAt` (index, for LRU) |
| **InstalledModel** | `sha256` | `voiceId`, `fileName`, `sizeBytes`, `installedAt`, `source` (`GITHUB`, `HF`, `PAD`) |
| **EngineCapability** | (`engineId`, `renderBandTenths`, `modelFingerprint`) | `rCool`, `measuredAt`, `appVersionCode` |

## Settings (DataStore, backed up)

`theme` (SYSTEM, LIGHT, DARK) · `defaultVoiceId` · `speedTenths` (5–30) · `skipSeconds` (10, 15, 30) · `sleepLastPreset` (15, 30, 45, 60, END\_OF\_CHAPTER; F08 remembers the last preset, never starts a timer) · `readingMode` (PAGE, REFLOW) · `reflowFontSp` (14–32, even) · `downloadsWifiOnly` · `listenedSecondsTotal` · `donationCardDismissed` · `footnotes` (END\_OF\_PAGE, SKIP) · `hideTitleOnLockScreen` · `keepLibraryOutOfBackups` (ARCHITECTURE §13) · `firstRunDone` (F11) · `naturalVoiceOfferDismissed` (F11 ON2 "Not now", for good).

In code: `data/settings/Settings.kt` holds the defaults (F09, F07, F06, F03) and `clamped()`; a stored value that is unknown or out of range reads as its default or nearest allowed value, so a restore from another version never breaks the app (P4-01).

## Rules

| Topic | Rule |
| --- | --- |
| Units and rounding | Durations in microseconds (Long). Speeds and bands as integer tenths (15 = 1.5x), never compared as floats. Sizes in bytes. |
| Time zones and day boundaries | Store UTC epoch ms; display in local time. No feature depends on calendar days (no streaks). Sleep timer uses `elapsedRealtime`, so clock or time-zone changes don't affect it. |
| Soft deletes | None. Data is local and single-user; a delete is final and immediate, with no Undo (F02). |
| Migrations | `library.db`: Room auto-migrations with exported schemas in the repo and a migration test per version. `extract.db` and `segindex.db`: caches, destructive migration allowed. `pipelineVersion` and `renderVersion` bumps invalidate cache rows, not schemas. |
| Retention | Segments: 300 MB LRU *(A)*, pinned working set never evicted. Extraction cache: until the document is deleted. Diagnostics: 7 days or 5 MB. |
| Backup and restore | `dataExtractionRules` and `fullBackupContent` include only `library.db` (with `-wal`, `-shm`) and DataStore. After restore, documents show as `MISSING` until re-imported. |
| Export and import | v1: no export format; Auto Backup covers moving phones. Reserved for v1.1: `positions.json` = `[{docSha, title, page, charOffset, updatedAt}]`. |
| Data deletion | Delete document: PDF copy, its extraction rows, segments and position. Clear cached audio: all segments. Remove voice: model folder. Uninstall: everything. |
| Personal data | `Document.title` and `ReadingPosition.updatedAt` (reading habits), plus the PDF content itself. None leaves the phone; diagnostics store only truncated hashes. |
