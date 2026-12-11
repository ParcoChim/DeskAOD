import SwiftUI
import UIKit

struct DeskDashboardView: View {
    @StateObject private var viewModel = DeskViewModel()
    @Environment(\.scenePhase) private var scenePhase

    @State private var editingSlotIndex: Int? = nil
    @State private var showSettings = false
    @State private var savedSystemBrightness: CGFloat? = nil

    var body: some View {
        let palette = DeskTheme.palette(for: viewModel.settings.themeMode)

        ZStack {
            // 1. Base Background + Ambient Midnight Glow
            palette.background.ignoresSafeArea()

            if viewModel.settings.themeMode == .ambientGlass {
                RadialGradient(
                    colors: [palette.ambientGlowTop.opacity(0.55), .clear],
                    center: .topLeading,
                    startRadius: 20,
                    endRadius: 480
                )
                .ignoresSafeArea()

                RadialGradient(
                    colors: [palette.ambientGlowBottom.opacity(0.45), .clear],
                    center: .bottomTrailing,
                    startRadius: 20,
                    endRadius: 520
                )
                .ignoresSafeArea()
            }

            // 2. Main Responsive Dashboard with OLED Pixel Shift
            GeometryReader { geo in
                let isLandscape = geo.size.width > geo.size.height
                let isWideLandscape = isLandscape && geo.size.width >= 660
                let isCompactHeight = geo.size.height < 360

                VStack(spacing: 6) {
                    if isWideLandscape {
                        // 3-Column Landscape Bedside Layout (32% / 38% / 30%)
                        HStack(spacing: 11) {
                            LeftClockWeatherView(
                                hourMinute: viewModel.hourMinute,
                                seconds: viewModel.seconds,
                                dateLine: viewModel.dateLine,
                                showSeconds: viewModel.settings.showSeconds,
                                weather: viewModel.weather,
                                battery: viewModel.battery,
                                palette: palette,
                                compact: isCompactHeight,
                                onDistrictTap: { showSettings = true }
                            )
                            .frame(width: (geo.size.width - 54) * 0.32)

                            TransitPanelView(
                                transitStates: viewModel.transitStates,
                                palette: palette,
                                compact: isCompactHeight,
                                onSlotTap: { idx in editingSlotIndex = idx }
                            )
                            .frame(width: (geo.size.width - 54) * 0.38)

                            CalendarAgendaView(
                                viewModel: viewModel,
                                palette: palette,
                                compactMode: false
                            )
                            .frame(maxWidth: .infinity)
                        }
                        .frame(maxHeight: .infinity)
                    } else if isLandscape {
                        // Compact 2-Column Landscape Layout (e.g. iPhone SE)
                        HStack(spacing: 10) {
                            LeftClockWeatherView(
                                hourMinute: viewModel.hourMinute,
                                seconds: viewModel.seconds,
                                dateLine: viewModel.dateLine,
                                showSeconds: viewModel.settings.showSeconds,
                                weather: viewModel.weather,
                                battery: viewModel.battery,
                                palette: palette,
                                compact: true,
                                onDistrictTap: { showSettings = true }
                            )
                            .frame(width: (geo.size.width - 42) * 0.42)

                            VStack(spacing: 6) {
                                TransitPanelView(
                                    transitStates: viewModel.transitStates,
                                    palette: palette,
                                    compact: true,
                                    onSlotTap: { idx in editingSlotIndex = idx }
                                )
                                .frame(height: (geo.size.height - 64) * 0.64)

                                CalendarAgendaView(
                                    viewModel: viewModel,
                                    palette: palette,
                                    compactMode: true
                                )
                            }
                            .frame(maxWidth: .infinity)
                        }
                        .frame(maxHeight: .infinity)
                    } else {
                        // Portrait Mode Fallback
                        ScrollView(.vertical, showsIndicators: false) {
                            VStack(spacing: 12) {
                                LeftClockWeatherView(
                                    hourMinute: viewModel.hourMinute,
                                    seconds: viewModel.seconds,
                                    dateLine: viewModel.dateLine,
                                    showSeconds: viewModel.settings.showSeconds,
                                    weather: viewModel.weather,
                                    battery: viewModel.battery,
                                    palette: palette,
                                    compact: false,
                                    onDistrictTap: { showSettings = true }
                                )

                                TransitPanelView(
                                    transitStates: viewModel.transitStates,
                                    palette: palette,
                                    compact: false,
                                    onSlotTap: { idx in editingSlotIndex = idx }
                                )
                                .frame(height: 300)

                                CalendarAgendaView(
                                    viewModel: viewModel,
                                    palette: palette,
                                    compactMode: false
                                )
                                .frame(height: 350)
                            }
                        }
                    }

                    // 3. Footer Bar
                    footerBar(palette: palette)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .offset(x: viewModel.pixelShiftX, y: viewModel.pixelShiftY)
                .animation(.easeInOut(duration: 1.4), value: viewModel.pixelShiftX)
                .animation(.easeInOut(duration: 1.4), value: viewModel.pixelShiftY)
            }

            // 4. Night Dim Veil (darker than hardware minimum for sleeping)
            if viewModel.settings.isNightDimActive {
                Color.black
                    .opacity(viewModel.settings.nightDimOverlay)
                    .ignoresSafeArea()
                    .onTapGesture {
                        viewModel.toggleNightDim()
                    }
            }
        }
        .statusBarHidden(true)
        .persistentSystemOverlays(.hidden)
        .preferredColorScheme(.dark)
        .onAppear {
            UIApplication.shared.isIdleTimerDisabled = true
            savedSystemBrightness = UIScreen.main.brightness
            applyBrightness()
        }
        .onChange(of: viewModel.settings.brightness) { _ in applyBrightness() }
        .onChange(of: viewModel.settings.isNightDimActive) { _ in applyBrightness() }
        .onChange(of: scenePhase) { phase in
            switch phase {
            case .active:
                UIApplication.shared.isIdleTimerDisabled = true
                applyBrightness()
                viewModel.refreshCalendar()
            case .background:
                if let orig = savedSystemBrightness {
                    UIScreen.main.brightness = orig
                }
            default:
                break
            }
        }
        .sheet(isPresented: $showSettings) {
            SettingsSheetView(
                viewModel: viewModel,
                onEditSlot: { idx in editingSlotIndex = idx }
            )
        }
        .sheet(item: Binding<SlotIndexWrapper?>(
            get: { editingSlotIndex.map(SlotIndexWrapper.init) },
            set: { editingSlotIndex = $0?.index }
        )) { wrapper in
            if viewModel.settings.transitSlots.indices.contains(wrapper.index) {
                RoutePickerSheet(
                    slotIndex: wrapper.index,
                    currentSlot: viewModel.settings.transitSlots[wrapper.index],
                    transitService: viewModel.transitService,
                    onSelect: { newSlot in
                        viewModel.updateTransitSlot(slotIndex: wrapper.index, newSlot: newSlot)
                    }
                )
            }
        }
    }

    @ViewBuilder
    private func footerBar(palette: DeskPalette) -> some View {
        let lastUpdate = viewModel.transitStates.first?.lastUpdatedText ?? ""
        HStack(spacing: 8) {
            Text(lastUpdate.isEmpty ? "Asia/Hong_Kong" : "HKT · 更新 \(lastUpdate)")
                .font(.system(size: 10))
                .monospacedDigit()
                .foregroundColor(palette.textMuted.opacity(0.8))
                .lineLimit(1)

            Spacer()

            Text(viewModel.footerNote)
                .font(.system(size: 10.5))
                .foregroundColor(palette.textSecondary.opacity(0.85))
                .lineLimit(1)

            Spacer()

            HStack(spacing: 6) {
                footerIconButton(
                    systemName: viewModel.settings.isNightDimActive ? "sun.max.fill" : "moon.fill",
                    active: viewModel.settings.isNightDimActive,
                    tint: viewModel.settings.isNightDimActive ? palette.accentAmber : palette.textMuted,
                    palette: palette
                ) { viewModel.toggleNightDim() }

                let isPureBlack = viewModel.settings.themeMode == .oledPureBlack
                footerIconButton(
                    systemName: "circle.lefthalf.filled",
                    active: isPureBlack,
                    tint: isPureBlack ? palette.accentCyan : palette.textMuted,
                    palette: palette
                ) { viewModel.toggleThemeMode() }

                footerIconButton(
                    systemName: "arrow.clockwise",
                    active: false,
                    tint: palette.textMuted,
                    palette: palette
                ) { viewModel.refreshAll() }

                footerIconButton(
                    systemName: "gearshape.fill",
                    active: false,
                    tint: palette.textSecondary,
                    palette: palette
                ) { showSettings = true }
            }
        }
    }

    private func footerIconButton(
        systemName: String,
        active: Bool,
        tint: Color,
        palette: DeskPalette,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Image(systemName: systemName)
                .font(.system(size: 11.5, weight: .semibold))
                .foregroundColor(tint)
                .frame(width: 26, height: 26)
                .background(active ? palette.accentBlue.opacity(0.22) : palette.pillBackground)
                .overlay(
                    Circle().stroke(active ? palette.accentBlue.opacity(0.6) : palette.pillBorder, lineWidth: 1)
                )
                .clipShape(Circle())
        }
        .buttonStyle(.plain)
    }

    private func applyBrightness() {
        UIScreen.main.brightness = viewModel.settings.isNightDimActive
            ? 0.01
            : CGFloat(min(1.0, max(0.02, viewModel.settings.brightness)))
    }
}

private struct SlotIndexWrapper: Identifiable {
    let index: Int
    var id: Int { index }
}
