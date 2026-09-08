package com.example.ui.theme

object ShiftPalette {
    const val WorkBgArgb = 0xFF1B5E20.toInt()
    const val FreeBgArgb = 0xFFFFAB91.toInt()
    const val WorkTextArgb = 0xFFFFFFFF.toInt()
    const val FreeTextArgb = 0xFF1A1A1A.toInt()

    private fun linearize(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

    fun relativeLuminance(argb: Int): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    fun contrastRatio(argb1: Int, argb2: Int): Double {
        val (hi, lo) = listOf(relativeLuminance(argb1), relativeLuminance(argb2)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
