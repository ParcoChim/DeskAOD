import SwiftUI

struct DeskPalette {
    let background: Color
    let ambientGlowTop: Color
    let ambientGlowBottom: Color
    let cardBackground: Color
    let cardBorder: Color
    let pillBackground: Color
    let pillBorder: Color
    let textPrimary: Color
    let textSecondary: Color
    let textMuted: Color
    let accentBlue: Color
    let accentCyan: Color
    let accentAmber: Color
    let accentGreen: Color
    let accentRed: Color
    let warningBg: Color
    let warningText: Color
    let divider: Color
}

enum DeskTheme {
    static func palette(for mode: AodThemeMode) -> DeskPalette {
        switch mode {
        case .ambientGlass:
            return DeskPalette(
                background: Color(hex: 0x070C1A),
                ambientGlowTop: Color(hex: 0x213A6E),
                ambientGlowBottom: Color(hex: 0x132A4A),
                cardBackground: Color(hex: 0x131E36).opacity(0.82),
                cardBorder: Color(hex: 0x93C5FD).opacity(0.20),
                pillBackground: Color(hex: 0x182542).opacity(0.75),
                pillBorder: Color(hex: 0x60A5FA).opacity(0.22),
                textPrimary: Color(hex: 0xF8FAFC),
                textSecondary: Color(hex: 0xCBD5E1),
                textMuted: Color(hex: 0x8AA0C2),
                accentBlue: Color(hex: 0x60A5FA),
                accentCyan: Color(hex: 0x22D3EE),
                accentAmber: Color(hex: 0xFBBF24),
                accentGreen: Color(hex: 0x34D399),
                accentRed: Color(hex: 0xF87171),
                warningBg: Color(hex: 0xF59E0B).opacity(0.22),
                warningText: Color(hex: 0xFDE68A),
                divider: Color(hex: 0x94A3B8).opacity(0.16)
            )
        case .oledPureBlack:
            return DeskPalette(
                background: .black,
                ambientGlowTop: .black,
                ambientGlowBottom: .black,
                cardBackground: Color(hex: 0x05060A),
                cardBorder: Color.white.opacity(0.14),
                pillBackground: Color(hex: 0x090B10),
                pillBorder: Color.white.opacity(0.12),
                textPrimary: Color(hex: 0xE5E7EB),
                textSecondary: Color(hex: 0xA1A1AA),
                textMuted: Color(hex: 0x6B7280),
                accentBlue: Color(hex: 0x60A5FA),
                accentCyan: Color(hex: 0x2DD4BF),
                accentAmber: Color(hex: 0xF59E0B),
                accentGreen: Color(hex: 0x10B981),
                accentRed: Color(hex: 0xEF4444),
                warningBg: Color(hex: 0xF59E0B).opacity(0.15),
                warningText: Color(hex: 0xFCD34D),
                divider: Color.white.opacity(0.12)
            )
        }
    }

    static func operatorBadgeColor(_ op: TransitOperator) -> Color {
        switch op {
        case .kmb: return Color(hex: 0xDC2626)
        case .ctb: return Color(hex: 0xD97706)
        case .gmb: return Color(hex: 0x059669)
        }
    }

    static func operatorAccentColor(_ op: TransitOperator) -> Color {
        switch op {
        case .kmb: return Color(hex: 0xF87171)
        case .ctb: return Color(hex: 0xFBBF24)
        case .gmb: return Color(hex: 0x34D399)
        }
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}
