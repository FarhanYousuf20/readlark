# A6 Privacy and compliance

Short version: **the developer collects nothing.** Every piece of personal data stays on the phone. The only things that leave it are (a) the voice pack download request, which goes to GitHub, Hugging Face or Google Play, (b) Android's own backup, if the user has it switched on, and (c) a diagnostics file, only when the user chooses to share it. This tab is written for a solo developer, not a lawyer; the items marked **Lawyer** at the end should get a short paid or pro-bono review before launch. \[A\] = check against the current Play help pages when filling the real form.

## 1. Personal data map

| Data | Source | Where stored | Leaves the phone? | Kept for | Deleted by |
| --- | --- | --- | --- | --- | --- |
| PDF content (as text and audio) | User imports | extract.db, segment cache (`noBackupFilesDir`) | Never | Until the book is removed or the cache is evicted (LRU, 300 MB) | Remove book, Clear cache, uninstall |
| Book titles, file URIs, reading positions, bookmarks | User imports and listening | library.db | Only through Android backup, if on | Until removed | Remove book, uninstall, Google account backup settings |
| Settings (voice, speed, theme) | User | DataStore | Only through Android backup, if on | Until changed | Reset settings, uninstall |
| Voice pack | Download | `models/` | No (it came in, it doesn't go out) | Until removed | Settings > Voices > Remove |
| Diagnostics ring log (no text, titles or paths; hashes only) | App | Internal files, max 5 MB and 7 days | Only when the user taps Share diagnostics and picks a target | 7 days rolling | Automatic; Clear diagnostics; uninstall |
| IP address and user agent of the download request | Network | Seen by GitHub, Hugging Face or Google, not by us | Yes, to that host | Per the host's policy | Not under our control |
| Donation | User taps the optional link | Handled entirely by the donation platform in the browser | n/a to the app | Platform's policy | Platform |

No analytics SDK, no crash reporter, no ads SDK, no account, no advertising ID. MediaPipe's own usage logging (Google's `datatransport`, which would send usage stats and needs INTERNET) is excluded from the build (P5-01). INTERNET is held only because DownloadManager refuses the voice download without it (P5-02); the network security config trusts certificates only for the model mirrors, so no other HTTPS request can succeed, and allows no plain HTTP. The merged manifest must not contain the `AD_ID` permission (checked in CI).

## 2. Google Play Data safety answers (draft)

