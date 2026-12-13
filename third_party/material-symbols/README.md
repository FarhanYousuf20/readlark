# Material Symbols Rounded

The app's icons (`app/src/main/res/drawable/ic_*.xml`, not the launcher icon) are Google's
Material Symbols Rounded, weight 400, grade 0, optical size 24, copied as Android vector drawables from <https://github.com/google/material-design-icons> at commit
`10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7`, path `symbols/android/<name>/materialsymbolsrounded/`.

One change in every file: the tint `?attr/colorControlNormal` (an AppCompat attribute; the app has no
AppCompat) becomes the platform's `?android:attr/colorControlNormal`. Nothing else differs.

Licence: Apache License 2.0 (`LICENSE` here). The ST5 Licences screen (P3-26) must list it.

`icons.tsv` lists each icon, its upstream path and the SHA-256 of the upstream file. `IconSetTest`
undoes the tint change and checks that hash, so it fails if a drawable differs from upstream in any
other way, goes missing, or stops matching the list in `design/DESIGN_SYSTEM.md`.
To add an icon: add it to DESIGN_SYSTEM.md › Iconography, copy the upstream file, add a row here and
an entry to `AppIcon`.
