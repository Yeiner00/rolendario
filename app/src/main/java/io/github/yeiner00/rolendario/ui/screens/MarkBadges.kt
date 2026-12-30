package io.github.yeiner00.rolendario.ui.screens

import androidx.annotation.StringRes
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance

/**
 * Un color de la paleta de insignias: [badge] es el círculo de la celda y [glyph] la figura
 * dentro; [onDarkCard] y [onLightCard] son la figura sola sobre las tarjetas del panel y la
 * bitácora. Independientes del tema: una marca se ve igual con cualquier tema.
 */
@Immutable
internal data class MarkColor(
    val key: String, @StringRes val labelRes: Int, val badge: Color, val glyph: Color, val onDarkCard: Color, val onLightCard: Color
) {
    fun onCard(dark: Boolean) = if (dark) onDarkCard else onLightCard
}

/**
 * Paleta propia de las insignias de marca. El naranja y el azul son los de la guardia de día
 * y de noche de siempre; el morado queda reservado para el apunte ([NoteBadge]).
 */
internal object MarkPalette {
    val colors = listOf(
        MarkColor("orange", R.string.mark_color_orange, GuardDayBadge, GuardDayGlyph, Color(0xFFFF8A3D), GuardDayBadge),
        MarkColor("blue", R.string.mark_color_blue, GuardNightBadge, GuardNightGlyph, Color(0xFF8EB8FF), GuardNightBadge),
        MarkColor("green", R.string.mark_color_green, Color(0xFF1E7F4F), Color.White, Color(0xFF5FD39A), Color(0xFF1E7F4F)),
        MarkColor("red", R.string.mark_color_red, Color(0xFFC62828), Color.White, Color(0xFFFF8A80), Color(0xFFC62828)),
        MarkColor("teal", R.string.mark_color_teal, Color(0xFF00796B), Color.White, Color(0xFF4DD0C1), Color(0xFF00796B)),
        MarkColor("pink", R.string.mark_color_pink, Color(0xFFAD1457), Color.White, Color(0xFFF48FB1), Color(0xFFAD1457)),
        MarkColor("brown", R.string.mark_color_brown, Color(0xFF7B5338), Color.White, Color(0xFFD7B49E), Color(0xFF7B5338)),
        MarkColor("slate", R.string.mark_color_slate, Color(0xFF455A64), Color.White, Color(0xFFB0BEC5), Color(0xFF455A64)),
        MarkColor("gold", R.string.mark_color_gold, Color(0xFFFFC441), Color(0xFF402900), Color(0xFFFFD166), Color(0xFF906300)),
        MarkColor("sky", R.string.mark_color_sky, Color(0xFF54C8F2), Color(0xFF003449), Color(0xFF69D6FF), Color(0xFF006D91))
    )
    private val byKey = colors.associateBy { it.key }
    // Cálidos y fríos en el editor, sin alterar la prioridad al sugerir el primer color libre.
    val pickerColors = listOf(
        "pink", "red", "orange", "gold", "brown",
        "green", "teal", "sky", "blue", "slate"
    ).map(byKey::getValue)

    /** Gris de lo que no tiene color propio: la marca eliminada y el círculo "+N". */
    val neutral = MarkColor("neutral", R.string.mark_color_neutral, Color(0xFF6B7280), Color.White, Color(0xFFB8BEC7), Color(0xFF5F6670))

    fun of(key: String?): MarkColor = byKey[key] ?: neutral
}

/** El catálogo de marcas tal como lo dibuja la interfaz: buscar por id y ordenar por su posición. */
@Immutable
internal data class MarkCatalog(
    val marks: List<Mark> = emptyList(),
    /** Nombre de los registros de una marca eliminada, en el idioma de la app. */
    val deletedName: String = DELETED_MARK_NAME
) {
    private val byId = marks.associateBy { it.id }
    private val order = marks.withIndex().associate { it.value.id to it.index }

    operator fun get(id: String): Mark? = byId[id]

    /** En el orden del catálogo; lo que ya no está en él (marca eliminada) va al final. */
    fun <T> sorted(items: List<T>, id: (T) -> String): List<T> =
        items.sortedWith(compareBy { order[id(it)] ?: Int.MAX_VALUE })

    /** Nombre para mostrar; un registro de una marca eliminada conserva su lugar con este nombre. */
    fun nameOf(id: String): String = byId[id]?.name ?: deletedName

    companion object {
        const val DELETED_MARK_NAME = "Marca eliminada"
    }
}

internal val LocalMarkCatalog = staticCompositionLocalOf { MarkCatalog() }

/** Las letras que se dibujan en lugar del ícono, o null si la marca usa uno del juego. */
private fun Mark.badgeLetters(): String? = letters?.trim()?.takeIf { it.isNotEmpty() }?.take(2)
    ?: if (MarkIcons[icon] != null) null else name.trim().take(1).uppercase().ifEmpty { "?" }

/** Figura de la marca dentro de [size]: su ícono, sus letras o, si fue eliminada, un punto. */
internal fun DrawScope.drawMarkGlyph(
    mark: Mark?, color: Color, textMeasurer: TextMeasurer,
    topLeft: Offset = Offset.Zero, size: Size = this.size
) {
    val side = minOf(size.width, size.height)
    val center = Offset(topLeft.x + size.width / 2f, topLeft.y + size.height / 2f)
    if (mark == null) {
        drawCircle(color, side * 0.2f, center)
        return
    }
    val letters = mark.badgeLetters()
    if (letters == null) {
        with(MarkIcons[mark.icon]!!) { draw(color, topLeft, size) }
        return
    }
    // Dos letras ocupan el ancho; una sola, algo más grande.
    val fontSize = (side * (if (letters.length > 1) 0.62f else 0.82f)).toSp()
    val layout = textMeasurer.measure(letters, TextStyle(color = color, fontSize = fontSize,
        fontWeight = FontWeight.Bold, lineHeight = fontSize))
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}

/** Insignia de la celda: círculo del color de la marca con su figura adentro. */
internal fun DrawScope.drawMarkBadge(mark: Mark?, textMeasurer: TextMeasurer) {
    val color = MarkPalette.of(mark?.color)
    val inset = size.minDimension * 0.18f
    drawCircle(color.badge)
    drawMarkGlyph(mark, color.glyph, textMeasurer, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2))
}

/** Círculo gris con "+N": las insignias que no caben en la celda. */
internal fun DrawScope.drawOverflowBadge(hidden: Int, textMeasurer: TextMeasurer) {
    drawCircle(MarkPalette.neutral.badge)
    val text = "+$hidden"
    val fontSize = (size.minDimension * (if (text.length > 2) 0.48f else 0.6f)).toSp()
    val layout = textMeasurer.measure(text, TextStyle(color = MarkPalette.neutral.glyph, fontSize = fontSize,
        fontWeight = FontWeight.Bold, lineHeight = fontSize, letterSpacing = (-0.3).sp))
    drawText(layout, topLeft = Offset((size.width - layout.size.width) / 2f, (size.height - layout.size.height) / 2f))
}

@Composable
internal fun MarkBadge(mark: Mark?, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(size)) { drawMarkBadge(mark, measurer) }
}

/** La figura sola, sin círculo, en el color de la marca para las tarjetas. */
@Composable
internal fun MarkGlyph(mark: Mark?, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val measurer = rememberTextMeasurer()
    val color = MarkPalette.of(mark?.color).onCard(LocalCalendarAppearance.current.isDark)
    Canvas(modifier.size(size)) { drawMarkGlyph(mark, color, measurer) }
}
