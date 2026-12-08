package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import kotlin.math.absoluteValue

/** Días que muestra la fila [index] del editor de tramos ("×8" → 8). */
internal fun SemanticsNodeInteractionsProvider.segmentDays(index: Int): Int =
    onNodeWithTag("segment_days_$index").performScrollTo().fetchSemanticsNode()
        .config[SemanticsProperties.Text].first().text.removePrefix("×").toInt()

/** Lleva la fila [index] a [days] días con los botones − y +. */
internal fun SemanticsNodeInteractionsProvider.setSegmentDays(index: Int, days: Int) {
    val delta = days - segmentDays(index)
    val tag = if (delta > 0) "segment_days_plus_$index" else "segment_days_minus_$index"
    repeat(delta.absoluteValue) { onNodeWithTag(tag).performScrollTo().performClick() }
}

internal fun SemanticsNodeInteractionsProvider.assertSegmentDays(index: Int, days: Int) {
    onNodeWithTag("segment_days_$index").performScrollTo().assertTextEquals("×$days")
}
