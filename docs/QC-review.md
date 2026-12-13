# Audio Reader QC1–QC4 Quality review

Dec 2, 2026

## 1. Summary

This is the last step of the playbook. It checked every document from D1 to L2 against the Project Context, the architecture and each other, fixed what disagreed, and attacked the plan as a competitor and as a malicious user. Readers: the owner, and any Claude Code session that starts from the starter pack.

**Result.** 9 cross-document conflicts were found and fixed in place (section 2). L1 passed its review; L2 had 2 features that B1 does not specify, now fixed (section 3). The last open decision, the store name, was settled on 3 Dec 2026: Readlark (section 4). The red team found 5 market threats and 8 abuse threats; all 13 already have a defence in the plan or got one here (sections 5 and 6). The top market threat is Google Reading mode getting better at background playback; the top abuse threat is repackaged copies of the app on other sites.

**Where the fixes live.** The live docs are updated, the decision log has 12 new rows, and the starter pack zip at `/mnt/project-files/audio-reader-starter/audio-reader-starter.zip` was rebuilt with the fixes plus the L1, L2 and privacy policy files.

## 2. QC3 consistency sweep

Each row is one conflict, the rule that settled it (precedence from `CLAUDE.md`: architecture, then B1, then PRD, then design, then stories), and every place changed. All changes are minimal edits; nothing else in those documents moved.

| # | Conflict | Settled by | Changed |
| --- | --- | --- | --- |
| 1 | RAM needed for natural voices: F05 said 2 GB, F11 said 4 GB in one place and 3 GB in another, the design said 4 GB | ARCHITECTURE §11.2 (3 GB \[A\]) | B1 F11 offer-timing rule; F11-AT05 now uses a 2 GB emulator; U3 and U4 canvases; handoff VO1-unsupported image, spec and HTML; handoff zip; starter specs; B2 gap list |
| 2 | B2 mapped an old F03-AT10 text ("Settings shows the banner") that predates the Android 13 media-notification exemption | B1 current text | B2 section 12 row; starter TEST\_STRATEGY.md |
| 3 | No acceptance test for folding, unfolding or rotating during playback | B1 shared rules (rotation and resize) | New F07-AT11 in B1; B2 map row (Emulator E-fold) and UF11 fold step; starter F07 spec |
| 4 | B2 counts still said 95 acceptance tests and 37 UI tests | Follows from #3 | B2 sections 1 and 12 now say 96 and 38 |
| 5 | B2 F10-AT03 wording differed from B1 | B1 | B2 row now matches B1 word for word |
| 6 | Decision log said "Dark theme in v1, light theme default"; PRD, B1 and design follow the system | PRD FR-SET-01, B1 F09 | Old row marked superseded; new row added |
| 7 | Decision log said "Two processes"; the architecture ships one process in v1 and `:synth` in v1.1 | ARCHITECTURE §3 | Old row marked superseded; new row added |
| 8 | Tide direction canvas and design system said "Try a sample"; B1 and U3 say "Try the sample" | B1 copy | Tide canvas (version 5), design-system button preview, project-file sources |
| 9 | B2 internal slips: 300 ms debounce, 360 x 800 design size, 52 screen folders, two invariants without a named test | B1 (600 ms), U5 handoff (360 x 760), B3 plan (50 folders), ARCHITECTURE §18 | B2 fixed in place before this pass |

**Decision log.** 12 rows added to the Project Context for decisions that were made during Phases 4 to 6 but never logged: store name pending, starter pack as the hand-off, documents only, cloud test lab, the 3 GB gate, F07-AT11, theme follows the system, no runtime permissions (ON3 retired), next and previous behaviour, the backups switch, the danger tokens, and one process in v1.

**Left as is, on purpose.** The Tide 5-screen direction canvas still shows its first-draft dark highlight and speed-sheet ticks. It is the record of the theme choice, not a build reference; the U4 canvas and the handoff pack are what Claude Code builds from, and both are correct.

## 3. QC1 critical review of L1 and L2

