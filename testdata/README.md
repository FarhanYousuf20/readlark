# Test data

The PDF corpus the tests need (`docs/TEST_STRATEGY.md`, task P0-10). Only commit files whose licence allows sharing in a public repository. Put anything else in `testdata/private/`, which git ignores, and make tests that need it skip with a clear message when it is missing.

| Folder | What | Used by |
|---|---|---|
| `golden/` | About 50 text PDFs (public domain books, CC-BY papers) with their expected spoken text and anchors | U01 to U08, F06-AT01 to AT03, F07-AT03 |
| `books/` | A 312-page and an 800-page book; 30 books for the header and footer check | F01-AT01, F01-AT09, F06-AT03, soaks |
| `scans/` | Image-only PDFs | F01-AT05, F11-AT07 |
| `locked/` | A password-protected PDF | F01-AT06 |
| `fuzz/` | Broken and hostile PDFs, a 2 GB file generator script, a zip renamed to .pdf | A5 AT-01, AT-02 |
| `other/` | A .docx and a text file | F01-AT07 |

Record every file below with its source URL and licence.

| File | Source | Licence |
|---|---|---|
