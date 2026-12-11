package com.deskaod.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deskaod.app.data.AodThemeMode
import com.deskaod.app.ui.components.AgendaPanel
import com.deskaod.app.ui.components.LeftClockWeatherPanel
import com.deskaod.app.ui.components.RoutePickerDialog
import com.deskaod.app.ui.components.SettingsDialog
import com.deskaod.app.ui.components.TransitPanel
import com.deskaod.app.ui.theme.DeskPalette
import com.deskaod.app.ui.theme.deskPaletteFor

@Composable
fun DeskDashboardScreen(
    viewModel: DeskViewModel,
    isDreamMode: Boolean = false,
    onRequestCalendarPermission: () -> Unit = {},
    onOpenScreenSaverSettings: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val palette = deskPaletteFor(state.settings.themeMode)

    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val shiftX by animateDpAsState(
        targetValue = state.pixelShiftDpX.dp,
        animationSpec = tween(durationMillis = 1500),
        label = "pixelShiftX"
    )
    val shiftY by animateDpAsState(
        targetValue = state.pixelShiftDpY.dp,
        animationSpec = tween(durationMillis = 1500),
        label = "pixelShiftY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Subtle ambient midnight glow matching reference photo (disabled in Pure Black OLED mode)
        if (state.settings.themeMode == AodThemeMode.AMBIENT_GLASS) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                palette.ambientGlowTop.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            center = Offset(260f, 120f),
                            radius = 900f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                palette.ambientGlowBottom.copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            center = Offset(1600f, 900f),
                            radius = 950f
                        )
                    )
            )
        }

        // Main dashboard with subtle OLED pixel shift
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shiftX, y = shiftY)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val isLandscape = maxWidth > maxHeight
            val isWideLandscape = isLandscape && maxWidth >= 680.dp
            val isCompactHeight = maxHeight < 360.dp

            Column(modifier = Modifier.fillMaxSize()) {
                when {
                    isWideLandscape -> {
                        // 3-Column Desk Stand Layout (ideal for modern 19:9 / 20:9 Android phones in landscape)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LeftClockWeatherPanel(
                                clock = state.clock,
                                weather = state.weather,
                                battery = state.battery,
                                showSeconds = state.settings.showSeconds,
                                palette = palette,
                                compact = isCompactHeight,
                                onDistrictClick = { if (!isDreamMode) showSettings = true },
                                modifier = Modifier
                                    .weight(0.32f)
                                    .fillMaxHeight()
                            )

                            TransitPanel(
                                transitStates = state.transitStates,
                                palette = palette,
                                compact = isCompactHeight,
                                onSlotClick = { idx -> if (!isDreamMode) editingSlotIndex = idx },
                                modifier = Modifier
                                    .weight(0.39f)
                                    .fillMaxHeight()
                            )

                            AgendaPanel(
                                todayDate = state.todayDate,
                                selectedDate = state.selectedDate,
                                displayedMonth = state.displayedMonth,
                                calendarEvents = state.calendarEvents,
                                monthEventCounts = state.monthEventCounts,
                                hasCalendarPermission = state.hasCalendarPermission,
                                todos = state.todos,
                                panelMode = state.settings.calendarPanelMode,
                                compactMode = false,
                                palette = palette,
                                onPanelModeChange = viewModel::setCalendarPanelMode,
                                onSelectDate = viewModel::selectDate,
                                onChangeMonth = viewModel::changeMonth,
                                onGoToToday = viewModel::goToToday,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                onAddTodo = viewModel::addTodo,
                                onToggleTodo = viewModel::toggleTodo,
                                onDeleteTodo = viewModel::deleteTodo,
                                modifier = Modifier
                                    .weight(0.29f)
                                    .fillMaxHeight()
                            )
                        }
                    }

                    isLandscape -> {
                        // Compact 2-Column Landscape Layout (for smaller 16:9 phones)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LeftClockWeatherPanel(
                                clock = state.clock,
                                weather = state.weather,
                                battery = state.battery,
                                showSeconds = state.settings.showSeconds,
                                palette = palette,
                                compact = true,
                                onDistrictClick = { if (!isDreamMode) showSettings = true },
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight()
                            )

                            Column(
                                modifier = Modifier
                                    .weight(0.58f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TransitPanel(
                                    transitStates = state.transitStates,
                                    palette = palette,
                                    compact = true,
                                    onSlotClick = { idx -> if (!isDreamMode) editingSlotIndex = idx },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.65f)
                                )
                                AgendaPanel(
                                    todayDate = state.todayDate,
                                    selectedDate = state.selectedDate,
                                    displayedMonth = state.displayedMonth,
                                    calendarEvents = state.calendarEvents,
                                    monthEventCounts = state.monthEventCounts,
                                    hasCalendarPermission = state.hasCalendarPermission,
                                    todos = state.todos,
                                    panelMode = state.settings.calendarPanelMode,
                                    compactMode = true,
                                    palette = palette,
                                    onPanelModeChange = viewModel::setCalendarPanelMode,
                                    onSelectDate = viewModel::selectDate,
                                    onChangeMonth = viewModel::changeMonth,
                                    onGoToToday = viewModel::goToToday,
                                    onRequestCalendarPermission = onRequestCalendarPermission,
                                    onAddTodo = viewModel::addTodo,
                                    onToggleTodo = viewModel::toggleTodo,
                                    onDeleteTodo = viewModel::deleteTodo,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.35f)
                                )
                            }
                        }
                    }

                    else -> {
                        // Portrait Mode Fallback
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LeftClockWeatherPanel(
                                clock = state.clock,
                                weather = state.weather,
                                battery = state.battery,
                                showSeconds = state.settings.showSeconds,
                                palette = palette,
                                compact = false,
                                onDistrictClick = { if (!isDreamMode) showSettings = true },
                                modifier = Modifier.fillMaxWidth()
                            )

                            TransitPanel(
                                transitStates = state.transitStates,
                                palette = palette,
                                compact = false,
                                onSlotClick = { idx -> if (!isDreamMode) editingSlotIndex = idx },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(310.dp)
                            )

                            AgendaPanel(
                                todayDate = state.todayDate,
                                selectedDate = state.selectedDate,
                                displayedMonth = state.displayedMonth,
                                calendarEvents = state.calendarEvents,
                                monthEventCounts = state.monthEventCounts,
                                hasCalendarPermission = state.hasCalendarPermission,
                                todos = state.todos,
                                panelMode = state.settings.calendarPanelMode,
                                compactMode = false,
                                palette = palette,
                                onPanelModeChange = viewModel::setCalendarPanelMode,
                                onSelectDate = viewModel::selectDate,
                                onChangeMonth = viewModel::changeMonth,
                                onGoToToday = viewModel::goToToday,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                onAddTodo = viewModel::addTodo,
                                onToggleTodo = viewModel::toggleTodo,
                                onDeleteTodo = viewModel::deleteTodo,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Sleek Footer Bar (matches reference photo's calm bottom strip + quick bedside buttons)
                FooterBar(
                    note = state.clock.footerNote,
                    lastTransitUpdate = state.transitStates.firstOrNull()?.lastUpdatedText.orEmpty(),
                    isNightDim = state.settings.isNightDimActive,
                    isPureBlack = state.settings.themeMode == AodThemeMode.OLED_PURE_BLACK,
                    isDreamMode = isDreamMode,
                    palette = palette,
                    onToggleNightDim = viewModel::toggleNightDim,
                    onTogglePureBlack = viewModel::toggleThemeMode,
                    onRefresh = viewModel::refreshAll,
                    onOpenSettings = { showSettings = true }
                )
            }
        }

        // Extra Night Dim Veil (lets bedside phone go darker than hardware minimum brightness)
        if (state.settings.isNightDimActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = state.settings.nightDimOverlay))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { viewModel.toggleNightDim() }
                    )
            )
        }
    }

    // Route & Stop Picker Dialog
    editingSlotIndex?.let { idx ->
        val slot = state.settings.transitSlots.getOrNull(idx)
        if (slot != null) {
            RoutePickerDialog(
                slotIndex = idx,
                currentSlot = slot,
                repository = viewModel.transitRepository,
                onDismiss = { editingSlotIndex = null },
                onSelectSlot = { newSlot ->
                    viewModel.updateTransitSlot(idx, newSlot)
                    editingSlotIndex = null
                }
            )
        }
    }

    // Settings Dialog
    if (showSettings) {
        SettingsDialog(
            settings = state.settings,
            availableDistricts = state.weather.availableDistricts,
            hasCalendarPermission = state.hasCalendarPermission,
            onDismiss = { showSettings = false },
            onThemeChange = viewModel::setThemeMode,
            onOrientationChange = viewModel::setOrientationMode,
            onCalendarModeChange = viewModel::setCalendarPanelMode,
            onBrightnessChange = viewModel::setBrightness,
            onNightDimOverlayChange = viewModel::setNightDimOverlay,
            onPixelShiftChange = viewModel::setPixelShiftEnabled,
            onShowSecondsChange = viewModel::setShowSeconds,
            onDistrictChange = viewModel::updateWeatherDistrict,
            onEditSlot = { idx ->
                showSettings = false
                editingSlotIndex = idx
            },
            onRequestCalendarPermission = onRequestCalendarPermission,
            onOpenScreenSaverSettings = onOpenScreenSaverSettings
        )
    }
}