Every feature claim in the store copy, screenshots plan and release plan was traced to a B1 spec line. Store rules were checked against Google's pages on 2 Dec 2026 when L1 was written (L1 section 12).

| Severity | Finding | Fix |
| --- | --- | --- |
| Contradiction | L2 said About has a "Send feedback" button that opens a GitHub issue form. B1 F10 has no such button; feedback goes through "Share diagnostics", whose text already carries a pre-filled GitHub issue link | L2 now points to Share diagnostics and the About links |
| Contradiction | L2 said "Tell a friend" in About opens the share sheet. Not in B1 F10 | Marked \[A\]: add to B1 first, v1.1 at the earliest |
| Checked, fine | Listing claims: screen-off playback, exact-sentence resume, page and text highlighting, header and footer removal, 0.5x to 3x with honest live labels, sleep timer to the end of a sentence or chapter, ±30 s on headset and car, theme follows the phone, Wi-Fi-only voice download by default, scanned-PDF detection, remove deletes audio | Each matches B1 (F01 to F11) |
| Checked, fine | Data safety "no data collected or shared", permissions table, privacy policy | Match A6, the manifest rules and invariant I9 |
| Checked, fine | Screenshot 8 shows "Hide title on lock screen" | Exists in B1 F03 (F03-AT09) |
| Watch | Store dates (target API, 16 KB pages, developer verification) move every year | P6-06 re-reads the three Google pages before submission |
| Over-engineering check | L2 dashboards and experiments | Kept small: one weekly 15-minute table, six experiments, all using Play Console or GitHub data; no analytics SDK |

## 4. QC2 gate check

This project produces documents only, so gates that need a running app stay open until the build reaches them. The documents for every phase are complete.

| Phase gate (from the playbook) | Status | What is still needed |
| --- | --- | --- |
| 1 Go decision with clear risks | Passed: "go, spike week first" | Nothing |
| 2 Scope frozen for v1 | Draft by decision | The 6-day phone spike (P0-11, in the cloud test lab) and the 20-person EPUB survey. Then freeze R2 |
| 3 Every P0 feature has a technical home | Passed | Nothing |
| 4 Every screen and state designed | Passed: 47 screens light and dark, 56 handoff folders | Nothing |
| 5 Starter pack builds task 1.1 | Pack ready; build not run here | Unzip into a repository and run P1-01, the project skeleton; it is done when `./gradlew build` passes on a clean clone |
| 6 Ready for closed testing | Kit and plan ready | The app itself (Phases 1 to 5 of the implementation plan), 15 testers recruited, and the Readlark trademark search |

**Expensive to change later.** Three choices get costly once the build starts. All three are now settled:

- **Store name and package name.** The package name can never change on Play. Decided on 3 Dec 2026: Readlark (L1 section 6). The hand trademark search and the package name are still due at P0-08.
- **Licence.** GPLv3 for the app and Apache-2.0 for the TTS modules is the default in force. Relicensing after outside contributions needs every contributor's consent. No change proposed.
- **Signing key.** One key for Play upload, GitHub and F-Droid (ADR 14). Losing it means a new app listing. P0-04 keeps it in two places.

## 5. QC4 red team: how a competitor beats us

Written as the competitor. Ranked by likelihood times damage to the day-90 goals in L2 (installs, retention, rating). Competitor facts are from D2 and D3 (Play listings read 2 Dec 2026).

