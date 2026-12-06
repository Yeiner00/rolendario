package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.theme.CalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Cómo se marcan guardia y apuntes en la celda: íconos en la esquina (sol, luna, nota,
 * campana), chip con sol o luna, o triángulo del tamaño de un punto. Elegible para
 * comparar las versiones en el teléfono.
 */
internal enum class GuardMarkerStyle { ICONS, CHIP, TRIANGLE }
internal val GUARD_MARKER_STYLE = GuardMarkerStyle.ICONS

/** Lo que se agrega desde el botón + del día: un apunte (con o sin recordar) o la guardia. */
internal enum class DayEntryKind { NOTE, GUARD }

/** Insignias de color propio: se ven igual sobre cualquier celda y tema. */
internal val GuardDayBadge = Color(0xFFD35400)
internal val GuardDayGlyph = Color.White
internal val GuardNightBadge = Color(0xFF3C3489)
internal val GuardNightGlyph = Color(0xFFFFF3C4)
internal val NoteBadge = Color(0xFF6A3FB5)
internal val NoteGlyph = Color.White

/** Lápiz (symbol_edit, 960) y campana (symbol_notifications, 24) como trazos: sin Painter por celda. */
private val PencilPath by lazy {
    androidx.compose.ui.graphics.vector.PathParser().parsePathString(
        "M160,840Q143,840 131.5,828.5Q120,817 120,800L120,703Q120,687 126,672.5Q132,658 143,647L648,143Q660,132 674.5,126Q689,120 705,120Q721,120 736,126Q751,132 762,144L817,200Q829,211 834.5,226Q840,241 840,256Q840,272 834.5,286.5Q829,301 817,313L313,817Q302,828 287.5,834Q273,840 257,840L160,840ZM704,312L760,256L704,200L648,256L704,312Z"
    ).toPath()
}
private val BellPath by lazy {
    androidx.compose.ui.graphics.vector.PathParser().parsePathString(
        "M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.89,2 2,2zM18,16v-5c0,-3.07 -1.64,-5.64 -4.5,-6.32L13.5,4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.63,5.36 6,7.92 6,11v5l-1.29,1.29c-0.63,0.63 -0.19,1.71 0.7,1.71h13.17c0.89,0 1.34,-1.08 0.71,-1.71L18,16z"
    ).toPath()
}

/** Lápiz del apunte, o campana si tiene recordar, dentro de [size]. */
internal fun DrawScope.drawNoteGlyph(reminder: Boolean, color: Color, topLeft: Offset = Offset.Zero, size: Size = this.size) {
    val viewport = if (reminder) 24f else 960f
    val scale = minOf(size.width, size.height) / viewport
    withTransform({ translate(topLeft.x, topLeft.y); scale(scale, scale, Offset.Zero) }) {
        drawPath(if (reminder) BellPath else PencilPath, color)
    }
}

/** Insignia redonda: círculo de color con el sol, la luna, el lápiz o la campana. */
internal fun DrawScope.drawGuardBadge(shift: GuardShift) {
    val inset = size.minDimension * 0.18f
    drawCircle(if (shift == GuardShift.DAY) GuardDayBadge else GuardNightBadge)
    drawGuardSymbol(shift, if (shift == GuardShift.DAY) GuardDayGlyph else GuardNightGlyph,
        Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2))
}

internal fun DrawScope.drawNoteBadge(reminder: Boolean) {
    val inset = size.minDimension * 0.22f
    drawCircle(NoteBadge)
    drawNoteGlyph(reminder, NoteGlyph, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2))
}

@Composable
internal fun NoteBadge(reminder: Boolean, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier.size(size)) { drawNoteBadge(reminder) }
}

@Composable
internal fun GuardBadge(shift: GuardShift, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier.size(size)) { drawGuardBadge(shift) }
}

internal fun CalendarAppearance.guardColor(shift: GuardShift): Color =
    if (shift == GuardShift.DAY) guardDay else guardNight

/** Texto legible sobre el color de la guardia: blanco o casi negro, el que más contraste. */
internal fun onGuardColor(color: Color): Color =
    listOf(Color.White, Color(0xFF1A1A1A)).maxBy { ShiftPalette.contrastRatio(color.toArgb(), it.toArgb()) }

/**
 * Triángulo de guardia dentro de [size]: hacia arriba de día, hacia abajo de noche.
 * Con [outline], un borde de [ring] lo separa de un fondo que no contrasta.
 */
