# PL1 Mini player states

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page PL)

## What

Docked on the Library while a book is loaded. Tap the card: Reader at the current sentence. Tap the button: play or pause.

## States

Paused; playing; preparing (arc on the rim); finished; hidden when no book.

## Edge cases

Time left rounds to 5 min above 1 h. Swipe down on the card does nothing (no accidental stop).

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
