import SwiftUI

struct CalendarAgendaView: View {
    @ObservedObject var viewModel: DeskViewModel
    let palette: DeskPalette
    let compactMode: Bool

    @State private var showAddTodoSheet = false
    @State private var newTodoTitle = ""
    @State private var newTodoTime = ""

    private let hkCalendar: Calendar = {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Asia/Hong_Kong") ?? .current
        return cal
    }()

    private let timeFormatter: DateFormatter = {
        let df = DateFormatter()
        df.timeZone = TimeZone(identifier: "Asia/Hong_Kong") ?? .current
        df.dateFormat = "HH:mm"
        return df
    }()

    private var effectiveMode: CalendarPanelMode {
        if compactMode && viewModel.settings.calendarPanelMode == .split {
            return .agenda
        }
        return viewModel.settings.calendarPanelMode
    }

    private var todayIso: String { viewModel.isoString(for: viewModel.todayDate) }
    private var selectedIso: String { viewModel.isoString(for: viewModel.selectedDate) }
    private var isViewingToday: Bool { selectedIso == todayIso }

    private var visibleTodos: [TodoItem] {
        viewModel.todos.filter { td in
            if isViewingToday {
                return td.dateIso.isEmpty || td.dateIso == selectedIso
            } else {
                return td.dateIso == selectedIso
            }
        }
    }

    private var todoIsoSet: Set<String> {
        Set(viewModel.todos.compactMap { td -> String? in
            guard !td.isDone else { return nil }
            return td.dateIso.isEmpty ? todayIso : td.dateIso
        })
    }

