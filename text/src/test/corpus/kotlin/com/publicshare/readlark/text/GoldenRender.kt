// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * F06-AT01: one corpus document rendered as its snapshot: the pipeline version, each page's status,
 * then every unit's text, pause, paragraph, phoneme estimate and anchors with the source they cover.
 * Shared by the JVM golden test (:text) and the device test (app, TextOnDeviceTest), so both compare
 * the same output with the same snapshots.
 */
object GoldenRender {
    /** Every corpus case, documents then pastes. */
    val names: List<String> get() = (Corpus.documents.keys + Corpus.pastes.keys).toList()

    fun render(name: String): String {
        val pipeline = TextPipeline()
        val pages = Corpus.documents[name]
        val result = pages?.let(pipeline::process) ?: pipeline.processPaste(Corpus.pastes.getValue(name))
        val sources: Map<Int, String> = pages?.associate { it.index to it.lines.joinToString("\n") { l -> l.text } }
            ?: mapOf(0 to Corpus.pastes.getValue(name))
        return buildString {
            append("# pipelineVersion ").append(PIPELINE_VERSION).append('\n')
            append("# pages ").append(result.pages.joinToString(" ") { "${it.index}:${it.status}" }).append('\n')
            result.units.forEach { unit -> append(line(unit, sources)) }
        }
    }

    private fun line(unit: SpeechUnit, sources: Map<Int, String>): String {
        val pause = if (unit.pauseAfter == PauseAfter.PARAGRAPH) "P" else "S"
        val anchors = unit.anchors.joinToString(" ") { "${it.page}:${it.charStart}-${it.charEnd}" }
        val excerpt = unit.anchors.joinToString(" / ") {
            sources.getValue(it.page).substring(it.charStart, it.charEnd).replace("\n", "⏎")
        }
        return "$pause ${unit.paragraphId} ${unit.estPhonemes} | ${unit.text}\n    @ $anchors « $excerpt »\n"
    }
}
