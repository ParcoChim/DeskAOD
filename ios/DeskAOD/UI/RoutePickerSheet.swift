import SwiftUI

struct RoutePickerSheet: View {
    let slotIndex: Int
    let currentSlot: TransitSlot
    let transitService: TransitService
    let onSelect: (TransitSlot) -> Void

    @Environment(\.dismiss) private var dismiss

    private enum PickerStep { case routeSearch, gmbDirection, stopSelect }

    @State private var operatorType: TransitOperator
    @State private var gmbRegion: GmbRegion
    @State private var searchQuery: String = ""
    @State private var step: PickerStep = .routeSearch

    @State private var isLoading = false
    @State private var errorMsg: String? = nil
    @State private var routeResults: [RouteOption] = []
    @State private var gmbCodes: [String] = []
    @State private var selectedRoute: RouteOption? = nil
    @State private var stopResults: [StopOption] = []

    init(
        slotIndex: Int,
        currentSlot: TransitSlot,
        transitService: TransitService,
        onSelect: @escaping (TransitSlot) -> Void
    ) {
        self.slotIndex = slotIndex
        self.currentSlot = currentSlot
        self.transitService = transitService
        self.onSelect = onSelect
        _operatorType = State(initialValue: currentSlot.operatorType)
        _gmbRegion = State(initialValue: currentSlot.gmbRegion)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 10) {
                if step == .routeSearch {
                    // Operator & Region picker
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(TransitOperator.allCases) { op in
                                let selected = op == operatorType
                                let opColor = DeskTheme.operatorBadgeColor(op)
                                Button {
                                    operatorType = op
                                    searchQuery = ""
                                    triggerSearch()
                                } label: {
                                    Text(op.displayName)
                                        .font(.system(size: 12.5, weight: selected ? .bold : .medium))
                                        .foregroundColor(selected ? .white : Color(hex: 0xCBD5E1))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 7)
                                        .background(selected ? opColor.opacity(0.32) : Color(hex: 0x17223B))
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 10)
                                                .stroke(selected ? DeskTheme.operatorAccentColor(op) : Color.white.opacity(0.15), lineWidth: 1)
                                        )
                                        .cornerRadius(10)
                                }
                                .buttonStyle(.plain)
                            }

                            if operatorType == .gmb {
                                Divider().frame(height: 20)
                                ForEach(GmbRegion.allCases) { reg in
                                    let sel = reg == gmbRegion
                                    Button {
                                        gmbRegion = reg
                                        triggerSearch()
                                    } label: {
                                        Text(reg.label)
                                            .font(.system(size: 11.5, weight: .semibold))
                                            .foregroundColor(sel ? .white : Color(hex: 0x94A3B8))
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(sel ? Color(hex: 0x065F46) : Color(hex: 0x17223B))
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 8)
                                                    .stroke(sel ? Color(hex: 0x34D399) : Color.white.opacity(0.15), lineWidth: 1)
                                            )
                                            .cornerRadius(8)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }

                    // Search Bar
                    HStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .foregroundColor(Color(hex: 0x94A3B8))
                        TextField(searchPlaceholder, text: $searchQuery)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .foregroundColor(.white)
                            .onChange(of: searchQuery) { _ in
                                triggerSearch()
                            }
                        if !searchQuery.isEmpty {
                            Button {
                                searchQuery = ""
                                triggerSearch()
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .foregroundColor(Color(hex: 0x64748B))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 9)
                    .background(Color(hex: 0x16223C))
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.white.opacity(0.16), lineWidth: 1))
                    .cornerRadius(10)
                }

                // Body List
                ZStack {
                    if isLoading {
                        VStack(spacing: 8) {
                            ProgressView().tint(Color(hex: 0x60A5FA))
                            Text("正在載入香港實時路線資料...")
                                .font(.system(size: 12))
                                .foregroundColor(Color(hex: 0x94A3B8))
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else if let errorMsg {
                        Text(errorMsg)
                            .font(.system(size: 13))
                            .foregroundColor(Color(hex: 0xFBBF24))
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else if step == .routeSearch && operatorType == .gmb {
                        ScrollView {
                            LazyVStack(spacing: 6) {
                                ForEach(gmbCodes, id: \.self) { code in
                                    Button {
                                        loadGmbDirections(code: code)
                                    } label: {
                                        HStack {
                                            Text("\(gmbRegion.label)小巴 \(code)")
                                                .font(.system(size: 13.5, weight: .bold))
                                                .foregroundColor(Color(hex: 0x6EE7B7))
                                                .padding(.horizontal, 8)
                                                .padding(.vertical, 4)
                                                .background(Color(hex: 0x065F46))
                                                .cornerRadius(6)
                                            Text("點擊選擇方向及車站")
                                                .font(.system(size: 12))
                                                .foregroundColor(Color(hex: 0x94A3B8))
                                            Spacer()
                                            Image(systemName: "chevron.right")
                                                .font(.system(size: 12))
                                                .foregroundColor(Color(hex: 0x64748B))
                                        }
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 10)
                                        .background(Color(hex: 0x16223C))
                                        .cornerRadius(10)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    } else if step == .routeSearch || step == .gmbDirection {
                        ScrollView {
                            LazyVStack(spacing: 6) {
                                ForEach(routeResults) { opt in
                                    Button {
                                        loadStops(for: opt)
                                    } label: {
                                        HStack(spacing: 10) {
                                            Text(opt.route)
                                                .font(.system(size: 14, weight: .bold))
                                                .foregroundColor(DeskTheme.operatorAccentColor(opt.operatorType))
                                                .padding(.horizontal, 8)
                                                .padding(.vertical, 4)
                                                .background(DeskTheme.operatorBadgeColor(opt.operatorType).opacity(0.25))
                                                .cornerRadius(6)
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text("往 \(opt.destTc)")
                                                    .font(.system(size: 13, weight: .semibold))
                                                    .foregroundColor(.white)
                                                    .lineLimit(1)
                                                Text("由 \(opt.origTc) 開出")
                                                    .font(.system(size: 11))
                                                    .foregroundColor(Color(hex: 0x94A3B8))
                                                    .lineLimit(1)
                                            }
                                            Spacer()
                                            Text("揀站 ›")
                                                .font(.system(size: 12, weight: .semibold))
                                                .foregroundColor(Color(hex: 0x60A5FA))
                                        }
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 9)
                                        .background(Color(hex: 0x16223C))
                                        .cornerRadius(10)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    } else {
                        ScrollView {
                            LazyVStack(spacing: 6) {
                                ForEach(stopResults) { stop in
                                    Button {
                                        guard let chosen = selectedRoute else { return }
                                        let newSlot = TransitSlot(
                                            slotIndex: slotIndex,
                                            operatorType: chosen.operatorType,
                                            route: chosen.route,
                                            bound: chosen.bound,
                                            serviceType: chosen.serviceType,
                                            gmbRegion: chosen.gmbRegion,
                                            gmbRouteId: chosen.gmbRouteId,
                                            gmbRouteSeq: chosen.gmbRouteSeq,
                                            stopSeq: stop.stopSeq,
                                            stopId: stop.stopId,
                                            stopNameTc: stop.nameTc,
                                            destTc: chosen.destTc
                                        )
                                        onSelect(newSlot)
                                        dismiss()
                                    } label: {
                                        HStack(spacing: 10) {
                                            Text("\(stop.stopSeq)")
                                                .font(.system(size: 11, weight: .bold))
                                                .monospacedDigit()
                                                .foregroundColor(Color(hex: 0x93C5FD))
                                                .padding(.horizontal, 7)
                                                .padding(.vertical, 3)
                                                .background(Color(hex: 0x253559))
                                                .cornerRadius(6)
                                            Text(stop.nameTc)
                                                .font(.system(size: 13))
                                                .foregroundColor(.white)
                                                .lineLimit(1)
                                            Spacer()
                                            Text("釘選")
                                                .font(.system(size: 12, weight: .bold))
                                                .foregroundColor(Color(hex: 0x34D399))
                                        }
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 10)
                                        .background(Color(hex: 0x16223C))
                                        .cornerRadius(10)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                }
            }
            .padding(14)
            .background(Color(hex: 0x0E1629).ignoresSafeArea())
            .navigationTitle(navigationTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    if step != .routeSearch {
                        Button("返回") {
                            step = (step == .stopSelect && operatorType == .gmb) ? .gmbDirection : .routeSearch
                            errorMsg = nil
                        }
                    }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("關閉") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
        .onAppear { triggerSearch() }
    }

    private var navigationTitle: String {
        switch step {
        case .routeSearch: return "設定路線 #\(slotIndex + 1)"
        case .gmbDirection: return "選擇小巴方向"
        case .stopSelect: return "\(selectedRoute?.route ?? "") — 選擇上車站"
        }
    }

    private var searchPlaceholder: String {
        switch operatorType {
        case .kmb: return "搜尋九巴/龍運路線或目的地（如 81C、284）"
        case .ctb: return "搜尋城巴路線號碼（如 170、980X）"
        case .gmb: return "搜尋\(gmbRegion.label)專線小巴號碼（如 803、65A）"
        }
    }

    private func triggerSearch() {
        let currentOp = operatorType
        let currentReg = gmbRegion
        let q = searchQuery
        Task {
            isLoading = true
            errorMsg = nil
            do {
                switch currentOp {
                case .kmb:
                    routeResults = try await transitService.searchKmbRoutes(query: q)
                case .ctb:
                    routeResults = try await transitService.searchCtbRoutes(query: q)
                case .gmb:
                    gmbCodes = try await transitService.searchGmbRouteCodes(region: currentReg, query: q)
                }
            } catch {
                errorMsg = "載入路線失敗：\(error.localizedDescription)"
            }
            isLoading = false
        }
    }

    private func loadGmbDirections(code: String) {
        step = .gmbDirection
        routeResults = []
        errorMsg = nil
        Task {
            isLoading = true
            do {
                routeResults = try await transitService.getGmbRouteDirections(region: gmbRegion, routeCode: code)
                if routeResults.isEmpty { errorMsg = "搵唔到小巴 \(code) 嘅方向資料" }
            } catch {
                errorMsg = "載入小巴方向失敗：\(error.localizedDescription)"
            }
            isLoading = false
        }
    }

    private func loadStops(for option: RouteOption) {
        selectedRoute = option
        step = .stopSelect
        stopResults = []
        errorMsg = nil
        Task {
            isLoading = true
            do {
                switch option.operatorType {
                case .kmb:
                    stopResults = try await transitService.getKmbStops(
                        route: option.route,
                        bound: option.bound,
                        serviceType: option.serviceType
                    )
                case .ctb:
                    stopResults = try await transitService.getCtbStops(
                        route: option.route,
                        bound: option.bound
                    )
                case .gmb:
                    stopResults = try await transitService.getGmbStops(
                        routeId: option.gmbRouteId,
                        routeSeq: option.gmbRouteSeq
                    )
                }
                if stopResults.isEmpty { errorMsg = "呢條路線暫時未有車站資料" }
            } catch {
                errorMsg = "載入車站失敗：\(error.localizedDescription)"
            }
            isLoading = false
        }
    }
}
