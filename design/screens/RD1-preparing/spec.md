# RD1 Reader, preparing audio

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page RD)

## What

PL6 short wait: the next sentence is not ready yet (E-PLY-01).

## States

Arc turns on the play button rim; a status line gives the honest wait in seconds, updated each second.

## Edge cases

Reduced motion: static arc. Under 1 s: no message, to avoid flicker. Never shown in the middle of a word.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
