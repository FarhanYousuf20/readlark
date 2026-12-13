# Readlark privacy policy

Effective date: 14 December 2026. Applies to Readlark for Android from Google Play and GitHub.

**In short: Readlark does not collect, store on any server, or share any personal data. Everything stays on your phone.**

## What the app keeps, and where

Readlark keeps the following only on your phone, in the app's private storage:

- Copies of the PDFs you open and the text you paste, so they still open if the original moves.
- Your library: book titles, reading positions and when you last opened each book.
- Generated audio for the parts of a book you listen to (a cache of up to 300 MB, cleared automatically).
- Your settings, such as theme, speed and sleep timer.
- A diagnostics log of technical events (for example "playback paused for 2 seconds"). It never contains book titles, file names or text. It keeps at most 5 MB and deletes entries older than 7 days.
- Voice files you choose to download.

We (the developer) cannot see any of it. There are no accounts, no analytics, no advertising, no crash-reporting service and no advertising ID.

## When the app uses the internet

Only to download a voice you asked for, from the app's GitHub releases page, from Hugging Face, or (in the Google Play version) from Google Play. These downloads send no information about you or your documents; the servers see an ordinary download request, as for any file. Readlark makes no other network connections.

Links in the About screen (source code, donation page, this policy) open in your browser, which has its own privacy policy.

## When you choose to share something

"Share diagnostics" opens Android's share sheet with the diagnostics log. Nothing is sent unless you pick an app and send it yourself. If you send it to us, we use it only to fix the problem you reported and delete it when the issue is closed.

## Backups

Android may back up the app's library database and settings to your Google account if you have backup turned on. Your documents, audio and voices are never backed up. In Settings you can turn on "Keep library out of backups" so only settings are backed up.

## Permissions

| Permission | Why |
|---|---|
| Internet, network state | Download a voice you asked for; respect "Wi-Fi only" |
| Foreground service (media playback), wake lock | Keep reading aloud with the screen off |
| Foreground service (data sync), Google Play version only | Let Google Play finish downloading a voice you asked for |

Readlark does not ask for access to your files, photos, contacts, location, microphone or camera. You choose each document with Android's file picker.

## Deleting your data

Remove a book to delete its copy, position and audio. Remove a voice in Voices. Uninstalling Readlark deletes everything it stored on your phone. Nothing exists anywhere else, so there is nothing else to request.

## Children

Readlark is not directed at children under 13 and collects no data from anyone.

## Changes

If this policy changes, the new version will be posted at this address with a new effective date, and noted in the release notes. A change that adds any data collection would be explained in the app before it takes effect.

## Contact

Questions about this policy: open an issue at [github.com/FarhanYousuf20/readlark](https://github.com/FarhanYousuf20/readlark/issues). To report a security problem privately, use that repository's Security tab ("Report a vulnerability").

Source code: [github.com/FarhanYousuf20/readlark](https://github.com/FarhanYousuf20/readlark)
