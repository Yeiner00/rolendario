package io.github.yeiner00.rolendario.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.ui.theme.themeDefinition
import io.github.yeiner00.rolendario.ui.theme.stateLegendColor
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * La presentación del primer arranque: tres páginas que cuentan qué hace la app y dónde se
 * hace, sin pedir nada (en la de temas, tocar uno lo prueba). Configurar queda para cuando la persona quiera; Empezar o Saltar
 * abren el calendario y la presentación no vuelve a salir.
 */
@Composable
internal fun WelcomeScreen(viewModel: MainViewModel) {
    val pages = 3
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val replay by viewModel.welcomeReplay.collectAsStateWithLifecycle()
    val pager = rememberPagerState { pages }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val last = pager.currentPage == pages - 1
    fun goTo(page: Int) {
        scope.launch { if (reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    }
    // Vista otra vez desde Acerca de, atrás en la primera página vuelve al calendario.
    BackHandler(enabled = pager.currentPage > 0 || replay) {
        if (pager.currentPage > 0) goTo(pager.currentPage - 1) else viewModel.finishWelcome()
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().testTag("welcome_screen").semantics { testTagsAsResourceId = true }
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = Spacing.xl, end = Spacing.s),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rolendario", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            // En la última página sobra: Empezar hace lo mismo. Se oculta sin mover nada.
            TextButton(onClick = viewModel::finishWelcome, enabled = !last,
                modifier = Modifier.alpha(if (last) 0f else 1f).testTag("welcome_skip")) { Text("Saltar") }
        }
        HorizontalPager(pager, Modifier.weight(1f).testTag("welcome_pager"), verticalAlignment = Alignment.Top) { page ->
            when (page) {
                0 -> IntroPage(
                    tag = "welcome_page_roles",
                    kicker = "Tu rol",
                    title = "Tus turnos, de un vistazo",
                    body = "Cada día toma el color de lo que te toca: trabajo o libre, día o noche. Elige un atajo " +
                        "como 8x8, 24x48 o 2D-2N-4L, o arma tu propio ciclo con los tramos que tenga. " +
                        "Los feriados y tus días de pago salen en el mismo calendario.",
                    illustration = { RolesIllustration() },
                    hints = listOf(
                        Hint(R.drawable.symbol_more_vert, "Configúralo en ", "Más opciones → Rol"),
                        Hint(R.drawable.symbol_flag, "Elige tu país en ", "Más opciones → Feriados"),
                        Hint(R.drawable.symbol_payments, "Elige cuándo cobras en ", "Más opciones → Pagos")
                    )
                )
                1 -> IntroPage(
                    tag = "welcome_page_marks",
                    kicker = "Apuntes y marcas",
                    title = "Cada cosa en su día",
                    body = "Escribe apuntes con aviso o registra marcas como guardias, horas extra o " +
                        "capacitaciones, con su horario y un detalle. Todo queda en la Bitácora, con buscador.",
                    illustration = { MarksIllustration() },
                    hints = listOf(
                        Hint(R.drawable.symbol_add, "Toca un día y usa el botón ", "+"),
                        Hint(R.drawable.symbol_label, "Crea tus marcas en ", "Más opciones → Marcas"),
                        Hint(R.drawable.symbol_manage_search, "Busca lo anotado en la ", "Bitácora")
                    )
                )
                else -> IntroPage(
                    tag = "welcome_page_themes",
                    kicker = "Temas",
                    title = "Con el color que te guste",
                    body = "Tres temas oscuros y tres claros, todos pensados para leer el rol de un vistazo. " +
                        "Marino y oro viene de fábrica: su fondo negro gasta menos batería en pantallas OLED.",
                    illustration = { ThemesIllustration(themeMode, viewModel::setThemeMode) },
                    hints = listOf(Hint(R.drawable.symbol_palette, "Toca uno para probarlo o cámbialo en ", "Más opciones → Temas"))
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.l),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PageDots(pages, pager.currentPage, Modifier.weight(1f))
            Button(
                onClick = { if (last) viewModel.finishWelcome() else goTo(pager.currentPage + 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("welcome_next")
            ) { Text(if (last) "Empezar" else "Siguiente") }
        }
    }
}

/** Dónde se hace algo: el icono que la persona va a buscar y el camino, con el destino resaltado. */
private data class Hint(val icon: Int, val lead: String, val place: String)

@Composable
private fun IntroPage(
    tag: String,
    kicker: String,
    title: String,
    body: String,
    illustration: @Composable () -> Unit,
    hints: List<Hint>
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl).testTag(tag)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xl), contentAlignment = Alignment.Center) {
                illustration()
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(kicker.uppercase(localeCR), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp,
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(Spacing.s))
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(Spacing.m))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xl))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            hints.forEach { HintRow(it) }
        }
        Spacer(Modifier.height(Spacing.l))
    }
}

@Composable
private fun HintRow(hint: Hint) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(hint.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(Spacing.m))
        Text(
            buildAnnotatedString {
                append(hint.lead)
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(hint.place)
                }
            },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = "Página ${current + 1} de $count"; testTag = "welcome_dots" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(if (active) 24.dp else 8.dp, label = "dot")
            val color by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "dot"
            )
            Box(Modifier.height(8.dp).width(width).clip(CircleShape).background(color))
        }
    }
}

private val ExampleRole = RoleShortcuts.first { it.label == "2D-2N-4L" }

