# LB1 Library at 200% font size

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page LB)

## What

The same Library with the system font at 200% (Android 14 non-linear scaling, so large text grows less than small text).

## States

Titles wrap to two lines instead of truncating; the voice chip moves into the overflow menu; rows grow taller.

## Edge cases

Nothing is clipped; the list scrolls. Touch targets stay 48 dp or more.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
