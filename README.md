# DeskAOD V2 — 香港床頭／枱面常亮 AOD 面板（Android · iOS · iPhone PWA）

專為閒置舊手機橫放喺床頭、書櫃或書枱充電座而設嘅長期 Always-On Display（AOD）資訊面板。

## 核心功能
- **3 個常駐香港巴士／小巴實時到站卡**：九巴／龍運（KMB）、城巴（CTB）、全港專線小巴（港島／九龍／新界 GMB），每 30 秒自動更新，點擊即可搜尋換路線同上車站
- **香港天文台（HKO）實時天氣與 5 日預報**：支援全港 27 個分區、實時溫度、濕度、降雨機率、風勢、天氣警告
- **V2 月曆 ＋ 日程與待辦**：支援「雙顯（月曆＋行程）／全版月曆／全版日程」切換、2026–2027 香港公眾假期紅字標示、日曆同步、午夜自動跳日
- **長期 AOD 護芒**：全螢幕防休眠常亮、質感星空 / OLED 純黑省電雙模式、60 秒防燒屏像素微移（Pixel Shift）、夜間微光額外壓暗

## 專案結構
- `android/` — 原生 Android App（Kotlin + Jetpack Compose + Android Screen Saver `DreamService`）
- `ios/` — 原生 iOS App（SwiftUI + EventKit，支援 iOS 16+）
- `docs/` — 免 Mac 免安裝 iPhone 全螢幕常亮 Web App（PWA，可直接開 GitHub Pages 使用）

## 自動編譯（GitHub Actions）
推送至 `main` 後會自動觸發：
1. **Build DeskAOD iOS Unsigned IPA**（macOS Runner）→ 產出 `DeskAOD-iOS-v2.0.0.ipa`（可用 AltStore / SideStore / Sideloadly / TrollStore 安裝）
2. **Build DeskAOD Android APK**（Ubuntu Runner）→ 產出 `DeskAOD-Android-v2.0.0.apk`

## 開啟免安裝 iPhone 網頁常亮版（GitHub Pages）
於本 Repo **Settings → Pages → Source** 揀選 `Deploy from a branch`，Branch 選 `main`、資料夾選 `/docs` → 儲存後用 iPhone Safari 打開網址並「分享 → 加到主畫面」即可全螢幕常亮使用。
