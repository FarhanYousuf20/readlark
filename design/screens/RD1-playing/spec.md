# RD1 Reader, page view, playing

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page RD)

## What

The Reader in page view, playing. The spoken sentence is highlighted on the real PDF page; the page scrolls only when the sentence leaves the screen.

## States

Ready (paused); playing; preparing (next); scan page; page load error; zoomed (pinch, 1x to 4x).

## Edge cases

Tap a sentence: playback jumps there. Long-press: paragraph. The highlight is drawn from currentPosition, never from a timer.

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
