# Additional permission under GNU GPL version 3 section 7

This applies to every part of Readlark licensed under GPL-3.0-or-later. The `:tts-*` modules are
Apache-2.0 and need no exception.

If you modify this Program, or any covered work, by linking or combining it with the Google Play
client libraries (Play Asset Delivery, Play Core Common, and the Google Play services Basement and
Tasks libraries), or a modified version of those libraries, containing parts covered by the terms
of the Play Core Software Development Kit Terms of Service or the Android Software Development Kit
License, the licensors of this Program grant you additional permission to convey the resulting
work. Corresponding Source for a non-source form of such a combination shall include the source
code for the parts of this Program used as well as that of the covered work, but need not include
the source code of those libraries.

Only the `play` build flavor links those libraries. The `foss` flavor (GitHub, F-Droid) contains no
Google Play or Google Play services code; its build fails if any appears (`checkFossHasNoPlay`).
