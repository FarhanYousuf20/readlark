# Android theme

- `Theme.kt` maps tokens.json one to one: Material 3 `ColorScheme` plus `ExtendedColors` for the listening surfaces (deep, coral, play, progress, highlight, covers, status).
- Copy fonts/manrope_*.ttf to app/src/main/res/font/ (names are already valid resource names).
- Read extended colours with `AppTheme.extended.deep` and so on.
- Dynamic colour (Material You) is off on purpose; see ACCESSIBILITY.md.