/** Dos semanas de un rol de días, noches y libres, con los colores del tema elegido. */
@Composable
private fun RolesIllustration() {
    val config = remember { ShiftConfig.DEFAULT.copy(base = ShiftPattern(ExampleRole.segments, "2026-11-30")) }
    val start = LocalDate.of(2026, 11, 29)
    val dates = remember { List(14) { start.plusDays(it.toLong()) } }
    val looks = remember(config) { dayLooks(dates, config) }
    val today = LocalDate.of(2026, 12, 3)
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Ejemplo: dos semanas de un rol de 2 días, 2 noches y 4 libres, cada día con su color"
        },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            listOf("D", "L", "K", "M", "J", "V", "S").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        for (week in 0 until 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (day in 0 until 7) {
                    val i = week * 7 + day
                    val colors = palette.of(looks[i])
                    val shape = Radius.control
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(shape).background(colors.background)
                            .then(if (dates[i] == today) Modifier.border(2.dp, colors.selection, shape) else Modifier)
                            .padding(5.dp)
                    ) {
                        Text("${dates[i].dayOfMonth}", color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.TopCenter))
                        looks[i].letter?.let {
                            Text(it, color = colors.text, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.BottomEnd))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.l, Alignment.CenterHorizontally)) {
            ExampleRole.segments.forEach { segment ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape)
                        .background(appearance.stateLegendColor(segment.colorIndex(), segment.isWork)))
                    Spacer(Modifier.width(6.dp))
                    Text(config.nameOf(segment), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Tres días con sus insignias y, debajo, cómo se ven en la Bitácora: una marca con su detalle
 * y un apunte con aviso, con las mismas tarjetas de la app.
 */
@Composable
private fun MarksIllustration() {
    val course = remember { MarkSuggestions[5].draft.toMark("course", 0) }
    val extra = remember { MarkSuggestions[2].draft.toMark("extra", 1) }
    val night = remember { MarkSuggestions[1].let { it.draft.toMark(it.id ?: "night", 2) } }
    val catalog = remember { MarkCatalog(listOf(course, extra, night)) }
    val entries = remember {
        listOf(
            DayNote("w1", "2026-12-15", "Primeros auxilios", markId = course.id, markHours = "08:00–16:00"),
            DayNote("w3", "2026-12-16", "Pagar el marchamo", reminderTime = "08:00")
        )
    }
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    // Cada día con su tramo del rol de ejemplo y lo que lleva: marcas y, el 16, el apunte con aviso.
    val days = listOf(
        Triple(15, ExampleRole.segments[0], listOf<@Composable () -> Unit>({ MarkBadge(course, size = 22.dp) })),
        Triple(16, ExampleRole.segments[0], listOf<@Composable () -> Unit>(
            { MarkBadge(extra, size = 22.dp) }, { NoteBadge(reminder = true, size = 22.dp) })),
        Triple(17, ExampleRole.segments[1], listOf<@Composable () -> Unit>({ MarkBadge(night, size = 22.dp) }))
    )
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Ejemplo: días con insignias de capacitación, horas extra, un aviso y guardia de noche, " +
                "y cómo se ven en la Bitácora"
        },
        verticalArrangement = Arrangement.spacedBy(Spacing.l)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            days.forEach { (number, segment, badges) ->
                val colors = palette.of(segment.isWork, segment.colorIndex())
                Box(Modifier.weight(1f).height(84.dp).clip(Radius.control).background(colors.background).padding(Spacing.s)) {
                    Text("$number", color = colors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopCenter))
                    Row(Modifier.align(Alignment.BottomStart), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        badges.forEach { it() }
                    }
                }
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.symbol_manage_search), contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text("Bitácora · Diciembre", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                CompositionLocalProvider(LocalMarkCatalog provides catalog) {
                    entries.forEach { DayEntryContent(it, maxTextLines = 1) }
                }
            }
        }
    }
}

/**
 * Los seis temas como muestras con sus propios colores: fondo, cuatro días y el nombre. Tocar uno
 * lo aplica y la presentación entera cambia con él.
 */
@Composable
private fun ThemesIllustration(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        ThemeMode.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                row.forEach { theme ->
                    ThemeSample(theme, theme == selected, Modifier.weight(1f)) { onSelect(theme) }
                }
            }
        }
    }
}

@Composable
private fun ThemeSample(theme: ThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val definition = remember(theme) { themeDefinition(theme) }
    val palette = remember(theme) { CellPalette(definition.calendar) }
    val shape = RoundedCornerShape(16.dp)
    // Trabajo, libre, trabajo y una noche: lo que más se ve de cada tema.
    val days = listOf(palette.of(true, ExampleRole.segments[0].colorIndex()), palette.of(false, ExampleRole.segments[2].colorIndex()),
        palette.of(true, ExampleRole.segments[1].colorIndex()), palette.of(false, ExampleRole.segments[2].colorIndex()))
    Column(
        modifier.clip(shape).background(definition.colors.background)
            .border(if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.s, vertical = Spacing.m)
            .testTag("welcome_${theme.testTag}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            days.forEachIndexed { index, colors ->
                Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(4.dp)).background(colors.background),
                    contentAlignment = Alignment.Center) {
                    Text("${index + 1}", color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(Spacing.s))
        Text(theme.displayName, color = definition.colors.onBackground, fontSize = 12.sp, lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center,
            minLines = 2, maxLines = 2)
    }
}
