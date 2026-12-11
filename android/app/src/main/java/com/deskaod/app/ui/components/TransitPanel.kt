package com.deskaod.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deskaod.app.data.TransitSlotState
import com.deskaod.app.ui.theme.DeskPalette
import com.deskaod.app.ui.theme.operatorAccentBarColor
import com.deskaod.app.ui.theme.operatorBadgeColor

@Composable
fun TransitPanel(
    transitStates: List<TransitSlotState>,
    palette: DeskPalette,
    compact: Boolean,
    onSlotClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        transitStates.take(3).forEach { state ->
            TransitEtaCard(
                state = state,
                palette = palette,
                compact = compact,
                onClick = { onSlotClick(state.slot.slotIndex) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
fun TransitEtaCard(
    state: TransitSlotState,
    palette: DeskPalette,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slot = state.slot
    val badgeColor = operatorBadgeColor(slot.operator)
    val accentColor = operatorAccentBarColor(slot.operator)

    val primaryEta = state.etas.firstOrNull()
    val secondaryEtas = state.etas.drop(1).take(2)

    // Visual proximity bar (closer arrival -> fuller bar, like status bars in reference photo)
    val progressFraction = when {
        primaryEta?.minutes == null -> 0.08f
        primaryEta.minutes <= 1 -> 0.98f
        primaryEta.minutes >= 25 -> 0.14f
        else -> (1f - (primaryEta.minutes / 25f)).coerceIn(0.14f, 0.96f)
    }

    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.cardBackground)
            .border(1.dp, palette.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 9.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Operator + Route badge + Destination + Stop
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Operator Pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeColor.copy(alpha = 0.22f))
                                .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = slot.operator.shortName,
                                color = accentColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        // Route Number
                        Text(
                            text = slot.route,
                            color = palette.textPrimary,
                            fontSize = if (compact) 17.sp else 19.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1
                        )

                        // Direction Destination
                        if (slot.destTc.isNotBlank()) {
                            Text(
                                text = "往 ${slot.destTc}",
                                color = palette.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Stop Name
                    Text(
                        text = slot.stopNameTc.ifBlank { "點擊設定車站" },
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right: Primary ETA + Next 2 ETAs
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center
                ) {
                    when {
                        state.isLoading -> {
                            Text(
                                text = "更新中…",
                                color = palette.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        primaryEta == null -> {
                            Text(
                                text = if (state.errorMessage != null) "連線中斷" else "暫無班次",
                                color = if (state.errorMessage != null) palette.accentAmber else palette.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        primaryEta.minutes == null -> {
                            Text(
                                text = primaryEta.remark.ifBlank { "暫無班次" },
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        else -> {
                            val isArrivingSoon = primaryEta.minutes <= 2
                            val etaColor = when {
                                primaryEta.minutes <= 1 -> palette.accentGreen
                                primaryEta.minutes <= 4 -> palette.accentCyan
                                else -> palette.textPrimary
                            }
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = if (primaryEta.minutes == 0) "即將" else "${primaryEta.minutes}",
                                    color = etaColor,
                                    fontSize = if (compact) 21.sp else 25.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = if (primaryEta.minutes == 0) "到站" else "分鐘",
                                    color = if (isArrivingSoon) etaColor else palette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }
                    }

                    // Secondary ETAs row
                    val subText = buildString {
                        val validMins = secondaryEtas.mapNotNull { it.minutes }
                        if (validMins.isNotEmpty()) {
                            append("下班 ")
                            append(validMins.joinToString(" · ") { "${it}分" })
                        } else if (!primaryEta?.clockTime.isNullOrBlank()) {
                            append(primaryEta?.clockTime)
                            if (!primaryEta?.remark.isNullOrBlank()) {
                                append(" · ${primaryEta?.remark}")
                            }
                        } else if (state.errorMessage != null) {
                            append("點擊重試或更換路線")
                        } else if (!primaryEta?.remark.isNullOrBlank()) {
                            append(primaryEta?.remark)
                        }
                    }

                    if (subText.isNotBlank()) {
                        Text(
                            text = subText,
                            color = palette.textMuted,
                            fontSize = 10.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Sleek proximity progress bar (matching reference photo's glowing horizontal meters)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(badgeColor, accentColor)
                            )
                        )
                )
            }
        }
    }
}
