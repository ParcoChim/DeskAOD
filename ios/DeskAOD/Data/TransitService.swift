import Foundation

actor TransitService {

    private let session: URLSession
    private let hkTimeZone = TimeZone(identifier: "Asia/Hong_Kong") ?? .current

    private var kmbRoutesCache: [RouteOption]?
    private var kmbStopsCache: [String: String]?
    private var ctbRoutesCache: [RouteOption]?
    private var ctbStopNameCache: [String: String] = [:]
    private var gmbRoutesByRegionCache: [GmbRegion: [String]]?

    init() {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 15
        config.timeoutIntervalForResource = 20
        self.session = URLSession(configuration: config)
    }

    private func fetchJSON(_ urlString: String) async throws -> [String: Any] {
        guard let url = URL(string: urlString) else {
            throw URLError(.badURL)
        }
        var req = URLRequest(url: url)
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        let (data, response) = try await session.data(for: req)
        if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            throw NSError(domain: "TransitService", code: http.statusCode, userInfo: [
                NSLocalizedDescriptionKey: "HTTP \(http.statusCode)"
            ])
        }
        guard let dict = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw URLError(.cannotParseResponse)
        }
        return dict
    }

    // MARK: - Live ETA Fetching

    func fetchEta(for slot: TransitSlot) async throws -> [EtaEntry] {
        switch slot.operatorType {
        case .kmb: return try await fetchKmbEta(slot)
        case .ctb: return try await fetchCtbEta(slot)
        case .gmb: return try await fetchGmbEta(slot)
        }
    }

    private func fetchKmbEta(_ slot: TransitSlot) async throws -> [EtaEntry] {
        let url = "https://data.etabus.gov.hk/v1/transport/kmb/eta/\(slot.stopId)/\(slot.route)/\(slot.serviceType)"
        let root = try await fetchJSON(url)
        let data = root["data"] as? [[String: Any]] ?? []
        let now = Date()

        let dirMatched = data.filter { item in
            let dir = (item["dir"] as? String) ?? ""
            return dir.caseInsensitiveCompare(slot.bound) == .orderedSame
        }

        let seqMatched = dirMatched.filter { item in
            guard let seq = intValue(item["seq"]) else { return true }
            return slot.stopSeq <= 0 || seq == slot.stopSeq
        }
        let finalList = seqMatched.isEmpty ? dirMatched : seqMatched

        return finalList.prefix(3).map { item in
            parseIsoEta(
                etaIso: item["eta"] as? String,
                remark: (item["rmk_tc"] as? String) ?? "",
                now: now
            )
        }
    }

    private func fetchCtbEta(_ slot: TransitSlot) async throws -> [EtaEntry] {
        let url = "https://rt.data.gov.hk/v2/transport/citybus/eta/CTB/\(slot.stopId)/\(slot.route)"
        let root = try await fetchJSON(url)
        let data = root["data"] as? [[String: Any]] ?? []
        let now = Date()

        let dirMatched = data.filter { item in
            let dir = (item["dir"] as? String) ?? ""
            return dir.caseInsensitiveCompare(slot.bound) == .orderedSame
        }

        let seqMatched = dirMatched.filter { item in
            guard let seq = intValue(item["seq"]) else { return true }
            return slot.stopSeq <= 0 || seq == slot.stopSeq
        }
        let finalList = seqMatched.isEmpty ? dirMatched : seqMatched

        return finalList.prefix(3).map { item in
            parseIsoEta(
                etaIso: item["eta"] as? String,
                remark: (item["rmk_tc"] as? String) ?? "",
                now: now
            )
        }
    }

    private func fetchGmbEta(_ slot: TransitSlot) async throws -> [EtaEntry] {
        let url = "https://data.etagmb.gov.hk/eta/route-stop/\(slot.gmbRouteId)/\(slot.gmbRouteSeq)/\(slot.stopSeq)"
        let root = try await fetchJSON(url)
        guard let dataObj = root["data"] as? [String: Any] else { return [] }
        if let enabled = dataObj["enabled"] as? Bool, !enabled {
            let desc = (dataObj["description_tc"] as? String) ?? "暫停服務"
            return [EtaEntry(minutes: nil, clockTime: "", remark: desc)]
        }
        let etaList = dataObj["eta"] as? [[String: Any]] ?? []
        return etaList.prefix(3).map { item in
            let diff = intValue(item["diff"]).map { max(0, $0) }
            let ts = item["timestamp"] as? String
            let rmk = (item["remarks_tc"] as? String) ?? ""
            let clock = ts.flatMap { parseIsoDate($0) }.map { formatHHmm($0) } ?? ""
            return EtaEntry(minutes: diff, clockTime: clock, remark: rmk)
        }
    }

    // MARK: - Route & Stop Search

    func searchKmbRoutes(query: String) async throws -> [RouteOption] {
        let all: [RouteOption]
        if let cached = kmbRoutesCache {
            all = cached
        } else {
            let root = try await fetchJSON("https://data.etabus.gov.hk/v1/transport/kmb/route/")
            let items = root["data"] as? [[String: Any]] ?? []
            all = items.map { o in
                RouteOption(
                    operatorType: .kmb,
                    route: (o["route"] as? String) ?? "",
                    bound: (o["bound"] as? String) ?? "O",
                    serviceType: (o["service_type"] as? String) ?? "1",
                    origTc: (o["orig_tc"] as? String) ?? "",
                    destTc: (o["dest_tc"] as? String) ?? ""
                )
            }
            kmbRoutesCache = all
        }

        let q = query.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        if q.isEmpty { return Array(all.prefix(40)) }

        return Array(all.filter {
            $0.route.uppercased().hasPrefix(q) ||
            $0.destTc.contains(q) ||
            $0.origTc.contains(q)
        }.sorted { a, b in
            let aExact = a.route.uppercased() == q
            let bExact = b.route.uppercased() == q
            if aExact != bExact { return aExact }
            if a.route.count != b.route.count { return a.route.count < b.route.count }
            return a.route < b.route
        }.prefix(40))
    }

    func getKmbStops(route: String, bound: String, serviceType: String) async throws -> [StopOption] {
        let dirWord = bound.uppercased() == "I" ? "inbound" : "outbound"
        let stopMap: [String: String]
        if let cached = kmbStopsCache {
            stopMap = cached
        } else {
            let root = try await fetchJSON("https://data.etabus.gov.hk/v1/transport/kmb/stop")
            let items = root["data"] as? [[String: Any]] ?? []
            var map: [String: String] = [:]
            map.reserveCapacity(items.count)
            for o in items {
                if let id = o["stop"] as? String, let name = o["name_tc"] as? String {
                    map[id] = name
                }
            }
            kmbStopsCache = map
            stopMap = map
        }

        let root = try await fetchJSON("https://data.etabus.gov.hk/v1/transport/kmb/route-stop/\(route)/\(dirWord)/\(serviceType)")
        let items = root["data"] as? [[String: Any]] ?? []
        return items.map { o in
            let stopId = (o["stop"] as? String) ?? ""
            let seq = intValue(o["seq"]) ?? 1
            let name = stopMap[stopId] ?? "車站 \(stopId)"
            return StopOption(stopId: stopId, stopSeq: seq, nameTc: name)
        }
    }

    func searchCtbRoutes(query: String) async throws -> [RouteOption] {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()

        // Fast direct route lookup when user typed a specific route code
        if !q.isEmpty, ctbRoutesCache == nil {
            if let root = try? await fetchJSON("https://rt.data.gov.hk/v2/transport/citybus/route/CTB/\(q)"),
               let o = root["data"] as? [String: Any],
               let routeCode = o["route"] as? String, !routeCode.isEmpty {
                let orig = (o["orig_tc"] as? String) ?? ""
                let dest = (o["dest_tc"] as? String) ?? ""
                return [
                    RouteOption(operatorType: .ctb, route: routeCode, bound: "O", origTc: orig, destTc: dest),
                    RouteOption(operatorType: .ctb, route: routeCode, bound: "I", origTc: dest, destTc: orig)
                ]
            }
        }

        let all: [RouteOption]
        if let cached = ctbRoutesCache {
            all = cached
        } else {
            let root = try await fetchJSON("https://rt.data.gov.hk/v2/transport/citybus/route/CTB")
            let items = root["data"] as? [[String: Any]] ?? []
            var built: [RouteOption] = []
            for o in items {
                let r = (o["route"] as? String) ?? ""
                let orig = (o["orig_tc"] as? String) ?? ""
                let dest = (o["dest_tc"] as? String) ?? ""
                built.append(RouteOption(operatorType: .ctb, route: r, bound: "O", origTc: orig, destTc: dest))
                built.append(RouteOption(operatorType: .ctb, route: r, bound: "I", origTc: dest, destTc: orig))
            }
            ctbRoutesCache = built
            all = built
        }

        if q.isEmpty { return Array(all.prefix(40)) }
        return Array(all.filter {
            $0.route.uppercased().hasPrefix(q) ||
            $0.destTc.contains(q) ||
            $0.origTc.contains(q)
        }.sorted { a, b in
            let aExact = a.route.uppercased() == q
            let bExact = b.route.uppercased() == q
            if aExact != bExact { return aExact }
            if a.route.count != b.route.count { return a.route.count < b.route.count }
            return a.route < b.route
        }.prefix(40))
    }

    func getCtbStops(route: String, bound: String) async throws -> [StopOption] {
        let dirWord = bound.uppercased() == "I" ? "inbound" : "outbound"
        let root = try await fetchJSON("https://rt.data.gov.hk/v2/transport/citybus/route-stop/CTB/\(route)/\(dirWord)")
        let items = root["data"] as? [[String: Any]] ?? []
        let rawPairs: [(String, Int)] = items.map { o in
            ((o["stop"] as? String) ?? "", intValue(o["seq"]) ?? 1)
        }

        var resolved: [StopOption] = []
        // Fetch stop names in batches of 8 concurrently
        for batchStart in stride(from: 0, to: rawPairs.count, by: 8) {
            let batchEnd = min(batchStart + 8, rawPairs.count)
            let slice = Array(rawPairs[batchStart..<batchEnd])
            let batchResult = await withTaskGroup(of: (Int, StopOption).self) { group in
                for (offset, pair) in slice.enumerated() {
                    let stopId = pair.0
                    let seq = pair.1
                    let cached = ctbStopNameCache[stopId]
                    group.addTask {
                        if let cached {
                            return (offset, StopOption(stopId: stopId, stopSeq: seq, nameTc: cached))
                        }
                        let fetchedName = await self.fetchCtbStopName(stopId)
                        return (offset, StopOption(stopId: stopId, stopSeq: seq, nameTc: fetchedName))
                    }
                }
                var tmp: [(Int, StopOption)] = []
                for await pair in group { tmp.append(pair) }
                return tmp.sorted { $0.0 < $1.0 }.map { $0.1 }
            }
            resolved.append(contentsOf: batchResult)
        }
        return resolved
    }

    private func fetchCtbStopName(_ stopId: String) async -> String {
        if let cached = ctbStopNameCache[stopId] { return cached }
        if let root = try? await fetchJSON("https://rt.data.gov.hk/v2/transport/citybus/stop/\(stopId)"),
           let dataObj = root["data"] as? [String: Any],
           let name = dataObj["name_tc"] as? String, !name.isEmpty {
            ctbStopNameCache[stopId] = name
            return name
        }
        return "車站 \(stopId)"
    }

    func searchGmbRouteCodes(region: GmbRegion, query: String) async throws -> [String] {
        let map: [GmbRegion: [String]]
        if let cached = gmbRoutesByRegionCache {
            map = cached
        } else {
            let root = try await fetchJSON("https://data.etagmb.gov.hk/route/")
            let routesObj = (root["data"] as? [String: Any])?["routes"] as? [String: Any] ?? [:]
            var parsed: [GmbRegion: [String]] = [:]
            for reg in GmbRegion.allCases {
                parsed[reg] = (routesObj[reg.rawValue] as? [String]) ?? []
            }
            gmbRoutesByRegionCache = parsed
            map = parsed
        }
        let list = map[region] ?? []
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        if q.isEmpty { return Array(list.prefix(60)) }
        return Array(list.filter { $0.uppercased().hasPrefix(q) }.sorted { a, b in
            let aExact = a.uppercased() == q
            let bExact = b.uppercased() == q
            if aExact != bExact { return aExact }
            if a.count != b.count { return a.count < b.count }
            return a < b
        }.prefix(60))
    }

    func getGmbRouteDirections(region: GmbRegion, routeCode: String) async throws -> [RouteOption] {
        let root = try await fetchJSON("https://data.etagmb.gov.hk/route/\(region.rawValue)/\(routeCode)")
        let variants = root["data"] as? [[String: Any]] ?? []
        var results: [RouteOption] = []
        for v in variants {
            guard let routeId = intValue(v["route_id"]) else { continue }
            let descTc = (v["description_tc"] as? String) ?? ""
            let suffix = (!descTc.isEmpty && descTc != "正常班次") ? " (\(descTc))" : ""
            let dirs = v["directions"] as? [[String: Any]] ?? []
            for d in dirs {
                let rSeq = intValue(d["route_seq"]) ?? 1
                let orig = (d["orig_tc"] as? String) ?? ""
                let dest = (d["dest_tc"] as? String) ?? ""
                results.append(RouteOption(
                    operatorType: .gmb,
                    route: routeCode,
                    gmbRegion: region,
                    gmbRouteId: routeId,
                    gmbRouteSeq: rSeq,
                    origTc: orig,
                    destTc: dest + suffix
                ))
            }
        }
        return results
    }

    func getGmbStops(routeId: Int, routeSeq: Int) async throws -> [StopOption] {
        let root = try await fetchJSON("https://data.etagmb.gov.hk/route-stop/\(routeId)/\(routeSeq)")
        let stops = (root["data"] as? [String: Any])?["route_stops"] as? [[String: Any]] ?? []
        return stops.map { o in
            let sid = String(intValue(o["stop_id"]) ?? 0)
            let seq = intValue(o["stop_seq"]) ?? 1
            let name = (o["name_tc"] as? String) ?? ""
            return StopOption(stopId: sid, stopSeq: seq, nameTc: name)
        }
    }

    // MARK: - Helpers

    private func parseIsoEta(etaIso: String?, remark: String, now: Date) -> EtaEntry {
        guard let etaIso, !etaIso.isEmpty, let date = parseIsoDate(etaIso) else {
            return EtaEntry(minutes: nil, clockTime: "", remark: remark.isEmpty ? "暫無班次" : remark)
        }
        let diffSec = date.timeIntervalSince(now)
        let mins = max(0, Int((diffSec + 29) / 60))
        return EtaEntry(minutes: mins, clockTime: formatHHmm(date), remark: remark)
    }

    private func parseIsoDate(_ str: String) -> Date? {
        let f1 = ISO8601DateFormatter()
        f1.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        if let d = f1.date(from: str) { return d }
        let f2 = ISO8601DateFormatter()
        f2.formatOptions = [.withInternetDateTime]
        return f2.date(from: str)
    }

    private func formatHHmm(_ date: Date) -> String {
        let df = DateFormatter()
        df.timeZone = hkTimeZone
        df.dateFormat = "HH:mm"
        return df.string(from: date)
    }

    private func intValue(_ any: Any?) -> Int? {
        if let i = any as? Int { return i }
        if let s = any as? String { return Int(s) }
        if let n = any as? NSNumber { return n.intValue }
        return nil
    }
}