| Rank | Attack | Why it would work | Our one defence |
| --- | --- | --- | --- |
| 1 | **Google fixes Reading mode.** Google's free reader (1M+ installs, 3.2 stars) already reads any screen aloud on-device. If Google fixes its background stops and adds a better voice, it wins by default on every Pixel | Free, preinstalled reach, same privacy story | Own what a screen reader cannot do: the real PDF page with the sentence highlighted, exact-sentence resume across restarts, a library, a sleep timer to the chapter end. Lead the listing with these (L1 screenshots 1 to 3), and re-check Reading mode's features at day 30 and 90 \[A\] |
| 2 | **@Voice Aloud Reader adds a neural voice.** 10M+ installs, 4.4 stars, years of features; its weakness is robotic system voices and ads. Kokoro is Apache-2.0, so they can ship the same voice | Huge installed base switches without reinstalling | Be the reliable one: zero "stopped" or "lost my place" reviews (L2 stop rules), no ads ever, a modern Tide UI. Reply to every review in 48 hours |
| 3 | **Speechify or ElevenReader push a free offline tier.** Their cloud voices sound better than any on-device model | Brand, marketing budget, cross-platform sync | Do not compete on voice quality. Compete on "no account, no upload, no limit, free forever", which a subscription business cannot match without hurting its own revenue |
| 4 | **An ad-stuffed fork on Play.** GPLv3 lets anyone copy the code; a fork with ads and our screenshots could outrank us | Costs them a weekend | Register the trademark for the chosen name (P0-08), publish the signing fingerprint, report impersonation through Play's policy form. GPLv3 also forces them to publish their changes |
| 5 | **A rival copies the never-stops design.** The architecture and invariants are public | Our edge is execution, not secrets | Ship first, stay reliable, and turn the openness into reputation: the dev.to write-up, the reusable Apache-2.0 TTS module and GitHub stars (L2 section 7) |

## 6. QC4 red team: how a malicious user abuses it

The playbook asks about free limits, trials and costs. The app has none of them: no trial to reset, no account to farm, no paid API, no server bill. So the usual abuse has nothing to attack, and the running cost stays $0. What remains is abuse of the phone, the downloads and the app's reputation. Ranked by likelihood times damage; each maps to the A5 threat model and an attack test.

| Rank | Abuse | Damage | Our one defence |
| --- | --- | --- | --- |
| 1 | **Repackaged copies with malware** on APK sites, using our name and icon | Users blame us; reviews and trust drop | Publish the signing certificate fingerprint in the README and on every release (P0-04, A5 AT-10); register the package and key for Android developer verification when it opens globally in 2027 (L1 section 5) |
| 2 | **A crafted PDF** that exploits a parser bug | Crash or code running in our process | Sandboxed PDF loader, PdfBox fallback in its own `:pdf` process with a memory cap, 2 s page budget, 1-hour fuzz run in CI (A5 T-01, AT-01) |
| 3 | **A tampered voice model** from a hijacked mirror | Bad audio or a crash on many phones at once | SHA-256 of every model pinned in the app's bundled manifest; only the two pinned hosts allowed; a mismatch deletes the file and tries the next mirror (AT-03) |
| 4 | **Diagnostics posted in a public GitHub issue** reveal what someone reads | Privacy harm, the one promise we cannot break | The log stores hashes only, never titles, file names, paths or text, and the user sees the file before sending (A5 T-07, AT-05, ARCHITECTURE §16) |
| 5 | **Mass scripted downloads** get a mirror to rate-limit us | New users cannot get the natural voice | Two mirrors plus the Play asset pack; resumable downloads with backoff; the phone voice keeps the app fully usable meanwhile (L2 stop rules) |
| 6 | **Huge files or a zip bomb** renamed to .pdf | Storage filled, app hangs | Limits of 500 MB and 20,000 pages, and a 200 MB free-space floor (F01, AT-02) |
| 7 | **Another app on the phone** sends media commands or intents | Opening files or changing settings without the user | Only the launcher, share target and media service are exported; media commands cannot open files or change settings (AT-04, AT-08) |
| 8 | **Review bombing** by a rival or an angry fork author | Rating below 4.5, lower store ranking | Report policy-violating reviews in Play Console; reply publicly and calmly; L2 stop rules act only on reviews that share a real cause |

## 7. Open questions

1. **Store name.** Readlark was chosen on 3 Dec 2026. Still to do before P0-08: a hand trademark search (USPTO, EUIPO, WIPO) and the package name.
2. **Spike results.** The 3 GB RAM gate, the 2 s fade, the 500 MB import limit and every other \[A\] number wait for the 6-day spike in the cloud test lab (P0-11).
3. **Reading mode check.** Re-read Google Reading mode's listing and changelog at day 30 and day 90; it is the biggest market threat (section 5).
