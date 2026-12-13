// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.ui.unit.dp

/**
 * Component sizes that are not spacing steps, each from design/DESIGN_SYSTEM.md › Components or,
 * where it is silent, the mockups' ar.css. Screens never use raw dp; components use these.
 */
object ComponentDimens {
    val buttonHeight = 48.dp // Buttons: 48 dp tall
    val buttonPaddingText = 12.dp // ar.css .btn-text padding 0 12px
    val outlineRing = 1.5.dp // Buttons: outline 1.5 dp ring
    val hairline = 1.dp // Chips and tags: 1 dp ring
    val focusRing = 2.dp // States: 2 dp focus ring
    val focusOffset = 2.dp // States: 2 dp offset
    val chipHeight = 36.dp // Chips: compact 36 dp
    val chipPadding = 14.dp // ar.css .chip padding 0 14px
    val chipIconGap = 6.dp // ar.css .chip gap 6px
    val chipTouchInset = 6.dp // (48 dp touch area - 36 dp chip) / 2: the touch area's share above and below
    val tagHeight = 24.dp // Status tag: 24 dp tall
    val iconButton = 20.dp // Iconography: 20 dp in buttons
    val iconChip = 18.dp // 18 dp in chips
    val iconTag = 14.dp // 14 dp in tags
    val iconList = 24.dp // 24 dp in app bars and lists
    val playGlyphLarge = 32.dp // ar.css .play svg 32px
    val playGlyphSmall = 22.dp // ar.css .play-sm svg 22px
    val arcStroke = 3.6.dp // ar.css: stroke 1.6 in a 24 box drawn at 54 px
    val arcOutset = 0.75.dp // arc centre line sits 0.75 dp outside the rim (r 11 of 24 at 54 px)
    val rowMinHeight = 72.dp // Book row: 72 dp minimum height
    val rowGap = 14.dp // ar.css .row gap 14px
    val coverWidth = 48.dp // ar.css .cover 48 x 60
    val coverHeight = 60.dp
    val coverLetter = 20.dp // ar.css .cover font-size 20px; drawn at a fixed size (decorative)
    val progressBar = 4.dp // Book row: a 4 dp progress bar
    val skeletonTitle = 16.dp // SH1 .skel title bar height 16px
    val skeletonMeta = 12.dp // SH1 .skel meta bar height 12px
    val percentMinWidth = 40.dp // ar.css: percent column 40px
    val inlineIcon = 16.dp // ar.css: warning-line and danger-line icons 16px
    val listRowMinHeight = 56.dp // ar.css .li min-height 56px
    val segHeight = 40.dp // ar.css .seg 40px tall, 48px per button
    val segItemWidth = 48.dp
    val sliderHeight = 48.dp // ar.css .slider 48px
    val sliderThumb = 24.dp // ar.css .thumb 24px
    val liveMarkerWidth = 2.dp // Speed slider: live-limit marker 2 x 32 dp
    val liveMarkerHeight = 32.dp
    val emptyTile = 64.dp // LB1-empty: 64px deep tile, 32px icon
    val emptyIcon = 32.dp
    val pageShadowOffset = 2.dp // RD1 .page shadow 0 2px 8px at 12%
    val pageErrorWidth = 220.dp // RD1-error: message max-width 220px
    val highlightRadius = 2.dp // ar.css .hl border-radius 2px
    val readerTextInset = 20.dp // RD2 article padding 0 20px
    val textHighlightRadius = 4.dp // RD2 .hl inline border-radius 4px
    val textHighlightPad = 2.dp // ar.css .hl padding 0 2px
    val highlightEdge = 2.dp // F07: 2 dp `highlight-edge` underline
    val donationTile = 40.dp // SH5: 40px deep tile
    val fabHeight = 56.dp // LB1 Add PDF: height 56px
    val fabPadding = 20.dp // LB1 Add PDF: padding 0 20px
    val fabShadowBlur = 12.dp // shadow-fab: 0 4px 12px
    const val FAB_SHADOW_ALPHA = 0.18f // shadow-fab, light: ink at 18%
    const val FAB_SHADOW_ALPHA_DARK = 0.5f // shadow-fab, dark: black at 50%
    const val PAGE_SHADOW_ALPHA = 0.12f
    const val DIVIDER_ALPHA = 0.7f // ar.css .divider opacity .7
    const val MISSING_ROW_ALPHA = 0.6f // F02 "Row dimmed" (file missing): cover and title; the line stays full
    val emptyLift = 80.dp // SH2: padding-bottom 80px lifts the quiet empty state above centre
    val miniCoverWidth = 36.dp // LB1, PL1: mini player cover 36 x 48
    val miniCoverHeight = 48.dp
    val miniRowMinHeight = 77.dp // ar.css mini player row 77px
    val miniProgress = 3.dp // Mini player: a 3 dp coral progress line across the top
    val miniPaddingVertical = 10.dp // ar.css mini player row padding 10 12 10 16
    val scrubberHeight = 28.dp // RD1: chapter scrubber 28px tall
    val scrubberThumb = 16.dp // RD1: scrubber thumb 16px
    val transportButton = 56.dp // components.css .ctrl 56px, icon 26px
    val iconTransport = 26.dp
    val chipIconOnlyPadding = 13.dp // RD1: icon-only Chapters chip 44px wide (18 + 2 x 13)
    val presetHeight = 48.dp // PL3, PL4 .preset height 48px
    val presetPadding = 14.dp // PL4 .preset padding 0 14px (as chips)
    val presetMinWidth = 56.dp // PL3 .preset min-width 56px: five speeds fit one 312 dp row
    val presetMinWidthTimer = 64.dp // PL4 .preset min-width 64px
    val radioSize = 24.dp // VO1 .radio 24px
    val radioDot = 12.dp // VO1 .radio.on::after inset 6px
    val radioRing = 2.dp // VO1 .radio ring 2px; selected voice card ring 2px
    val inlineIconGap = 6.dp // VO1-unsupported reason: icon and words 6px apart
    val voiceTile = 48.dp // VO2: 48px `deep` tile, coral voice icon
    val downloadBar = 8.dp // VO2 .progress height 8px
    val featurePill = 32.dp // ON1 .pill: 32px tall
    val featurePillRadius = 10.dp // its 10px corners
    val pillIcon = 16.dp // its 16px icons
    val waveform = 64.dp // ON1 hero waveform, 64px tall
    val appMark = 56.dp // ST4, SY1, SY2, SY4: the app's mark, 56px tile
    val appMarkRadius = 18.dp // its 18px corners
    val appMarkIcon = 30.dp // the 30px waveform inside
    val storageBar = 10.dp // ST2: stacked bar 10px tall, radius 5px
    val legendDot = 10.dp // ST2: 10px legend dot
    const val UNSUPPORTED_RADIO_ALPHA = 0.4f // VO1-unsupported .radio opacity .4
    const val MINI_TRACK_ALPHA = 0.2f // ar.css mini player track on-deep 20%
    const val SCRUBBER_TRACK_ALPHA = 0.25f // Player card: 25% on-deep track
    const val ON_DEEP_MUTED_ALPHA = 0.85f // Player card: secondary text on-deep at 85%
    val snackbarTextPadding = 10.dp // ar.css .snackbar padding 14px, with the 48 dp action inside (4 + 10)
    val dialogShadowBlur = 40.dp // SH3, LB5: dialog shadow 0 12px 40px at 25%
    const val DIALOG_SHADOW_ALPHA = 0.25f
    const val SHEET_SHADOW_ALPHA = 0.14f // shadow-sheet: 0 -12px 32px at 14% of ink
    const val IMPORTING_FILL = 0.3f // LB2: indeterminate copy shows a still 30% fill at 60%
    const val IMPORTING_ALPHA = 0.6f
    const val ARC_SWEEP_DEGREES = 94f // dash 18 of a 69 circumference
    const val ARC_TURN_MILLIS = 1200 // Motion: a 1.2 s arc
    const val PRESSED_ALPHA = 0.12f // States: 12% overlay
    const val ON_DEEP_RING_ALPHA = 0.45f // Player card: chip edges on-deep at 45%
}
