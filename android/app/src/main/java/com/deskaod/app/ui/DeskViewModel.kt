package com.deskaod.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deskaod.app.data.AodThemeMode
import com.deskaod.app.data.AppSettings
import com.deskaod.app.data.BatteryMonitor
import com.deskaod.app.data.BatteryState
import com.deskaod.app.data.CalendarEventItem
import com.deskaod.app.data.CalendarPanelMode
import com.deskaod.app.data.CalendarRepository
import com.deskaod.app.data.OrientationMode
import com.deskaod.app.data.SettingsStore
import com.deskaod.app.data.TodoItem
import com.deskaod.app.data.TransitRepository
import com.deskaod.app.data.TransitSlot
import com.deskaod.app.data.TransitSlotState
import com.deskaod.app.data.WeatherRepository
import com.deskaod.app.data.WeatherState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class ClockUiState(
    val hourMinute: String = "--:--",
    val seconds: String = "--",
    val dateLine: String = "",
    val footerNote: String = ""
)

data class DeskUiState(
    val clock: ClockUiState = ClockUiState(),
    val battery: BatteryState = BatteryState(),
    val weather: WeatherState = WeatherState(),
    val transitStates: List<TransitSlotState> = emptyList(),
    val todayDate: LocalDate = LocalDate.now(ZoneId.of("Asia/Hong_Kong")),
    val selectedDate: LocalDate = LocalDate.now(ZoneId.of("Asia/Hong_Kong")),
    val displayedMonth: YearMonth = YearMonth.now(ZoneId.of("Asia/Hong_Kong")),
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val monthEventCounts: Map<LocalDate, Int> = emptyMap(),
    val hasCalendarPermission: Boolean = false,
    val todos: List<TodoItem> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val pixelShiftDpX: Float = 0f,
    val pixelShiftDpY: Float = 0f,
    val isRefreshingAll: Boolean = false
)

class DeskViewModel(application: Application) : AndroidViewModel(application) {

    val transitRepository = TransitRepository()
    private val weatherRepository = WeatherRepository()
    private val calendarRepository = CalendarRepository(application)
    private val batteryMonitor = BatteryMonitor(application)
    private val settingsStore = SettingsStore(application)

    private val hkZone = ZoneId.of("Asia/Hong_Kong")
    private val hhmmFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val ssFormatter = DateTimeFormatter.ofPattern("ss")
    private val hhmmssFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<DeskUiState> = _uiState.asStateFlow()

    private val shiftPath = listOf(
        0f to 0f, 3f to 1f, 5f to 3f, 2f to 5f,
        -2f to 4f, -5f to 2f, -4f to -2f, -1f to -5f,
        3f to -4f, 5f to -1f, 1f to 2f, -3f to 0f
    )
    private var shiftStep = 0

    init {
        startClockLoop()
        observeBattery()
        startTransitLoop()
        startWeatherLoop()
        startCalendarLoop()
        startPixelShiftLoop()
    }

    private fun buildInitialState(): DeskUiState {
        val savedSettings = settingsStore.loadSettings()
        val savedTodos = settingsStore.loadTodos()
        val today = LocalDate.now(hkZone)
        return DeskUiState(
            clock = buildClockState(),
            weather = WeatherState(district = savedSettings.weatherDistrict, isLoading = true),
            transitStates = savedSettings.transitSlots.map { TransitSlotState(slot = it, isLoading = true) },
            todayDate = today,
            selectedDate = today,
            displayedMonth = YearMonth.from(today),
            hasCalendarPermission = calendarRepository.hasCalendarPermission(),
            todos = savedTodos,
            settings = savedSettings
        )
    }

    private fun buildClockState(): ClockUiState {
        val now = LocalDateTime.now(hkZone)
        val weekdayTc = when (now.dayOfWeek) {
            DayOfWeek.MONDAY -> "星期一"
            DayOfWeek.TUESDAY -> "星期二"
            DayOfWeek.WEDNESDAY -> "星期三"
            DayOfWeek.THURSDAY -> "星期四"
            DayOfWeek.FRIDAY -> "星期五"
            DayOfWeek.SATURDAY -> "星期六"
            DayOfWeek.SUNDAY -> "星期日"
        }
        val dateStr = "${now.year}年${now.monthValue}月${now.dayOfMonth}日 $weekdayTc"
        val note = when (now.hour) {
            in 0..5 -> "🌙 夜深了，早啲休息，聽日再努力。"
            in 6..11 -> "☀️ 早晨！出門前記得望實巴士同天氣。"
            in 12..17 -> "🌤️ 保持節奏，今日行程一切順利。"
            in 18..21 -> "🌆 辛苦晒！放工返到屋企放鬆吓。"
            else -> "🌙 今日已經做得好好，休息同樣重要。"
        }
        return ClockUiState(
            hourMinute = now.format(hhmmFormatter),
            seconds = now.format(ssFormatter),
            dateLine = dateStr,
            footerNote = note
        )
    }

