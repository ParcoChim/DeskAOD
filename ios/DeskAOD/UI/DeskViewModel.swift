import Combine
import Foundation
import UIKit

@MainActor
final class DeskViewModel: ObservableObject {

    let transitService = TransitService()
    private let weatherService = WeatherService()
    private let calendarService = CalendarService()
    private let settingsStore = SettingsStore()

    private let hkCalendar: Calendar = {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Asia/Hong_Kong") ?? .current
        return cal
    }()

    private let hhmmFormatter: DateFormatter
    private let ssFormatter: DateFormatter
    private let hhmmssFormatter: DateFormatter
    private let isoFormatter: DateFormatter

    @Published var hourMinute: String = "--:--"
    @Published var seconds: String = "--"
    @Published var dateLine: String = ""
    @Published var footerNote: String = ""

    @Published var battery = BatteryState()
    @Published var weather = WeatherState()
    @Published var transitStates: [TransitSlotState] = []

    @Published var todayDate: Date = Date()
    @Published var selectedDate: Date = Date()
    @Published var displayedMonth: Date = Date()
    @Published var calendarEvents: [CalendarEventItem] = []
    @Published var monthEventCounts: [String: Int] = [:]
    @Published var hasCalendarPermission: Bool = false

    @Published var todos: [TodoItem] = []
    @Published var settings: AppSettings
    @Published var pixelShiftX: CGFloat = 0
    @Published var pixelShiftY: CGFloat = 0
    @Published var isRefreshingAll: Bool = false

    private let shiftPath: [(CGFloat, CGFloat)] = [
        (0, 0), (3, 1), (5, 3), (2, 5),
        (-2, 4), (-5, 2), (-4, -2), (-1, -5),
        (3, -4), (5, -1), (1, 2), (-3, 0)
    ]
    private var shiftStep = 0
    private var tasks: [Task<Void, Never>] = []
    private var batteryObservers: [NSObjectProtocol] = []

    init() {
        let tz = TimeZone(identifier: "Asia/Hong_Kong") ?? .current
        hhmmFormatter = DateFormatter()
        hhmmFormatter.timeZone = tz
        hhmmFormatter.dateFormat = "HH:mm"

        ssFormatter = DateFormatter()
        ssFormatter.timeZone = tz
        ssFormatter.dateFormat = "ss"

        hhmmssFormatter = DateFormatter()
        hhmmssFormatter.timeZone = tz
        hhmmssFormatter.dateFormat = "HH:mm:ss"

        isoFormatter = DateFormatter()
        isoFormatter.timeZone = tz
        isoFormatter.dateFormat = "yyyy-MM-dd"

        let savedSettings = settingsStore.loadSettings()
        let savedTodos = settingsStore.loadTodos()
        let now = Date()

        self.settings = savedSettings
        self.todos = savedTodos
        self.todayDate = now
        self.selectedDate = now
        self.displayedMonth = now
        self.weather = WeatherState(district: savedSettings.weatherDistrict, isLoading: true)
        self.transitStates = savedSettings.transitSlots.map { TransitSlotState(slot: $0, isLoading: true) }
        self.hasCalendarPermission = calendarService.hasAccess

        updateClockStrings(now: now)
        setupBatteryMonitoring()
        startLoops()
    }

    deinit {
        tasks.forEach { $0.cancel() }
        batteryObservers.forEach { NotificationCenter.default.removeObserver($0) }
    }

    func isoString(for date: Date) -> String {
        isoFormatter.string(from: date)
    }

    private func setupBatteryMonitoring() {
        UIDevice.current.isBatteryMonitoringEnabled = true
        refreshBattery()

        let nc = NotificationCenter.default
        let names: [NSNotification.Name] = [
            UIDevice.batteryLevelDidChangeNotification,
            UIDevice.batteryStateDidChangeNotification,
            ProcessInfo.thermalStateDidChangeNotification
        ]
        batteryObservers = names.map { name in
            nc.addObserver(forName: name, object: nil, queue: .main) { [weak self] _ in
                Task { @MainActor in
                    self?.refreshBattery()
                }
            }
        }
    }

    private func refreshBattery() {
        let rawLevel = UIDevice.current.batteryLevel
        let pct = rawLevel < 0 ? 100 : Int(round(rawLevel * 100))
        let state = UIDevice.current.batteryState
        let charging = state == .charging || state == .full
        let thermal: String
        switch ProcessInfo.processInfo.thermalState {
        case .nominal: thermal = "正常"
        case .fair: thermal = "微溫"
        case .serious: thermal = "偏熱"
        case .critical: thermal = "過熱"
        @unknown default: thermal = "正常"
        }
        battery = BatteryState(percent: pct, isCharging: charging, thermalStateText: thermal)
    }

