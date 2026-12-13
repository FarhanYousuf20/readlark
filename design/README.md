# Audio Reader: design handoff

The app is called **Readlark** in the store and on screen (chosen 3 Dec 2026). "Audio Reader" is the project's working name and the design system's name.

Everything a developer needs to build the v1 screens. Made in Phase 4 of the playbook (U1 to U5), 2 Dec 2026. Theme: **Tide** (deep teal, one coral accent, Manrope).

## What is in here

| Path | What |
|---|---|
| `screens/<code>/` | One folder per screen or state: `light.webp` and `dark.webp` (360 x 760 dp at 2x), `spec.md` (what it does, every state, edge cases) and `screen.html` (the mockup source; add `?theme=dark`). |
| `screens/ar.css` | The stylesheet every `screen.html` uses. |
| `tokens/` | `tokens.json` is the source of truth for colours, type, space, radii, shadows and sizes. `tokens.css` and `components.css` are the web versions used by the mockups. |
| `android/Theme.kt` | Compose theme generated from `tokens.json`: Material 3 `ColorScheme`, `ExtendedColors`, typography, shapes and sizes. |
| `fonts/` | Manrope 400 to 800 (SIL Open Font License 1.1). Bundle them; do not download fonts at run time. |
| `DESIGN_SYSTEM.md` | Brand rules, colour roles, type, space, motion, icons and every component. |
| `ACCESSIBILITY.md` | The U5 WCAG 2.2 AA review: what was checked, what was fixed, and the rules the build must keep. |

## Live versions

- All screens canvas, one page per part, light and dark with spec cards: https://claude.ai/artifact/HmRtVBm6UrxpKT8vM7ZZAZ
- Onboarding clickable prototype: https://claude.ai/artifact/9v37Gz6RMjo8LFBukkqQNb
- Design system: https://claude.ai/artifact/LL4PRXAHYQJWgmMxmFfbtP
- Phase 4 doc (U1 screen list and flows, U2 direction, U3, U4 spec tables, U5): https://claude.ai/artifact/Py2GJokYWUPymdYtcqePdd

## Rules that matter most

1. 1 px in a mockup = 1 dp. Every text size is sp and scales to 200%. Layouts wrap, never clip.
2. Coral only on `deep` or dark grounds. On light paper use `progress` for book progress.
3. Status always has an icon and words (Live, Prepares ahead, scan, errors), never colour alone.
4. Every tappable thing has a 48 dp touch area, even when it is drawn smaller (chips 36, buttons 40, switches 32).
5. No runtime permission prompts in v1. The media notification is exempt on Android 13+.
6. Error copy comes from the A4 error catalogue (codes such as E-IMP-03 appear in the specs).
7. Things marked [A] are assumptions the device spike settles.

## Screens (56)

### Onboarding (U3 flow)

- [Onboarding step 1: Welcome](screens/ON-U3-01/spec.md)
- [Onboarding step 2: Android's file picker](screens/ON-U3-02/spec.md)
- [Onboarding step 3: First import](screens/ON-U3-03/spec.md)
- [Onboarding step 4: Ready to play](screens/ON-U3-04/spec.md)
- [Onboarding step 5: Listening, phone voice](screens/ON-U3-05/spec.md)
- [Onboarding step 6: Natural voice offer](screens/ON-U3-06/spec.md)
- [Onboarding step 7: Downloading](screens/ON-U3-07/spec.md)
- [Onboarding step 8: Natural voice ready](screens/ON-U3-08/spec.md)
- [Onboarding step 9: Listening, natural voice](screens/ON-U3-09/spec.md)

### Library

- [LB1 Library, empty](screens/LB1-empty/spec.md)
- [LB1 Library, four books, mini player](screens/LB1-books/spec.md)
- [LB1 Library at 200% font size](screens/LB1-font200/spec.md)
- [LB2 Import in progress and failed](screens/LB2-importing/spec.md)
- [LB3 Paste text](screens/LB3-paste/spec.md)
- [LB3 Paste text, over the limit](screens/LB3-over/spec.md)
- [LB4 Book actions sheet](screens/LB4-actions/spec.md)
- [LB5 Remove book confirm](screens/LB5-remove/spec.md)

### Reader

- [RD1 Reader, page view, playing](screens/RD1-playing/spec.md)
- [RD1 Reader, preparing audio](screens/RD1-preparing/spec.md)
- [RD1 Reader, scanned page](screens/RD1-scan/spec.md)
- [RD1 Reader, page could not be shown](screens/RD1-error/spec.md)
- [RD2 Reader, text view, playing](screens/RD2-reflow/spec.md)
- [RD2 Reader, text size sheet](screens/RD2-textsize/spec.md)

### Player

- [PL1 Mini player states](screens/PL1-states/spec.md)
- [PL2 Player, end of book](screens/PL2-finished/spec.md)
- [PL3 Speed sheet, within live limit](screens/PL3-live/spec.md)
- [PL3 Speed sheet, above live limit](screens/PL3-ahead/spec.md)
- [PL3 Speed sheet, phone voice](screens/PL3-phonevoice/spec.md)
- [PL4 Sleep timer sheet](screens/PL4-off/spec.md)
- [PL4 Sleep timer running](screens/PL4-running/spec.md)
- [PL5 Chapters sheet (v1.1)](screens/PL5-chapters/spec.md)
- [PL6 Long wait with offer](screens/PL6-long/spec.md)

### Voices

- [VO1 Voices, natural installed](screens/VO1-installed/spec.md)
- [VO1 Voices, unsupported phone](screens/VO1-unsupported/spec.md)
- [VO2 Voice download in progress](screens/VO2-downloading/spec.md)
- [VO2 Voice download, waiting for Wi-Fi](screens/VO2-wifi/spec.md)
- [VO2 Voice download, not enough space](screens/VO2-space/spec.md)
- [VO2 Voice download failed](screens/VO2-failed/spec.md)
- [VO3 Benchmark running](screens/VO3-running/spec.md)
- [VO3 Benchmark result](screens/VO3-result/spec.md)

### Settings

- [ST1 Settings](screens/ST1-settings/spec.md)
- [ST2 Storage](screens/ST2-storage/spec.md)
- [ST3 Diagnostics](screens/ST3-diagnostics/spec.md)
- [ST4 About](screens/ST4-about/spec.md)
- [ST5 Licences](screens/ST5-licences/spec.md)

### System surfaces

- [SY1 Media notification](screens/SY1-notification/spec.md)
- [SY2 Lock screen](screens/SY2-lockscreen/spec.md)
- [SY3 Bluetooth, car and watch metadata](screens/SY3-metadata/spec.md)
- [SY4 Share target](screens/SY4-share/spec.md)

### Shared states

- [SH1 Loading](screens/SH1-loading/spec.md)
- [SH2 Empty states](screens/SH2-empty/spec.md)
- [SH3 Snackbars](screens/SH3-snackbars/spec.md)
- [SH3 Error dialogs](screens/SH3-dialogs/spec.md)
- [SH3 Banners and Cooling down](screens/SH3-banners/spec.md)
- [SH4 Confirmation with undo](screens/SH4-confirm/spec.md)
- [SH5 Donation card (once)](screens/SH5-donation/spec.md)
