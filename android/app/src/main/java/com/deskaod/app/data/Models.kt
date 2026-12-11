package com.deskaod.app.data

import kotlinx.serialization.Serializable

@Serializable
enum class TransitOperator(val shortName: String, val displayName: String) {
    KMB("九巴", "九巴 / 龍運"),
    CTB("城巴", "城巴"),
    GMB("小巴", "專線小巴")
}

@Serializable
enum class GmbRegion(val code: String, val label: String) {
    HKI("HKI", "港島"),
    KLN("KLN", "九龍"),
    NT("NT", "新界")
}

@Serializable
data class TransitSlot(
    val slotIndex: Int,
    val operator: TransitOperator,
    val route: String,
    val bound: String = "O",            // "O" or "I" for KMB/CTB
    val serviceType: String = "1",      // KMB service_type
    val gmbRegion: GmbRegion = GmbRegion.NT,
    val gmbRouteId: Int = 0,            // GMB route_id
    val gmbRouteSeq: Int = 1,           // GMB route_seq
    val stopSeq: Int = 1,               // stop sequence
    val stopId: String = "",
    val stopNameTc: String = "",
    val destTc: String = ""
)

data class EtaEntry(
    val minutes: Int?,                  // null means remark-only or no exact time
    val clockTime: String = "",         // e.g. "08:15"
    val remark: String = ""             // e.g. "實時", "預定班次", "尾班車已過"
)

data class TransitSlotState(
    val slot: TransitSlot,
    val etas: List<EtaEntry> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val lastUpdatedText: String = ""
)

data class RouteOption(
    val operator: TransitOperator,
    val route: String,
    val bound: String = "O",
    val serviceType: String = "1",
    val gmbRegion: GmbRegion = GmbRegion.NT,
    val gmbRouteId: Int = 0,
    val gmbRouteSeq: Int = 1,
    val origTc: String = "",
    val destTc: String = ""
)

data class StopOption(
    val stopId: String,
    val stopSeq: Int,
    val nameTc: String
)

data class WeatherForecastDay(
    val dayLabel: String,       // "今日", "週五", etc.
    val dateLabel: String,      // "12/11"
    val iconCode: Int,
    val maxTemp: Int,
    val minTemp: Int,
    val psr: String             // "低", "中", "高"
)

data class WeatherState(
    val district: String = "沙田",
    val currentTemp: Int? = null,
    val humidity: Int? = null,
    val iconCode: Int = 60,
    val conditionText: String = "載入中",
    val maxTemp: Int? = null,
    val minTemp: Int? = null,
    val minRh: Int? = null,
    val maxRh: Int? = null,
    val windSummary: String = "",
    val rainProb: String = "",
    val warnings: List<String> = emptyList(),
    val forecastDays: List<WeatherForecastDay> = emptyList(),
    val availableDistricts: List<String> = DEFAULT_HK_DISTRICTS,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val lastUpdatedText: String = ""
)

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean,
    val location: String = ""
)

@Serializable
data class TodoItem(
    val id: String,
    val title: String,
    val timeLabel: String = "",
    val isDone: Boolean = false,
    val dateIso: String = "" // "" = pinned/today, or "YYYY-MM-DD"
)

data class BatteryState(
    val percent: Int = 100,
    val isCharging: Boolean = false,
    val tempCelsius: Float = 28.0f
)

@Serializable
enum class AodThemeMode(val label: String) {
    AMBIENT_GLASS("質感星空（似相片風格）"),
    OLED_PURE_BLACK("OLED 純黑省電（防燒屏）")
}

@Serializable
enum class OrientationMode(val label: String) {
    LANDSCAPE("鎖定橫屏（床頭/枱面專用）"),
    AUTO("自動旋轉"),
    PORTRAIT("鎖定直屏")
}

@Serializable
enum class CalendarPanelMode(val shortLabel: String, val fullLabel: String) {
    SPLIT("雙顯", "月曆＋日程（雙顯）"),
    MONTH("月曆", "全版月曆"),
    AGENDA("日程", "全版日程清單")
}

