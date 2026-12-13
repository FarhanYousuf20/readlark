# A7 Cost model

The app is free forever with no paid plan (decided 2026-12-02), and the budget is **$0 a month**. The design makes that possible: speech is generated on the phone, so more users cost the developer nothing in compute. The only thing that grows with users is the voice pack download, and that is carried by free hosts. \[A\] = free-tier terms to re-check before launch, because hosts change them.

## 1. One-time costs

| Item | Cost | Needed? |
| --- | --- | --- |
| Google Play developer registration | $25 once | Yes, for the Play channel |
| Identity verification for a personal Play account (and the 12 testers for 14 days rule for new personal accounts) | $0, but takes about 2 to 3 weeks of calendar time | Yes; already in the R2 roadmap as the closed test weeks |
| A budget Android phone for testing (arm64, about $150 to $200) | Optional | Strongly recommended before the closed test; until then, borrowed phones or a cloud device lab |
| Domain name for the privacy policy | $0 with GitHub Pages (`<user>.github.io`) | No |
| Lawyer review (A6 flags) | $0 (pro-bono clinic or open-source legal help) to a few hundred dollars | Recommended |

## 2. Monthly cost by scale

Assumptions: 351 MB voice pack; 15% of monthly active devices download it in a given month (new installs plus re-installs and new phones); everything else is on-device. Download volumes match the A2 scalability table.

| Item | 1k MAU | 10k MAU | 100k MAU | Who pays |
| --- | --- | --- | --- | --- |
| Speech generation (compute) | $0 | $0 | $0 | The user's phone |
| Voice pack downloads, foss flavor (GitHub releases, then Hugging Face) | about 53 GB, $0 | about 530 GB, $0 | about 5.3 TB, $0 | Free public hosting \[A\] |
| Voice pack downloads, play flavor (Play Asset Delivery) | $0 | $0 | $0 | Google Play |
| CI (GitHub Actions, public repo) | $0 | $0 | $0 | Free for public repositories \[A\] |
| Device tests in a cloud lab (Firebase Test Lab free quota) | $0 | $0 | $0 | Daily free quota on the no-cost plan \[A\] |
| F-Droid builds and hosting | $0 | $0 | $0 | F-Droid |
| Privacy policy and website (GitHub Pages) | $0 | $0 | $0 | GitHub |
| Servers, databases, analytics | none | none | none | Not used |
| **Total** | **$0** | **$0** | **$0** |  |

At 100k MAU the 5.3 TB a month of foss downloads is the one figure that could hit a fair-use limit. Two things keep it low in practice: most users at that scale come through Play (Play Asset Delivery carries them), and the foss mirrors are only for GitHub and F-Droid installs.

## 3. Plan B if a free host stops being free

| Trigger | Response | Cost |
| --- | --- | --- |
| GitHub rate-limits or asks us to move the release asset | Make Hugging Face the first mirror; it is built for model files | $0 |
| Both hosts throttle | Add a third mirror (for example a free object-storage tier or a community mirror); this needs an app update because the mirror list is pinned in the APK | $0 to low |
| Cloud test lab quota too small | Spread device runs across days, or buy one budget phone | One-time phone cost |

No plan B involves charging users. Donations, if any arrive, go first to a test phone and the Play fee.

## 4. Worst-case abuse and caps

There is no backend to attack, so abuse cannot run up a bill. What remains is someone hurting the free hosts or other users.

| Abuse | Effect | Cap or control |
| --- | --- | --- |
| A script downloads the voice pack in a loop from our GitHub release | GitHub may throttle the asset; real users fall back to Hugging Face | Nothing to pay; mirrors fall back (A4 §2). Watch the release download counter monthly. |
| A bug in the app re-downloads the pack on every start | Many TB of wasted traffic; users' data plans | Download only when the hash is missing; at most 3 tries per mirror, then stop; Wi-Fi only by default. B2 test: start the app 50 times, count downloads = 1. |
| A user's phone fills with cached audio | Their storage, not our money | 300 MB LRU cap on the segment cache; pins released on book removal. |
| Spam issues or fake diagnostics on GitHub | Maintainer time | Issue templates, GitHub's spam tools, label and close. |
| Someone repackages the app with ads | Users harmed, reputation | Publish the signing certificate fingerprint (A5 T-11); GPL lets us demand source. |

## 5. The real cost: time

The build estimate from D5 is about 240 hours over about 12 weeks part-time, then about 2 to 4 hours a week for issues, Android version updates and store policy changes. That time, not money, is the constraint the roadmap protects.