    private fun startClockLoop() {
        viewModelScope.launch {
            while (isActive) {
                val nowDate = LocalDate.now(hkZone)
                val prev = _uiState.value
                val rolledOverMidnight = nowDate != prev.todayDate
                _uiState.update { state ->
                    if (rolledOverMidnight) {
                        val wasOnToday = state.selectedDate == state.todayDate
                        val wasOnCurrentMonth = state.displayedMonth == YearMonth.from(state.todayDate)
                        state.copy(
                            clock = buildClockState(),
                            todayDate = nowDate,
                            selectedDate = if (wasOnToday) nowDate else state.selectedDate,
                            displayedMonth = if (wasOnCurrentMonth) YearMonth.from(nowDate) else state.displayedMonth
                        )
                    } else {
                        state.copy(clock = buildClockState())
                    }
                }
                if (rolledOverMidnight) {
                    refreshCalendar()
                }
                delay(1000L)
            }
        }
    }

    private fun observeBattery() {
        viewModelScope.launch {
            batteryMonitor.observeBattery().collect { bat ->
                _uiState.update { it.copy(battery = bat) }
            }
        }
    }

    private fun startTransitLoop() {
        viewModelScope.launch {
            while (isActive) {
                refreshTransit()
                delay(30_000L)
            }
        }
    }

    private fun startWeatherLoop() {
        viewModelScope.launch {
            while (isActive) {
                refreshWeather()
                delay(15 * 60_000L)
            }
        }
    }

    private fun startCalendarLoop() {
        viewModelScope.launch {
            while (isActive) {
                refreshCalendar()
                delay(5 * 60_000L)
            }
        }
    }