@Serializable
data class AppSettings(
    val weatherDistrict: String = "沙田",
    val themeMode: AodThemeMode = AodThemeMode.AMBIENT_GLASS,
    val orientationMode: OrientationMode = OrientationMode.LANDSCAPE,
    val calendarPanelMode: CalendarPanelMode = CalendarPanelMode.SPLIT,
    val pixelShiftEnabled: Boolean = true,
    val brightness: Float = 0.65f,            // 0.02f..1.0f
    val nightDimOverlay: Float = 0.45f,       // extra dark veil when night dim is ON (0..0.82)
    val isNightDimActive: Boolean = false,
    val showSeconds: Boolean = true,
    val transitSlots: List<TransitSlot> = DEFAULT_TRANSIT_SLOTS
)

val HK_PUBLIC_HOLIDAYS: Map<String, String> = mapOf(
    // 2026
    "2026-01-01" to "元旦",
    "2026-02-17" to "農曆年初一",
    "2026-02-18" to "農曆年初二",
    "2026-02-19" to "農曆年初三",
    "2026-04-03" to "耶穌受難節",
    "2026-04-04" to "耶穌受難節翌日",
    "2026-04-06" to "清明節翌日",
    "2026-04-07" to "復活節星期一翌日",
    "2026-05-01" to "勞動節",
    "2026-05-25" to "佛誕翌日",
    "2026-06-19" to "端午節",
    "2026-07-01" to "特區成立紀念日",
    "2026-09-26" to "中秋節翌日",
    "2026-10-01" to "國慶日",
    "2026-10-19" to "重陽節翌日",
    "2026-12-25" to "聖誕節",
    "2026-12-26" to "聖誕節後首個周日",
    // 2027
    "2027-01-01" to "元旦",
    "2027-02-06" to "農曆年初一",
    "2027-02-08" to "農曆年初三",
    "2027-02-09" to "農曆年初四",
    "2027-03-26" to "耶穌受難節",
    "2027-03-27" to "耶穌受難節翌日",
    "2027-03-29" to "復活節星期一",
    "2027-04-05" to "清明節",
    "2027-05-01" to "勞動節",
    "2027-05-13" to "佛誕",
    "2027-06-09" to "端午節",
    "2027-07-01" to "特區成立紀念日",
    "2027-09-16" to "中秋節翌日",
    "2027-10-01" to "國慶日",
    "2027-10-08" to "重陽節",
    "2027-12-25" to "聖誕節",
    "2027-12-27" to "聖誕節後首個周日"
)

val DEFAULT_HK_DISTRICTS = listOf(
    "沙田", "香港天文台", "京士柏", "黃竹坑", "打鼓嶺", "流浮山",
    "大埔", "屯門", "將軍澳", "西貢", "長洲", "赤鱲角",
    "青衣", "石崗", "荃灣可觀", "荃灣城門谷", "香港公園", "筲箕灣",
    "九龍城", "跑馬地", "黃大仙", "赤柱", "觀塘", "深水埗",
    "啟德跑道公園", "元朗公園", "大美督"
)

val DEFAULT_TRANSIT_SLOTS = listOf(
    TransitSlot(
        slotIndex = 0,
        operator = TransitOperator.KMB,
        route = "81C",
        bound = "O",
        serviceType = "1",
        stopSeq = 11,
        stopId = "823E3EE2413E40E2",
        stopNameTc = "石門轉車站-新界鄉議局大樓",
        destTc = "尖沙咀東(麼地道)"
    ),
    TransitSlot(
        slotIndex = 1,
        operator = TransitOperator.CTB,
        route = "170",
        bound = "O",
        stopSeq = 1,
        stopId = "002337",
        stopNameTc = "華富 (中)",
        destTc = "沙田站"
    ),
    TransitSlot(
        slotIndex = 2,
        operator = TransitOperator.GMB,
        route = "803",
        gmbRegion = GmbRegion.NT,
        gmbRouteId = 2010269,
        gmbRouteSeq = 1,
        stopSeq = 1,
        stopId = "20002241",
        stopNameTc = "顯田街, 近梁文燕紀念中學",
        destTc = "利安"
    )
)
