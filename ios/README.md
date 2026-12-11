# DeskAOD V2 — iOS 原生版（SwiftUI）

同 Android V2 功能完全同步嘅 iOS 原生版本（支援 iOS 16.0+ iPhone / iPad，零第三方依賴）。

## 功能清單
- **3 個常駐香港巴士／小巴實時到站卡**：九巴／龍運（KMB）、城巴（CTB）、全港專線小巴（港島／九龍／新界 GMB），30 秒自動刷新，點擊任何卡即可搜尋換路線同上車站
- **香港天文台（HKO）實時天氣與 5 日預報**：支援全港 27 個分區、濕度、降雨機率、風勢、天氣警告
- **V2 月曆 ＋ Apple 日曆（EventKit）＋ 內置待辦**：支援「雙顯／全版月曆／全版日程」切換、2026–2027 香港公眾假期紅字標示、藍／綠／紅圓點標記、點擊任何日期查行程或加專屬待辦、午夜自動跳日
- **長期 AOD 床頭護芒設計**：
  - 永久防止自動鎖屏（`UIApplication.shared.isIdleTimerDisabled = true`）
  - 隱藏系統狀態列與底部白條（`.persistentSystemOverlays(.hidden)`），防 OLED 燒屏
  - `質感星空` / `OLED 純黑省電` 雙模式 ＋ 60 秒像素微移（Pixel Shift）
  - 硬件亮度滑桿（`UIScreen.main.brightness`）＋ 夜間微光額外黑色壓暗遮罩

## 點樣裝落部 iPhone？

### 方法一：有 Mac（最快，免費 Apple ID 即裝）
1. 用 Xcode 15 / 16 打開 `DeskAOD.xcodeproj`
2. 揀選 `DeskAOD` Target → **Signing & Capabilities** → 揀你嘅免費 Apple ID（Personal Team），將 Bundle Identifier 改成獨一無二（例如 `com.yourname.deskaod`）
3. 插線連去部 iPhone，撳 **Run (⌘R)** 即可安裝！

### 方法二：冇 Mac（透過 GitHub Actions 免費編譯 `.ipa`）
1. 將成個 `DeskAOD-iOS` 資料夾推上你自己嘅 GitHub Repo
2. 入 GitHub **Actions** 頁面執行 `Build DeskAOD iOS Unsigned IPA`，幾分鐘後下載 `DeskAOD-iOS-v2.0.0.ipa`
3. 用 **Sideloadly / AltStore / SideStore / TrollStore** 簽名安裝到 iPhone

### 配合充電自動開啟（iPhone 專用技巧）
喺 iPhone 內置「捷徑」App → **自動化** → 新增「充電器（連接時）」→ 動作揀「打開 App：DeskAOD」→ 關閉「執行前詢問」。之後每次將舊 iPhone 擺上床頭無線充電座，就會自動彈出 DeskAOD！