| Question | Answer | Why |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **No** | Nothing is sent to the developer or to third parties by the app. |
| Data transferred by Android backup | Not declared as collected | Play treats data the user backs up through Android's own backup as not collected by the developer \[A\]. |
| Voice pack download (play flavor) | Not declared | It is a Play Asset Delivery download; Play handles it. |
| Is all data encrypted in transit? | Answer only appears if data is collected; in the privacy policy we say the download uses HTTPS |  |
| Can users request deletion? | Not applicable (no collection); the privacy policy explains on-device deletion |  |
| Independent security review | No | Optional; not worth the cost for v1. |
| Target audience | 13 and older | Keeps the app out of the Families program and its extra rules; the content is whatever PDF the user opens. |
| Permissions to declare | `FOREGROUND_SERVICE` (Android requires it for any foreground service; L1 lists it), `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`. Not `POST_NOTIFICATIONS`: the media-session notification is exempt on Android 13+, and v1 asks for no runtime permission (security audit, 13 Dec 2026) | Each mapped to a feature in the privacy policy. No storage permission (the file picker is used). Also present, added by androidx.core: `<applicationId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, a signature-level permission the app defines and holds only itself, so its dynamically registered receivers (battery and battery saver, §12) stay private on Android 12 and older; no user sees it and it grants no access to anything (owner, 5 Dec 2026). The `play` flavor only also holds `FOREGROUND_SERVICE_DATA_SYNC`, added by Play Asset Delivery for its own pack-extraction service; it must be declared in Play Console's foreground service form (owner, 7 Dec 2026). |
| Foreground service declaration | Media playback, with a short video of read-aloud in the background | Required by Play for the `mediaPlayback` type \[A\]. |

## 3. Privacy policy outline

Hosted as a plain page in the GitHub repo (GitHub Pages) and linked from the store listing and the About screen. Plain English, about one screen long.

1. **Who we are:** a free, open-source app made by one developer; contact email or GitHub issues.
2. **What we collect:** nothing. No accounts, no analytics, no ads, no tracking.
3. **What stays on your phone:** the PDFs you open, the text and audio made from them, your library, positions and settings.
4. **What leaves your phone and when:** the voice pack download (who sees the request: GitHub, Hugging Face or Google Play); Android backup, if you have it on (library and settings only, never the book text or audio); diagnostics, only if you send them yourself, and what is in them.
5. **Permissions and why** each one is needed.
6. **Children:** not directed at children under 13.
7. **How to delete your data:** remove a book, clear the cache, remove the voice pack, uninstall; how to delete the backup copy in Google account settings.
8. **Donations:** handled by the donation platform; we receive only what it shares with recipients.
9. **Changes:** posted in the repo with a date; the app never changes what it collects without an app update and a new policy.
10. **Open source:** link to the code so anyone can check these claims.

## 4. Deletion

| User action | What is deleted | Test |
| --- | --- | --- |
| Remove book | Its library row, position, bookmarks, extracted pages and units, every segment for its docSha (pins released first), and the URI permission grant | B2: after removal, no file or row for that docSha remains |
| Clear listening cache | All unpinned segments; pinned ones are released if no book is playing | Cache size reads 0 MB after |
| Remove voice pack | Model folder, its capability rows, its segments; ladder falls back to the next voice | Engine list no longer shows it |
| Clear diagnostics | The ring log | Log file size is 0 |
| Uninstall | Everything the app wrote (internal storage) | Android behaviour |
| Backup copy | Not deletable by the app | Privacy policy explains Google account > backups |

## 5. Laws and policies that apply

| Rule | Applies? | What we do |
| --- | --- | --- |
| GDPR / UK GDPR | Barely: the developer processes no personal data. On-device processing by the user's own app is outside the developer's control as long as nothing is sent. | Keep it that way; the policy states it. If telemetry or crash reporting is ever added, this changes and needs a consent screen and a lawful basis. |
| CCPA / CPRA | No (no collection, no sale, under thresholds) | Nothing. |
| COPPA | No (not directed at children; 13+) | Target audience 13+. |
| Google Play Developer Program policies | Yes | Data safety form, foreground service declaration, accessibility of the listing, no misleading claims ("human-like" is fine, "best" is not). |
| F-Droid inclusion policy | Yes for that channel | No proprietary blobs in the foss build. The MediaPipe native library may be an issue (architecture §15); ask early. Anti-features to expect: "NonFreeNet" is unlikely because mirrors are open hosts \[A\]. |
| Accessibility (EU Accessibility Act) | Possibly, for e-book related services; a free app by a micro-enterprise is exempt in most member states \[A\] | Meet WCAG AA anyway (U5). |
| Copyright | Users read their own PDFs; the app does not distribute content | No audio export or sharing of generated audio in v1. Revisit if export is ever added. |
| Open-source licences | Yes | GPLv3-or-later app, Apache-2.0 TTS modules, licence screen listing every dependency and the voice model licence and attribution. |

## 6. Lawyer flags

1. **GPLv3 plus Google Play libraries** (Play Asset Delivery, Play Core) in the play flavor: the owner chose a section 7 additional permission (7 Dec 2026); its wording is in `LICENSE-EXCEPTION.md`. Have it checked before outside contributions are accepted.
2. **Voice model licences:** Kokoro weights are Apache-2.0, but confirm the voice data and any phonemizer dictionary (eSpeak NG is GPLv3) have no extra terms that affect redistribution through our GitHub mirror.
3. **Rehosting the model** on our own GitHub release: confirm redistribution is allowed and what attribution is needed.
4. **App name and trademark:** "Audio Reader" collides with existing apps; clear the new name before launch (L1).
5. **Donation link:** confirm whether accepting donations as an individual has tax or registration effects where the owner lives, and that the Play listing wording follows Play's payments policy (donations through an external link in a free app are allowed for some cases only \[A\]).
