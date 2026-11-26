package io.github.yeiner00.rolendario.ui.calendar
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
fun heightForOffset(offsetPx: Float, hiddenPx: Float, expandedPx: Float): Float = offsetPx.coerceIn(minOf(hiddenPx, expandedPx), maxOf(hiddenPx, expandedPx))