@Composable
private fun FooterBar(
    note: String,
    lastTransitUpdate: String,
    isNightDim: Boolean,
    isPureBlack: Boolean,
    isDreamMode: Boolean,
    palette: DeskPalette,
    onToggleNightDim: () -> Unit,
    onTogglePureBlack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (lastTransitUpdate.isNotBlank()) "HKT · 更新 $lastTransitUpdate" else "Asia/Hong_Kong",
            color = palette.textMuted.copy(alpha = 0.75f),
            fontSize = 10.sp,
            maxLines = 1
        )

        Text(
            text = note,
            color = palette.textSecondary.copy(alpha = 0.8f),
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )

        if (!isDreamMode) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FooterActionIcon(
                    palette = palette,
                    active = isNightDim,
                    onClick = onToggleNightDim
                ) {
                    Icon(
                        imageVector = if (isNightDim) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "夜間微光",
                        tint = if (isNightDim) palette.accentAmber else palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }

                FooterActionIcon(
                    palette = palette,
                    active = isPureBlack,
                    onClick = onTogglePureBlack
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Contrast,
                        contentDescription = "純黑 OLED",
                        tint = if (isPureBlack) palette.accentCyan else palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }

                FooterActionIcon(
                    palette = palette,
                    active = false,
                    onClick = onRefresh
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "立即更新",
                        tint = palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }

                FooterActionIcon(
                    palette = palette,
                    active = false,
                    onClick = onOpenSettings
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "設定",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterActionIcon(
    palette: DeskPalette,
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (active) palette.accentBlue.copy(alpha = 0.22f) else palette.pillBackground)
            .border(1.dp, if (active) palette.accentBlue.copy(alpha = 0.6f) else palette.pillBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
