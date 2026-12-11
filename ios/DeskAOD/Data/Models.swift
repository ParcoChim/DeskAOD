import Foundation

enum TransitOperator: String, Codable, CaseIterable, Identifiable {
    case kmb = "KMB"
    case ctb = "CTB"
    case gmb = "GMB"

    var id: String { rawValue }

    var shortName: String {
        switch self {
        case .kmb: return "九巴"
        case .ctb: return "城巴"
        case .gmb: return "小巴"
        }
    }

    var displayName: String {
        switch self {
        case .kmb: return "九巴 / 龍運"
        case .ctb: return "城巴"
        case .gmb: return "專線小巴"
        }
    }
}

enum GmbRegion: String, Codable, CaseIterable, Identifiable {
    case hki = "HKI"
    case kln = "KLN"
    case nt = "NT"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .hki: return "港島"
        case .kln: return "九龍"
        case .nt: return "新界"
        }
    }
}

struct TransitSlot: Codable, Equatable, Identifiable {
    var slotIndex: Int
    var operatorType: TransitOperator
    var route: String
    var bound: String = "O"
    var serviceType: String = "1"
    var gmbRegion: GmbRegion = .nt
    var gmbRouteId: Int = 0
    var gmbRouteSeq: Int = 1
    var stopSeq: Int = 1
    var stopId: String = ""
    var stopNameTc: String = ""
    var destTc: String = ""

    var id: Int { slotIndex }
}

struct EtaEntry: Identifiable, Equatable {
    let id = UUID()
    let minutes: Int?
    let clockTime: String
    let remark: String
}

struct TransitSlotState: Identifiable, Equatable {
    var slot: TransitSlot
    var etas: [EtaEntry] = []
    var isLoading: Bool = true
    var errorMessage: String? = nil
    var lastUpdatedText: String = ""

    var id: Int { slot.slotIndex }
}

struct RouteOption: Identifiable, Hashable {
    let id = UUID()
    let operatorType: TransitOperator
    let route: String
    var bound: String = "O"
    var serviceType: String = "1"
    var gmbRegion: GmbRegion = .nt
    var gmbRouteId: Int = 0
    var gmbRouteSeq: Int = 1
    var origTc: String = ""
    var destTc: String = ""
}

struct StopOption: Identifiable, Hashable {
    var id: String { "\(stopSeq)_\(stopId)" }
    let stopId: String
    let stopSeq: Int
    let nameTc: String
}

struct WeatherForecastDay: Identifiable, Equatable {
    var id: String { "\(dayLabel)_\(dateLabel)" }
    let dayLabel: String
    let dateLabel: String
    let iconCode: Int
    let maxTemp: Int
    let minTemp: Int
    let psr: String
}

struct WeatherState: Equatable {
    var district: String = "沙田"
    var currentTemp: Int? = nil
    var humidity: Int? = nil
    var iconCode: Int = 60
    var conditionText: String = "載入中"
    var maxTemp: Int? = nil
    var minTemp: Int? = nil
    var windSummary: String = ""
    var rainProb: String = ""
    var warnings: [String] = []
    var forecastDays: [WeatherForecastDay] = []
    var availableDistricts: [String] = DeskDefaults.hkDistricts
    var isLoading: Bool = true
    var errorMessage: String? = nil
    var lastUpdatedText: String = ""
}

struct CalendarEventItem: Identifiable, Equatable {
    let id: String
    let title: String
    let startDate: Date
    let endDate: Date
    let isAllDay: Bool
    let location: String
}

struct TodoItem: Codable, Identifiable, Equatable {
    var id: String = UUID().uuidString
    var title: String
    var timeLabel: String = ""
    var isDone: Bool = false
    var dateIso: String = "" // "" = pinned/today, or "YYYY-MM-DD"
}

struct BatteryState: Equatable {
    var percent: Int = 100
    var isCharging: Bool = false
    var thermalStateText: String = "正常"
}

enum AodThemeMode: String, Codable, CaseIterable, Identifiable {
    case ambientGlass = "AMBIENT_GLASS"
    case oledPureBlack = "OLED_PURE_BLACK"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .ambientGlass: return "質感星空（似相片風格）"
        case .oledPureBlack: return "OLED 純黑省電（防燒屏）"
        }
    }
}