    private fun startPixelShiftLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(60_000L)
                val enabled = _uiState.value.settings.pixelShiftEnabled
                if (enabled) {
                    shiftStep = (shiftStep + 1) % shiftPath.size
                    val (dx, dy) = shiftPath[shiftStep]
                    _uiState.update { it.copy(pixelShiftDpX = dx, pixelShiftDpY = dy) }
                } else if (_uiState.value.pixelShiftDpX != 0f || _uiState.value.pixelShiftDpY != 0f) {
                    _uiState.update { it.copy(pixelShiftDpX = 0f, pixelShiftDpY = 0f) }
                }
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingAll = true) }
            coroutineScope {
                val t = async { refreshTransit() }
                val w = async { refreshWeather() }
                val c = async { refreshCalendarSuspend() }
                t.await(); w.await(); c.await()
            }
            _uiState.update { it.copy(isRefreshingAll = false) }
        }
    }

    suspend fun refreshTransit() {
        val slots = _uiState.value.settings.transitSlots
        val updatedTime = LocalDateTime.now(hkZone).format(hhmmssFormatter)
        val newStates = coroutineScope {
            slots.map { slot ->
                async {
                    runCatching {
                        val etas = transitRepository.fetchEta(slot)
                        TransitSlotState(
                            slot = slot,
                            etas = etas,
                            isLoading = false,
                            errorMessage = null,
                            lastUpdatedText = updatedTime
                        )
                    }.getOrElse { err ->
                        val prev = _uiState.value.transitStates.firstOrNull { it.slot.slotIndex == slot.slotIndex }
                        TransitSlotState(
                            slot = slot,
                            etas = prev?.etas.orEmpty(),
                            isLoading = false,
                            errorMessage = "連線異常 (${err.message?.take(20) ?: "重試中"})",
                            lastUpdatedText = prev?.lastUpdatedText.orEmpty()
                        )
                    }
                }
            }.awaitAll()
        }
        _uiState.update { it.copy(transitStates = newStates) }
    }

    suspend fun refreshWeather() {
        val district = _uiState.value.settings.weatherDistrict
        runCatching {
            weatherRepository.fetchWeather(district)
        }.onSuccess { fresh ->
            _uiState.update { it.copy(weather = fresh) }
        }.onFailure { err ->
            _uiState.update { state ->
                state.copy(
                    weather = state.weather.copy(
                        isLoading = false,
                        errorMessage = "天氣更新失敗 (${err.message?.take(18) ?: "離線"})"
                    )
                )
            }
        }
    }

    fun refreshCalendar() {
        viewModelScope.launch { refreshCalendarSuspend() }
    }

    private suspend fun refreshCalendarSuspend() {
        val granted = calendarRepository.hasCalendarPermission()
        val selected = _uiState.value.selectedDate
        val month = _uiState.value.displayedMonth
        val events = if (granted) calendarRepository.getEventsForDate(selected) else emptyList()
        val monthCounts = if (granted) calendarRepository.getEventCountsForMonth(month) else emptyMap()
        _uiState.update {
            it.copy(
                hasCalendarPermission = granted,
                calendarEvents = events,
                monthEventCounts = monthCounts
            )
        }
    }

    // =========================================================================
    // MONTHLY CALENDAR NAVIGATION & DATE SELECTION
    // =========================================================================

    fun selectDate(date: LocalDate) {
        val targetMonth = YearMonth.from(date)
        val monthChanged = targetMonth != _uiState.value.displayedMonth
        _uiState.update {
            it.copy(
                selectedDate = date,
                displayedMonth = targetMonth
            )
        }
        viewModelScope.launch {
            if (calendarRepository.hasCalendarPermission()) {
                val events = calendarRepository.getEventsForDate(date)
                val counts = if (monthChanged) {
                    calendarRepository.getEventCountsForMonth(targetMonth)
                } else {
                    _uiState.value.monthEventCounts
                }
                _uiState.update {
                    it.copy(calendarEvents = events, monthEventCounts = counts)
                }
            }
        }
    }

    fun changeMonth(deltaMonths: Long) {
        val nextMonth = _uiState.value.displayedMonth.plusMonths(deltaMonths)
        _uiState.update { it.copy(displayedMonth = nextMonth) }
        viewModelScope.launch {
            if (calendarRepository.hasCalendarPermission()) {
                val counts = calendarRepository.getEventCountsForMonth(nextMonth)
                _uiState.update { it.copy(monthEventCounts = counts) }
            }
        }
    }

    fun goToToday() {
        val today = LocalDate.now(hkZone)
        selectDate(today)
    }

    fun setCalendarPanelMode(mode: CalendarPanelMode) {
        updateSettings { it.copy(calendarPanelMode = mode) }
    }

    // =========================================================================
    // USER ACTIONS & SETTINGS MUTATIONS
    // =========================================================================

    fun updateTransitSlot(slotIndex: Int, newSlot: TransitSlot) {
        val updatedSlots = _uiState.value.settings.transitSlots.toMutableList()
        if (slotIndex in updatedSlots.indices) {
            updatedSlots[slotIndex] = newSlot.copy(slotIndex = slotIndex)
        }
        updateSettings { it.copy(transitSlots = updatedSlots) }
        _uiState.update { state ->
            val updatedStates = state.transitStates.toMutableList()
            if (slotIndex in updatedStates.indices) {
                updatedStates[slotIndex] = TransitSlotState(slot = updatedSlots[slotIndex], isLoading = true)
            }
            state.copy(transitStates = updatedStates)
        }
        viewModelScope.launch { refreshTransit() }
    }

    fun updateWeatherDistrict(district: String) {
        updateSettings { it.copy(weatherDistrict = district) }
        viewModelScope.launch { refreshWeather() }
    }

    fun toggleThemeMode() {
        updateSettings { s ->
            val next = if (s.themeMode == AodThemeMode.AMBIENT_GLASS) {
                AodThemeMode.OLED_PURE_BLACK
            } else {
                AodThemeMode.AMBIENT_GLASS
            }
            s.copy(themeMode = next)
        }
    }

    fun setThemeMode(mode: AodThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun setOrientationMode(mode: OrientationMode) = updateSettings { it.copy(orientationMode = mode) }

    fun setPixelShiftEnabled(enabled: Boolean) {
        updateSettings { it.copy(pixelShiftEnabled = enabled) }
        if (!enabled) {
            _uiState.update { it.copy(pixelShiftDpX = 0f, pixelShiftDpY = 0f) }
        }
    }

    fun setShowSeconds(show: Boolean) = updateSettings { it.copy(showSeconds = show) }

    fun setBrightness(value: Float) = updateSettings { it.copy(brightness = value.coerceIn(0.02f, 1.0f)) }

    fun setNightDimOverlay(value: Float) = updateSettings { it.copy(nightDimOverlay = value.coerceIn(0f, 0.82f)) }

    fun toggleNightDim() = updateSettings { it.copy(isNightDimActive = !it.isNightDimActive) }

    fun addTodo(title: String, timeLabel: String, forDate: LocalDate? = null) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val today = _uiState.value.todayDate
        val targetDate = forDate ?: _uiState.value.selectedDate
        val dateIso = if (targetDate == today) "" else targetDate.toString()
        val newItem = TodoItem(
            id = UUID.randomUUID().toString(),
            title = clean,
            timeLabel = timeLabel.trim(),
            isDone = false,
            dateIso = dateIso
        )
        val updated = _uiState.value.todos + newItem
        settingsStore.saveTodos(updated)
        _uiState.update { it.copy(todos = updated) }
    }

    fun toggleTodo(id: String) {
        val updated = _uiState.value.todos.map {
            if (it.id == id) it.copy(isDone = !it.isDone) else it
        }
        settingsStore.saveTodos(updated)
        _uiState.update { it.copy(todos = updated) }
    }

    fun deleteTodo(id: String) {
        val updated = _uiState.value.todos.filterNot { it.id == id }
        settingsStore.saveTodos(updated)
        _uiState.update { it.copy(todos = updated) }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_uiState.value.settings)
        settingsStore.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }
}
