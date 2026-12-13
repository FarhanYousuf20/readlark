# D6 Business model

**Recommendation: everything free on every store, no ads, no paid features, with one quiet donation link.** The app's job is reach and reputation; the money goal ($250 a month) is met more reliably by one freelance contract that the app wins than by the app itself. A paid tier could plausibly earn more, but it would break the positioning that makes the app worth building.

## Free vs paid

| Item | Free or paid | Why |
| --- | --- | --- |
| All reading, voices, speeds, background playback, sleep timer, resume | Free | Competitors' top complaint is "free" that isn't (D3); this is the differentiation |
| Neural voice downloads | Free | $0 marginal cost: they run on the phone and download from GitHub, Hugging Face or Play Asset Delivery |
| Future features (EPUB, OCR, more languages) | Free | Same reason; GPLv3 means anyone can rebuild a paid feature for free anyway |
| Support | Donation link in Settings and About; GitHub Sponsors, Liberapay or Ko-fi | Users accept donation asks that don't spam, coerce or block the app ([F-Droid, Apr 2026](https://f-droid.org/en/2026/04/20/exploring-sustainable-funding.html)) |

No price points, trials or regional pricing are needed. Donation platforms handle currencies.

## Could the app itself earn $250 a month?

| Model | Expected income at 20,000 installs | Basis | Verdict |
| --- | --- | --- | --- |
| Donations only | About $0–$50 a month *(estimate)* | No public per-app figures found. For scale, F-Droid itself, used by millions, raised $1,577–$2,662 a month on Liberapay in 2025 ([F-Droid monitor](https://monitor.f-droid.org/donations)) | Won't reach $250 |
| Freemium subscription on Play | About $800 a month at benchmark rates, realistically far less | Freemium converts 2.1% of downloads by day 35, and median first-year revenue per payer is $23 ([RevenueCat 2026](https://revenuecat.com/blog/growth/subscription-app-trends-benchmarks-2026)): 20,000 × 2.1% × $23 ÷ 12. A GPL app with a free F-Droid build would convert well below benchmark. | Breaks the positioning |
| Paid Play build (\~$3), free on F-Droid and GitHub | Unclear; paid listings get a small fraction of free installs | Legal under GPLv3 | Cuts reach, the main goal |
| One freelance or contract job won through the repo | $250 is about 6 hours at $40 an hour *(assumption)* | Portfolio effect | **Most reliable route** |

**Decided 2026-12-02: the app stays completely free with no paid plan, now or later.** The subscription and paid-build rows above are kept only as the record of what was considered. The $250 a month goal is therefore met indirectly, through work the project brings in.

## Unit economics (free model)

| Metric | Value |
| --- | --- |
| Cost to acquire a user (CAC) | $0: organic only (README, F-Droid, r/androiddev, one blog post) |
| Cost to serve a user | $0 a month |
| Donor lifetime value | Unknown; track donors per 1,000 installs from launch |
| Payback | Immediate in cash; in time, 240 hours repaid by job and freelance leads |
| Indirect value to track | GitHub stars, inbound job or freelance messages, blog post views |

## Abuse risks and defences

| Risk | Defence |
| --- | --- |
| A fork republished on Play with ads under a similar name | GPLv3 forces the fork to publish its source; a distinctive name (D5); Play App Signing with your own key; README points to the only official listings |
| Fake "Pro" clones charging money | Same; report to Play under impersonation policy |
| Donation-link phishing in clones | Links only on the official site and inside signed builds |
| Trial farming, refunds, shared accounts | Not applicable: nothing is sold |

## Ethics check

- No dark patterns: no paywall, no trial, no countdowns, no guilt copy.
- The donation ask never appears at launch or during playback. At most one dismissible card after 10 hours of listening, with "Don't ask again".
- No tracking of who donates inside the app.
