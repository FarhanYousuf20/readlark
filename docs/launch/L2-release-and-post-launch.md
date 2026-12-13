# Audio Reader: L2 Release and post-launch plan

Dec 2, 2026

## 1. Summary

This plan takes Readlark (the store name chosen on 3 Dec 2026, see L1) from the closed test to a full release, then through the first 90 days. It is written for one developer with no ad budget and no telemetry, so every signal comes from Play Console, GitHub, reviews, diagnostics users choose to share, and talking to people.

**The app is free forever** (decided 2 Dec 2026). The playbook's paywall experiments and refund metrics do not apply. In their place: the store listing, the first-listen experience, and the natural-voice offer.

**What success looks like at day 90** (from R1 and R4)

| Goal | Target | Source |
| --- | --- | --- |
| North Star: monthly active devices on Play | Rising every week from week 3 | Play Console statistics |
| Installs, all channels | 5,000 | Play Console, GitHub release downloads |
| GitHub stars | 500 | GitHub |
| Store listing visitor to installer conversion | 30% or more \[A\] | Play Console acquisition |
| 30-day installer retention | 25% or more \[A\] | Play Console |
| Rating | 4.5 or more with 50 or more ratings | Play Console |
| User-perceived crash rate | Under 1.09% (Play's bad-behaviour line); our own limit is 0.5% | Android vitals |
| User-perceived ANR rate | Under 0.47% (Play's line); our own limit is 0.25% | Android vitals |
| Reviews saying it "stops" or "lost my place" | 0 per week | Play reviews |
| Running cost | $0 per month | Bills |
| Inbound job or freelance contacts | 3 or more | Your inbox |

## 2. Release path

Each stage has an entry rule, a minimum time, and an exit rule. Never skip a stage to hit a date.

| Stage | Who | Entry rule | Minimum time | Exit rule |
| --- | --- | --- | --- | --- |
| Internal testing | You, on cloud lab phones and any borrowed phone | Phase 5 gate passed | Until the B2 automated gates are green | Pre-launch report clean; B2 manual checklist done once |
| Closed testing | 15 recruited testers (12 must stay) | Internal exit | 14 days, required for new personal accounts | 12+ testers opted in for 14 days; no open P0 bug; 2+ fix updates shipped; production access granted |
| Open testing (optional) | Anyone who joins from the listing | Production access granted | 7 days | Skip if the closed test went well. Use it if the closed test found playback stops on any phone model, to widen the device spread before production |
| Production 5% | Random 5% of new installs and updates | Closed or open exit | 2 days, and at least 100 installs \[A\] | No stop rule hit (section 3) |
| Production 20% |  | 5% exit | 3 days | No stop rule hit |
| Production 50% |  | 20% exit | 3 days | No stop rule hit. Publish the GitHub release now, and tag for F-Droid |
| Production 100% | Everyone | 50% exit |  | Announce (section 7) |

**Why GitHub and F-Droid wait for 50%.** Play can halt a rollout; a GitHub download or an F-Droid build cannot be recalled. Ship them once Play has shown the build is safe on a few hundred phones. F-Droid builds from the tag on its own schedule, often days later.

**Every later update** follows the same path with shorter times: internal, then production 20% for 2 days, 50% for 2 days, 100%. Any update that touches playback, the scheduler, storage or migrations goes back to the full path, including 5%.

**Release day checklist**: B2 §11 manual checklist done; release notes written in plain words (what changed for the listener); L1 §11 pre-submission checklist done for the first release; the rollout percentage and date logged in the release issue.

## 3. Stop rules

If any rule below fires during a staged rollout, **halt the rollout in Play Console first, then investigate**. Halting is free and reversible; pushing on is not. At small stages Android vitals may show too few sessions to be meaningful, so the absolute-count rules matter most early on.

| Signal | Halt when | Source | Then |
| --- | --- | --- | --- |
| User-perceived crash rate | Over 0.5% for the new version, or any new crash cluster affecting 3 or more users | Android vitals, crashes | Fix, release to internal, restart at the stage that failed |
| User-perceived ANR rate | Over 0.25%, or any ANR in `PlaybackService` | Android vitals, ANRs | Same |
| Playback stops or lost place | 2 or more independent reports (reviews, issues, email) of audio stopping by itself or resuming at the wrong place | Reviews, GitHub issues | Ask for shared diagnostics; reproduce on that phone model in the cloud lab; this breaks the app's core promise (G1, G3) |
| Low ratings | 3 or more 1 to 2 star reviews for the new version in one stage | Play reviews | Read them all; halt if they share a cause |
| Voice download failures | 3 or more reports of a voice that will not download or verify | Issues, reviews | Check both mirrors and the asset pack; the phone voice keeps the app usable, so halt only if it also breaks playback |
| Data or privacy problem | Any report that book data appeared somewhere it should not | Any | Halt, fix, and explain openly in the release notes |
| Cost | Any bill above $0 (for example bandwidth on a mirror) | Bills, GitHub | Not a rollout stop; move downloads to the other mirror and Play asset packs |
| Refunds | Not applicable: nothing is sold |  |  |

**Rollback.** Play cannot roll a user back to an older version. The fix is always a new version with a higher version code. Keep the previous release's tag ready to rebuild with a bumped code if the fix will take more than a day.

**Play's own lines.** Above 1.09% crashes or 0.47% ANRs (user-perceived, across all versions), Play may lower the app's visibility and show a warning on the listing. Our halt lines sit at about half of those, so we act long before Play does.

## 4. First 30 days: what to watch

**Daily, 10 minutes, every morning**

- Android vitals: crash and ANR rate for the newest version; any new cluster.
- New Play reviews: read every one; reply within 48 hours (section 5); tag them (stops, lost place, voice, PDF text, speed, request).
- New GitHub issues: label and answer within 48 hours; ask for shared diagnostics on any playback problem.
- Rollout stage: is a stop rule close? Is it time to move to the next stage?

**Weekly, Mondays, 15 minutes (the R4 dashboard)**

| Metric | Where | Week 1 | Week 2 | Week 3 | Week 4 |
| --- | --- | --- | --- | --- | --- |
| Monthly active devices | Play statistics |  |  |  |  |
| New installs: Play, GitHub, F-Droid \[A: F-Droid publishes no per-app counts\] | Play, GitHub API |  |  |  |  |
| Listing visitors to installers | Play acquisition |  |  |  |  |
| Uninstalls | Play statistics |  |  |  |  |
| Rating and count | Play |  |  |  |  |
| Crash and ANR rate | Android vitals |  |  |  |  |
| Review tags: stops, lost place, voice, PDF text, requests | Your tag sheet |  |  |  |  |
| GitHub stars, open issues | GitHub |  |  |  |  |
| Latest soak result for the current release | Cloud lab |  |  |  |  |

**Every two weeks:** one short call with a listener (section 5), and a short public update (release notes or a GitHub discussion post) on what was fixed.

**Do not** add analytics to answer a question faster. If a question cannot be answered from these sources, ask users.

## 5. Feedback and review replies

**Ways to hear from users (no telemetry)**

| Channel | How | Rule |
| --- | --- | --- |
| In-app | Settings > Diagnostics > "Share diagnostics" (F10): the share text carries a pre-filled GitHub issue link, and the user sees the file before sending. About links to the source code and issues | Never prompt during listening. Never ask for a rating inside the app in the first 30 days |
| Play reviews | Read daily, reply within 48 hours | Replies are public; write for the next reader too |
| GitHub issues and discussions | Issue templates: bug (phone model, Android version, voice, what happened), feature request | Close with a link to the release that fixed it |
| Interviews | Five 15-minute calls in weeks 2 and 4, from closed testers and users who wrote in | Ask: when did you last listen, what did you listen to, what made you stop, what almost made you uninstall |
| Sharing diagnostics | User-initiated only (F10) | Delete received logs when the issue closes (privacy policy) |

**Review reply templates** (edit each one to the review; never paste blindly)

- **Playback stopped:** "Thank you, and sorry: audio stopping by itself is the one thing this app must never do. Could you open the app, go to Settings > Diagnostics > Share, and send it to \[email\] or attach it to a GitHub issue? It contains no book titles or text. Some phones also stop background apps to save battery; \[dontkillmyapp.com link\] shows how to exempt the app on your model."
- **Lost my place:** "Sorry about that. Which phone and Android version do you use, and did the app close or restart before it happened? Shared diagnostics (Settings > Diagnostics) would help us find it quickly."
- **Voice sounds robotic:** "You are hearing your phone's built-in voice. If your phone supports it, Settings > Voices offers a natural voice as a one-time download that then works offline."
- **Feature request (EPUB, other languages, web pages):** "Thanks for asking. It's on the list: \[link to the GitHub issue\]. Add a thumbs-up there so we can see how many people want it."
- **Praise:** "Thank you! If you have a minute, the code is on GitHub, and a star there helps other people find the app."

Never argue, never blame the user's phone without offering a fix, and never promise a date.

## 6. First experiments

The playbook suggests onboarding, paywall and notification experiments. Here: **no paywall** (free forever), **no marketing notifications** (the tone rules forbid nags), and **no in-app A/B framework** (no telemetry). So experiments run where measurement already exists: Play's store listing experiments, closed-test cohorts, and moderated sessions.

| # | Experiment | Method | Success threshold | When |
| --- | --- | --- | --- | --- |
| X1 | First screenshot: "Your PDFs, read aloud" on the Reader vs "Keeps reading with the screen off" on the lock screen | Play store listing experiment, 50/50, default listing only | Winner lifts first-time installers by 10% or more at Play's 90% confidence; otherwise keep the current one | From day 7, once there is steady listing traffic \[A: needs a few hundred visitors a week\] |
| X2 | Short description: "natural voice, offline, free" vs "never loses your place" | Store listing experiment | Same as X1 | After X1 ends |
| X3 | Icon: lark mark vs page-and-waveform mark | Store listing experiment | Same as X1 | After X2 |
| X4 | First listen: "Try the sample" as the main button vs "Add a PDF" as the main button on the empty Library | 5 moderated sessions per variant with people who have not seen the app (cloud lab phone streamed, or a borrowed phone) | 5 of 5 hear audio within 3 taps and 60 s without help; pick the variant with the shorter median time | Weeks 2 to 3 |
| X5 | Natural-voice offer timing: after 60 s of listening (current, F11) vs at the end of the first session | Two closed-test groups on separate tracks, 10+ testers each; ask each tester at day 7 | 60% or more of a group downloaded the voice and none called the offer annoying | Next closed-test round, after launch |
| X6 | Release notes style: plain list vs one short story of the fix | GitHub release page reactions and Play review mentions | Directional only; keep whichever draws more replies | Ongoing |

**Rules for every experiment:** one change at a time, decided threshold before starting, minimum 7 days for listing experiments, write the result in the decision log even when nothing wins.

## 7. Growth with no ad budget

The two strongest assets are rare in this category: **open source** and **no ads, no account, no tracking**. Every channel below leans on them. Budget: about 3 hours a week after launch.

**Store search (ASO)**

- Title and short description from L1 carry the main phrases ("PDF read aloud", "natural voice", "offline").
- Reply to every review; recent, answered reviews help conversion.
- Ship a meaningful update every 2 to 4 weeks with clear release notes; ask happy users (only ones who wrote in) for a rating.
- Re-check the listing at day 30 and day 90 with Play's search terms report \[A: in Play Console acquisition reports\].

**Content (also builds the portfolio, goal G6)**

| Piece | Where | When |
| --- | --- | --- |
| "How I made on-device text-to-speech never stutter on Android" (placeholder playlist, invariants) | dev.to, Medium, LinkedIn; submit to Android Weekly and Kotlin Weekly | Launch week |
| 60-second screen-off demo video | YouTube Shorts, linked from the README and listing | Launch week |
| "Reading PDFs aloud without sending them to a server" (privacy angle) | Personal blog, r/privacy-adjacent forums where self-promotion is allowed | Week 3 |
| Technical write-up of the text cleanup golden tests | dev.to | Week 6 |
| The Apache-2.0 TTS module as a reusable library with its own README | GitHub, Maven Central later | Week 8 |

**Community** (read each forum's self-promotion rules first; post once, answer every comment)

- Show HN on Hacker News ("Show HN: an offline, open-source PDF reader that reads aloud").
- Reddit: r/androidapps, r/fossdroid, r/audiobooks; r/dyslexia and r/Blind only if their rules allow, framed as asking for accessibility feedback.
- F-Droid forum and the IzzyOnDroid repository as a faster early channel.
- Lists: awesome-android-apps, privacy-focused app lists, "open-source alternatives to Speechify" pages.
- XDA Developers forum thread for bug reports from enthusiasts.

**Referral without incentives**

- "Tell a friend" in About could open the share sheet with the store link. No rewards, no tracking codes \[A: not in B1 F10; add it there first, in v1.1 at the earliest\].
- The finished-book screen (PL2) can offer "Enjoyed listening? Share the app" once per book, never during playback \[A: needs a B1 change to F03; leave out if it feels pushy\].
- GitHub README with a demo GIF, the privacy promise in one line, and download badges for all three channels.

## 8. 90-day review template

Copy this section into a new doc on day 90. Fill the numbers first, then decide. Every decision goes into the decision log.

**Numbers**

| R4 metric | Target | Day 30 | Day 60 | Day 90 | Trend |
| --- | --- | --- | --- | --- | --- |
| Monthly active devices (North Star) | Rising weekly |  |  |  |  |
| Installs, all channels | 5,000 |  |  |  |  |
| Listing visitors to installers | 30% |  |  |  |  |
| 30-day installer retention | 25% |  |  |  |  |
| Rating (count) | 4.5 (50+) |  |  |  |  |
| GitHub stars | 500 |  |  |  |  |
| Crash rate / ANR rate | under 0.5% / 0.25% |  |  |  |  |
| Reviews about stops or lost place, per week | 0 |  |  |  |  |
| Inbound job or freelance contacts | 3 |  |  |  |  |
| Running cost per month | $0 |  |  |  |  |

**What users asked for** (count of issues, reviews and interview mentions): EPUB \_\_\_, other languages \_\_\_, web articles \_\_\_, more voices \_\_\_, word highlighting \_\_\_, chapters \_\_\_, other \_\_\_.

**Decide: keep, kill or double down**

| If | Then |
| --- | --- |
| Retention is at or above 25% and stop reports are 0 | **Double down:** the core works. Spend the next 90 days on the top requested feature (likely EPUB) and on growth content |
| Retention is under 15%, or stop reports continue | **Fix the core first:** no new features until a 4-week stretch with no stop or lost-place reports. Run more soaks on the phone models in the reports |
| Conversion is under 20% | Run X1 to X3 again with bolder variants; rewrite the first three screenshots |
| The natural voice is downloaded by under 30% of active users | Revisit the offer timing (X5) and the size; consider a smaller voice as the default download |
| Stars are over 500 but installs are under 2,000 | The developer audience likes it; listeners have not found it. Shift effort from dev posts to listener communities and ASO |
| A feature is used by almost nobody (from interviews and issues) | **Kill or hide it** in the next release; less to maintain |
| Costs rise above $0 | Move model downloads fully to Play asset packs and the GitHub mirror |

**Questions to answer in writing**

1. What is the single biggest reason people stop using the app?
2. Which channel brought the most installs per hour of effort?
3. Is the app meeting the portfolio goal (contacts, stars, interviews mentioning it)?
4. What will the next 90 days focus on, and what will they deliberately not do?
