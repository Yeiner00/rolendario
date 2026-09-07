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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.calendar.panelHeightForAnchor
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.CRHolidayConfig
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
    modifier: Modifier = Modifier
) {
    val daysOfWeek = remember { listOf("Dom", "Lun", "Mar", "MiÃ©", "Jue", "Vie", "SÃ¡b") }
    val today = remember { LocalDate.now() }
    // Base costosa (turno + feriado) solo depende de mes+config.
    // Eventos/anotaciones NO la invalidan -> el swipe no recalcula Easter ni parses.
    val baseDays = remember(currentMonth, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
        val firstDay = LocalDate.of(currentMonth.year, currentMonth.month, 1)
        val startOfWeekOffset = firstDay.dayOfWeek.value % 7
        val startGridDate = firstDay.minusDays(startOfWeekOffset.toLong())
        val dates = List(42) { index -> startGridDate.plusDays(index.toLong()) }
        val isWorkList = ShiftCalculator.calculateGridIsWork(dates, config)
        List(42) { i ->
            Triple(dates[i], isWorkList[i], CRHolidayConfig.getHolidayForDate(dates[i]))
        }
    }
    // Colores y texto calculados UNA vez por config (no 42Ã—luminance por frame).
    val workBg = remember(config.workColorArgb) { Color(config.workColorArgb) }
    val freeBg = remember(config.freeColorArgb) { Color(config.freeColorArgb) }
    val workText: Color = remember(workBg) {
        if (workBg.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
    }
    val freeText: Color = remember(freeBg) {
        if (freeBg.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
    }

    Column(
        modifier = modifier
            .testTag("calendar_grid")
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
                    val (date, isWork, holidayName) = baseDays[idx]
                    val isSelected = date == selectedDate
                    key(date, isWork, holidayName, isSelected) {
                    CalendarDayCell(
                        date = date,
                        currentMonth = currentMonth,
                        isSelected = isSelected,
                        today = today,
                        bgColor = if (isWork) workBg else freeBg,
                        textColor = if (isWork) workText else freeText,
                        isWork = isWork,
                        holidayName = holidayName,
                        onDayClick = onDayClick,
                        modifier = if (isExpanded) {
                            Modifier.weight(1f).fillMaxHeight()
                        } else {
                            Modifier.weight(1f).aspectRatio(1f)
                        }
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    currentMonth: YearMonth,
    isSelected: Boolean,
    today: LocalDate,
    bgColor: Color,
    textColor: Color,
    isWork: Boolean,
    holidayName: String?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentMonth = date.month == currentMonth.month && date.year == currentMonth.year
    val isToday = date == today
    val finalBgColor = if (isCurrentMonth) bgColor else bgColor.copy(alpha = 0.35f)
    val finalTextColor = if (isCurrentMonth) textColor else textColor.copy(alpha = 0.5f)
    val hasHolidayDot = holidayName != null
    // Border solo cuando hace falta: evita capa de dibujo en las 42 celdas.
    var cellMod = modifier
        .padding(1.5.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(finalBgColor)
        .clickable(role = Role.Button, onClickLabel = "Ver detalle del dÃ­a") { onDayClick(date) }
        .semantics {
            contentDescription = "DÃ­a ${date.dayOfMonth}, ${if (isWork) "trabajo" else "libre"}" +
                (holidayName?.let { ", feriado $it" } ?: "") +
                if (isSelected) ", seleccionado" else ""
        }
    if (isSelected) {
        cellMod = cellMod.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
    } else if (isToday) {
        cellMod = cellMod.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
    }

    Box(
        modifier = cellMod,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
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

            // Grid minimalista: solo dot de feriado.
            if (hasHolidayDot) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DotIndicator(MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DotIndicator(color: Color) {
    Box(
        modifier = Modifier
            .size(5.dp)
            .padding(horizontal = 0.5.dp)
            .clip(CircleShape)
            .background(color)
    )
}
