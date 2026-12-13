# PL6 Long wait with offer

Canvas: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ (page PL)

## What

Repeated or long stalls (over 15 s, or 3 stalls in 10 min). A one-tap offer, never an automatic switch (architecture 11.5).

## States

Offer; accepted (phone voice until the buffer is 90 s ahead, then back automatically); dismissed (not offered again this session).

## Edge cases

E-PLY-03 Cooling down uses the same slot with its own copy (see SH).

## Files

- light.webp, dark.webp: 360 x 760 dp at 2x
- screen.html: the mockup source; open it with ?theme=dark for dark
