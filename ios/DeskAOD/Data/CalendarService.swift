import EventKit
import Foundation

final class CalendarService {

    private let store = EKEventStore()
    private let hkCalendar: Calendar = {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Asia/Hong_Kong") ?? .current
        return cal
    }()

    var hasAccess: Bool {
        let status = EKEventStore.authorizationStatus(for: .event)
        if #available(iOS 17.0, *) {
            return status == .fullAccess || status == .authorized
        } else {
            return status == .authorized
        }
    }

    func requestAccess() async -> Bool {
        if hasAccess { return true }
        do {
            if #available(iOS 17.0, *) {
                return try await store.requestFullAccessToEvents()
            } else {
                return try await withCheckedThrowingContinuation { cont in
                    store.requestAccess(to: .event) { granted, error in
                        if let error {
                            cont.resume(throwing: error)
                        } else {
                            cont.resume(returning: granted)
                        }
                    }
                }
            }
        } catch {
            return false
        }
    }

    func fetchEvents(for date: Date) -> [CalendarEventItem] {
        guard hasAccess else { return [] }
        let start = hkCalendar.startOfDay(for: date)
        guard let end = hkCalendar.date(byAdding: .day, value: 1, to: start)?.addingTimeInterval(-1) else {
            return []
        }
        let predicate = store.predicateForEvents(withStart: start, end: end, calendars: nil)
        let events = store.events(matching: predicate).sorted { $0.startDate < $1.startDate }
        return events.map { ev in
            CalendarEventItem(
                id: ev.eventIdentifier ?? UUID().uuidString,
                title: ev.title ?? "",
                startDate: ev.startDate,
                endDate: ev.endDate,
                isAllDay: ev.isAllDay,
                location: ev.location ?? ""
            )
        }.filter { !$0.title.isEmpty }
    }

    func fetchEventCounts(forMonthOf date: Date) -> [String: Int] {
        guard hasAccess else { return [:] }
        let comps = hkCalendar.dateComponents([.year, .month], from: date)
        guard let firstDay = hkCalendar.date(from: comps),
              let nextMonth = hkCalendar.date(byAdding: .month, value: 1, to: firstDay) else {
            return [:]
        }
        let predicate = store.predicateForEvents(withStart: firstDay, end: nextMonth.addingTimeInterval(-1), calendars: nil)
        let events = store.events(matching: predicate)

        let isoFormatter = DateFormatter()
        isoFormatter.calendar = hkCalendar
        isoFormatter.timeZone = hkCalendar.timeZone
        isoFormatter.dateFormat = "yyyy-MM-dd"

        var counts: [String: Int] = [:]
        for ev in events {
            guard let title = ev.title, !title.isEmpty else { continue }
            let key = isoFormatter.string(from: ev.startDate)
            counts[key, default: 0] += 1
        }
        return counts
    }
}
