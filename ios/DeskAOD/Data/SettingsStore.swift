import Foundation

final class SettingsStore {

    private let defaults = UserDefaults.standard
    private let settingsKey = "deskaod_ios_settings_v2"
    private let todosKey = "deskaod_ios_todos_v2"

    func loadSettings() -> AppSettings {
        guard let data = defaults.data(forKey: settingsKey),
              var decoded = try? JSONDecoder().decode(AppSettings.self, from: data) else {
            return AppSettings()
        }
        while decoded.transitSlots.count < 3 {
            decoded.transitSlots.append(DeskDefaults.transitSlots[decoded.transitSlots.count])
        }
        decoded.transitSlots = Array(decoded.transitSlots.prefix(3))
        return decoded
    }

    func saveSettings(_ settings: AppSettings) {
        if let data = try? JSONEncoder().encode(settings) {
            defaults.set(data, forKey: settingsKey)
        }
    }

    func loadTodos() -> [TodoItem] {
        guard let data = defaults.data(forKey: todosKey),
              let decoded = try? JSONDecoder().decode([TodoItem].self, from: data) else {
            return [
                TodoItem(title: "出門前睇實巴士／小巴時間", timeLabel: "08:30"),
                TodoItem(title: "點擊右上角「+」加入今日事項", timeLabel: "今日")
            ]
        }
        return decoded
    }

    func saveTodos(_ todos: [TodoItem]) {
        if let data = try? JSONEncoder().encode(todos) {
            defaults.set(data, forKey: todosKey)
        }
    }
}
