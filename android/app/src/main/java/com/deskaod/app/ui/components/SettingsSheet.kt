package com.deskaod.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deskaod.app.data.AodThemeMode
import com.deskaod.app.data.AppSettings
import com.deskaod.app.data.CalendarPanelMode
import com.deskaod.app.data.OrientationMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    settings: AppSettings,
    availableDistricts: List<String>,
    hasCalendarPermission: Boolean,
    onDismiss: () -> Unit,
    onThemeChange: (AodThemeMode) -> Unit,
    onOrientationChange: (OrientationMode) -> Unit,
    onCalendarModeChange: (CalendarPanelMode) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onNightDimOverlayChange: (Float) -> Unit,
    onPixelShiftChange: (Boolean) -> Unit,
    onShowSecondsChange: (Boolean) -> Unit,
    onDistrictChange: (String) -> Unit,
    onEditSlot: (Int) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenScreenSaverSettings: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0E1629)
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, Color(0x3360A5FA), RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DeskAOD 面板設定",
                        color = Color(0xFFF8FAFC),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "關閉", tint = Color(0xFF94A3B8))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Section 1: 3 Transit Slots
                    SectionTitle("巴士 / 小巴路線設定（3 個常駐位）")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.transitSlots.take(3).forEach { slot ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF16223C))
                                    .border(1.dp, Color(0x2860A5FA), RoundedCornerShape(12.dp))
                                    .clickable { onEditSlot(slot.slotIndex) }
                                    .padding(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "路線 #${slot.slotIndex + 1} · ${slot.operator.shortName} ${slot.route}",
                                        color = Color(0xFFF8FAFC),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = slot.stopNameTc.ifBlank { "點擊選擇車站" },
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "點擊更換 ›",
                                        color = Color(0xFF60A5FA),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Theme & Orientation
                    SectionTitle("顯示風格與方向")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AodThemeMode.entries.forEach { mode ->
                            SelectableChip(
                                label = mode.label,
                                selected = settings.themeMode == mode,
                                onClick = { onThemeChange(mode) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OrientationMode.entries.forEach { mode ->
                            SelectableChip(
                                label = mode.label,
                                selected = settings.orientationMode == mode,
                                onClick = { onOrientationChange(mode) }
                            )
                        }
                    }

                    SectionTitle("右側月曆／日程顯示模式")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CalendarPanelMode.entries.forEach { mode ->
                            SelectableChip(
                                label = mode.fullLabel,
                                selected = settings.calendarPanelMode == mode,
                                onClick = { onCalendarModeChange(mode) }
                            )
                        }
                    }

                    // Section 3: Brightness & Night Dim & Burn-in Protection
                    SectionTitle("亮度與防燒屏（床頭長期常亮專用）")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF141E34))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("面板亮度", color = Color(0xFFE2E8F0), fontSize = 12.5.sp)
                            Text("${(settings.brightness * 100).toInt()}%", color = Color(0xFF60A5FA), fontSize = 12.5.sp)
                        }
                        Slider(
                            value = settings.brightness,
                            onValueChange = onBrightnessChange,
                            valueRange = 0.02f..1.0f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("夜間微光額外壓暗（開🌙時生效）", color = Color(0xFFE2E8F0), fontSize = 12.5.sp)
                            Text("${(settings.nightDimOverlay * 100).toInt()}%", color = Color(0xFFFBBF24), fontSize = 12.5.sp)
                        }
                        Slider(
                            value = settings.nightDimOverlay,
                            onValueChange = onNightDimOverlayChange,
                            valueRange = 0.1f..0.82f
                        )

                        ToggleRow(
                            title = "OLED 防燒屏像素微移 (Pixel Shift)",
                            subtitle = "每分鐘輕微移動像素，長期長開唔傷芒",
                            checked = settings.pixelShiftEnabled,
                            onCheckedChange = onPixelShiftChange
                        )
                        ToggleRow(
                            title = "顯示秒數 (:ss)",
                            subtitle = "關閉可進一步減低 OLED 刷新耗電",
                            checked = settings.showSeconds,
                            onCheckedChange = onShowSecondsChange
                        )
                    }

                    // Section 4: Weather District
                    SectionTitle("香港天文台天氣分區（目前：${settings.weatherDistrict}）")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableDistricts.forEach { dist ->
                            SelectableChip(
                                label = dist,
                                selected = dist == settings.weatherDistrict,
                                onClick = { onDistrictChange(dist) }
                            )
                        }
                    }

                    // Section 5: System Integrations
                    SectionTitle("系統整合（日曆 & 充電自動啟動）")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRequestCalendarPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hasCalendarPermission) Color(0xFF065F46) else Color(0xFF1D4ED8)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (hasCalendarPermission) "✓ 已連結手機日曆" else "授權讀取手機日曆",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = onOpenScreenSaverSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "設為充電螢幕保護程式 (AOD)",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Color(0xFF93C5FD),
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFF1E3A8A) else Color(0xFF16223C))
            .border(
                1.dp,
                if (selected) Color(0xFF60A5FA) else Color(0x22FFFFFF),
                RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFCBD5E1),
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF8FAFC), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color(0xFF94A3B8), fontSize = 10.5.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
