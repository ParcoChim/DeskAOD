package com.deskaod.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.math.max

class TransitRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val hkZone = ZoneId.of("Asia/Hong_Kong")
    private val hhmmFormatter = DateTimeFormatter.ofPattern("HH:mm")

    // In-memory caches to keep route/stop picking snappy
    @Volatile
    private var kmbRoutesCache: List<RouteOption>? = null

    @Volatile
    private var kmbStopsCache: Map<String, String>? = null

    @Volatile
    private var ctbRoutesCache: List<RouteOption>? = null

    private val ctbStopNameCache = mutableMapOf<String, String>()

    @Volatile
    private var gmbRoutesByRegionCache: Map<GmbRegion, List<String>>? = null

    private suspend fun getJsonObject(url: String): JsonObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val body = resp.body?.string() ?: throw IllegalStateException("Empty response")
            json.parseToJsonElement(body).jsonObject
        }
    }

    // =========================================================================
    // LIVE ETA FETCHING (KMB / CTB / GMB)
    // =========================================================================

    suspend fun fetchEta(slot: TransitSlot): List<EtaEntry> = when (slot.operator) {
        TransitOperator.KMB -> fetchKmbEta(slot)
        TransitOperator.CTB -> fetchCtbEta(slot)
        TransitOperator.GMB -> fetchGmbEta(slot)
    }

    private suspend fun fetchKmbEta(slot: TransitSlot): List<EtaEntry> {
        val url = "https://data.etabus.gov.hk/v1/transport/kmb/eta/${slot.stopId}/${slot.route}/${slot.serviceType}"
        val root = getJsonObject(url)
        val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
        val now = OffsetDateTime.now(hkZone)

        val matched = data.mapNotNull { it.jsonObject }
            .filter { obj ->
                val dir = obj["dir"]?.jsonPrimitive?.contentOrNull ?: ""
                dir.equals(slot.bound, ignoreCase = true)
            }

        // If the same stop appears multiple times on circular routes, prefer matching seq
        val seqFiltered = matched.filter { obj ->
            val seq = obj["seq"]?.jsonPrimitive?.intOrNull
            seq == null || slot.stopSeq <= 0 || seq == slot.stopSeq
        }.ifEmpty { matched }

        return seqFiltered.take(3).map { obj ->
            parseIsoEtaEntry(
                etaIso = obj["eta"]?.jsonPrimitive?.contentOrNull,
                remark = obj["rmk_tc"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                now = now
            )
        }
    }

    private suspend fun fetchCtbEta(slot: TransitSlot): List<EtaEntry> {
        val url = "https://rt.data.gov.hk/v2/transport/citybus/eta/CTB/${slot.stopId}/${slot.route}"
        val root = getJsonObject(url)
        val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
        val now = OffsetDateTime.now(hkZone)

        val matched = data.mapNotNull { it.jsonObject }
            .filter { obj ->
                val dir = obj["dir"]?.jsonPrimitive?.contentOrNull ?: ""
                dir.equals(slot.bound, ignoreCase = true)
            }

        val seqFiltered = matched.filter { obj ->
            val seq = obj["seq"]?.jsonPrimitive?.intOrNull
            seq == null || slot.stopSeq <= 0 || seq == slot.stopSeq
        }.ifEmpty { matched }

        return seqFiltered.take(3).map { obj ->
            parseIsoEtaEntry(
                etaIso = obj["eta"]?.jsonPrimitive?.contentOrNull,
                remark = obj["rmk_tc"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                now = now
            )
        }
    }

    private suspend fun fetchGmbEta(slot: TransitSlot): List<EtaEntry> {
        val url = "https://data.etagmb.gov.hk/eta/route-stop/${slot.gmbRouteId}/${slot.gmbRouteSeq}/${slot.stopSeq}"
        val root = getJsonObject(url)
        val dataObj = root["data"]?.jsonObject ?: return emptyList()
        val enabled = dataObj["enabled"]?.jsonPrimitive?.contentOrNull != "false"
        if (!enabled) {
            val desc = dataObj["description_tc"]?.jsonPrimitive?.contentOrNull ?: "暫停服務"
            return listOf(EtaEntry(minutes = null, remark = desc))
        }
        val etaList = dataObj["eta"]?.jsonArray ?: return emptyList()
        return etaList.take(3).map { elem ->
            val obj = elem.jsonObject
            val diff = obj["diff"]?.jsonPrimitive?.intOrNull
            val ts = obj["timestamp"]?.jsonPrimitive?.contentOrNull
            val rmk = obj["remarks_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val clock = ts?.let {
                runCatching {
                    OffsetDateTime.parse(it).atZoneSameInstant(hkZone).format(hhmmFormatter)
                }.getOrDefault("")
            }.orEmpty()
            EtaEntry(
                minutes = diff?.let { max(0, it) },
                clockTime = clock,
                remark = rmk
            )
        }
    }

    private fun parseIsoEtaEntry(etaIso: String?, remark: String, now: OffsetDateTime): EtaEntry {
        if (etaIso.isNullOrBlank()) {
            return EtaEntry(minutes = null, remark = remark.ifBlank { "暫無班次" })
        }
        return runCatching {
            val etaTime = OffsetDateTime.parse(etaIso)
            val diffSec = Duration.between(now, etaTime).seconds
            val mins = max(0, ((diffSec + 29) / 60).toInt())
            val clock = etaTime.atZoneSameInstant(hkZone).format(hhmmFormatter)
            EtaEntry(minutes = mins, clockTime = clock, remark = remark)
        }.getOrElse {
            EtaEntry(minutes = null, remark = remark.ifBlank { "暫無班次" })
        }
    }

    // =========================================================================
    // ROUTE & STOP PICKER SEARCH APIs
    // =========================================================================

    suspend fun searchKmbRoutes(query: String): List<RouteOption> {
        val all = kmbRoutesCache ?: run {
            val root = getJsonObject("https://data.etabus.gov.hk/v1/transport/kmb/route/")
            val list = root["data"]?.jsonArray.orEmpty().map { elem ->
                val o = elem.jsonObject
                RouteOption(
                    operator = TransitOperator.KMB,
                    route = o["route"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    bound = o["bound"]?.jsonPrimitive?.contentOrNull ?: "O",
                    serviceType = o["service_type"]?.jsonPrimitive?.contentOrNull ?: "1",
                    origTc = o["orig_tc"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    destTc = o["dest_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                )
            }
            kmbRoutesCache = list
            list
        }
        val q = query.trim().uppercase()
        if (q.isEmpty()) return all.take(40)
        return all.filter {
            it.route.uppercase().startsWith(q) ||
                it.destTc.contains(q) ||
                it.origTc.contains(q)
        }.sortedWith(
            compareByDescending<RouteOption> { it.route.equals(q, ignoreCase = true) }
                .thenBy { it.route.length }
                .thenBy { it.route }
                .thenBy { it.serviceType }
        ).take(40)
    }

    suspend fun getKmbStops(route: String, bound: String, serviceType: String): List<StopOption> {
        val dirWord = if (bound.equals("I", ignoreCase = true)) "inbound" else "outbound"
        val stopMap = kmbStopsCache ?: run {
            val root = getJsonObject("https://data.etabus.gov.hk/v1/transport/kmb/stop")
            val map = root["data"]?.jsonArray.orEmpty().associate { elem ->
                val o = elem.jsonObject
                val id = o["stop"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val name = o["name_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                id to name
            }
            kmbStopsCache = map
            map
        }

        val root = getJsonObject("https://data.etabus.gov.hk/v1/transport/kmb/route-stop/$route/$dirWord/$serviceType")
        return root["data"]?.jsonArray.orEmpty().map { elem ->
            val o = elem.jsonObject
            val stopId = o["stop"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val seq = o["seq"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1
            StopOption(
                stopId = stopId,
                stopSeq = seq,
                nameTc = stopMap[stopId].orEmpty().ifBlank { "車站 $stopId" }
            )
        }
    }

    suspend fun searchCtbRoutes(query: String): List<RouteOption> {
        val q = query.trim().uppercase()
        // Fast direct lookup if user typed a specific route code and full list isn't cached yet
        if (q.isNotEmpty() && ctbRoutesCache == null) {
            val direct = runCatching {
                val root = getJsonObject("https://rt.data.gov.hk/v2/transport/citybus/route/CTB/$q")
                val o = root["data"]?.jsonObject
                val routeCode = o?.get("route")?.jsonPrimitive?.contentOrNull
                if (!routeCode.isNullOrBlank()) {
                    val orig = o["orig_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val dest = o["dest_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    listOf(
                        RouteOption(TransitOperator.CTB, routeCode, "O", "1", origTc = orig, destTc = dest),
                        RouteOption(TransitOperator.CTB, routeCode, "I", "1", origTc = dest, destTc = orig)
                    )
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())
            if (direct.isNotEmpty()) return direct
        }

        val all = ctbRoutesCache ?: run {
            val root = getJsonObject("https://rt.data.gov.hk/v2/transport/citybus/route/CTB")
            val list = root["data"]?.jsonArray.orEmpty().flatMap { elem ->
                val o = elem.jsonObject
                val r = o["route"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val orig = o["orig_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val dest = o["dest_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                listOf(
                    RouteOption(TransitOperator.CTB, r, "O", "1", origTc = orig, destTc = dest),
                    RouteOption(TransitOperator.CTB, r, "I", "1", origTc = dest, destTc = orig)
                )
            }
            ctbRoutesCache = list
            list
        }

        if (q.isEmpty()) return all.take(40)
        return all.filter {
            it.route.uppercase().startsWith(q) ||
                it.destTc.contains(q) ||
                it.origTc.contains(q)
        }.sortedWith(
            compareByDescending<RouteOption> { it.route.equals(q, ignoreCase = true) }
                .thenBy { it.route.length }
                .thenBy { it.route }
        ).take(40)
    }

    suspend fun getCtbStops(route: String, bound: String): List<StopOption> = coroutineScope {
        val dirWord = if (bound.equals("I", ignoreCase = true)) "inbound" else "outbound"
        val root = getJsonObject("https://rt.data.gov.hk/v2/transport/citybus/route-stop/CTB/$route/$dirWord")
        val rawStops = root["data"]?.jsonArray.orEmpty().map { elem ->
            val o = elem.jsonObject
            val stopId = o["stop"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val seq = o["seq"]?.jsonPrimitive?.intOrNull ?: 1
            stopId to seq
        }

        // Resolve stop names in small parallel batches
        val result = mutableListOf<StopOption>()
        rawStops.chunked(8).forEach { batch ->
            val resolved = batch.map { (stopId, seq) ->
                async {
                    val cached = synchronized(ctbStopNameCache) { ctbStopNameCache[stopId] }
                    val name = cached ?: runCatching {
                        val sRoot = getJsonObject("https://rt.data.gov.hk/v2/transport/citybus/stop/$stopId")
                        val n = sRoot["data"]?.jsonObject?.get("name_tc")?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (n.isNotBlank()) {
                            synchronized(ctbStopNameCache) { ctbStopNameCache[stopId] = n }
                        }
                        n
                    }.getOrDefault("")
                    StopOption(stopId = stopId, stopSeq = seq, nameTc = name.ifBlank { "車站 $stopId" })
                }
            }.awaitAll()
            result.addAll(resolved)
        }
        result
    }

    suspend fun searchGmbRouteCodes(region: GmbRegion, query: String): List<String> {
        val map = gmbRoutesByRegionCache ?: run {
            val root = getJsonObject("https://data.etagmb.gov.hk/route/")
            val routesObj = root["data"]?.jsonObject?.get("routes")?.jsonObject ?: JsonObject(emptyMap())
            val parsed = GmbRegion.entries.associateWith { reg ->
                routesObj[reg.code]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonPrimitive.contentOrNull }
            }
            gmbRoutesByRegionCache = parsed
            parsed
        }
        val list = map[region].orEmpty()
        val q = query.trim().uppercase()
        if (q.isEmpty()) return list.take(60)
        return list.filter { it.uppercase().startsWith(q) }
            .sortedWith(compareByDescending<String> { it.equals(q, ignoreCase = true) }.thenBy { it.length }.thenBy { it })
            .take(60)
    }

    suspend fun getGmbRouteDirections(region: GmbRegion, routeCode: String): List<RouteOption> {
        val root = getJsonObject("https://data.etagmb.gov.hk/route/${region.code}/$routeCode")
        val variants = root["data"]?.jsonArray.orEmpty()
        val results = mutableListOf<RouteOption>()
        variants.forEach { variantElem ->
            val v = variantElem.jsonObject
            val routeId = v["route_id"]?.jsonPrimitive?.intOrNull ?: return@forEach
            val descTc = v["description_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val dirs = v["directions"]?.jsonArray.orEmpty()
            dirs.forEach { dElem ->
                val d = dElem.jsonObject
                val rSeq = d["route_seq"]?.jsonPrimitive?.intOrNull ?: 1
                val orig = d["orig_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val dest = d["dest_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val suffix = if (descTc.isNotBlank() && descTc != "正常班次") " ($descTc)" else ""
                results.add(
                    RouteOption(
                        operator = TransitOperator.GMB,
                        route = routeCode,
                        gmbRegion = region,
                        gmbRouteId = routeId,
                        gmbRouteSeq = rSeq,
                        origTc = orig,
                        destTc = dest + suffix
                    )
                )
            }
        }
        return results
    }

    suspend fun getGmbStops(routeId: Int, routeSeq: Int): List<StopOption> {
        val root = getJsonObject("https://data.etagmb.gov.hk/route-stop/$routeId/$routeSeq")
        val stops = root["data"]?.jsonObject?.get("route_stops")?.jsonArray.orEmpty()
        return stops.map { elem ->
            val o = elem.jsonObject
            StopOption(
                stopId = o["stop_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                stopSeq = o["stop_seq"]?.jsonPrimitive?.intOrNull ?: 1,
                nameTc = o["name_tc"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
        }
    }
}