enum CalendarPanelMode: String, Codable, CaseIterable, Identifiable {
    case split = "SPLIT"
    case month = "MONTH"
    case agenda = "AGENDA"

    var id: String { rawValue }

    var shortLabel: String {
        switch self {
        case .split: return "雙顯"
        case .month: return "月曆"
        case .agenda: return "日程"
        }
    }

    var fullLabel: String {
        switch self {
        case .split: return "月曆＋日程（雙顯）"
        case .month: return "全版月曆"
        case .agenda: return "全版日程清單"
        }
    }
}

struct AppSettings: Codable, Equatable {
    var weatherDistrict: String = "沙田"
    var themeMode: AodThemeMode = .ambientGlass
    var calendarPanelMode: CalendarPanelMode = .split
    var pixelShiftEnabled: Bool = true
    var brightness: Double = 0.65
    var nightDimOverlay: Double = 0.50
    var isNightDimActive: Bool = false
    var showSeconds: Bool = true
    var transitSlots: [TransitSlot] = DeskDefaults.transitSlots
}

enum DeskDefaults {
    static let hkDistricts: [String] = [
        "沙田", "香港天文台", "京士柏", "黃竹坑", "打鼓嶺", "流浮山",
        "大埔", "屯門", "將軍澳", "西貢", "長洲", "赤鱲角",
        "青衣", "石崗", "荃灣可觀", "荃灣城門谷", "香港公園", "筲箕灣",
        "九龍城", "跑馬地", "黃大仙", "赤柱", "觀塘", "深水埗",
        "啟德跑道公園", "元朗公園", "大美督"
    ]

    static let transitSlots: [TransitSlot] = [
        TransitSlot(
            slotIndex: 0,
            operatorType: .kmb,
            route: "81C",
            bound: "O",
            serviceType: "1",
            stopSeq: 11,
            stopId: "823E3EE2413E40E2",
            stopNameTc: "石門轉車站-新界鄉議局大樓",
            destTc: "尖沙咀東(麼地道)"
        ),
        TransitSlot(
            slotIndex: 1,
            operatorType: .ctb,
            route: "170",
            bound: "O",
            stopSeq: 1,
            stopId: "002337",
            stopNameTc: "華富 (中)",
            destTc: "沙田站"
        ),
        TransitSlot(
            slotIndex: 2,
            operatorType: .gmb,
            route: "803",
            gmbRegion: .nt,
            gmbRouteId: 2010269,
            gmbRouteSeq: 1,
            stopSeq: 1,
            stopId: "20002241",
            stopNameTc: "顯田街, 近梁文燕紀念中學",
            destTc: "利安"
        )
    ]

    static let hkPublicHolidays: [String: String] = [
        // 2026
        "2026-01-01": "元旦",
        "2026-02-17": "農曆年初一",
        "2026-02-18": "農曆年初二",
        "2026-02-19": "農曆年初三",
        "2026-04-03": "耶穌受難節",
        "2026-04-04": "耶穌受難節翌日",
        "2026-04-06": "清明節翌日",
        "2026-04-07": "復活節星期一翌日",
        "2026-05-01": "勞動節",
        "2026-05-25": "佛誕翌日",
        "2026-06-19": "端午節",
        "2026-07-01": "特區成立紀念日",
        "2026-09-26": "中秋節翌日",
        "2026-10-01": "國慶日",
        "2026-10-19": "重陽節翌日",
        "2026-12-25": "聖誕節",
        "2026-12-26": "聖誕節後首個周日",
        // 2027
        "2027-01-01": "元旦",
        "2027-02-06": "農曆年初一",
        "2027-02-08": "農曆年初三",
        "2027-02-09": "農曆年初四",
        "2027-03-26": "耶穌受難節",
        "2027-03-27": "耶穌受難節翌日",
        "2027-03-29": "復活節星期一",
        "2027-04-05": "清明節",
        "2027-05-01": "勞動節",
        "2027-05-13": "佛誕",
        "2027-06-09": "端午節",
        "2027-07-01": "特區成立紀念日",
        "2027-09-16": "中秋節翌日",
        "2027-10-01": "國慶日",
        "2027-10-08": "重陽節",
        "2027-12-25": "聖誕節",
        "2027-12-27": "聖誕節後首個周日"
    ]
}
