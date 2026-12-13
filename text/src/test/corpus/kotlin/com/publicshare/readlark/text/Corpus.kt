// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * The golden corpus (F06-AT01, U03): built documents that cover each F06 rule and edge case.
 * Real PDFs join it once P4-03 can extract them (their pages are saved as fixtures the same way).
 */
object Corpus {
    val documents: Map<String, List<PageText>> by lazy {
        linkedMapOf(
            "novel" to novel(),
            "paper-two-column" to paper(),
            "slides" to slides(),
            "report-numbers" to report(),
            "legal-long-sentences" to legal(),
            "ligatures-and-marks" to ligatures(),
            "footnotes" to footnotes(),
            "toc" to toc(),
            "rtl-and-cjk" to rtlCjk(),
            "scan-in-the-middle" to scanInTheMiddle(),
        )
    }

    /** Pasted texts (§4.1: no extraction, no layout cleanup). */
    val pastes: Map<String, String> = linkedMapOf(
        "paste-article" to """
            The Lamp at Night

            Dr. Hale lit the lamp at 9:30 and read until the oil ran out. It was, she wrote, “the best
            light in the house.” The infor-
            mation in her notes, about 1,250 pages of it, is now online at www.example.org/hale.

            She died in 1921.
        """.trimIndent(),
        // Digits other than 0 to 9 (plan, 10 Dec 2026): Android's regular expressions may take `\d` as any
        // Unicode digit while the JVM takes 0 to 9 only. This case pins one output for both; the device
        // test (app, TextOnDeviceTest) compares it with the same snapshot.
        "paste-unicode-digits" to """
            Arabic-Indic: chapter ٣, the year ٢٠٢٤, ٥٠% off, ١٢:٣٠ and ٣.٥ km.
            Devanagari: page १२ of ४५. Mixed: 1٣ and ٣1. Fullwidth: １２ and ３.５.
            Plain: chapter 3, the year 2024, 50% off, 12:30 and 3.5 km.
        """.trimIndent(),
    )

    /** Six pages: chapter opening, alternating running heads, page numbers, a word broken across pages. */
    private fun novel() = novelStart() + novelEnd()

    private fun novelStart() = listOf(
        page(0) {
            y = 200f
            heading("CHAPTER ONE")
            paragraph(
                "The lamp was lit at dusk, as it had been every night for forty years. Dr. Hale climbed the " +
                    "stairs slowly. “Stop!” she said. The keeper did not stop; he never did.",
                indent = false,
            )
            paragraph(
                "He waited... Then he left. J. R. Hale, her brother, had served in the U.S. Navy for 12 years " +
                    "before he came home to the island and took the keys from their father.",
            )
            footer("1")
        },
        page(1) {
            header("CHAPTER ONE")
            paragraph(
                "Every evening the keeper wound the clockwork, trimmed the wick and wiped the great lens until " +
                    "it shone. The ships passed far out, small and silent, and none of them ever stopped.",
            )
            paragraph("“Is it always this quiet?” asked the boy. “Always,” said the keeper, and he smiled.")
            footer("2")
        },
        page(2) {
            header("2 THE QUIET ENGINE")
            paragraph(
                "In the winter of the storm the light failed for the first time. The keeper climbed with a " +
                    "candle and found the mechanism jammed with salt and sand.",
            )
            block(
                "Nobody on the island had ever written down the infor-",
                indent = true,
            )
            footer("3")
        },
    )

    private fun novelEnd() = listOf(
        page(3) {
            header("CHAPTER ONE 3")
            block(
                "mation the keepers passed from father to son, so he wrote it all down that night, by",
                "candle, in a notebook that still sits in the museum in the harbour town.",
                indent = false,
            )
            paragraph("It was a self-", indent = true)
            footer("4")
        },
        page(4) {
            header("4 THE QUIET ENGINE")
            block(
                "aware book, the curator says, written by a man who knew he was the last of his kind.",
                indent = false,
            )
            paragraph("The light was automated in 1984, and the keeper moved to the mainland.")
            footer("5")
        },
        page(5) {
            header("CHAPTER ONE 5")
            paragraph("He never went back.")
            footer("6")
        },
    )

    /** A two-column paper with a full-width title, centred authors, citations, a link and a caption. */
    private fun paper() = listOf(
        page(0) {
            centred("Measuring Light Loss in Coastal Lenses", 72f, 18f)
            centred("A. Rivera and M. Okafor", 100f, 11f)
            val col1 = 72f to 296f
            val col2 = 316f to 540f
            y = 140f
            paragraph(
                "Coastal lights lose about 12.5% of their output each decade [3]. Salt deposits on the lens are " +
                    "the main cause (Smith, 2020), although heat damage also plays a part (Jones et al., 2019; " +
                    "Lee and Park, 2021).",
                left = col1.first, right = col1.second, indent = false,
            )
            paragraph(
                "We measured 40 lights between 1990–2000 and again in 2015. Fig. 3 shows the results. " +
                    "The data are at https://example.com/lenses [12].",
                left = col1.first, right = col1.second,
            )
            y = 140f
            paragraph(
                "The second column starts here. Cleaning restored most of the loss, i.e. the damage is " +
                    "reversible, but only if the lens is cleaned at least twice a year.",
                left = col2.first, right = col2.second, indent = false,
            )
            paragraph(
                "Future work will look at e.g. automated cleaning, cost, etc. We thank the keepers.",
                left = col2.first, right = col2.second,
            )
            footer("1")
        },
    )

