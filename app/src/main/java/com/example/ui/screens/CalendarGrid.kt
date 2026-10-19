package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.ShiftConfig
import com.example.ui.calendar.CENTER_PAGE
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.calendar.TOTAL_MONTH_PAGES
import com.example.ui.calendar.monthForPage
import com.example.ui.calendar.pagesBetween
import com.example.ui.theme.ShiftPalette
import com.example.ui.calendar.panelHeightForAnchor
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.CRHolidayConfig
import com.example.utils.PayDayConfig
import com.example.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.*
import kotlinx.coroutines.launch

@Composable
internal fun CalendarDaysGrid(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isExpanded: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val daysOfWeek = remember(Unit) { listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb") }
    // Base costosa (turno + feriado) solo depende de mes+config.
    // El detalle del día NO la invalida -> el swipe no recalcula Easter ni parses.
    val baseDays = remember(currentMonth, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
        val firstDay = LocalDate.of(currentMonth.year, currentMonth.month, 1)
        val startOfWeekOffset = firstDay.dayOfWeek.value % 7
        val startGridDate = firstDay.minusDays(startOfWeekOffset.toLong())
        val dates = List(42) { index -> startGridDate.plusDays(index.toLong()) }
        val isWorkList = ShiftCalculator.calculateGridIsWork(dates, config)
        List(42) { i ->
            val d = dates[i]
            DayCellData(d, isWorkList[i], CRHolidayConfig.getHolidayForDate(d), PayDayConfig.getPayInfo(d))
        }
    }
    // Paleta fija (ShiftPalette): sin 42×luminance por frame.
    val workBg = remember(ShiftPalette.WorkBgArgb) { Color(ShiftPalette.WorkBgArgb) }
    val freeBg = remember(ShiftPalette.FreeBgArgb) { Color(ShiftPalette.FreeBgArgb) }
    val workText: Color = remember(ShiftPalette.WorkTextArgb) { Color(ShiftPalette.WorkTextArgb) }
    val freeText: Color = remember(ShiftPalette.FreeTextArgb) { Color(ShiftPalette.FreeTextArgb) }

    Column(
        modifier = modifier
            .testTag("calendar_grid")
            .semantics {
                contentDescription = "Calendario de ${currentMonth.month.getDisplayName(TextStyle.FULL, localeCR)} de ${currentMonth.year}"
            }
            .padding(horizontal = 4.dp)
    ) {
        // Week days row
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        for (row in 0 until 6) {
            val rowModifier = if (isExpanded) {
                Modifier.weight(1f).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth()
            }
            Row(modifier = rowModifier) {
                for (col in 0 until 7) {
                    val idx = row * 7 + col
                    val (date, isWork, holidayName, payInfo) = baseDays[idx]
                    val isSelected = date == selectedDate
                    // Selección y colores actualizan el nodo; no deben destruirlo
                    // (se perdían foco, interacción y nodos de layout en cada tap).
                    key(date) {
                    CalendarDayCell(
                        date = date,
                        currentMonth = currentMonth,
                        isSelected = isSelected,
                        today = today,
                        bgColor = if (isWork) workBg else freeBg,
                        textColor = if (isWork) workText else freeText,
                        dayLabel = if (isWork) config.workLabel else config.freeLabel,
                        holidayName = holidayName,
                        payInfo = payInfo,
                        onDayClick = onDayClick,
                        isExpanded = isExpanded
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.CalendarDayCell(
    date: LocalDate,
    currentMonth: YearMonth,
    isSelected: Boolean,
    today: LocalDate,
    bgColor: Color,
    textColor: Color,
    dayLabel: String,
    holidayName: String?,
    payInfo: String?,
    onDayClick: (LocalDate) -> Unit,
    isExpanded: Boolean
) {
    val isCurrentMonth = date.month == currentMonth.month && date.year == currentMonth.year
    val isToday = date == today
    val finalBgColor = if (isCurrentMonth) bgColor else bgColor.copy(alpha = 0.35f)
    val finalTextColor = if (isCurrentMonth) textColor else textColor.copy(alpha = 0.5f)
    val hasHolidayDot = holidayName != null
    val hasPayBadge = payInfo != null
    val fullDate = remember(date) {
        "Día ${date.dayOfMonth}, ${date.month.getDisplayName(TextStyle.FULL, localeCR)} de ${date.year}"
    }
    // Border solo cuando hace falta: evita capa de dibujo en las 42 celdas.
    var cellMod = (if (isExpanded) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f).aspectRatio(1f))
        .padding(1.5.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(finalBgColor)
        .clickable(role = Role.Button, onClickLabel = "Ver detalle del día") { onDayClick(date) }
        .semantics {
            selected = isSelected
            contentDescription = "$fullDate, $dayLabel" +
                (holidayName?.let { ", feriado $it" } ?: "") +
                (payInfo?.let { ", pago $it" } ?: "") +
                if (isSelected) ", seleccionado" else ""
        }
    if (isSelected) {
        cellMod = cellMod.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
    } else if (isToday) {
        cellMod = cellMod.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
    }

    Box(
        modifier = cellMod
    ) {
        if (hasPayBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 4.dp)
                    .testTag("pay_marker")
                    .size(6.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color(0xFF2E9E57))
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = finalTextColor,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            // Grid minimalista: dot de feriado con borde (forma, no solo color).
            if (hasHolidayDot) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HolidayMarker()
                }
            }
        }
    }
}

@Composable
private fun HolidayMarker() {
    Box(
        modifier = Modifier
            .size(6.dp)
            .testTag("holiday_marker")
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
    )
}

private data class DayCellData(val date: LocalDate, val isWork: Boolean, val holidayName: String?, val payInfo: String?)