    var body: some View {
        let selectedHoliday = DeskDefaults.hkPublicHolidays[selectedIso]
        let now = Date()

        VStack(alignment: .leading, spacing: 6) {
            // Top Bar: Mode Segmented Tabs + Back to Today + Add Todo
            HStack(spacing: 4) {
                HStack(spacing: 2) {
                    ForEach(CalendarPanelMode.allCases) { mode in
                        let active = effectiveMode == mode
                        Button {
                            viewModel.setCalendarPanelMode(mode)
                        } label: {
                            Text(mode.shortLabel)
                                .font(.system(size: 10, weight: active ? .bold : .medium))
                                .foregroundColor(active ? palette.textPrimary : palette.textMuted)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 3)
                                .background(active ? palette.accentBlue.opacity(0.30) : Color.clear)
                                .cornerRadius(6)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(2)
                .background(Color.white.opacity(0.06))
                .cornerRadius(8)

                Spacer()

                if !isViewingToday || !isSameMonth(viewModel.displayedMonth, viewModel.todayDate) {
                    Button {
                        viewModel.goToToday()
                    } label: {
                        Text("返今日")
                            .font(.system(size: 9.5, weight: .bold))
                            .foregroundColor(palette.accentCyan)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2.5)
                            .background(palette.accentCyan.opacity(0.18))
                            .cornerRadius(7)
                    }
                    .buttonStyle(.plain)
                }

                Button {
                    newTodoTitle = ""
                    newTodoTime = ""
                    showAddTodoSheet = true
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(palette.accentCyan)
                        .frame(width: 22, height: 22)
                        .background(palette.pillBackground)
                        .overlay(Circle().stroke(palette.pillBorder, lineWidth: 1))
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
            }

            // 1. Monthly Calendar Grid (SPLIT or MONTH mode)
            if effectiveMode == .split || effectiveMode == .month {
                monthlyCalendarGrid(expanded: effectiveMode == .month)
                    .frame(maxHeight: effectiveMode == .month ? .infinity : nil)
            }

            if effectiveMode == .split {
                Rectangle()
                    .fill(palette.divider)
                    .frame(height: 0.8)
            }

            // 2. Bottom Section
            if effectiveMode == .month {
                let comps = hkCalendar.dateComponents([.month, .day], from: viewModel.selectedDate)
                let label = isViewingToday
                    ? "今日 (\(comps.month ?? 1)/\(comps.day ?? 1))"
                    : "\(comps.month ?? 1)月\(comps.day ?? 1)日"
                let count = viewModel.calendarEvents.count + visibleTodos.filter { !$0.isDone }.count
                let holText = selectedHoliday.map { " · 🇭🇰 \($0)" } ?? ""
                let cntText = count > 0 ? " · \(count)項行程" : " · 暫無日程"

                Button {
                    viewModel.setCalendarPanelMode(.split)
                } label: {
                    Text("\(label)\(holText)\(cntText)")
                        .font(.system(size: 10.5, weight: .medium))
                        .foregroundColor(selectedHoliday != nil ? palette.accentRed : palette.textSecondary)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 5)
                        .background(Color.white.opacity(0.05))
                        .cornerRadius(8)
                }
                .buttonStyle(.plain)
            } else {
                // Selected Date Header
                HStack {
                    let comps = hkCalendar.dateComponents([.month, .day], from: viewModel.selectedDate)
                    let baseTitle = isViewingToday ? "今日行程" : "\(comps.month ?? 1)月\(comps.day ?? 1)日 行程"
                    let fullTitle = selectedHoliday.map { "\(baseTitle) · \($0)" } ?? baseTitle

                    Text(fullTitle)
                        .font(.system(size: 10.5, weight: .semibold))
                        .foregroundColor(selectedHoliday != nil ? palette.accentRed : palette.textSecondary)
                        .lineLimit(1)

                    Spacer()

                    let pendingCount = viewModel.calendarEvents.count + visibleTodos.filter { !$0.isDone }.count
                    Text("\(pendingCount)項")
                        .font(.system(size: 10, weight: .bold))
                        .monospacedDigit()
                        .foregroundColor(palette.accentBlue)
                }

                if !viewModel.hasCalendarPermission && effectiveMode == .agenda {
                    Button {
                        viewModel.requestCalendarAccess()
                    } label: {
                        Text("📅 點擊連結 Apple 日曆，同步每月行程")
                            .font(.system(size: 10))
                            .foregroundColor(palette.accentBlue)
                            .lineLimit(1)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(palette.accentBlue.opacity(0.14))
                            .overlay(
                                RoundedRectangle(cornerRadius: 8)
                                    .stroke(palette.accentBlue.opacity(0.35), lineWidth: 1)
                            )
                            .cornerRadius(8)
                    }
                    .buttonStyle(.plain)
                }

                if viewModel.calendarEvents.isEmpty && visibleTodos.isEmpty {
                    Spacer()
                    HStack {
                        Spacer()
                        if !viewModel.hasCalendarPermission && effectiveMode == .split {
                            Button("暫無事項 · 點此連結日曆") {
                                viewModel.requestCalendarAccess()
                            }
                            .font(.system(size: 10.5))
                            .foregroundColor(palette.accentBlue)
                            .buttonStyle(.plain)
                        } else {
                            Text("呢日暫無日程 ✨")
                                .font(.system(size: 10.5))
                                .foregroundColor(palette.textMuted)
                        }
                        Spacer()
                    }
                    Spacer()
                } else {
                    ScrollView(.vertical, showsIndicators: false) {
                        LazyVStack(spacing: 5) {
                            ForEach(viewModel.calendarEvents) { ev in
                                let ongoing = isViewingToday && !ev.isAllDay && (ev.startDate...ev.endDate).contains(now)
                                let past = isViewingToday && !ev.isAllDay && now > ev.endDate
                                let timeStr = ev.isAllDay ? "全日" : timeFormatter.string(from: ev.startDate)

                                HStack(spacing: 6) {
                                    RoundedRectangle(cornerRadius: 2)
                                        .fill(ongoing ? palette.accentCyan : (past ? palette.textMuted.opacity(0.45) : palette.accentBlue))
                                        .frame(width: 2.5, height: 18)

                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(ev.title)
                                            .font(.system(size: 11, weight: ongoing ? .bold : .medium))
                                            .foregroundColor(past ? palette.textMuted : palette.textPrimary)
                                            .lineLimit(1)

                                        Text(eventSubtitle(time: timeStr, ongoing: ongoing, location: ev.location))
                                            .font(.system(size: 9.5))
                                            .monospacedDigit()
                                            .foregroundColor(ongoing ? palette.accentCyan : palette.textMuted)
                                            .lineLimit(1)
                                    }
                                    Spacer(minLength: 0)
                                }
                                .padding(.horizontal, 7)
                                .padding(.vertical, 4)
                                .background(ongoing ? palette.accentCyan.opacity(0.14) : Color.white.opacity(0.04))
                                .cornerRadius(8)
                            }

                            ForEach(visibleTodos) { todo in
                                HStack(spacing: 6) {
                                    Button {
                                        viewModel.toggleTodo(todo.id)
                                    } label: {
                                        ZStack {
                                            Circle()
                                                .fill(todo.isDone ? palette.accentGreen : Color.clear)
                                                .frame(width: 14, height: 14)
                                                .overlay(
                                                    Circle().stroke(todo.isDone ? palette.accentGreen : palette.textMuted, lineWidth: 1.2)
                                                )
                                            if todo.isDone {
                                                Image(systemName: "checkmark")
                                                    .font(.system(size: 8.5, weight: .bold))
                                                    .foregroundColor(Color(hex: 0x04130D))
                                            }
                                        }
                                    }
                                    .buttonStyle(.plain)

                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(todo.title)
                                            .font(.system(size: 11))
                                            .strikethrough(todo.isDone)
                                            .foregroundColor(todo.isDone ? palette.textMuted : palette.textPrimary)
                                            .lineLimit(1)
                                        if !todo.timeLabel.isEmpty {
                                            Text(todo.timeLabel)
                                                .font(.system(size: 9))
                                                .monospacedDigit()
                                                .foregroundColor(palette.textMuted)
                                                .lineLimit(1)
                                        }
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .contentShape(Rectangle())
                                    .onTapGesture { viewModel.toggleTodo(todo.id) }

                                    Button {
                                        viewModel.deleteTodo(todo.id)
                                    } label: {
                                        Image(systemName: "xmark")
                                            .font(.system(size: 9, weight: .semibold))
                                            .foregroundColor(palette.textMuted.opacity(0.65))
                                    }
                                    .buttonStyle(.plain)
                                }
                                .padding(.horizontal, 7)
                                .padding(.vertical, 4)
                                .background(Color.white.opacity(0.04))
                                .cornerRadius(8)
                            }
                        }
                    }
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(palette.cardBackground)
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(palette.cardBorder, lineWidth: 1)
        )
        .cornerRadius(14)
        .alert(addTodoAlertTitle, isPresented: $showAddTodoSheet) {
            TextField("要做咩？（例如：買餸、覆診）", text: $newTodoTitle)
            TextField("時間（可選，例如：14:30）", text: $newTodoTime)
            Button("加入") {
                viewModel.addTodo(title: newTodoTitle, timeLabel: newTodoTime, forDate: viewModel.selectedDate)
            }
            Button("取消", role: .cancel) {}
        }
    }

    private var addTodoAlertTitle: String {
        if isViewingToday { return "新增今日待辦" }
        let comps = hkCalendar.dateComponents([.month, .day], from: viewModel.selectedDate)
        return "新增 \(comps.month ?? 1)月\(comps.day ?? 1)日 待辦"
    }

    @ViewBuilder
    private func monthlyCalendarGrid(expanded: Bool) -> some View {
        let weekdays = ["日", "一", "二", "三", "四", "五", "六"]
        let comps = hkCalendar.dateComponents([.year, .month], from: viewModel.displayedMonth)
        let year = comps.year ?? 2026
        let month = comps.month ?? 1
        let cells = monthGridCells(for: viewModel.displayedMonth)
        let columns = Array(repeating: GridItem(.flexible(), spacing: 2), count: 7)

        VStack(spacing: expanded ? 4 : 2) {
            // Month Header
            HStack {
                Button {
                    viewModel.changeMonth(by: -1)
                } label: {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(palette.textMuted)
                        .frame(width: 22, height: 18)
                }
                .buttonStyle(.plain)

                Spacer()

                Text("\(year)年\(month)月")
                    .font(.system(size: expanded ? 13 : 11.5, weight: .bold))
                    .monospacedDigit()
                    .foregroundColor(palette.textPrimary)

                Spacer()

                Button {
                    viewModel.changeMonth(by: 1)
                } label: {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(palette.textMuted)
                        .frame(width: 22, height: 18)
                }
                .buttonStyle(.plain)
            }

            // Weekday Row
            LazyVGrid(columns: columns, spacing: 2) {
                ForEach(Array(weekdays.enumerated()), id: \.offset) { idx, wd in
                    Text(wd)
                        .font(.system(size: expanded ? 10 : 9, weight: .semibold))
                        .foregroundColor(idx == 0 ? palette.accentRed.opacity(0.85) : palette.textMuted)
                }
            }

            // Day Cells
            LazyVGrid(columns: columns, spacing: expanded ? 4 : 2) {
                ForEach(Array(cells.enumerated()), id: \.offset) { _, dateOpt in
                    if let date = dateOpt {
                        let iso = viewModel.isoString(for: date)
                        let dayNum = hkCalendar.component(.day, from: date)
                        let weekday = hkCalendar.component(.weekday, from: date) // 1 = Sun
                        let isToday = iso == todayIso
                        let isSelected = iso == selectedIso
                        let isHoliday = DeskDefaults.hkPublicHolidays[iso] != nil
                        let hasCalEvent = (viewModel.monthEventCounts[iso] ?? 0) > 0
                        let hasTodo = todoIsoSet.contains(iso)

                        let bg: Color = isToday
                            ? palette.accentCyan
                            : (isSelected ? palette.accentBlue.opacity(0.35) : .clear)
                        let fg: Color = isToday
                            ? Color(hex: 0x04131A)
                            : ((isHoliday || weekday == 1) ? palette.accentRed : (isSelected ? palette.textPrimary : palette.textSecondary))

                        Button {
                            viewModel.selectDate(date)
                        } label: {
                            VStack(spacing: 1.5) {
                                Text("\(dayNum)")
                                    .font(.system(size: expanded ? 12 : 10, weight: (isToday || isSelected) ? .bold : .medium))
                                    .monospacedDigit()
                                    .foregroundColor(fg)
                                    .lineLimit(1)

                                HStack(spacing: 2) {
                                    if hasCalEvent {
                                        Circle()
                                            .fill(isToday ? Color(hex: 0x04131A) : palette.accentBlue)
                                            .frame(width: 3.5, height: 3.5)
                                    }
                                    if hasTodo {
                                        Circle()
                                            .fill(isToday ? Color(hex: 0x04131A) : palette.accentGreen)
                                            .frame(width: 3.5, height: 3.5)
                                    }
                                    if isHoliday && !hasCalEvent && !hasTodo {
                                        Circle()
                                            .fill(isToday ? Color(hex: 0x04131A) : palette.accentRed.opacity(0.85))
                                            .frame(width: 3, height: 3)
                                    }
                                }
                                .frame(height: 4)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, expanded ? 4 : 2)
                            .background(bg)
                            .overlay(
                                RoundedRectangle(cornerRadius: 6)
                                    .stroke((isSelected && !isToday) ? palette.accentBlue : .clear, lineWidth: 1)
                            )
                            .cornerRadius(6)
                        }
                        .buttonStyle(.plain)
                    } else {
                        Color.clear.frame(height: expanded ? 24 : 16)
                    }
                }
            }
        }
    }

    private func monthGridCells(for monthDate: Date) -> [Date?] {
        let comps = hkCalendar.dateComponents([.year, .month], from: monthDate)
        guard let firstDay = hkCalendar.date(from: comps),
              let range = hkCalendar.range(of: .day, in: .month, for: firstDay) else {
            return []
        }
        let firstWeekday = hkCalendar.component(.weekday, from: firstDay) // 1 = Sun, ..., 7 = Sat
        let leadingBlanks = firstWeekday - 1
        var cells: [Date?] = Array(repeating: nil, count: leadingBlanks)
        for day in range {
            if let d = hkCalendar.date(byAdding: .day, value: day - 1, to: firstDay) {
                cells.append(d)
            }
        }
        while cells.count % 7 != 0 {
            cells.append(nil)
        }
        return cells
    }

    private func isSameMonth(_ a: Date, _ b: Date) -> Bool {
        let ca = hkCalendar.dateComponents([.year, .month], from: a)
        let cb = hkCalendar.dateComponents([.year, .month], from: b)
        return ca.year == cb.year && ca.month == cb.month
    }

    private func eventSubtitle(time: String, ongoing: Bool, location: String) -> String {
        var s = time
        if ongoing { s += " · 進行中" }
        if !location.isEmpty { s += " · \(location)" }
        return s
    }
}
