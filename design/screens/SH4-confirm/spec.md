# SH4 Confirmation with undo

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page SH)

## What

Confirmations are snackbars; dialogs only before destructive steps (LB5).

**Changed 4 Dec 2026 (owner):** removing a book is final, with no Undo (spec F02 wins). `light.webp`, `dark.webp` and `screen.html` still draw an Undo button on the "Removed" snackbar. Do not build it; the design compare shows it as a known difference.

## States

Removed (no action); cache cleared; voice removed.

## Edge cases

None for removal: it is final.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
