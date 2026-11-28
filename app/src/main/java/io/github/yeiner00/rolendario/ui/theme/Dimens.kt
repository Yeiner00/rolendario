package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Medidas compartidas. Espaciado en múltiplos de 4dp y una escala corta de radios:
 * muestras 2, celdas 4, controles y tarjetas 8, panel 12. Todos los diálogos usan
 * `MaterialTheme.shapes.extraLarge`, relleno de 24dp y título `headlineSmall`, igual que AlertDialog.
 */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp

    /** Margen lateral común de cuadrícula, leyenda y panel. */
    val gutter = 8.dp

    /** Relleno interior del panel; el título del mes se alinea con este borde. */
    val panelInset = 12.dp
}

object Radius {
    val swatch = RoundedCornerShape(2.dp)
    val cell = RoundedCornerShape(4.dp)
    val control = RoundedCornerShape(8.dp)
    val panel = RoundedCornerShape(12.dp)
}