    /** Four slides: different titles kept, the same footer and slide numbers dropped. */
    private fun slides() = (0 until 4).map { i ->
        page(i, width = 720f, height = 540f) {
            val titles = listOf("Why lighthouses matter", "How the lens works", "What we found", "Next steps")
            line(titles[i], 60f, 30f, size = 24f)
            y = 110f
            listOf("First point on slide ${i + 1}.", "A second point, with more detail.").forEach {
                line("• $it", 80f, y, size = 18f)
                y += 40f
            }
            line("Acme Lighthouse Trust", 60f, 510f, size = 9f)
            line("${i + 1}", 660f, 510f, size = 9f)
        }
    }

    /** Money, percentages, dates, times, units, ordinals, ranges and abbreviations. */
    private fun report() = listOf(
        page(0) {
            heading("Annual Report")
            paragraph("Revenue rose 12.5% to \$4.2 million in 2023, up from \$3,850,000 in 2022.", indent = false)
            paragraph("The meeting is at 3:30 on Jan. 5 in room No. 7, on the 21st floor.")
            paragraph("Temperatures reached 38°C and the tower is 52 m tall; the lamp weighs 1 kg.")
            paragraph("See Fig. 3 and pp. 10–12. Costs fell by -4 points, to \$0.99 per hour.")
            paragraph("Visitors: 1,204,377 in total. Prof. Adams said the 1900s were the busiest decade.")
            footer("Page 1 of 1")
        },
    )

    /** Very long sentences that must split at clause boundaries (U05). */
    private fun legal() = listOf(
        page(0) {
            paragraph(
                "The keeper shall maintain the light in good working order at all times, including during " +
                    "storms, fog and periods of reduced visibility, and shall record every failure of the " +
                    "mechanism in the log provided for that purpose, which shall be inspected by the board at " +
                    "least once in every calendar year; furthermore, the keeper shall not leave the island " +
                    "without the written permission of the board, except in an emergency that endangers life, " +
                    "in which case he shall inform the board as soon as he reasonably can.",
                indent = false,
            )
            paragraph(
                "Notwithstanding anything in the foregoing provisions the board may at its sole discretion " +
                    "and without giving any reason whatsoever terminate this agreement by notice in writing " +
                    "delivered by hand or sent by registered post to the last known address of the keeper",
            )
        },
    )

    /** Ligatures, curly quotes, superscript note markers, units squared, a soft hyphen, NBSP, an ellipsis. */
    private fun ligatures() = listOf(
        page(0) {
            block(
                "The ﬁnal ﬂight of the gulls¹ was “beautiful”, he wrote… The room is 20 m² and the",
                "tank holds 3 m³. The keeper’s notes were care­fully kept in a sealed box, safe from the",
                "damp sea air, on a shelf above the stove.",
                indent = false,
            )
        },
    )

    /** Footnotes in a smaller font: read after the paragraph running at the page end, or skipped. */
    private fun footnotes() = listOf(
        page(0) {
            paragraph(
                "The lens was made in Paris in 1872 and shipped in forty crates. It arrived damaged, and the " +
                    "keeper spent the whole of that first winter repairing it by hand with tools he made himself " +
                    "from scrap iron, brass and driftwood found on the shore, because the",
                indent = false,
            )
            line("1 The crates are now in the harbour museum.", 72f, 700f, size = 8f)
            line("2 Letter from the keeper to the board, 1873.", 72f, 712f, size = 8f)
            footer("1")
        },
        page(1) {
            block("supply ship would not come again until spring.", indent = false)
            paragraph("In April the light shone again.")
            footer("2")
        },
    )

    /** A table of contents: read as text in v1 (F06 edge case). */
    private fun toc() = listOf(
        page(0) {
            heading("Contents")
            listOf("1 The Lamp .......... 3", "2 The Storm .......... 17", "3 The Notebook .......... 42").forEach {
                line(it, 72f, y)
                y += 20f
            }
        },
    )

    /** Out of scope (English only): read as extracted, no crash (F06 edge case). */
    private fun rtlCjk() = listOf(
        page(0) {
            line("المنارة على الجزيرة.", 300f, 100f)
            line("灯台は島にあります。", 72f, 130f)
            line("The lighthouse is on the island.", 72f, 160f)
        },
    )

    /** A scanned page between two text pages: no text from it, and it ends the paragraph. */
    private fun scanInTheMiddle() = listOf(
        page(0) { paragraph("The first page has text, and the sentence runs on to", indent = false) },
        PageText(1, PageDsl.LETTER_W, PageDsl.LETTER_H, emptyList(), PageStatus.SCANNED),
        page(2) { block("the third page after the scan.", indent = false) },
    )
}
