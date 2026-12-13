# LB5 Remove book confirm

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page LB)

## What

Confirms a destructive action. Danger colour plus the verb on the button.

## States

Default; removing (button shows progress); done (snackbar "Removed The Quiet Engine", no action).

## Edge cases

Removing the playing book stops playback first. Removing a book is final, with no Undo (F02; owner, 4 Dec 2026). The PDF stays in the user's files, so adding it again is cheap.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
