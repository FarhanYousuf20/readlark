# PL4 Sleep timer sheet

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page PL)

## What

Sleep timer, off.

## States

Off; running; end of chapter chosen; fading (last 2 s).

## Edge cases

Counts with elapsedRealtime, so clock or time zone changes do not affect it. Survives the app being closed.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
