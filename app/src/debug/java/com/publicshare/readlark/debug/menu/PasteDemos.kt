// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.publicshare.readlark.ui.screens.paste.PasteActions
import com.publicshare.readlark.ui.screens.paste.PasteTextScreen
import com.publicshare.readlark.ui.screens.paste.PasteUiState

/** The LB3 mockup's text. Its count line says 12,400; the app counts what is really there. */
internal val fakePaste = PasteUiState(
    title = "Quarterly report Q3",
    text = "Revenue for the third quarter rose 4% on the same period last year, driven by renewals in the " +
        "education segment. Operating costs were flat. The board approved the second phase of the " +
        "warehouse project, with work starting in January and finishing before the summer peak.",
)

private const val LETTERS_LENGTH = 612_300 // LB3-over: "This text is 612,300 characters"

/** LB3-over: the mockup's letter, repeated to the mockup's 612,300 characters. */
internal val fakePasteOver: PasteUiState by lazy {
    val line = "Dear Marta, the snow came early this year and the road to the mill has been closed since " +
        "Tuesday. I am writing by the stove with the last of the good paper… "
    PasteUiState(title = "Collected letters", text = line.repeat(LETTERS_LENGTH / line.length + 1).take(LETTERS_LENGTH))
}

@Composable
internal fun PasteDemo(state: PasteUiState) {
    PasteTextScreen(state, PasteActions(), Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
}
