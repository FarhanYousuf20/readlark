# Readlark 0.9.0 on Google Play: release guide

This covers the first upload: version 0.9.0, a testing build. 1.0.0 is the public launch.

Decisions (owner, 14 Dec 2026):
- Personal developer account created before November 2023, so no 14-day closed test is required.
- Play App Signing uses the owner's own key, so GitHub APKs and Play share one app signing key.
- The privacy policy contact is GitHub only.

Everything in this guide is done by the owner. Keys and passwords never go into the repository, a chat or CI.

## 1. Before you start

- [ ] The privacy policy is live at **https://farhanyousuf20.github.io/readlark/privacy/**
  - Turn on GitHub Pages: repository **Settings → Pages → Source: Deploy from a branch → Branch `main`, folder `/docs` → Save**.
  - Wait about a minute, then open the link.
  - The page is built from `docs/store/PRIVACY_POLICY.md` by `python3 scripts/make-privacy-page.py`. Run that script again whenever the policy changes.
- [ ] The voice models are in one folder on your Mac (now `spike/models/`): `kokoro_int8_gpu_fp16.litertlm` and `phonon_int8.litertlm`.

## 2. Create your two keys (once, on your Mac)

| Key | File | What it signs |
|---|---|---|
| **App signing key** | `readlark-app` | The app itself: GitHub APKs, and Google re-signs Play downloads with it |
| **Upload key** | `readlark-upload` | Only the bundle you upload to Play. If it is ever lost, Google can reset it |

Create each key with Android Studio (**Build → Generate Signed Bundle/APK → Create new…**) or with the JDK's key tool:
- RSA, 4096 bits, validity 10,000 days;
- one strong password per key;
- for "first and last name", use a public name such as `Readlark`.

Store both files and their passwords:
1. in your password manager;
2. as one offline backup, for example an encrypted USB stick.

Losing the **app signing key** means you can never update the GitHub APKs again. Never commit either file: the pre-commit hook blocks them anyway.

## 3. Create the app in Play Console

1. **Create app:**
   - Name: **Readlark: PDF Read Aloud**
   - Default language: English (United States)
   - App, not game
   - Free
   - Accept the declarations
2. **Test and release → App integrity → App signing:**
   - Choose **Use a different key**, then **Export and upload a key from Java keystore**.
   - Follow Play's steps: download its PEPK tool and encryption key, run the tool on your **app signing key**, then upload the zip it makes.
   - Then upload your **upload key's certificate** (Play shows how to export it).

## 4. Build and sign the bundle

From the project folder:

```bash
git tag v0.9.0                                   # the build is made from this tag
scripts/build-release.sh spike/models            # makes dist/0.9.0/ (unsigned files + SHA256SUMS)
READLARK_KEYSTORE=<app key file> READLARK_KEY_ALIAS=<alias> \
READLARK_UPLOAD_KEYSTORE=<upload key file> READLARK_UPLOAD_KEY_ALIAS=<alias> \
scripts/sign-release.sh dist/0.9.0               # asks for the passwords; signs APKs and the bundle
```

You upload `dist/0.9.0/readlark-0.9.0-play.aab`. Its version code is 9009.

The APKs in the same folder are for a GitHub Release, if you publish one. They are signed with the app signing key.

## 5. Store listing (Grow users → Store presence → Main store listing)

| Field | Value |
|---|---|
| App name | Readlark: PDF Read Aloud |
| Short description | `fastlane/metadata/android/en-US/short_description.txt` |
| Full description | `fastlane/metadata/android/en-US/full_description.txt` |
| App icon (512 × 512) | `fastlane/metadata/android/en-US/images/icon.png` |
| Feature graphic (1024 × 500) | `fastlane/metadata/android/en-US/images/featureGraphic.png` |
| Phone screenshots (1080 × 1920) | `fastlane/metadata/android/en-US/images/phoneScreenshots/1_en-US.png` to `5_en-US.png` |
| Category | Books & Reference |
| Tags | Books, Education, Productivity |
| Email | Your developer contact email (Play requires one) |
| Website | https://github.com/FarhanYousuf20/readlark |
| Privacy policy | https://farhanyousuf20.github.io/readlark/privacy/ |

## 6. App content (Policy and programs → App content)

| Section | Answer |
|---|---|
| Privacy policy | https://farhanyousuf20.github.io/readlark/privacy/ |
| Ads | **No**, the app contains no ads |
| App access | **All functionality is available without special access** (no login) |
| Content rating | See below |
| Target audience | **13–15, 16–17 and 18+**; not under 13 (the policy says the app is not directed at children) |
| Data safety | See below |
| Advertising ID | **No**, the app does not use it |
| Government apps | No |
| Financial features | No |
| Health | No |
| News app | No |

**Content rating (IARC questionnaire)**
- Category: **Reference, News, or Educational**.
- Violence, fear, sexuality, language, controlled substances, gambling, crude humour: **No** to all.
- Do users interact or exchange content? **No**. Users read their own files; nothing is shared between users.
- Does the app share the user's location? **No**.
- Digital purchases: **No**.
- Expected result: everyone, or the lowest rating.

**Data safety**
- Does your app collect or share any of the required user data types? **No.**
  - Diagnostics are shared only when the user sends them through Android's share sheet to an app they choose. Play counts that as user-initiated sharing, not collection.
  - Voice downloads send no user data.
- Is all user data encrypted in transit? Not applicable when no data is collected.
- Do you provide a way for users to request deletion? Not applicable when no data is collected. Uninstalling removes everything.
- Result: **"No data collected · No data shared"**.

**Foreground service permissions** (Play asks you to declare each type)
- **Media playback** (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`):
  - "Reads the user's document aloud while the screen is off or the app is in the background. Playback starts only when the user presses Play."
  - User impact if denied: reading stops when the screen turns off.
- **Data sync** (`FOREGROUND_SERVICE_DATA_SYNC`), added by Google Play's asset-pack library:
  - "Downloads a voice pack the user chose (Play Asset Delivery), so the download finishes if the user leaves the app."
  - If Play asks for a video, record the voice download: Voices → Download.

## 7. Release

- Track:
  - **Internal testing** first: up to 100 testers by email, available within minutes. Check it installs and reads.
  - Then **Production** (or closed/open testing if you want more testers first).
- Upload `readlark-0.9.0-play.aab`.
- Release name: `0.9.0`.
- Release notes (en-US):

  > First test release of Readlark: listen to PDFs and pasted text with a natural voice that runs entirely on your phone. Highlights each sentence, keeps reading with the screen off, and picks up where you stopped. No ads, no account, no tracking.

- Production rollout: start at 20 %, as L2 plans, and watch the Android vitals.

## 8. After the upload

- [ ] Install from the internal testing link on your phone:
  - first run;
  - open the sample;
  - choose the Natural voice; it downloads through Play this time;
  - listen for a minute.
- [ ] Check the store page preview: icon, screenshots and texts.
- [ ] Optional: publish the signed APKs from `dist/0.9.0/` as a GitHub Release `v0.9.0`, with `SHA256SUMS-signed`.
- [ ] Put the app signing certificate's SHA-256 fingerprint in the README (P0-04).
  - Play Console shows it under App integrity.
  - `sign-release.sh` prints it too.
