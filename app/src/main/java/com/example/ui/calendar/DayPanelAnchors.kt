package com.example.ui.calendar
import kotlin.math.abs
enum class DayPanelAnchor { Hidden, Normal, Expanded }
fun panelHeightForAnchor(
    anchor: DayPanelAnchor,
    availableHeightPx: Float,
    hiddenPx: Float = 48f,
    normalPx: Float = 320f,
    expandedFraction: Float = 0.7f,
    expandedExtraPx: Float = 64f,
    expansionReferenceHeightPx: Float = availableHeightPx
): Float {
    val available = availableHeightPx.coerceAtLeast(0f)
    val hidden = hiddenPx.coerceIn(0f, available)
    val expanded = maxOf(normalPx + expandedExtraPx, expansionReferenceHeightPx * expandedFraction)
        .coerceIn(hidden, available)
    // Con poco espacio, mantener recorrido a ambos lados de Normal.
    val normal = minOf(normalPx, maxOf((hidden + expanded) / 2f, expanded - expandedExtraPx))
        .coerceIn(hidden, expanded)
    return when (anchor) {
        DayPanelAnchor.Hidden -> hidden
        DayPanelAnchor.Normal -> normal
        DayPanelAnchor.Expanded -> expanded
    }
}
fun targetAnchor(currentOffsetPx: Float, velocityPxPerSec: Float, anchors: Map<DayPanelAnchor, Float>, flingThresholdPxPerSec: Float = 1250f): DayPanelAnchor { val ordered = anchors.entries.sortedBy { it.value }; val nearest = ordered.minByOrNull { abs(it.value - currentOffsetPx) }!!.key; if (abs(velocityPxPerSec) < flingThresholdPxPerSec) return nearest; val idx = ordered.indexOfFirst { it.key == nearest }; return if (velocityPxPerSec < 0) ordered[minOf(idx + 1, ordered.lastIndex)].key else ordered[maxOf(idx - 1, 0)].key }
fun heightForOffset(offsetPx: Float, hiddenPx: Float, expandedPx: Float): Float = offsetPx.coerceIn(minOf(hiddenPx, expandedPx), maxOf(hiddenPx, expandedPx))
