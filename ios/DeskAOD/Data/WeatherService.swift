import Foundation

actor WeatherService {

    private let session: URLSession
    private let hkTimeZone = TimeZone(identifier: "Asia/Hong_Kong") ?? .current

    init() {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 15
        self.session = URLSession(configuration: config)
    }

    private func fetchJSON(dataType: String) async throws -> [String: Any] {
        guard let url = URL(string: "https://data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=\(dataType)&lang=tc") else {
            throw URLError(.badURL)
        }
        let (data, response) = try await session.data(from: url)
        if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            throw NSError(domain: "WeatherService", code: http.statusCode, userInfo: [
                NSLocalizedDescriptionKey: "HKO HTTP \(http.statusCode)"
            ])
        }
        guard let dict = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw URLError(.cannotParseResponse)
        }
        return dict
    }

    func fetchWeather(preferredDistrict: String) async throws -> WeatherState {
        async let rhrTask = fetchJSON(dataType: "rhrread")
        async let fndTask: [String: Any]? = try? fetchJSON(dataType: "fnd")

        let rhr = try await rhrTask
        let fnd = await fndTask

        let tempList = (rhr["temperature"] as? [String: Any])?["data"] as? [[String: Any]] ?? []
        let districts = tempList.compactMap { $0["place"] as? String }
        let availableDistricts = districts.isEmpty ? DeskDefaults.hkDistricts : districts

        let selectedObj = tempList.first { ($0["place"] as? String) == preferredDistrict }
            ?? tempList.first { ($0["place"] as? String) == "香港天文台" }
            ?? tempList.first

        let resolvedDistrict = (selectedObj?["place"] as? String) ?? preferredDistrict
        let currentTemp = intValue(selectedObj?["value"])

        let humidityList = (rhr["humidity"] as? [String: Any])?["data"] as? [[String: Any]] ?? []
        let humidity = intValue(humidityList.first?["value"])

        let icons = rhr["icon"] as? [Any] ?? []
        let iconCode = intValue(icons.first) ?? 60

        var warnings: [String] = []
        if let warnArr = rhr["warningMessage"] as? [String] {
            warnings = warnArr.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        }

        let forecastRaw = (fnd?["weatherForecast"] as? [[String: Any]]) ?? []
        let todayForecast = forecastRaw.first

        let maxTemp = intValue((todayForecast?["forecastMaxtemp"] as? [String: Any])?["value"])
        let minTemp = intValue((todayForecast?["forecastMintemp"] as? [String: Any])?["value"])
        let psr = (todayForecast?["PSR"] as? String) ?? ""
        let windRaw = (todayForecast?["forecastWind"] as? String) ?? ""
        let windShort = String(windRaw.split(separator: "。").first.map(String.init)?.prefix(22) ?? "")

        let forecastDays: [WeatherForecastDay] = forecastRaw.prefix(5).enumerated().map { idx, o in
            let weekRaw = (o["week"] as? String) ?? ""
            let shortWeek: String
            if idx == 0 {
                shortWeek = "今日"
            } else if weekRaw.hasPrefix("星期") {
                shortWeek = "週" + weekRaw.dropFirst(2)
            } else {
                shortWeek = weekRaw
            }

            let dateStr = (o["forecastDate"] as? String) ?? ""
            var dateLabel = ""
            if dateStr.count == 8 {
                let m = Int(dateStr.dropFirst(4).prefix(2)) ?? 0
                let d = Int(dateStr.dropFirst(6).prefix(2)) ?? 0
                dateLabel = "\(m)/\(d)"
            }

            return WeatherForecastDay(
                dayLabel: shortWeek,
                dateLabel: dateLabel,
                iconCode: intValue(o["ForecastIcon"]) ?? 60,
                maxTemp: intValue((o["forecastMaxtemp"] as? [String: Any])?["value"]) ?? 0,
                minTemp: intValue((o["forecastMintemp"] as? [String: Any])?["value"]) ?? 0,
                psr: (o["PSR"] as? String) ?? ""
            )
        }

        let df = DateFormatter()
        df.timeZone = hkTimeZone
        df.dateFormat = "HH:mm"

        return WeatherState(
            district: resolvedDistrict,
            currentTemp: currentTemp,
            humidity: humidity,
            iconCode: iconCode,
            conditionText: Self.hkoIconToDescription(iconCode),
            maxTemp: maxTemp,
            minTemp: minTemp,
            windSummary: windShort,
            rainProb: psr,
            warnings: warnings,
            forecastDays: forecastDays,
            availableDistricts: availableDistricts,
            isLoading: false,
            errorMessage: nil,
            lastUpdatedText: df.string(from: Date())
        )
    }

    private func intValue(_ any: Any?) -> Int? {
        if let i = any as? Int { return i }
        if let s = any as? String { return Int(s) }
        if let n = any as? NSNumber { return n.intValue }
        return nil
    }

    static func hkoIconToEmoji(_ code: Int) -> String {
        switch code {
        case 50: return "☀️"
        case 51, 52: return "⛅"
        case 53, 54: return "🌦️"
        case 60, 61: return "☁️"
        case 62, 63: return "🌧️"
        case 64: return "⛈️"
        case 65: return "🌩️"
        case 70...75: return "🌙"
        case 76, 77: return "☁️"
        case 80: return "💨"
        case 81: return "🌵"
        case 82: return "💧"
        case 83...85: return "🌫️"
        case 90, 91: return "🔥"
        case 92, 93: return "❄️"
        default: return "☁️"
        }
    }

    static func hkoIconToDescription(_ code: Int) -> String {
        switch code {
        case 50: return "天色良好"
        case 51: return "間有陽光"
        case 52: return "短暫陽光"
        case 53: return "間有陽光及驟雨"
        case 54: return "短暫陽光有驟雨"
        case 60: return "大致多雲"
        case 61: return "密雲"
        case 62: return "微雨"
        case 63: return "有雨"
        case 64: return "大雨"
        case 65: return "雷暴"
        case 70...75: return "天色良好"
        case 76: return "大致多雲"
        case 77: return "天色大致良好"
        case 80: return "大風"
        case 81: return "乾燥"
        case 82: return "潮濕"
        case 83...85: return "有霧"
        case 90: return "酷熱"
        case 91: return "天氣炎熱"
        case 92: return "天氣清涼"
        case 93: return "天氣寒冷"
        default: return "大致多雲"
        }
    }
}
