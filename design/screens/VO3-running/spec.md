# VO3 Benchmark running

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page VO)

## What

Runs once after install and on Test again. At most 15 s, with the screen on.

## States

Running; result Live up to n.nx; result Prepare-ahead only.

## Edge cases

Phone hot (thermal SEVERE or worse): waits and says so. R is measured cool and stored as R_hot = 0.7 × R_cool.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
