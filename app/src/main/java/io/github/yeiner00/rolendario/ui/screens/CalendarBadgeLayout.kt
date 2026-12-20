package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

internal const val MAX_DAY_BADGES = 4

/** Medidas en píxeles. Se calculan al medir, sin cambiar la composición durante el arrastre. */
internal class BadgeLayout(
    val count: Int,
    val size: Int,
    private val left: Int,
    private val bottom: Int,
    private val step: Int,
    private val horizontal: Boolean
) {
    fun x(index: Int) = left + (if (horizontal) index else index / 2) * step
    fun y(index: Int): Int {
        val row = when {
            horizontal -> 0
            count == 3 && index == 2 -> 1 // deja libre la esquina de la letra
            else -> index % 2
        }
        return bottom - size - row * step
    }
}

/**
 * Sin letra, centra el grupo. Con letra, una o dos marcas van a su izquierda o encima; desde
 * tres, la letra ocupa la cuarta posición de la cuadrícula, siempre en su esquina.
 * Si no cabe un segundo piso legible, conserva una fila con la primera marca y +N.
 * Con letra, [BadgeLayout.count] 0 indica que no queda sitio legible junto a ella.
 */
internal fun Density.fitDayBadges(
    total: Int, width: Int, top: Int, bottom: Int, inset: Int,
    letterWidth: Int, letterHeight: Int
): BadgeLayout {
    val gap = 2.dp.roundToPx()
    val full = (width - 2 * inset).coerceAtLeast(0)
    val height = (bottom - top).coerceAtLeast(0)
    val hasLetter = letterWidth > 0
    val leftSpace = if (hasLetter) (full - letterWidth - gap).coerceAtLeast(0) else full
    val above = if (hasLetter) (height - letterHeight - gap).coerceAtLeast(0) else height
    val minSize = 12.dp.roundToPx()
    for (count in minOf(total, if (hasLetter) MAX_DAY_BADGES - 1 else MAX_DAY_BADGES) downTo 1) {
        // Dos marcas miden lo mismo que una; tres o cuatro, lo que deja la cuadrícula.
        val maxSize = (if (count <= 2) 21.dp else 19.dp).roundToPx()
        val rows = minOf(count, 2)
        val cols = (count + 1) / 2
        fun fit(w: Int, h: Int) = minOf(
            maxSize, (w - gap * (cols - 1)) / cols, (h - gap * (rows - 1)) / rows
        )
        val beside = fit(leftSpace, height)
        val over = fit(full, above)
        val three = if (count == 3) minOf(fit(full, height), leftSpace, above) else 0
        val lifted = over > maxOf(beside, three)
        val size = maxOf(beside, over, three)
        if (size >= minSize || count == 1 && size >= (if (hasLetter) 10.dp.roundToPx() else 1)) {
            val x = if (hasLetter && !lifted) inset else (width - cols * size - (cols - 1) * gap) / 2
            val y = if (lifted) top + above else bottom - (height - rows * size - (rows - 1) * gap) / 4
            return BadgeLayout(count, size, x, y, size + gap, false)
        }
        if (count == 2) {
            val row = minOf(maxSize, height, (leftSpace - gap) / 2)
            val raised = minOf(maxSize, above, (full - gap) / 2)
            val horizontalSize = maxOf(row, raised)
            if (horizontalSize >= 10.dp.roundToPx()) {
                val x = if (hasLetter && row >= raised) inset else (width - horizontalSize * 2 - gap) / 2
                return BadgeLayout(2, horizontalSize, x, if (raised > row) top + above else bottom,
                    horizontalSize + gap, true)
            }
        }
    }
    return BadgeLayout(0, 0, 0, 0, 0, false)
}
