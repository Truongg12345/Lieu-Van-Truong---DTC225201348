package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.ChiTietMonEntity;
import com.restaurant.chatbot.model.KhoEntity;
import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.ChiTietMonRepository;
import com.restaurant.chatbot.repository.CthdRepository;
import com.restaurant.chatbot.repository.KhoRepository;
import com.restaurant.chatbot.repository.MenuRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class InventoryModule {

    static final double WARNING_THRESHOLD = 10D;
    static final double CRITICAL_THRESHOLD = 5D;

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 31;
    private static final int DEFAULT_TOP_LIMIT = 5;
    private static final int MAX_TOP_LIMIT = 20;
    private static final int DEFAULT_LIST_LIMIT = 20;
    private static final int MAX_LIST_LIMIT = 50;
    private static final int MAX_LOOKUP_CANDIDATES = 10;

    private final KhoRepository khoRepository;
    private final CthdRepository cthdRepository;
    private final MenuRepository menuRepository;
    private final ChiTietMonRepository chiTietMonRepository;

    public InventoryStatusResult getInventoryStatus(String tenSanPham) {
        return khoRepository.findByTenSanPhamIgnoreCase(tenSanPham)
                .map(item -> new InventoryStatusResult(
                        true,
                        item.getTenSanPham(),
                        item.getTonDu(),
                        item.getDonVi(),
                        item.getDonGia(),
                        estimateValue(item.getTonDu(), item.getDonGia()),
                        "OK"))
                .orElseGet(() -> new InventoryStatusResult(
                        false,
                        tenSanPham,
                        null,
                        null,
                        null,
                        BigDecimal.ZERO,
                        "Khong tim thay san pham nay trong kho"));
    }

    public InventoryItemsListResult listInventoryItems(String keyword, Boolean lowStockOnly, Integer limit) {
        int topN = sanitizeListLimit(limit);
        boolean lowStockFilter = Boolean.TRUE.equals(lowStockOnly);
        String normalizedKeyword = normalizeKey(keyword);

        List<InventoryBasicItem> items = getActiveItems().stream()
                .filter(item -> normalizedKeyword.isEmpty() || normalizeKey(item.getTenSanPham()).contains(normalizedKeyword))
                .map(this::toInventoryBasicItem)
                .filter(item -> !lowStockFilter || item.severity() != Severity.NORMAL)
                .sorted(Comparator.comparing(InventoryBasicItem::tenSanPham, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(topN)
                .toList();

        return new InventoryItemsListResult(
                safeTrim(keyword),
                lowStockFilter,
                topN,
                items.size(),
                items);
    }

    public InventoryItemDetailResult getInventoryItemDetail(String ingredientRef) {
        IngredientLookupResult lookupResult = resolveIngredient(ingredientRef);
        if (!lookupResult.matched()) {
            return new InventoryItemDetailResult(
                    false,
                    lookupResult.ambiguous(),
                    lookupResult.message(),
                    null,
                    lookupResult.candidates(),
                    null);
        }

        InventoryStatusResult status = getInventoryStatus(lookupResult.ingredientName());
        if (!status.found()) {
            return new InventoryItemDetailResult(
                    false,
                    false,
                    "Khong tim thay nguyen lieu phu hop trong kho.",
                    new IngredientLookupCandidate(lookupResult.ingredientName(), lookupResult.donVi()),
                    List.of(),
                    null);
        }

        InventoryBasicItem item = new InventoryBasicItem(
                status.tenSanPham(),
                status.tonDu(),
                status.donVi(),
                status.donGia(),
                status.estimatedValue(),
                classifySeverity(status.tonDu()));

        return new InventoryItemDetailResult(
                true,
                false,
                "OK",
                new IngredientLookupCandidate(status.tenSanPham(), status.donVi()),
                List.of(),
                item);
    }

    public List<InventoryAlertItem> getLowStockItems() {
        return getActiveItems().stream()
                .filter(item -> stockValue(item.getTonDu()) < WARNING_THRESHOLD)
                .map(this::toAlertItem)
                .sorted(Comparator.comparing(InventoryAlertItem::tenSanPham))
                .toList();
    }

    public InventoryOverviewResult getInventoryOverview() {
        List<KhoEntity> items = getActiveItems();

        long warningCount = 0L;
        long criticalCount = 0L;
        long outOfStockCount = 0L;

        for (KhoEntity item : items) {
            Severity severity = classifySeverity(item.getTonDu());
            if (severity == Severity.WARNING) {
                warningCount++;
            } else if (severity == Severity.CRITICAL) {
                criticalCount++;
            } else if (severity == Severity.OUT_OF_STOCK) {
                outOfStockCount++;
            }
        }

        BigDecimal totalEstimatedValue = khoRepository.sumEstimatedStockValue();
        return new InventoryOverviewResult(
                items.size(),
                warningCount,
                criticalCount,
                outOfStockCount,
                totalEstimatedValue == null ? BigDecimal.ZERO : totalEstimatedValue);
    }

    public MenuIngredientsResult getMenuIngredients(String menuRef) {
        MenuLookupResult menuLookup = resolveMenu(menuRef);
        if (!menuLookup.matched()) {
            return new MenuIngredientsResult(
                    false,
                    menuLookup.ambiguous(),
                    menuLookup.message(),
                    null,
                    menuLookup.candidates(),
                    List.of());
        }

        Map<String, KhoEntity> stockByIngredient = activeStockByNormalizedName();
        List<MenuIngredientItem> items = chiTietMonRepository.findByIdMaMon(menuLookup.menu().getMaMon()).stream()
                .map(item -> toMenuIngredientItem(item, stockByIngredient))
                .sorted(Comparator.comparing(MenuIngredientItem::tenNguyenLieu, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();

        return new MenuIngredientsResult(
                true,
                false,
                items.isEmpty() ? "Mon nay chua co cong thuc nguyen lieu." : "OK",
                toMenuLookupCandidate(menuLookup.menu()),
                List.of(),
                items);
    }

    public MenuIngredientsComparisonResult compareMenuIngredients(String menuRefA, String menuRefB) {
        MenuLookupResult lookupA = resolveMenu(menuRefA);
        MenuLookupResult lookupB = resolveMenu(menuRefB);

        if (!lookupA.matched() || !lookupB.matched()) {
            return new MenuIngredientsComparisonResult(
                    false,
                    lookupA.ambiguous() || lookupB.ambiguous(),
                    buildMenuLookupFailureMessage(lookupA, lookupB),
                    lookupA.menu() == null ? null : toMenuLookupCandidate(lookupA.menu()),
                    lookupB.menu() == null ? null : toMenuLookupCandidate(lookupB.menu()),
                    lookupA.candidates(),
                    lookupB.candidates(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of());
        }

        Map<String, IngredientRequirement> requirementsA = ingredientRequirementsByMenu(lookupA.menu().getMaMon());
        Map<String, IngredientRequirement> requirementsB = ingredientRequirementsByMenu(lookupB.menu().getMaMon());

        Set<String> keys = requirementsA.keySet().stream().collect(Collectors.toSet());
        keys.addAll(requirementsB.keySet());

        Map<String, KhoEntity> stockByIngredient = activeStockByNormalizedName();

        List<IngredientComparisonItem> common = new ArrayList<>();
        List<IngredientComparisonItem> onlyA = new ArrayList<>();
        List<IngredientComparisonItem> onlyB = new ArrayList<>();
        List<String> shortageWarnings = new ArrayList<>();

        for (String key : keys) {
            IngredientRequirement reqA = requirementsA.get(key);
            IngredientRequirement reqB = requirementsB.get(key);
            IngredientComparisonItem item = toIngredientComparisonItem(key, reqA, reqB, stockByIngredient.get(key));
            if (item.shortageA() || item.shortageB()) {
                shortageWarnings.add(item.tenNguyenLieu());
            }
            if (reqA != null && reqB != null) {
                common.add(item);
            } else if (reqA != null) {
                onlyA.add(item);
            } else {
                onlyB.add(item);
            }
        }

        Comparator<IngredientComparisonItem> byName = Comparator.comparing(
                IngredientComparisonItem::tenNguyenLieu,
                Comparator.nullsLast(String::compareToIgnoreCase));
        common.sort(byName);
        onlyA.sort(byName);
        onlyB.sort(byName);
        shortageWarnings.sort(String::compareToIgnoreCase);

        return new MenuIngredientsComparisonResult(
                true,
                false,
                "OK",
                toMenuLookupCandidate(lookupA.menu()),
                toMenuLookupCandidate(lookupB.menu()),
                List.of(),
                List.of(),
                common,
                onlyA,
                onlyB,
                shortageWarnings);
    }

    public InventoryDailyDemandSummaryResult getInventoryDailyDemandSummary(Integer days) {
        int windowDays = sanitizeDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LinkedHashMap<LocalDate, DailyDemandAccumulator> buckets = new LinkedHashMap<>();
        for (int i = 0; i < windowDays; i++) {
            LocalDate date = fromDate.plusDays(i);
            buckets.put(date, new DailyDemandAccumulator());
        }

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        for (Object[] row : cthdRepository.summarizeDailyDemandBetween(fromDateTime, toDateTimeExclusive)) {
            LocalDate date = asLocalDate(row, 0);
            DailyDemandAccumulator acc = buckets.get(date);
            if (acc == null) {
                continue;
            }
            acc.totalOrders += asLong(row, 1);
            acc.totalQuantity = acc.totalQuantity.add(asBigDecimal(row, 2));
        }

        List<InventoryDailyDemandItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, DailyDemandAccumulator> entry : buckets.entrySet()) {
            DailyDemandAccumulator acc = entry.getValue();
            items.add(new InventoryDailyDemandItem(
                    entry.getKey(),
                    acc.totalOrders,
                    acc.totalQuantity));
        }

        return new InventoryDailyDemandSummaryResult(fromDate, toDate, items);
    }

    public IngredientDemandTrendResult getIngredientDemandTrend(String ingredientRef, Integer days) {
        IngredientLookupResult ingredientLookup = resolveIngredient(ingredientRef);
        if (!ingredientLookup.matched()) {
            return new IngredientDemandTrendResult(
                    false,
                    ingredientLookup.ambiguous(),
                    ingredientLookup.message(),
                    null,
                    ingredientLookup.candidates(),
                    null,
                    null,
                    List.of());
        }

        int windowDays = sanitizeDays(days);
        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LinkedHashMap<LocalDate, IngredientDailyDemandAccumulator> buckets = new LinkedHashMap<>();
        for (int i = 0; i < windowDays; i++) {
            LocalDate date = fromDate.plusDays(i);
            buckets.put(date, new IngredientDailyDemandAccumulator());
        }

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();
        for (Object[] row : chiTietMonRepository.summarizeIngredientDailyDemandBetween(
                fromDateTime,
                toDateTimeExclusive,
                ingredientLookup.ingredientName())) {
            LocalDate date = asLocalDate(row, 0);
            IngredientDailyDemandAccumulator acc = buckets.get(date);
            if (acc == null) {
                continue;
            }
            acc.totalOrders += asLong(row, 1);
            acc.estimatedUsage = acc.estimatedUsage.add(asBigDecimal(row, 2));
        }

        List<IngredientDemandTrendItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, IngredientDailyDemandAccumulator> entry : buckets.entrySet()) {
            IngredientDailyDemandAccumulator acc = entry.getValue();
            items.add(new IngredientDemandTrendItem(
                    entry.getKey(),
                    acc.totalOrders,
                    acc.estimatedUsage));
        }

        return new IngredientDemandTrendResult(
                true,
                false,
                "OK",
                new IngredientLookupCandidate(ingredientLookup.ingredientName(), ingredientLookup.donVi()),
                List.of(),
                fromDate,
                toDate,
                items);
    }

    public List<DemandItemStat> getTopDemandItems(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTopLimit(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        List<Object[]> rows = cthdRepository.summarizeTopDemandItemsBetween(fromDateTime, toDateTimeExclusive);
        Set<String> maMonSet = rows.stream()
                .map(row -> asString(row, 0))
                .filter(x -> !x.isBlank())
                .collect(Collectors.toSet());

        Map<String, String> menuNames = resolveMenuNames(maMonSet);

        return rows.stream()
                .map(row -> {
                    String maMon = asString(row, 0);
                    return new DemandItemStat(
                            maMon,
                            menuNames.getOrDefault(maMon, maMon),
                            asLong(row, 1),
                            asBigDecimal(row, 2));
                })
                .sorted(Comparator.comparing(DemandItemStat::totalOrders, Comparator.reverseOrder())
                        .thenComparing(DemandItemStat::totalQuantity, Comparator.reverseOrder()))
                .limit(topN)
                .toList();
    }

    public IngredientStockRiskReportResult getIngredientStockRiskReport(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTopLimit(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);
        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        Map<String, KhoEntity> stockByName = activeStockByNormalizedName();
        List<IngredientStockRiskItem> items = new ArrayList<>();
        for (Object[] row : chiTietMonRepository.summarizeIngredientDemandBetween(fromDateTime, toDateTimeExclusive)) {
            String ingredientName = safeTrim(asString(row, 0));
            if (ingredientName.isEmpty()) {
                continue;
            }

            BigDecimal totalUsage = asBigDecimal(row, 2);
            BigDecimal avgDailyUsage = totalUsage.divide(BigDecimal.valueOf(windowDays), 4, RoundingMode.HALF_UP);

            KhoEntity stock = stockByName.get(normalizeKey(ingredientName));
            Double tonDu = stock == null ? null : stock.getTonDu();
            String donVi = stock == null ? null : stock.getDonVi();

            BigDecimal daysToStockout = null;
            if (tonDu != null && avgDailyUsage.compareTo(BigDecimal.ZERO) > 0) {
                daysToStockout = BigDecimal.valueOf(stockValue(tonDu))
                        .divide(avgDailyUsage, 2, RoundingMode.HALF_UP);
            }

            StockRiskLevel riskLevel = classifyStockRisk(tonDu, avgDailyUsage, daysToStockout);
            String reason = buildRiskReason(riskLevel);

            items.add(new IngredientStockRiskItem(
                    ingredientName,
                    donVi,
                    tonDu,
                    asLong(row, 1),
                    totalUsage,
                    avgDailyUsage,
                    daysToStockout,
                    riskLevel,
                    reason));
        }

        List<IngredientStockRiskItem> sorted = items.stream()
                .sorted(Comparator.comparing((IngredientStockRiskItem item) -> stockRiskScore(item.riskLevel())).reversed()
                        .thenComparing(IngredientStockRiskItem::avgDailyUsage, Comparator.reverseOrder())
                        .thenComparing(IngredientStockRiskItem::tenNguyenLieu, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(topN)
                .toList();

        return new IngredientStockRiskReportResult(fromDate, toDate, windowDays, sorted);
    }

    public InventoryAlertOverviewResult getInventoryAlertOverview() {
        List<InventoryAlertItem> alerts = getActiveItems().stream()
                .filter(item -> stockValue(item.getTonDu()) < WARNING_THRESHOLD)
                .map(this::toAlertItem)
                .sorted(Comparator.comparing(InventoryAlertItem::severity)
                        .thenComparing(InventoryAlertItem::tenSanPham))
                .toList();

        long warningCount = alerts.stream().filter(x -> x.severity() == Severity.WARNING).count();
        long criticalCount = alerts.stream().filter(x -> x.severity() == Severity.CRITICAL).count();
        long outOfStockCount = alerts.stream().filter(x -> x.severity() == Severity.OUT_OF_STOCK).count();

        return new InventoryAlertOverviewResult(warningCount, criticalCount, outOfStockCount, alerts);
    }

    private Map<String, IngredientRequirement> ingredientRequirementsByMenu(String maMon) {
        Map<String, IngredientRequirement> result = new HashMap<>();
        for (ChiTietMonEntity item : chiTietMonRepository.findByIdMaMon(maMon)) {
            if (item == null || item.getId() == null) {
                continue;
            }
            String tenNl = safeTrim(item.getId().getTenNL());
            if (tenNl.isEmpty()) {
                continue;
            }
            result.put(normalizeKey(tenNl), new IngredientRequirement(tenNl, quantityValue(item.getSoLuong())));
        }
        return result;
    }

    private IngredientComparisonItem toIngredientComparisonItem(
            String key,
            IngredientRequirement reqA,
            IngredientRequirement reqB,
            KhoEntity stock) {
        String ingredientName = reqA != null ? reqA.tenNguyenLieu() : reqB.tenNguyenLieu();
        Double requiredA = reqA == null ? null : reqA.requiredQuantity();
        Double requiredB = reqB == null ? null : reqB.requiredQuantity();
        Double tonDu = stock == null ? null : stock.getTonDu();
        String donVi = stock == null ? null : stock.getDonVi();

        boolean shortageA = requiredA != null && requiredA > 0D && stockValue(tonDu) < requiredA;
        boolean shortageB = requiredB != null && requiredB > 0D && stockValue(tonDu) < requiredB;
        Double delta = null;
        if (requiredA != null && requiredB != null) {
            delta = requiredA - requiredB;
        }

        String availabilityStatus;
        if (stock == null) {
            availabilityStatus = "Khong co du lieu ton kho";
        } else if (shortageA || shortageB) {
            availabilityStatus = "Canh bao thieu kho";
        } else {
            availabilityStatus = "On dinh";
        }

        return new IngredientComparisonItem(
                ingredientName == null || ingredientName.isBlank() ? key : ingredientName,
                requiredA,
                requiredB,
                delta,
                donVi,
                tonDu,
                shortageA,
                shortageB,
                availabilityStatus);
    }

    private MenuIngredientItem toMenuIngredientItem(ChiTietMonEntity ingredient, Map<String, KhoEntity> stockByIngredient) {
        if (ingredient == null || ingredient.getId() == null) {
            return new MenuIngredientItem("", 0D, null, null, null, false, "Du lieu khong hop le");
        }

        String tenNl = safeTrim(ingredient.getId().getTenNL());
        Double requiredQty = quantityValue(ingredient.getSoLuong());
        KhoEntity stock = stockByIngredient.get(normalizeKey(tenNl));

        Double tonDu = stock == null ? null : stock.getTonDu();
        String donVi = stock == null ? null : stock.getDonVi();
        boolean shortage = requiredQty > 0D && stockValue(tonDu) < requiredQty;

        BigDecimal availableServings = null;
        if (requiredQty > 0D && tonDu != null) {
            availableServings = BigDecimal.valueOf(stockValue(tonDu))
                    .divide(BigDecimal.valueOf(requiredQty), 2, RoundingMode.HALF_UP);
        }

        String note;
        if (stock == null) {
            note = "Khong tim thay nguyen lieu nay trong kho";
        } else if (shortage) {
            note = "Ton kho thap hon dinh luong 1 phan";
        } else {
            note = "Du cho 1 phan";
        }

        return new MenuIngredientItem(
                tenNl,
                requiredQty,
                donVi,
                tonDu,
                availableServings,
                shortage,
                note);
    }

    private IngredientLookupResult resolveIngredient(String ingredientRef) {
        String normalized = safeTrim(ingredientRef);
        if (normalized.isEmpty()) {
            return IngredientLookupResult.notFound("Ban can cung cap ten nguyen lieu.");
        }

        Map<String, KhoEntity> stockByName = activeStockByNormalizedName();
        KhoEntity exactStock = stockByName.get(normalizeKey(normalized));
        if (exactStock != null) {
            return IngredientLookupResult.matched(exactStock.getTenSanPham(), exactStock.getDonVi());
        }

        List<KhoEntity> stockCandidates = getActiveItems().stream()
                .filter(item -> normalizeKey(item.getTenSanPham()).contains(normalizeKey(normalized)))
                .sorted(Comparator.comparing(KhoEntity::getTenSanPham, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
        if (stockCandidates.size() == 1) {
            KhoEntity item = stockCandidates.get(0);
            return IngredientLookupResult.matched(item.getTenSanPham(), item.getDonVi());
        }
        if (stockCandidates.size() > 1) {
            return IngredientLookupResult.ambiguous(
                    "Co nhieu nguyen lieu khop voi yeu cau, vui long chi ro ten chinh xac.",
                    stockCandidates.stream()
                            .limit(MAX_LOOKUP_CANDIDATES)
                            .map(item -> new IngredientLookupCandidate(item.getTenSanPham(), item.getDonVi()))
                            .toList());
        }

        List<String> recipeCandidates = chiTietMonRepository.findDistinctIngredientNamesByKeyword(normalized);
        if (recipeCandidates.size() == 1) {
            return IngredientLookupResult.matched(recipeCandidates.get(0), null);
        }
        if (recipeCandidates.size() > 1) {
            return IngredientLookupResult.ambiguous(
                    "Co nhieu nguyen lieu trong cong thuc khop voi yeu cau, vui long chi ro ten.",
                    recipeCandidates.stream()
                            .limit(MAX_LOOKUP_CANDIDATES)
                            .map(name -> new IngredientLookupCandidate(name, null))
                            .toList());
        }

        return IngredientLookupResult.notFound("Khong tim thay nguyen lieu phu hop trong he thong.");
    }

    private MenuLookupResult resolveMenu(String menuRef) {
        String normalized = safeTrim(menuRef);
        if (normalized.isEmpty()) {
            return MenuLookupResult.notFound("Ban can cung cap ma mon hoac ten mon.");
        }

        return menuRepository.findByMaMonIgnoreCase(normalized)
                .map(MenuLookupResult::matched)
                .orElseGet(() -> {
                    List<MenuEntity> candidates = menuRepository.findByTenMonContainingIgnoreCase(normalized).stream()
                            .sorted(Comparator.comparing(MenuEntity::getTenMon, Comparator.nullsLast(String::compareToIgnoreCase))
                                    .thenComparing(MenuEntity::getMaMon, Comparator.nullsLast(String::compareToIgnoreCase)))
                            .toList();
                    if (candidates.isEmpty()) {
                        return MenuLookupResult.notFound("Khong tim thay mon phu hop trong he thong.");
                    }
                    if (candidates.size() > 1) {
                        return MenuLookupResult.ambiguous(
                                "Co nhieu mon khop voi yeu cau, vui long chi ro ma mon.",
                                candidates.stream().limit(MAX_LOOKUP_CANDIDATES).map(this::toMenuLookupCandidate).toList());
                    }
                    return MenuLookupResult.matched(candidates.get(0));
                });
    }

    private String buildMenuLookupFailureMessage(MenuLookupResult lookupA, MenuLookupResult lookupB) {
        if (!lookupA.matched() && !lookupB.matched()) {
            return "Khong the xac dinh ca hai mon. Mon A: " + lookupA.message() + " Mon B: " + lookupB.message();
        }
        if (!lookupA.matched()) {
            return "Khong the xac dinh mon A. " + lookupA.message();
        }
        return "Khong the xac dinh mon B. " + lookupB.message();
    }

    private List<KhoEntity> getActiveItems() {
        return khoRepository.findByXoaFalseOrXoaIsNull();
    }

    private Map<String, KhoEntity> activeStockByNormalizedName() {
        Map<String, KhoEntity> result = new HashMap<>();
        for (KhoEntity item : getActiveItems()) {
            if (item == null || item.getTenSanPham() == null) {
                continue;
            }
            result.put(normalizeKey(item.getTenSanPham()), item);
        }
        return result;
    }

    private MenuLookupCandidate toMenuLookupCandidate(MenuEntity menu) {
        return new MenuLookupCandidate(menu.getMaMon(), menu.getTenMon());
    }

    private InventoryAlertItem toAlertItem(KhoEntity item) {
        Severity severity = classifySeverity(item.getTonDu());
        double threshold = severity == Severity.WARNING ? WARNING_THRESHOLD : CRITICAL_THRESHOLD;
        if (severity == Severity.OUT_OF_STOCK) {
            threshold = 0D;
        }

        String reason = switch (severity) {
            case OUT_OF_STOCK -> "Ton kho da het";
            case CRITICAL -> "Ton kho rat thap, can nhap gap";
            case WARNING -> "Ton kho duoi nguong canh bao";
            default -> "";
        };

        return new InventoryAlertItem(
                item.getTenSanPham(),
                item.getTonDu(),
                item.getDonVi(),
                severity,
                threshold,
                reason);
    }

    private Severity classifySeverity(Double tonDu) {
        double stock = stockValue(tonDu);
        if (stock <= 0D) {
            return Severity.OUT_OF_STOCK;
        }
        if (stock <= CRITICAL_THRESHOLD) {
            return Severity.CRITICAL;
        }
        if (stock < WARNING_THRESHOLD) {
            return Severity.WARNING;
        }
        return Severity.NORMAL;
    }

    private StockRiskLevel classifyStockRisk(Double tonDu, BigDecimal avgDailyUsage, BigDecimal daysToStockout) {
        if (tonDu == null) {
            return StockRiskLevel.UNKNOWN;
        }
        if (stockValue(tonDu) <= 0D) {
            return StockRiskLevel.OUT_OF_STOCK;
        }
        if (avgDailyUsage == null || avgDailyUsage.compareTo(BigDecimal.ZERO) <= 0) {
            return StockRiskLevel.LOW;
        }
        if (daysToStockout == null) {
            return StockRiskLevel.MEDIUM;
        }
        if (daysToStockout.compareTo(BigDecimal.ONE) <= 0) {
            return StockRiskLevel.CRITICAL;
        }
        if (daysToStockout.compareTo(new BigDecimal("3")) <= 0) {
            return StockRiskLevel.HIGH;
        }
        if (daysToStockout.compareTo(new BigDecimal("7")) <= 0) {
            return StockRiskLevel.MEDIUM;
        }
        return StockRiskLevel.LOW;
    }

    private String buildRiskReason(StockRiskLevel level) {
        return switch (level) {
            case OUT_OF_STOCK -> "Ton kho bang 0";
            case CRITICAL -> "Du kien het kho trong <= 1 ngay";
            case HIGH -> "Du kien het kho trong <= 3 ngay";
            case MEDIUM -> "Du kien het kho trong <= 7 ngay";
            case UNKNOWN -> "Khong co du lieu ton kho";
            case LOW -> "Muc rui ro thap";
        };
    }

    private int stockRiskScore(StockRiskLevel level) {
        return switch (level) {
            case OUT_OF_STOCK -> 5;
            case CRITICAL -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case UNKNOWN -> 1;
            case LOW -> 0;
        };
    }

    private BigDecimal estimateValue(Double tonDu, BigDecimal donGia) {
        return BigDecimal.valueOf(stockValue(tonDu))
                .multiply(donGia == null ? BigDecimal.ZERO : donGia)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private double stockValue(Double tonDu) {
        return tonDu == null ? 0D : tonDu;
    }

    private double quantityValue(Double soLuong) {
        return soLuong == null ? 0D : soLuong;
    }

    private int sanitizeDays(Integer days) {
        if (days == null || days <= 0) {
            return DEFAULT_DAYS;
        }
        return Math.min(days, MAX_DAYS);
    }

    private int sanitizeTopLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_TOP_LIMIT;
        }
        return Math.min(limit, MAX_TOP_LIMIT);
    }

    private int sanitizeListLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIST_LIMIT;
        }
        return Math.min(limit, MAX_LIST_LIMIT);
    }

    private Map<String, String> resolveMenuNames(Set<String> maMonSet) {
        if (maMonSet.isEmpty()) {
            return Map.of();
        }

        Map<String, String> result = new HashMap<>();
        for (MenuEntity menu : menuRepository.findByMaMonIn(new ArrayList<>(maMonSet))) {
            result.put(menu.getMaMon(), menu.getTenMon());
        }
        return result;
    }

    private String normalizeKey(String value) {
        return safeTrim(value).toLowerCase();
    }

    private InventoryBasicItem toInventoryBasicItem(KhoEntity item) {
        return new InventoryBasicItem(
                item.getTenSanPham(),
                item.getTonDu(),
                item.getDonVi(),
                item.getDonGia(),
                estimateValue(item.getTonDu(), item.getDonGia()),
                classifySeverity(item.getTonDu()));
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private String asString(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return "";
        }
        return row[index].toString();
    }

    private long asLong(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return 0L;
        }
        Object value = row[index];
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private BigDecimal asBigDecimal(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return BigDecimal.ZERO;
        }
        Object value = row[index];
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return new BigDecimal(value.toString());
    }

    private LocalDate asLocalDate(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return null;
        }
        Object value = row[index];
        if (value instanceof LocalDate localDate) {
            return localDate;
        }
        if (value instanceof Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

    private record IngredientRequirement(String tenNguyenLieu, Double requiredQuantity) {
    }

    private record MenuLookupResult(
            boolean matched,
            boolean ambiguous,
            String message,
            MenuEntity menu,
            List<MenuLookupCandidate> candidates) {
        private static MenuLookupResult matched(MenuEntity menu) {
            return new MenuLookupResult(true, false, "OK", menu, List.of());
        }

        private static MenuLookupResult notFound(String message) {
            return new MenuLookupResult(false, false, message, null, List.of());
        }

        private static MenuLookupResult ambiguous(String message, List<MenuLookupCandidate> candidates) {
            return new MenuLookupResult(false, true, message, null, candidates);
        }
    }

    private record IngredientLookupResult(
            boolean matched,
            boolean ambiguous,
            String message,
            String ingredientName,
            String donVi,
            List<IngredientLookupCandidate> candidates) {
        private static IngredientLookupResult matched(String ingredientName, String donVi) {
            return new IngredientLookupResult(true, false, "OK", ingredientName, donVi, List.of());
        }

        private static IngredientLookupResult notFound(String message) {
            return new IngredientLookupResult(false, false, message, null, null, List.of());
        }

        private static IngredientLookupResult ambiguous(String message, List<IngredientLookupCandidate> candidates) {
            return new IngredientLookupResult(false, true, message, null, null, candidates);
        }
    }

    private static class DailyDemandAccumulator {
        long totalOrders;
        BigDecimal totalQuantity = BigDecimal.ZERO;
    }

    private static class IngredientDailyDemandAccumulator {
        long totalOrders;
        BigDecimal estimatedUsage = BigDecimal.ZERO;
    }

    public enum Severity {
        NORMAL,
        WARNING,
        CRITICAL,
        OUT_OF_STOCK
    }

    public enum StockRiskLevel {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL,
        OUT_OF_STOCK,
        UNKNOWN
    }

    public record InventoryStatusResult(
            boolean found,
            String tenSanPham,
            Double tonDu,
            String donVi,
            BigDecimal donGia,
            BigDecimal estimatedValue,
            String message) {
    }

    public record InventoryBasicItem(
            String tenSanPham,
            Double tonDu,
            String donVi,
            BigDecimal donGia,
            BigDecimal estimatedValue,
            Severity severity) {
    }

    public record InventoryItemsListResult(
            String keyword,
            boolean lowStockOnly,
            int limit,
            long total,
            List<InventoryBasicItem> items) {
    }

    public record InventoryItemDetailResult(
            boolean found,
            boolean ambiguous,
            String message,
            IngredientLookupCandidate matchedIngredient,
            List<IngredientLookupCandidate> candidates,
            InventoryBasicItem item) {
    }

    public record InventoryOverviewResult(
            long totalItems,
            long lowStockItems,
            long criticalItems,
            long outOfStockItems,
            BigDecimal totalEstimatedValue) {
    }

    public record MenuLookupCandidate(
            String maMon,
            String tenMon) {
    }

    public record MenuIngredientItem(
            String tenNguyenLieu,
            Double requiredQuantity,
            String donVi,
            Double tonDu,
            BigDecimal availableServings,
            boolean shortage,
            String note) {
    }

    public record MenuIngredientsResult(
            boolean found,
            boolean ambiguous,
            String message,
            MenuLookupCandidate matchedMenu,
            List<MenuLookupCandidate> candidates,
            List<MenuIngredientItem> items) {
    }

    public record IngredientComparisonItem(
            String tenNguyenLieu,
            Double requiredInMenuA,
            Double requiredInMenuB,
            Double deltaQuantity,
            String donVi,
            Double tonDu,
            boolean shortageA,
            boolean shortageB,
            String availabilityStatus) {
    }

    public record MenuIngredientsComparisonResult(
            boolean found,
            boolean ambiguous,
            String message,
            MenuLookupCandidate matchedMenuA,
            MenuLookupCandidate matchedMenuB,
            List<MenuLookupCandidate> candidatesA,
            List<MenuLookupCandidate> candidatesB,
            List<IngredientComparisonItem> commonIngredients,
            List<IngredientComparisonItem> onlyInMenuA,
            List<IngredientComparisonItem> onlyInMenuB,
            List<String> shortageWarnings) {
    }

    public record InventoryAlertItem(
            String tenSanPham,
            Double tonDu,
            String donVi,
            Severity severity,
            double threshold,
            String reason) {
    }

    public record InventoryAlertOverviewResult(
            long warningCount,
            long criticalCount,
            long outOfStockCount,
            List<InventoryAlertItem> items) {
    }

    public record InventoryDailyDemandItem(
            LocalDate date,
            long totalOrders,
            BigDecimal totalQuantity) {
    }

    public record InventoryDailyDemandSummaryResult(
            LocalDate fromDate,
            LocalDate toDate,
            List<InventoryDailyDemandItem> items) {
    }

    public record IngredientLookupCandidate(
            String tenNguyenLieu,
            String donVi) {
    }

    public record IngredientDemandTrendItem(
            LocalDate date,
            long totalOrders,
            BigDecimal estimatedUsage) {
    }

    public record IngredientDemandTrendResult(
            boolean found,
            boolean ambiguous,
            String message,
            IngredientLookupCandidate matchedIngredient,
            List<IngredientLookupCandidate> candidates,
            LocalDate fromDate,
            LocalDate toDate,
            List<IngredientDemandTrendItem> items) {
    }

    public record DemandItemStat(
            String maMon,
            String tenMon,
            long totalOrders,
            BigDecimal totalQuantity) {
    }

    public record IngredientStockRiskItem(
            String tenNguyenLieu,
            String donVi,
            Double tonDu,
            long totalOrders,
            BigDecimal totalUsage,
            BigDecimal avgDailyUsage,
            BigDecimal estimatedDaysToStockout,
            StockRiskLevel riskLevel,
            String reason) {
    }

    public record IngredientStockRiskReportResult(
            LocalDate fromDate,
            LocalDate toDate,
            int days,
            List<IngredientStockRiskItem> items) {
    }
}