    private func updateClockStrings(now: Date) {
        hourMinute = hhmmFormatter.string(from: now)
        seconds = ssFormatter.string(from: now)

        let comps = hkCalendar.dateComponents([.year, .month, .day, .weekday, .hour], from: now)
        let weekdays = ["", "星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"]
        let wd = weekdays[comps.weekday ?? 1]
        dateLine = "\(comps.year ?? 2026)年\(comps.month ?? 1)月\(comps.day ?? 1)日 \(wd)"

        let h = comps.hour ?? 12
        switch h {
        case 0...5: footerNote = "🌙 夜深了，早啲休息，聽日再努力。"
        case 6...11: footerNote = "☀️ 早晨！出門前記得望實巴士同天氣。"
        case 12...17: footerNote = "🌤️ 保持節奏，今日行程一切順利。"
        case 18...21: footerNote = "🌆 辛苦晒！放工返到屋企放鬆吓。"
        default: footerNote = "🌙 今日已經做得好好，休息同樣重要。"
        }
    }

    private func startLoops() {
        // 1. Clock + midnight rollover loop
        tasks.append(Task { [weak self] in
            while !Task.isCancelled {
                guard let self else { break }
                let now = Date()
                let prevTodayIso = self.isoString(for: self.todayDate)
                let newTodayIso = self.isoString(for: now)
                self.updateClockStrings(now: now)
                if prevTodayIso != newTodayIso {
                    let wasViewingToday = self.isoString(for: self.selectedDate) == prevTodayIso
                    self.todayDate = now
                    if wasViewingToday {
                        self.selectedDate = now
                        self.displayedMonth = now
                    }
                    self.refreshCalendar()
                }
                try? await Task.sleep(nanoseconds: 1_000_000_000)
            }
        })

        // 2. Transit ETA 30s loop
        tasks.append(Task { [weak self] in
            while !Task.isCancelled {
                await self?.refreshTransit()
                try? await Task.sleep(nanoseconds: 30_000_000_000)
            }
        })

        // 3. Weather 15m loop
        tasks.append(Task { [weak self] in
            while !Task.isCancelled {
                await self?.refreshWeather()
                try? await Task.sleep(nanoseconds: 15 * 60 * 1_000_000_000)
            }
        })

        // 4. Calendar 5m loop
        tasks.append(Task { [weak self] in
            while !Task.isCancelled {
                self?.refreshCalendar()
                try? await Task.sleep(nanoseconds: 5 * 60 * 1_000_000_000)
            }
        })

        // 5. OLED Pixel Shift 60s loop
        tasks.append(Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 60_000_000_000)
                guard let self else { break }
                if self.settings.pixelShiftEnabled {
                    self.shiftStep = (self.shiftStep + 1) % self.shiftPath.count
                    let (dx, dy) = self.shiftPath[self.shiftStep]
                    self.pixelShiftX = dx
                    self.pixelShiftY = dy
                } else {
                    self.pixelShiftX = 0
                    self.pixelShiftY = 0
                }
            }
        })
    }

    // MARK: - Refreshers

    func refreshAll() {
        Task {
            isRefreshingAll = true
            await withTaskGroup(of: Void.self) { group in
                group.addTask { await self.refreshTransit() }
                group.addTask { await self.refreshWeather() }
            }
            refreshCalendar()
            isRefreshingAll = false
        }
    }

    func refreshTransit() async {
        let slots = settings.transitSlots
        let updatedTime = hhmmssFormatter.string(from: Date())
        let prevStates = transitStates

        let results: [TransitSlotState] = await withTaskGroup(of: (Int, TransitSlotState).self) { group in
            for slot in slots {
                let prev = prevStates.first { $0.slot.slotIndex == slot.slotIndex }
                group.addTask {
                    do {
                        let etas = try await self.transitService.fetchEta(for: slot)
                        return (slot.slotIndex, TransitSlotState(
                            slot: slot,
                            etas: etas,
                            isLoading: false,
                            errorMessage: nil,
                            lastUpdatedText: updatedTime
                        ))
                    } catch {
                        return (slot.slotIndex, TransitSlotState(
                            slot: slot,
                            etas: prev?.etas ?? [],
                            isLoading: false,
                            errorMessage: "連線異常 (\(error.localizedDescription.prefix(18)))",
                            lastUpdatedText: prev?.lastUpdatedText ?? ""
                        ))
                    }
                }
            }
            var collected: [(Int, TransitSlotState)] = []
            for await item in group { collected.append(item) }
            return collected.sorted { $0.0 < $1.0 }.map { $0.1 }
        }
        transitStates = results
    }

    func refreshWeather() async {
        do {
            let fresh = try await weatherService.fetchWeather(preferredDistrict: settings.weatherDistrict)
            weather = fresh
        } catch {
            weather.isLoading = false
            weather.errorMessage = "天氣更新失敗"
        }
    }

    func refreshCalendar() {
        hasCalendarPermission = calendarService.hasAccess
        if hasCalendarPermission {
            calendarEvents = calendarService.fetchEvents(for: selectedDate)
            monthEventCounts = calendarService.fetchEventCounts(forMonthOf: displayedMonth)
        } else {
            calendarEvents = []
            monthEventCounts = [:]
        }
    }

    func requestCalendarAccess() {
        Task {
            _ = await calendarService.requestAccess()
            refreshCalendar()
        }
    }

    // MARK: - Monthly Calendar Actions

    func selectDate(_ date: Date) {
        selectedDate = date
        displayedMonth = date
        refreshCalendar()
    }

    func changeMonth(by delta: Int) {
        if let next = hkCalendar.date(byAdding: .month, value: delta, to: displayedMonth) {
            displayedMonth = next
            if hasCalendarPermission {
                monthEventCounts = calendarService.fetchEventCounts(forMonthOf: next)
            }
        }
    }

    func goToToday() {
        let now = Date()
        todayDate = now
        selectedDate = now
        displayedMonth = now
        refreshCalendar()
    }

    // MARK: - User Mutations

    func updateTransitSlot(slotIndex: Int, newSlot: TransitSlot) {
        guard settings.transitSlots.indices.contains(slotIndex) else { return }
        var slotCopy = newSlot
        slotCopy.slotIndex = slotIndex
        settings.transitSlots[slotIndex] = slotCopy
        persistSettings()

        if transitStates.indices.contains(slotIndex) {
            transitStates[slotIndex] = TransitSlotState(slot: slotCopy, isLoading: true)
        }
        Task { await refreshTransit() }
    }

    func updateWeatherDistrict(_ district: String) {
        settings.weatherDistrict = district
        persistSettings()
        Task { await refreshWeather() }
    }

    func toggleThemeMode() {
        settings.themeMode = settings.themeMode == .ambientGlass ? .oledPureBlack : .ambientGlass
        persistSettings()
    }

    func setThemeMode(_ mode: AodThemeMode) {
        settings.themeMode = mode
        persistSettings()
    }

    func setCalendarPanelMode(_ mode: CalendarPanelMode) {
        settings.calendarPanelMode = mode
        persistSettings()
    }

    func toggleNightDim() {
        settings.isNightDimActive.toggle()
        persistSettings()
    }

    func setPixelShiftEnabled(_ enabled: Bool) {
        settings.pixelShiftEnabled = enabled
        if !enabled {
            pixelShiftX = 0
            pixelShiftY = 0
        }
        persistSettings()
    }

    func setShowSeconds(_ show: Bool) {
        settings.showSeconds = show
        persistSettings()
    }

    func setBrightness(_ value: Double) {
        settings.brightness = min(1.0, max(0.02, value))
        persistSettings()
    }

    func setNightDimOverlay(_ value: Double) {
        settings.nightDimOverlay = min(0.82, max(0.05, value))
        persistSettings()
    }

    func addTodo(title: String, timeLabel: String, forDate: Date) {
        let clean = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let targetIso = isoString(for: forDate)
        let todayIso = isoString(for: todayDate)
        let item = TodoItem(
            title: clean,
            timeLabel: timeLabel.trimmingCharacters(in: .whitespacesAndNewlines),
            isDone: false,
            dateIso: targetIso == todayIso ? "" : targetIso
        )
        todos.append(item)
        settingsStore.saveTodos(todos)
    }

    func toggleTodo(_ id: String) {
        if let idx = todos.firstIndex(where: { $0.id == id }) {
            todos[idx].isDone.toggle()
            settingsStore.saveTodos(todos)
        }
    }

    func deleteTodo(_ id: String) {
        todos.removeAll { $0.id == id }
        settingsStore.saveTodos(todos)
    }

    private func persistSettings() {
        settingsStore.saveSettings(settings)
    }
}
