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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deskaod.app.data.GmbRegion
import com.deskaod.app.data.RouteOption
import com.deskaod.app.data.StopOption
import com.deskaod.app.data.TransitOperator
import com.deskaod.app.data.TransitRepository
import com.deskaod.app.data.TransitSlot
import com.deskaod.app.ui.theme.operatorAccentBarColor
import com.deskaod.app.ui.theme.operatorBadgeColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PickerStep { ROUTE_SEARCH, GMB_DIRECTION, STOP_SELECT }

@Composable
fun RoutePickerDialog(
    slotIndex: Int,
    currentSlot: TransitSlot,
    repository: TransitRepository,
    onDismiss: () -> Unit,
    onSelectSlot: (TransitSlot) -> Unit
) {
    val scope = rememberCoroutineScope()

    var operator by remember { mutableStateOf(currentSlot.operator) }
    var gmbRegion by remember { mutableStateOf(currentSlot.gmbRegion) }
    var searchQuery by remember { mutableStateOf("") }

    var step by remember { mutableStateOf(PickerStep.ROUTE_SEARCH) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var routeResults by remember { mutableStateOf<List<RouteOption>>(emptyList()) }
    var gmbCodes by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedRoute by remember { mutableStateOf<RouteOption?>(null) }
    var stopResults by remember { mutableStateOf<List<StopOption>>(emptyList()) }

    // Trigger route search whenever operator, region, or searchQuery changes
    LaunchedEffect(operator, gmbRegion, searchQuery, step) {
        if (step != PickerStep.ROUTE_SEARCH) return@LaunchedEffect
        delay(220)
        isLoading = true
        errorMsg = null
        runCatching {
            when (operator) {
                TransitOperator.KMB -> {
                    routeResults = repository.searchKmbRoutes(searchQuery)
                }
                TransitOperator.CTB -> {
                    routeResults = repository.searchCtbRoutes(searchQuery)
                }
                TransitOperator.GMB -> {
                    gmbCodes = repository.searchGmbRouteCodes(gmbRegion, searchQuery)
                }
            }
        }.onFailure {
            errorMsg = "載入路線失敗：${it.message ?: "請檢查網絡"}"
        }
        isLoading = false
    }

    fun loadStopsFor(option: RouteOption) {
        selectedRoute = option
        step = PickerStep.STOP_SELECT
        stopResults = emptyList()
        errorMsg = null
        scope.launch {
            isLoading = true
            runCatching {
                when (option.operator) {
                    TransitOperator.KMB -> repository.getKmbStops(option.route, option.bound, option.serviceType)
                    TransitOperator.CTB -> repository.getCtbStops(option.route, option.bound)
                    TransitOperator.GMB -> repository.getGmbStops(option.gmbRouteId, option.gmbRouteSeq)
                }
            }.onSuccess {
                stopResults = it
                if (it.isEmpty()) errorMsg = "呢條路線暫時未有車站資料"
            }.onFailure {
                errorMsg = "載入車站失敗：${it.message ?: "請重試"}"
            }
            isLoading = false
        }
    }

    fun loadGmbDirections(code: String) {
        step = PickerStep.GMB_DIRECTION
        routeResults = emptyList()
        errorMsg = null
        scope.launch {
            isLoading = true
            runCatching {
                repository.getGmbRouteDirections(gmbRegion, code)
            }.onSuccess {
                routeResults = it
                if (it.isEmpty()) errorMsg = "搵唔到小巴 $code 嘅方向資料"
            }.onFailure {
                errorMsg = "載入小巴方向失敗：${it.message ?: "請重試"}"
            }
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0E1629),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, Color(0x3360A5FA), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (step != PickerStep.ROUTE_SEARCH) {
                            IconButton(
                                onClick = {
                                    step = if (step == PickerStep.STOP_SELECT && operator == TransitOperator.GMB) {
                                        PickerStep.GMB_DIRECTION
                                    } else {
                                        PickerStep.ROUTE_SEARCH
                                    }
                                    errorMsg = null
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "返回",
                                    tint = Color(0xFFF8FAFC)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        val titleText = when (step) {
                            PickerStep.ROUTE_SEARCH -> "設定路線 #${slotIndex + 1}（巴士 / 小巴）"
                            PickerStep.GMB_DIRECTION -> "選擇小巴方向"
                            PickerStep.STOP_SELECT -> "${selectedRoute?.route.orEmpty()} 往 ${selectedRoute?.destTc.orEmpty()} — 選擇上車站"
                        }
                        Text(
                            text = titleText,
                            color = Color(0xFFF8FAFC),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "關閉",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (step == PickerStep.ROUTE_SEARCH) {
                    // Operator selector + Search bar on one sleek row for landscape ergonomics
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TransitOperator.entries.forEach { op ->
                            val selected = op == operator
                            val opColor = operatorBadgeColor(op)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) opColor.copy(alpha = 0.28f) else Color(0xFF17223B))
                                    .border(
                                        1.dp,
                                        if (selected) operatorAccentBarColor(op) else Color(0x22FFFFFF),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        operator = op
                                        searchQuery = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = op.displayName,
                                    color = if (selected) Color.White else Color(0xFFCBD5E1),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }

                        if (operator == TransitOperator.GMB) {
                            Spacer(modifier = Modifier.width(4.dp))
                            GmbRegion.entries.forEach { reg ->
                                val sel = reg == gmbRegion
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) Color(0xFF065F46) else Color(0xFF17223B))
                                        .border(
                                            1.dp,
                                            if (sel) Color(0xFF34D399) else Color(0x22FFFFFF),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { gmbRegion = reg }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = reg.label,
                                        color = if (sel) Color.White else Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = when (operator) {
                                    TransitOperator.KMB -> "輸入九巴/龍運路線號碼或目的地（例如 81C、284、尖沙咀）"
                                    TransitOperator.CTB -> "輸入城巴路線號碼（例如 170、980X、E21）"
                                    TransitOperator.GMB -> "輸入${gmbRegion.label}專線小巴號碼（例如 803、65A、28K）"
                                },
                                fontSize = 12.5.sp
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Body content
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF60A5FA),
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Text("正在載入實時路線資料...", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            }
                        }
                        errorMsg != null -> {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = Color(0xFFFBBF24),
                                fontSize = 13.sp,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        step == PickerStep.ROUTE_SEARCH && operator == TransitOperator.GMB -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(gmbCodes) { code ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF16223C))
                                            .clickable { loadGmbDirections(code) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF065F46))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = "${gmbRegion.label}小巴 $code",
                                                    color = Color(0xFF6EE7B7),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = "點擊選擇方向及車站",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text("›", color = Color(0xFF64748B), fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                        step == PickerStep.ROUTE_SEARCH || step == PickerStep.GMB_DIRECTION -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(routeResults) { option ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF16223C))
                                            .clickable { loadStopsFor(option) }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(operatorBadgeColor(option.operator).copy(alpha = 0.25f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = option.route,
                                                color = operatorAccentBarColor(option.operator),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "往 ${option.destTc}",
                                                color = Color(0xFFF8FAFC),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "由 ${option.origTc} 開出",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text("揀站 ›", color = Color(0xFF60A5FA), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        step == PickerStep.STOP_SELECT -> {
                            val chosen = selectedRoute
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(stopResults) { stop ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF16223C))
                                            .clickable {
                                                if (chosen != null) {
                                                    onSelectSlot(
                                                        TransitSlot(
                                                            slotIndex = slotIndex,
                                                            operator = chosen.operator,
                                                            route = chosen.route,
                                                            bound = chosen.bound,
                                                            serviceType = chosen.serviceType,
                                                            gmbRegion = chosen.gmbRegion,
                                                            gmbRouteId = chosen.gmbRouteId,
                                                            gmbRouteSeq = chosen.gmbRouteSeq,
                                                            stopSeq = stop.stopSeq,
                                                            stopId = stop.stopId,
                                                            stopNameTc = stop.nameTc,
                                                            destTc = chosen.destTc
                                                        )
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF253559))
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "${stop.stopSeq}",
                                                color = Color(0xFF93C5FD),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = stop.nameTc,
                                            color = Color(0xFFF8FAFC),
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text("釘選", color = Color(0xFF34D399), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
