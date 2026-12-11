import SwiftUI

struct LeftClockWeatherView: View {
    let hourMinute: String
    let seconds: String
    let dateLine: String
    let showSeconds: Bool
    let weather: WeatherState
    let battery: BatteryState
    let palette: DeskPalette
    let compact: Bool
    let onDistrictTap: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // 1. Giant Clock + Date
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .lastTextBaseline, spacing: 4) {
                    Text(hourMinute)
                        .font(.system(size: compact ? 44 : 56, weight: .light, design: .default))
                        .monospacedDigit()
                        .tracking(-1.5)
                        .foregroundColor(palette.textPrimary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)

                    if showSeconds {
                        Text(":\(seconds)")
                            .font(.system(size: compact ? 15 : 19, weight: .regular))
                            .monospacedDigit()
                            .foregroundColor(palette.textMuted)
                            .lineLimit(1)
                    }
                }

                Text(dateLine)
                    .font(.system(size: compact ? 11.5 : 13, weight: .medium))
                    .foregroundColor(palette.textSecondary)
                    .lineLimit(1)
            }

            Spacer(minLength: 6)

            // 2. Status Pills (Weather + Battery)
            HStack(spacing: 6) {
                let emoji = WeatherService.hkoIconToEmoji(weather.iconCode)
                let tempStr = weather.currentTemp.map { "\($0)°" } ?? "--°"

                Button(action: onDistrictTap) {
                    Text("\(emoji) \(tempStr) \(weather.district) · \(weather.conditionText)")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundColor(palette.textPrimary)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 5)
                        .background(palette.pillBackground)
                        .overlay(
                            RoundedRectangle(cornerRadius: 10)
                                .stroke(palette.pillBorder, lineWidth: 1)
                        )
                        .cornerRadius(10)
                }
                .buttonStyle(.plain)

                let batIcon = battery.isCharging ? "⚡" : "🔋"
                let batColor: Color = battery.isCharging
                    ? palette.accentAmber
                    : (battery.percent <= 20 ? palette.accentRed : palette.textSecondary)

                Text("\(batIcon) \(battery.percent)% · \(battery.thermalStateText)")
                    .font(.system(size: 10.5, weight: .medium))
                    .monospacedDigit()
                    .foregroundColor(batColor)
                    .lineLimit(1)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 5)
                    .background(palette.pillBackground)
                    .overlay(
                        RoundedRectangle(cornerRadius: 10)
                            .stroke(palette.pillBorder, lineWidth: 1)
                    )
                    .cornerRadius(10)
            }

            Spacer(minLength: 6)

            // 3. Weather Details + Warnings
            VStack(alignment: .leading, spacing: 2.5) {
                Text(weatherSummaryLine)
                    .font(.system(size: 11.5))
                    .monospacedDigit()
                    .foregroundColor(palette.textSecondary)
                    .lineLimit(1)

                if !weatherSubDetail.isEmpty {
                    Text(weatherSubDetail)
                        .font(.system(size: 10.5))
                        .foregroundColor(palette.textMuted)
                        .lineLimit(1)
                }

                if let warn = weather.warnings.first {
                    Text("⚠️ \(warn)")
                        .font(.system(size: 10, weight: .semibold))
                        .foregroundColor(palette.warningText)
                        .lineLimit(1)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(palette.warningBg)
                        .overlay(
                            RoundedRectangle(cornerRadius: 8)
                                .stroke(palette.accentAmber.opacity(0.45), lineWidth: 1)
                        )
                        .cornerRadius(8)
                        .padding(.top, 2)
                }
            }

            Spacer(minLength: 6)

            // 4. 5-Day Forecast Strip
            if !weather.forecastDays.isEmpty {
                HStack(spacing: 2) {
                    ForEach(Array(weather.forecastDays.prefix(5).enumerated()), id: \.element.id) { idx, day in
                        VStack(spacing: 2) {
                            Text(day.dayLabel)
                                .font(.system(size: 9.5, weight: idx == 0 ? .bold : .medium))
                                .foregroundColor(idx == 0 ? palette.accentCyan : palette.textMuted)
                                .lineLimit(1)
                            Text(WeatherService.hkoIconToEmoji(day.iconCode))
                                .font(.system(size: 13))
                            Text("\(day.maxTemp)°/\(day.minTemp)°")
                                .font(.system(size: 10, weight: .medium))
                                .monospacedDigit()
                                .foregroundColor(palette.textPrimary)
                                .lineLimit(1)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                .padding(.horizontal, 6)
                .padding(.vertical, 7)
                .background(palette.cardBackground)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(palette.cardBorder, lineWidth: 1)
                )
                .cornerRadius(12)
            }
        }
    }

    private var weatherSummaryLine: String {
        var parts: [String] = []
        if let hi = weather.maxTemp { parts.append("高 \(hi)°") }
        if let lo = weather.minTemp { parts.append("低 \(lo)°") }
        if let rh = weather.humidity { parts.append("濕度 \(rh)%") }
        if !parts.isEmpty { return parts.joined(separator: "  ") }
        return weather.isLoading ? "正在載入天文台實時天氣..." : (weather.errorMessage ?? "")
    }

    private var weatherSubDetail: String {
        var parts: [String] = []
        if !weather.rainProb.isEmpty { parts.append("降雨\(weather.rainProb)") }
        if !weather.windSummary.isEmpty { parts.append(weather.windSummary) }
        return parts.joined(separator: " · ")
    }
}
