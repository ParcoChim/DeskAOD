package com.deskaod.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deskaod.app.data.BatteryState
import com.deskaod.app.data.WeatherRepository
import com.deskaod.app.data.WeatherState
import com.deskaod.app.ui.ClockUiState
import com.deskaod.app.ui.theme.DeskPalette
import java.util.Locale

@Composable
fun LeftClockWeatherPanel(
    clock: ClockUiState,
    weather: WeatherState,
    battery: BatteryState,
    showSeconds: Boolean,
    palette: DeskPalette,
    compact: Boolean,
    onDistrictClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Big Clock + Date
        Column {
            Row(
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = clock.hourMinute,
                    style = TextStyle(
                        fontSize = if (compact) 46.sp else 58.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.5).sp,
                        fontFeatureSettings = "tnum",
                        color = palette.textPrimary
                    ),
                    maxLines = 1
                )
                if (showSeconds) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = ":${clock.seconds}",
                        style = TextStyle(
                            fontSize = if (compact) 16.sp else 20.sp,
                            fontWeight = FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                            color = palette.textMuted
                        ),
                        modifier = Modifier.padding(bottom = if (compact) 7.dp else 10.dp),
                        maxLines = 1
                    )
                }
            }

            Text(
                text = clock.dateLine,
                color = palette.textSecondary,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Status Pills Row (Weather + Battery/Temp — inspired by reference photo)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val emoji = WeatherRepository.hkoIconToEmoji(weather.iconCode)
            val tempText = weather.currentTemp?.let { "${it}°" } ?: "--°"

            // Weather Pill
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.pillBackground)
                    .border(1.dp, palette.pillBorder, RoundedCornerShape(10.dp))
                    .clickable(onClick = onDistrictClick)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$emoji $tempText ${weather.district} · ${weather.conditionText}",
                    color = palette.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Battery + Temp Pill
            val chargeIcon = if (battery.isCharging) "⚡" else "🔋"
            val tempStr = String.format(Locale.US, "%.1f°C", battery.tempCelsius)
            val batColor = when {
                battery.isCharging -> palette.accentAmber
                battery.percent <= 20 -> palette.accentRed
                else -> palette.textSecondary
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.pillBackground)
                    .border(1.dp, palette.pillBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$chargeIcon ${battery.percent}% · $tempStr",
                    color = batColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 3. Weather Details + Active Warnings
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val highLow = buildString {
                weather.maxTemp?.let { append("高 ${it}°  ") }
                weather.minTemp?.let { append("低 ${it}°  ") }
                weather.humidity?.let { append("濕度 ${it}%") }
            }.ifBlank {
                if (weather.isLoading) "正在載入天文台實時天氣..." else weather.errorMessage.orEmpty()
            }

            Text(
                text = highLow,
                color = palette.textSecondary,
                fontSize = 11.5.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val subDetail = buildString {
                if (weather.rainProb.isNotBlank()) append("降雨${weather.rainProb}")
                if (weather.windSummary.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(weather.windSummary)
                }
            }
            if (subDetail.isNotBlank()) {
                Text(
                    text = subDetail,
                    color = palette.textMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (weather.warnings.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.warningBg)
                        .border(1.dp, palette.accentAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "⚠️ ${weather.warnings.first()}",
                        color = palette.warningText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 4. 5-Day Compact Forecast Strip
        if (weather.forecastDays.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardBackground)
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                weather.forecastDays.take(5).forEachIndexed { idx, day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = day.dayLabel,
                            color = if (idx == 0) palette.accentCyan else palette.textMuted,
                            fontSize = 10.sp,
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = WeatherRepository.hkoIconToEmoji(day.iconCode),
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${day.maxTemp}°/${day.minTemp}°",
                            color = palette.textPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
