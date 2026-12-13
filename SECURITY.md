# Security policy

## Reporting a problem

Please report security problems privately, through GitHub: open the repository's **Security** tab and choose **Report a vulnerability**. Do not open a public issue.

Please include what you found, the steps to reproduce it, and the app version (Settings › About). We will reply as soon as we can, and credit you in the fix unless you prefer not to be named.

## What counts

Anything that breaks Readlark's promises, for example:

- document data (titles, file names, paths or text) leaving the phone, reaching another app, or appearing in the diagnostics log;
- any network request other than a voice download from the pinned hosts, or a voice file used without its SHA-256 check;
- another app opening files, changing settings or starting playback through Readlark's exported components or its media session;
- backups holding more than the library database and settings.

## Supported versions

Only the latest release gets fixes.
