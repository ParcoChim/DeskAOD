import SwiftUI

struct SettingsSheetView: View {
    @ObservedObject var viewModel: DeskViewModel
    let onEditSlot: (Int) -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    // 1. 3 Transit Slots
                    sectionTitle("巴士 / 小巴路線設定（3 個常駐位）")
                    HStack(spacing: 8) {
                        ForEach(viewModel.settings.transitSlots.prefix(3)) { slot in
                            Button {
                                dismiss()
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) {
                                    onEditSlot(slot.slotIndex)
                                }
                            } label: {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text("路線 #\(slot.slotIndex + 1) · \(slot.operatorType.shortName) \(slot.route)")
                                        .font(.system(size: 12.5, weight: .bold))
                                        .foregroundColor(.white)
                                        .lineLimit(1)
                                    Text(slot.stopNameTc.isEmpty ? "點擊選擇車站" : slot.stopNameTc)
                                        .font(.system(size: 11))
                                        .foregroundColor(Color(hex: 0x94A3B8))
                                        .lineLimit(1)
                                    Text("點擊更換 ›")
                                        .font(.system(size: 10.5, weight: .semibold))
                                        .foregroundColor(Color(hex: 0x60A5FA))
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(10)
                                .background(Color(hex: 0x16223C))
                                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x60A5FA).opacity(0.22), lineWidth: 1))
                                .cornerRadius(12)
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    // 2. Theme & Calendar Mode
                    sectionTitle("顯示風格與月曆模式")
                    HStack(spacing: 8) {
                        ForEach(AodThemeMode.allCases) { mode in
                            chipButton(
                                title: mode.label,
                                selected: viewModel.settings.themeMode == mode
                            ) { viewModel.setThemeMode(mode) }
                        }
                    }

                    HStack(spacing: 8) {
                        ForEach(CalendarPanelMode.allCases) { mode in
                            chipButton(
                                title: mode.fullLabel,
                                selected: viewModel.settings.calendarPanelMode == mode
                            ) { viewModel.setCalendarPanelMode(mode) }
                        }
                    }

                    // 3. Brightness, Night Dim & OLED Protection
                    sectionTitle("亮度與 OLED 防燒屏（床頭長期常亮專用）")
                    VStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text("螢幕亮度")
                                    .font(.system(size: 12.5))
                                    .foregroundColor(Color(hex: 0xE2E8F0))
                                Spacer()
                                Text("\(Int(viewModel.settings.brightness * 100))%")
                                    .font(.system(size: 12.5, weight: .semibold))
                                    .monospacedDigit()
                                    .foregroundColor(Color(hex: 0x60A5FA))
                            }
                            Slider(
                                value: Binding(
                                    get: { viewModel.settings.brightness },
                                    set: { viewModel.setBrightness($0) }
                                ),
                                in: 0.02...1.0
                            )
                        }

                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text("夜間微光額外壓暗（開🌙時生效）")
                                    .font(.system(size: 12.5))
                                    .foregroundColor(Color(hex: 0xE2E8F0))
                                Spacer()
                                Text("\(Int(viewModel.settings.nightDimOverlay * 100))%")
                                    .font(.system(size: 12.5, weight: .semibold))
                                    .monospacedDigit()
                                    .foregroundColor(Color(hex: 0xFBBF24))
                            }
                            Slider(
                                value: Binding(
                                    get: { viewModel.settings.nightDimOverlay },
                                    set: { viewModel.setNightDimOverlay($0) }
                                ),
                                in: 0.10...0.82
                            )
                        }

                        Toggle(isOn: Binding(
                            get: { viewModel.settings.pixelShiftEnabled },
                            set: { viewModel.setPixelShiftEnabled($0) }
                        )) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("OLED 防燒屏像素微移 (Pixel Shift)")
                                    .font(.system(size: 12.5, weight: .medium))
                                    .foregroundColor(.white)
                                Text("每分鐘輕微移動像素，舊 iPhone 長開唔易燒芒")
                                    .font(.system(size: 10.5))
                                    .foregroundColor(Color(hex: 0x94A3B8))
                            }
                        }

                        Toggle(isOn: Binding(
                            get: { viewModel.settings.showSeconds },
                            set: { viewModel.setShowSeconds($0) }
                        )) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("顯示秒數 (:ss)")
                                    .font(.system(size: 12.5, weight: .medium))
                                    .foregroundColor(.white)
                                Text("關閉可進一步減低刷新耗電")
                                    .font(.system(size: 10.5))
                                    .foregroundColor(Color(hex: 0x94A3B8))
                            }
                        }
                    }
                    .padding(12)
                    .background(Color(hex: 0x141E34))
                    .cornerRadius(12)

                    // 4. HK Observatory District
                    sectionTitle("香港天文台天氣分區（目前：\(viewModel.settings.weatherDistrict)）")
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 84), spacing: 6)], spacing: 6) {
                        ForEach(viewModel.weather.availableDistricts, id: \.self) { dist in
                            chipButton(
                                title: dist,
                                selected: dist == viewModel.settings.weatherDistrict
                            ) { viewModel.updateWeatherDistrict(dist) }
                        }
                    }

                    // 5. Apple Calendar Integration & Guided Access Tip
                    sectionTitle("系統整合（Apple 日曆 & 長期常亮小貼士）")
                    HStack(spacing: 10) {
                        Button {
                            viewModel.requestCalendarAccess()
                        } label: {
                            Text(viewModel.hasCalendarPermission ? "✓ 已連結 Apple 日曆" : "授權讀取 Apple 日曆")
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundColor(.white)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(viewModel.hasCalendarPermission ? Color(hex: 0x065F46) : Color(hex: 0x1D4ED8))
                                .cornerRadius(10)
                        }
                        .buttonStyle(.plain)
                    }

                    Text("💡 床頭專用小貼士：App 已內置防止自動鎖屏（isIdleTimerDisabled），建議把 iPhone 放喺橫向無線充電座並配合 iOS「捷徑自動化」（接上電源時自動開啟 DeskAOD），即可做到充電自動變身床頭 AOD！")
                        .font(.system(size: 11))
                        .foregroundColor(Color(hex: 0x94A3B8))
                        .padding(10)
                        .background(Color(hex: 0x141E34))
                        .cornerRadius(10)
                }
                .padding(16)
            }
            .background(Color(hex: 0x0E1629).ignoresSafeArea())
            .navigationTitle("DeskAOD V2 設定")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("完成") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func sectionTitle(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 12.5, weight: .bold))
            .foregroundColor(Color(hex: 0x93C5FD))
    }

    private func chipButton(title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 11.5, weight: selected ? .semibold : .regular))
                .foregroundColor(selected ? .white : Color(hex: 0xCBD5E1))
                .lineLimit(1)
                .padding(.horizontal, 10)
                .padding(.vertical, 7)
                .frame(maxWidth: .infinity)
                .background(selected ? Color(hex: 0x1E3A8A) : Color(hex: 0x16223C))
                .overlay(
                    RoundedRectangle(cornerRadius: 9)
                        .stroke(selected ? Color(hex: 0x60A5FA) : Color.white.opacity(0.14), lineWidth: 1)
                )
                .cornerRadius(9)
        }
        .buttonStyle(.plain)
    }
}
