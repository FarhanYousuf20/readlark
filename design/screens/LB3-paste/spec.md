# LB3 Paste text

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page LB)

## What

Paste any text and listen to it like a book. Reached from the Library overflow and the empty state.

## States

Empty (Save disabled, hint "Paste or type text"); text pasted (character count); over the limit (LB3 over); saving.

## Edge cases

Title defaults to the first 6 words (superseded: F01's first line, trimmed to 60 characters, wins; decision log 4 Dec 2026). Back with unsaved text asks "Discard this text?". Text is cleaned with the same F06 pipeline as PDFs.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