internal fun DrawScope.drawGuardTriangle(
    shift: GuardShift, color: Color, size: Size = this.size,
    topLeft: Offset = Offset.Zero, outline: Color = Color.Unspecified, ring: Float = 0f
) {
    fun triangle(grow: Float) = Path().apply {
        val left = topLeft.x - grow
        val right = topLeft.x + size.width + grow
        val top = topLeft.y - grow
        val bottom = topLeft.y + size.height + grow
        val middle = topLeft.x + size.width / 2f
        if (shift == GuardShift.DAY) {
            moveTo(middle, top); lineTo(right, bottom); lineTo(left, bottom)
        } else {
            moveTo(left, top); lineTo(right, top); lineTo(middle, bottom)
        }
        close()
    }
    if (outline != Color.Unspecified && ring > 0f) drawPath(triangle(ring * 1.6f), outline)
    drawPath(triangle(0f), color)
}

/** Sol (día) o luna creciente (noche) dentro de [size]. */
internal fun DrawScope.drawGuardSymbol(shift: GuardShift, color: Color, topLeft: Offset = Offset.Zero, size: Size = this.size) {
    val side = minOf(size.width, size.height)
    val center = Offset(topLeft.x + size.width / 2f, topLeft.y + size.height / 2f)
    if (shift == GuardShift.DAY) {
        // Seis rayos gruesos: a 10dp ocho rayos finos se empastan.
        drawCircle(color, side * 0.23f, center)
        val stroke = side * 0.13f
        for (i in 0 until 6) {
            val angle = Math.toRadians(i * 60.0 - 90.0)
            val dx = kotlin.math.cos(angle).toFloat()
            val dy = kotlin.math.sin(angle).toFloat()
            drawLine(color, Offset(center.x + dx * side * 0.36f, center.y + dy * side * 0.36f),
                Offset(center.x + dx * side * 0.48f, center.y + dy * side * 0.48f), stroke, StrokeCap.Round)
        }
    } else {
        val radius = side * 0.44f
        val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) }
        val bite = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(Offset(center.x + side * 0.24f, center.y - side * 0.2f), radius * 0.85f))
        }
        drawPath(Path.combine(PathOperation.Difference, moon, bite), color)
    }
}

/** Ícono de guardia según [GUARD_MARKER_STYLE]: sol o luna, o el triángulo. */
@Composable
internal fun GuardTriangle(shift: GuardShift, modifier: Modifier = Modifier, size: Dp = 14.dp, color: Color? = null) {
    val fill = color ?: LocalCalendarAppearance.current.guardColor(shift)
    Canvas(modifier.size(size)) {
        if (GUARD_MARKER_STYLE != GuardMarkerStyle.TRIANGLE) {
            drawGuardSymbol(shift, fill)
            return@Canvas
        }
        // Un poco más bajo que ancho, como el marcador del calendario.
        val height = this.size.height * 0.87f
        drawGuardTriangle(shift, fill, Size(this.size.width, height), Offset(0f, (this.size.height - height) / 2f))
    }
}

/** "Guardia de noche · 00:00–11:00". */

/**
 * Elegir si la guardia del día fue de día o de noche. Tocar una opción la guarda;
 * si el día ya tenía guardia, también se puede eliminar.
 */
@Composable
internal fun GuardDialog(
    date: LocalDate,
    current: GuardShift?,
    state: NoteSaveState,
    /** Horario que se muestra en cada opción: el de la guardia actual o el configurado. */
    hoursFor: (GuardShift) -> String,
    onPick: (GuardShift) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val busy = state == NoteSaveState.Saving
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    NoteDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(if (current == null) "Oficial de guarda" else "Cambiar guardia", Modifier.weight(1f, fill = false).alignByBaseline())
                Text(date.format(DateTimeFormatter.ofPattern("dd/MM/yy", localeCR)), style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.alignByBaseline())
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                GuardShift.entries.forEach { shift ->
                    val chosen = shift == current
                    val tint = appearance.guardColor(shift)
                    Card(
                        onClick = { if (!busy) onPick(shift) },
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (chosen) androidx.compose.ui.graphics.lerp(colors.surface, tint, 0.22f)
                                else colors.onSurface.copy(alpha = if (appearance.isDark) 0.08f else 0.04f),
                            contentColor = colors.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("guard_option_${shift.name.lowercase()}")
                            .semantics { selected = chosen; role = Role.RadioButton }
                    ) {
                        Row(Modifier.padding(Spacing.m), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                            GuardBadge(shift, size = 24.dp)
                            Column(Modifier.weight(1f)) {
                                Text(if (shift == GuardShift.DAY) "Día" else "Noche", style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal)
                                Text(hoursFor(shift), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
                (state as? NoteSaveState.Error)?.let {
                    Text(it.message, color = colors.error, modifier = Modifier.testTag("guard_error"))
                }
            }
        },
        leadingAction = if (current == null) null else { {
            TextButton(onClick = onDelete, enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                modifier = Modifier.testTag("guard_delete")) { Text("Eliminar") }
        } },
        confirmButton = {},
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } }
    )
}
