package com.deskaod.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deskaod.app.data.CalendarEventItem
import com.deskaod.app.data.CalendarPanelMode
import com.deskaod.app.data.HK_PUBLIC_HOLIDAYS
import com.deskaod.app.data.TodoItem
import com.deskaod.app.ui.theme.DeskPalette
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Date
import java.util.Locale

@Composable
fun AgendaPanel(
    todayDate: LocalDate,
    selectedDate: LocalDate,
    displayedMonth: YearMonth,
    calendarEvents: List<CalendarEventItem>,
    monthEventCounts: Map<LocalDate, Int>,
    hasCalendarPermission: Boolean,
    todos: List<TodoItem>,
    panelMode: CalendarPanelMode,
    compactMode: Boolean,
    palette: DeskPalette,
    onPanelModeChange: (CalendarPanelMode) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onChangeMonth: (Long) -> Unit,
    onGoToToday: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onAddTodo: (title: String, timeLabel: String, forDate: LocalDate) -> Unit,
    onToggleTodo: (String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val nowMillis = System.currentTimeMillis()
    val isViewingToday = selectedDate == todayDate
    val selectedIso = selectedDate.toString()

    // Todos belonging to the selected date (blank dateIso items show on today)
    val visibleTodos = remember(todos, selectedDate, todayDate) {
        todos.filter { td ->
            if (isViewingToday) {
                td.dateIso.isBlank() || td.dateIso == selectedIso
            } else {
                td.dateIso == selectedIso
            }
        }
    }

    // Dates in the displayed month that have local todos (for dot indicators!)
    val todoDatesInMonth = remember(todos, displayedMonth, todayDate) {
        todos.mapNotNull { td ->
            if (td.isDone) return@mapNotNull null
            if (td.dateIso.isBlank()) todayDate
            else runCatching { LocalDate.parse(td.dateIso) }.getOrNull()
        }.filter { YearMonth.from(it) == displayedMonth }.toSet()
    }

    val selectedHoliday = HK_PUBLIC_HOLIDAYS[selectedIso]
    val effectiveMode = if (compactMode && panelMode == CalendarPanelMode.SPLIT) {
        CalendarPanelMode.AGENDA
    } else {
        panelMode
    }

    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.cardBackground)
            .border(1.dp, palette.cardBorder, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Mode Segmented Tabs (雙顯 / 月曆 / 日程) + Add Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CalendarPanelMode.entries.forEach { mode ->
                        val active = effectiveMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) palette.accentBlue.copy(alpha = 0.30f) else Color.Transparent)
                                .clickable { onPanelModeChange(mode) }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = mode.shortLabel,
                                color = if (active) palette.textPrimary else palette.textMuted,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (!isViewingToday || displayedMonth != YearMonth.from(todayDate)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(palette.accentCyan.copy(alpha = 0.18f))
                                .clickable(onClick = onGoToToday)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "返今日",
                                color = palette.accentCyan,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(palette.pillBackground)
                            .border(1.dp, palette.pillBorder, CircleShape)
                            .clickable { showAddDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "新增待辦",
                            tint = palette.accentCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 1. MONTHLY CALENDAR SECTION (shown in SPLIT or MONTH mode)
            if (effectiveMode == CalendarPanelMode.SPLIT || effectiveMode == CalendarPanelMode.MONTH) {
                MonthlyCalendarGrid(
                    displayedMonth = displayedMonth,
                    todayDate = todayDate,
                    selectedDate = selectedDate,
                    monthEventCounts = monthEventCounts,
                    todoDatesInMonth = todoDatesInMonth,
                    expanded = effectiveMode == CalendarPanelMode.MONTH,
                    palette = palette,
                    onChangeMonth = onChangeMonth,
                    onSelectDate = onSelectDate,
                    modifier = if (effectiveMode == CalendarPanelMode.MONTH) {
                        Modifier.fillMaxWidth().weight(1f)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
            }

            // Divider between Monthly Calendar and Agenda in SPLIT mode
            if (effectiveMode == CalendarPanelMode.SPLIT) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 5.dp),
                    thickness = 0.8.dp,
                    color = palette.divider
                )
            }

            // 2. SELECTED DAY AGENDA & TODOS (shown in SPLIT or AGENDA mode; compact holiday strip in MONTH mode)
            if (effectiveMode == CalendarPanelMode.MONTH) {
                // Bottom Selected-Day Summary Strip under full-height calendar
                val dateLabel = if (isViewingToday) {
                    "今日 (${selectedDate.monthValue}/${selectedDate.dayOfMonth})"
                } else {
                    "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日"
                }
                val summary = buildString {
                    append(dateLabel)
                    if (selectedHoliday != null) append(" · 🇭🇰 $selectedHoliday")
                    val totalItems = calendarEvents.size + visibleTodos.count { !it.isDone }
                    if (totalItems > 0) append(" · ${totalItems}項行程")
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .clickable { onPanelModeChange(CalendarPanelMode.SPLIT) }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = summary,
                        color = if (selectedHoliday != null) palette.accentRed else palette.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                // Selected Date Mini Sub-Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(
                                if (isViewingToday) "今日行程"
                                else "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 行程"
                            )
                            if (selectedHoliday != null) append(" · $selectedHoliday")
                        },
                        color = if (selectedHoliday != null) palette.accentRed else palette.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val pendingCount = calendarEvents.size + visibleTodos.count { !it.isDone }
                    Text(
                        text = "${pendingCount}項",
                        color = palette.accentBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                // Connect Calendar Prompt if not yet granted (compact)
                if (!hasCalendarPermission && effectiveMode == CalendarPanelMode.AGENDA) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentBlue.copy(alpha = 0.14f))
                            .border(1.dp, palette.accentBlue.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .clickable(onClick = onRequestCalendarPermission)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "📅 點擊連結手機日曆，同步每月行程",
                            color = palette.accentBlue,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (calendarEvents.isEmpty() && visibleTodos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (!hasCalendarPermission && effectiveMode == CalendarPanelMode.SPLIT) {
                                "暫無事項 · 點此連結日曆"
                            } else {
                                "呢日暫無日程 ✨"
                            },
                            color = if (!hasCalendarPermission && effectiveMode == CalendarPanelMode.SPLIT) {
                                palette.accentBlue
                            } else {
                                palette.textMuted
                            },
                            fontSize = 10.5.sp,
                            modifier = if (!hasCalendarPermission && effectiveMode == CalendarPanelMode.SPLIT) {
                                Modifier.clickable(onClick = onRequestCalendarPermission)
                            } else {
                                Modifier
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(calendarEvents, key = { "cal_${it.id}_${it.startMillis}" }) { event ->
                            val isOngoing = isViewingToday && !event.isAllDay && nowMillis in event.startMillis..event.endMillis
                            val isPast = isViewingToday && !event.isAllDay && nowMillis > event.endMillis
                            val timeText = if (event.isAllDay) {
                                "全日"
                            } else {
                                timeFormatter.format(Date(event.startMillis))
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isOngoing) palette.accentCyan.copy(alpha = 0.14f)
                                        else Color.White.copy(alpha = 0.04f)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            when {
                                                isOngoing -> palette.accentCyan
                                                isPast -> palette.textMuted.copy(alpha = 0.45f)
                                                else -> palette.accentBlue
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = event.title,
                                        color = if (isPast) palette.textMuted else palette.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isOngoing) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(timeText)
                                            if (isOngoing) append(" · 進行中")
                                            if (event.location.isNotBlank()) append(" · ${event.location}")
                                        },
                                        color = if (isOngoing) palette.accentCyan else palette.textMuted,
                                        fontSize = 9.5.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        items(visibleTodos, key = { "todo_${it.id}" }) { todo ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .clickable { onToggleTodo(todo.id) }
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(if (todo.isDone) palette.accentGreen else Color.Transparent)
                                        .border(
                                            1.2.dp,
                                            if (todo.isDone) palette.accentGreen else palette.textMuted,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (todo.isDone) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF04130D),
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = todo.title,
                                        color = if (todo.isDone) palette.textMuted else palette.textPrimary,
                                        fontSize = 11.sp,
                                        textDecoration = if (todo.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (todo.timeLabel.isNotBlank()) {
                                        Text(
                                            text = todo.timeLabel,
                                            color = palette.textMuted,
                                            fontSize = 9.sp,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            maxLines = 1
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "刪除",
                                    tint = palette.textMuted.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clickable { onDeleteTodo(todo.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTodoDialog(
            targetDateLabel = if (isViewingToday) "今日" else "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日",
            onDismiss = { showAddDialog = false },
            onConfirm = { title, time ->
                onAddTodo(title, time, selectedDate)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun MonthlyCalendarGrid(
    displayedMonth: YearMonth,
    todayDate: LocalDate,
    selectedDate: LocalDate,
    monthEventCounts: Map<LocalDate, Int>,
    todoDatesInMonth: Set<LocalDate>,
    expanded: Boolean,
    palette: DeskPalette,
    onChangeMonth: (Long) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekdays = listOf("日", "一", "二", "三", "四", "五", "六")
    val firstDayOfMonth = displayedMonth.atDay(1)
    // Sunday = 0, Monday = 1, ..., Saturday = 6
    val leadingBlanks = firstDayOfMonth.dayOfWeek.value % 7
    val daysInMonth = displayedMonth.lengthOfMonth()

    val cells = remember(displayedMonth) {
        buildList<LocalDate?> {
            repeat(leadingBlanks) { add(null) }
            for (d in 1..daysInMonth) {
                add(displayedMonth.atDay(d))
            }
            while (size % 7 != 0) add(null)
        }
    }
    val weeks = remember(cells) { cells.chunked(7) }

    Column(
        modifier = modifier,
        verticalArrangement = if (expanded) Arrangement.SpaceBetween else Arrangement.spacedBy(2.dp)
    ) {
        // Month Header with Prev / Next buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "上個月",
                tint = palette.textMuted,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable { onChangeMonth(-1) }
            )

            Text(
                text = "${displayedMonth.year}年${displayedMonth.monthValue}月",
                color = palette.textPrimary,
                fontSize = if (expanded) 13.sp else 11.5.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "下個月",
                tint = palette.textMuted,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable { onChangeMonth(1) }
            )
        }

        // Weekday Labels Row (Sun..Sat)
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEachIndexed { idx, wd ->
                Text(
                    text = wd,
                    color = if (idx == 0) palette.accentRed.copy(alpha = 0.85f) else palette.textMuted,
                    fontSize = if (expanded) 10.sp else 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Calendar Week Rows
        weeks.forEach { week ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (expanded) Modifier.weight(1f) else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        val isToday = date == todayDate
                        val isSelected = date == selectedDate
                        val isSunday = date.dayOfWeek == DayOfWeek.SUNDAY
                        val isHoliday = HK_PUBLIC_HOLIDAYS.containsKey(date.toString())
                        val hasCalEvent = (monthEventCounts[date] ?: 0) > 0
                        val hasTodo = date in todoDatesInMonth

                        val bgColor = when {
                            isToday -> palette.accentCyan
                            isSelected -> palette.accentBlue.copy(alpha = 0.35f)
                            else -> Color.Transparent
                        }
                        val textColor = when {
                            isToday -> Color(0xFF04131A)
                            isHoliday || isSunday -> palette.accentRed
                            isSelected -> palette.textPrimary
                            else -> palette.textSecondary
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bgColor)
                                .then(
                                    if (isSelected && !isToday) {
                                        Modifier.border(1.dp, palette.accentBlue, RoundedCornerShape(6.dp))
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelectDate(date) }
                                .padding(vertical = if (expanded) 4.dp else 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "${date.dayOfMonth}",
                                color = textColor,
                                fontSize = if (expanded) 12.sp else 10.sp,
                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                            // Tiny event / holiday indicator dot
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.height(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasCalEvent) {
                                    Box(
                                        modifier = Modifier
                                            .size(3.5.dp)
                                            .clip(CircleShape)
                                            .background(if (isToday) Color(0xFF04131A) else palette.accentBlue)
                                    )
                                }
                                if (hasTodo) {
                                    Box(
                                        modifier = Modifier
                                            .size(3.5.dp)
                                            .clip(CircleShape)
                                            .background(if (isToday) Color(0xFF04131A) else palette.accentGreen)
                                    )
                                }
                                if (isHoliday && !hasCalEvent && !hasTodo) {
                                    Box(
                                        modifier = Modifier
                                            .size(3.dp)
                                            .clip(CircleShape)
                                            .background(if (isToday) Color(0xFF04131A) else palette.accentRed.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTodoDialog(
    targetDateLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增「$targetDateLabel」待辦", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("要做咩？") },
                    placeholder = { Text("例如：買餸、交電費、覆客") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("時間（可選）") },
                    placeholder = { Text("例如：14:30 或 今晚") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onConfirm(title, time) },
                enabled = title.isNotBlank()
            ) {
                Text("加入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
