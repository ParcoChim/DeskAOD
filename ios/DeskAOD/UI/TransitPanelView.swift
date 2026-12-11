import SwiftUI

struct TransitPanelView: View {
    let transitStates: [TransitSlotState]
    let palette: DeskPalette
    let compact: Bool
    let onSlotTap: (Int) -> Void

    var body: some View {
        VStack(spacing: compact ? 6 : 8) {
            ForEach(transitStates.prefix(3)) { state in
                TransitEtaCardView(
                    state: state,
                    palette: palette,
                    compact: compact,
                    onTap: { onSlotTap(state.slot.slotIndex) }
                )
                .frame(maxHeight: .infinity)
            }
        }
    }
}

struct TransitEtaCardView: View {
    let state: TransitSlotState
    let palette: DeskPalette
    let compact: Bool
    let onTap: () -> Void

    var body: some View {
        let slot = state.slot
        let badgeColor = DeskTheme.operatorBadgeColor(slot.operatorType)
        let accentColor = DeskTheme.operatorAccentColor(slot.operatorType)
        let primary = state.etas.first
        let secondary = Array(state.etas.dropFirst().prefix(2))

        let progress: CGFloat = {
            guard let mins = primary?.minutes else { return 0.08 }
            if mins <= 1 { return 0.98 }
            if mins >= 25 { return 0.14 }
            return min(0.96, max(0.14, CGFloat(1.0 - Double(mins) / 25.0)))
        }()

        Button(action: onTap) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 8) {
                    // Left: Operator + Route + Dest + Stop
                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 5) {
                            Text(slot.operatorType.shortName)
                                .font(.system(size: 9.5, weight: .bold))
                                .foregroundColor(accentColor)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1.5)
                                .background(badgeColor.opacity(0.22))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 6)
                                        .stroke(badgeColor.opacity(0.65), lineWidth: 1)
                                )
                                .cornerRadius(6)

                            Text(slot.route)
                                .font(.system(size: compact ? 16 : 18, weight: .bold))
                                .monospacedDigit()
                                .foregroundColor(palette.textPrimary)
                                .lineLimit(1)

                            if !slot.destTc.isEmpty {
                                Text("往 \(slot.destTc)")
                                    .font(.system(size: 11, weight: .medium))
                                    .foregroundColor(palette.textSecondary)
                                    .lineLimit(1)
                            }
                        }

                        Text(slot.stopNameTc.isEmpty ? "點擊設定車站" : slot.stopNameTc)
                            .font(.system(size: 10.5))
                            .foregroundColor(palette.textMuted)
                            .lineLimit(1)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)

                    // Right: Primary ETA + Next 2
                    VStack(alignment: .trailing, spacing: 1) {
                        if state.isLoading {
                            Text("更新中…")
                                .font(.system(size: 12, weight: .medium))
                                .foregroundColor(palette.textMuted)
                        } else if let primary {
                            if let mins = primary.minutes {
                                let etaColor: Color = mins <= 1
                                    ? palette.accentGreen
                                    : (mins <= 4 ? palette.accentCyan : palette.textPrimary)
                                HStack(alignment: .lastTextBaseline, spacing: 2) {
                                    Text(mins == 0 ? "即將" : "\(mins)")
                                        .font(.system(size: compact ? 20 : 24, weight: .bold))
                                        .monospacedDigit()
                                        .foregroundColor(etaColor)
                                    Text(mins == 0 ? "到站" : "分鐘")
                                        .font(.system(size: 10.5, weight: .medium))
                                        .foregroundColor(mins <= 2 ? etaColor : palette.textSecondary)
                                }
                            } else {
                                Text(primary.remark.isEmpty ? "暫無班次" : primary.remark)
                                    .font(.system(size: 11.5, weight: .medium))
                                    .foregroundColor(palette.textMuted)
                                    .lineLimit(1)
                            }
                        } else {
                            Text(state.errorMessage != nil ? "連線中斷" : "暫無班次")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(state.errorMessage != nil ? palette.accentAmber : palette.textMuted)
                        }

                        let subText = secondarySubtitle(primary: primary, secondary: secondary, error: state.errorMessage)
                        if !subText.isEmpty {
                            Text(subText)
                                .font(.system(size: 10))
                                .monospacedDigit()
                                .foregroundColor(palette.textMuted)
                                .lineLimit(1)
                        }
                    }
                }

                Spacer(minLength: 4)

                // Proximity Progress Bar
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(Color.white.opacity(0.08))
                        Capsule()
                            .fill(
                                LinearGradient(
                                    colors: [badgeColor, accentColor],
                                    startPoint: .leading,
                                    endPoint: .trailing
                                )
                            )
                            .frame(width: max(8, geo.size.width * progress))
                    }
                }
                .frame(height: 3.5)
            }
            .padding(.horizontal, 11)
            .padding(.vertical, compact ? 6 : 8)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(palette.cardBackground)
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(palette.cardBorder, lineWidth: 1)
            )
            .cornerRadius(14)
        }
        .buttonStyle(.plain)
    }

    private func secondarySubtitle(primary: EtaEntry?, secondary: [EtaEntry], error: String?) -> String {
        let validMins = secondary.compactMap { $0.minutes }
        if !validMins.isEmpty {
            return "下班 " + validMins.map { "\($0)分" }.joined(separator: " · ")
        }
        if let clock = primary?.clockTime, !clock.isEmpty {
            let rmk = primary?.remark ?? ""
            return rmk.isEmpty ? clock : "\(clock) · \(rmk)"
        }
        if error != nil {
            return "點擊重試或更換路線"
        }
        return primary?.remark ?? ""
    }
}
