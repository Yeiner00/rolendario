package io.github.yeiner00.rolendario.ui.screens

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
                modifier = Modifier.alpha(if (last) 0f else 1f).testTag("welcome_skip")) { Text(stringResource(R.string.welcome_skip)) }
        }
        HorizontalPager(pager, Modifier.weight(1f).testTag("welcome_pager"), verticalAlignment = Alignment.Top) { page ->
            when (page) {
                0 -> IntroPage(
                    tag = "welcome_page_roles",
                    kicker = stringResource(R.string.welcome_roles_kicker),
                    title = stringResource(R.string.welcome_roles_title),
                    body = stringResource(R.string.welcome_roles_body),
                    illustration = { RolesIllustration() },
                    hints = listOf(
                        Hint(R.drawable.symbol_more_vert, R.string.welcome_hint_role, R.string.welcome_place_role),
                        Hint(R.drawable.symbol_flag, R.string.welcome_hint_holidays, R.string.welcome_place_holidays),
                        Hint(R.drawable.symbol_payments, R.string.welcome_hint_pays, R.string.welcome_place_pays)
                    )
                )
                1 -> IntroPage(
                    tag = "welcome_page_marks",
                    kicker = stringResource(R.string.welcome_marks_kicker),
                    title = stringResource(R.string.welcome_marks_title),
                    body = stringResource(R.string.welcome_marks_body),
                    illustration = { MarksIllustration() },
                    hints = listOf(
                        Hint(R.drawable.symbol_add, R.string.welcome_hint_add, R.string.welcome_place_add),
                        Hint(R.drawable.symbol_label, R.string.welcome_hint_marks, R.string.welcome_place_marks),
                        Hint(R.drawable.symbol_manage_search, R.string.welcome_hint_logbook, R.string.menu_logbook)
                    )
                )
                else -> IntroPage(
                    tag = "welcome_page_themes",
                    kicker = stringResource(R.string.themes),
                    title = stringResource(R.string.welcome_themes_title),
                    body = stringResource(R.string.welcome_themes_body),
                    illustration = { ThemesIllustration(themeMode, viewModel::setThemeMode) },
                    hints = listOf(Hint(R.drawable.symbol_palette, R.string.welcome_hint_themes, R.string.welcome_place_themes))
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
            ) { Text(stringResource(if (last) R.string.welcome_start else R.string.welcome_next)) }
        }
    }
}

/** Dónde se hace algo: el icono que la persona va a buscar y el camino, con el destino resaltado. */
private data class Hint(val icon: Int, @StringRes val lead: Int, @StringRes val place: Int)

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
        Text(kicker.uppercase(appLocale), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp,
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
        val lead = stringResource(hint.lead)
        val place = stringResource(hint.place)
        Text(
            buildAnnotatedString {
                append(lead)
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(place)
                }
            },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val pageDescription = stringResource(R.string.a11y_page_of, current + 1, count)
    Row(
        modifier.clearAndSetSemantics { contentDescription = pageDescription; testTag = "welcome_dots" },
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

/** El atajo de días, noches y libres, con los nombres en el idioma de la app. */
@Composable
private fun exampleRole(): RoleShortcut {
    val resources = LocalResources.current
    return remember(resources) { roleShortcuts(resources).first { it.key == "2D-2N-4L" } }
}

/** Dos semanas de un rol de días, noches y libres, con los colores del tema elegido. */
@Composable
private fun RolesIllustration() {
    val exampleRole = exampleRole()
    val config = remember(exampleRole) { ShiftConfig.DEFAULT.copy(base = ShiftPattern(exampleRole.segments, "2026-11-30")) }
    val start = LocalDate.of(2026, 11, 29)
    val dates = remember { List(14) { start.plusDays(it.toLong()) } }
    val looks = remember(config) { dayLooks(dates, config) }
    val today = LocalDate.of(2026, 12, 3)
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    val rolesDescription = stringResource(R.string.a11y_welcome_roles_example)
    val initials = stringArrayResource(R.array.weekdays_initial)
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = rolesDescription },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            initials.forEach {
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
            exampleRole.segments.forEach { segment ->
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
    val resources = LocalResources.current
    val exampleRole = exampleRole()
    val suggestions = remember(resources) { markSuggestions(resources) }
    val course = remember(suggestions) { suggestions[5].draft.toMark("course", 0) }
    val extra = remember(suggestions) { suggestions[2].draft.toMark("extra", 1) }
    val night = remember(suggestions) { suggestions[1].let { it.draft.toMark(it.id ?: "night", 2) } }
    val catalog = remember(course, extra, night) { MarkCatalog(listOf(course, extra, night)) }
    val entries = remember(resources, course) {
        listOf(
            DayNote("w1", "2026-12-15", resources.getString(R.string.welcome_example_course), markId = course.id, markHours = "08:00–16:00"),
            DayNote("w3", "2026-12-16", resources.getString(R.string.welcome_example_note), reminderTime = "08:00")
        )
    }
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    // Cada día con su tramo del rol de ejemplo y lo que lleva: marcas y, el 16, el apunte con aviso.
    val days = listOf(
        Triple(15, exampleRole.segments[0], listOf<@Composable () -> Unit>({ MarkBadge(course, size = 22.dp) })),
        Triple(16, exampleRole.segments[0], listOf<@Composable () -> Unit>(
            { MarkBadge(extra, size = 22.dp) }, { NoteBadge(reminder = true, size = 22.dp) })),
        Triple(17, exampleRole.segments[1], listOf<@Composable () -> Unit>({ MarkBadge(night, size = 22.dp) }))
    )
    val marksDescription = stringResource(R.string.a11y_welcome_marks_example)
    val logbookTitle = stringResource(R.string.welcome_logbook_december)
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = marksDescription },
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
                    Text(logbookTitle, style = MaterialTheme.typography.labelLarge,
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
    val segments = exampleRole().segments
    val days = listOf(palette.of(true, segments[0].colorIndex()), palette.of(false, segments[2].colorIndex()),
        palette.of(true, segments[1].colorIndex()), palette.of(false, segments[2].colorIndex()))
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
        Text(stringResource(theme.nameRes), color = definition.colors.onBackground, fontSize = 12.sp, lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center,
            minLines = 2, maxLines = 2)
    }
}
