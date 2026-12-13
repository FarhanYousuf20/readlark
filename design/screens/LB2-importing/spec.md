# LB2 Import in progress and failed

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page LB)

## What

Imports run inline as rows, never as a blocking screen. Several can run at once (one at a time on disk, others queued).

## States

Copying (indeterminate); reading pages (n of N); done (row becomes a normal book); failed E-IMP-03 (row stays with Remove, snackbar with Try again; superseded: F01 removes the row, the snackbar stays; decision log 4 Dec 2026).

## Edge cases

E-IMP-01 not a PDF: snackbar, no row. E-IMP-02 locked: dialog (see SH). App killed mid-import: row resumes at the last finished page on next open.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
