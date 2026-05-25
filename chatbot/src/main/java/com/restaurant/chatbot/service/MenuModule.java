package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.CthdRepository;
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
public class MenuModule {

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 31;
    private static final int DEFAULT_TOP_LIMIT = 5;
    private static final int MAX_TOP_LIMIT = 20;

    private static final int DEFAULT_FIND_LIMIT = 10;
    private static final int MAX_FIND_LIMIT = 50;
    private static final int DEFAULT_READ_LIMIT = 20;
    private static final int MAX_READ_LIMIT = 50;
    private static final int MAX_LOOKUP_CANDIDATES = 10;

    private static final BigDecimal BAND_1_MAX = new BigDecimal("50000");
    private static final BigDecimal BAND_2_MAX = new BigDecimal("100000");
    private static final BigDecimal BAND_3_MAX = new BigDecimal("200000");

    private final MenuRepository menuRepository;
    private final CthdRepository cthdRepository;

    public List<MenuItemResult> findMenuItems(String keyword, BigDecimal minPrice, BigDecimal maxPrice, Integer limit) {
        int topN = sanitizeFindLimit(limit);
        return menuRepository.search(keyword, minPrice, maxPrice)
                .stream()
                .sorted(Comparator.comparing(MenuEntity::getTenMon, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(topN)
                .map(item -> new MenuItemResult(item.getMaMon(), item.getTenMon(), item.getGia(),
                        item.getThoiGianLam()))
                .toList();
    }

    public MenuOverviewResult getMenuOverview() {
        long totalItems = menuRepository.count();
        long missingPrepTimeCount = menuRepository.countByThoiGianLamIsNull();

        Object[] row = menuRepository.summarizePriceStats();
        BigDecimal avgPrice = asBigDecimal(row, 0).setScale(2, RoundingMode.HALF_UP);
        BigDecimal minPrice = asBigDecimal(row, 1);
        BigDecimal maxPrice = asBigDecimal(row, 2);

        return new MenuOverviewResult(totalItems, avgPrice, minPrice, maxPrice, missingPrepTimeCount);
    }

    public long getMenuTotalItems() {
        return menuRepository.count();
    }

    public MenuPriceExtremesResult getMenuPriceExtremes(Integer limit) {
        int topN = sanitizeTopLimit(limit);
        Comparator<MenuEntity> tieBreaker = Comparator
                .comparing(MenuEntity::getTenMon, Comparator.nullsLast(String::compareToIgnoreCase))
                .thenComparing(MenuEntity::getMaMon, Comparator.nullsLast(String::compareToIgnoreCase));
        List<MenuEntity> items = menuRepository.findAll();

        List<PriceRankedMenuItem> highest = items.stream()
                .filter(item -> item.getGia() != null)
                .sorted(Comparator.comparing(MenuEntity::getGia, Comparator.reverseOrder()).thenComparing(tieBreaker))
                .limit(topN)
                .map(item -> new PriceRankedMenuItem(item.getMaMon(), item.getTenMon(), item.getGia()))
                .toList();

        List<PriceRankedMenuItem> lowest = items.stream()
                .filter(item -> item.getGia() != null)
                .sorted(Comparator.comparing(MenuEntity::getGia).thenComparing(tieBreaker))
                .limit(topN)
                .map(item -> new PriceRankedMenuItem(item.getMaMon(), item.getTenMon(), item.getGia()))
                .toList();

        return new MenuPriceExtremesResult(topN, highest, lowest);
    }

    public MenuItemDetailResult getMenuItemDetail(String menuRef) {
        MenuLookupResult lookupResult = resolveMenu(menuRef);
        if (!lookupResult.matched()) {
            return new MenuItemDetailResult(
                    false,
                    lookupResult.ambiguous(),
                    lookupResult.message(),
                    null,
                    lookupResult.candidates());
        }

        return new MenuItemDetailResult(
                true,
                false,
                "OK",
                toMenuItemResult(lookupResult.menu()),
                List.of());
    }

    public MenuPriceRangeListResult listMenuItemsByPriceRange(BigDecimal minPrice, BigDecimal maxPrice, Integer limit) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            int topN = sanitizeReadLimit(limit);
            return new MenuPriceRangeListResult(
                    false,
                    "Khoang gia khong hop le: minPrice lon hon maxPrice.",
                    minPrice,
                    maxPrice,
                    topN,
                    0L,
                    List.of());
        }

        int topN = sanitizeReadLimit(limit);
        List<MenuItemResult> items = findMenuItems(null, minPrice, maxPrice, topN);
        return new MenuPriceRangeListResult(
                true,
                "OK",
                minPrice,
                maxPrice,
                topN,
                items.size(),
                items);
    }

    public List<MenuPriceBandItem> getMenuPriceBands() {
        List<MenuEntity> items = menuRepository.findAll();

        long band1 = 0L;
        long band2 = 0L;
        long band3 = 0L;
        long band4 = 0L;

        for (MenuEntity item : items) {
            BigDecimal price = item.getGia();
            if (price == null) {
                continue;
            }
            if (price.compareTo(BAND_1_MAX) <= 0) {
                band1++;
            } else if (price.compareTo(BAND_2_MAX) <= 0) {
                band2++;
            } else if (price.compareTo(BAND_3_MAX) <= 0) {
                band3++;
            } else {
                band4++;
            }
        }

        return List.of(
                new MenuPriceBandItem("LOW", BigDecimal.ZERO, BAND_1_MAX, band1),
                new MenuPriceBandItem("MEDIUM", BAND_1_MAX.add(BigDecimal.ONE), BAND_2_MAX, band2),
                new MenuPriceBandItem("HIGH", BAND_2_MAX.add(BigDecimal.ONE), BAND_3_MAX, band3),
                new MenuPriceBandItem("PREMIUM", BAND_3_MAX.add(BigDecimal.ONE), null, band4));
    }

    public List<TopMenuItemStat> getTopSellingMenuItems(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTopLimit(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        List<Object[]> rows = cthdRepository.summarizeTopSellingMenuItemsBetween(fromDateTime, toDateTimeExclusive);

        Set<String> maMonSet = rows.stream()
                .map(row -> asString(row, 0))
                .filter(code -> !code.isBlank())
                .collect(Collectors.toSet());
        Map<String, String> names = resolveMenuNames(maMonSet);

        return rows.stream()
                .map(row -> {
                    String maMon = asString(row, 0);
                    return new TopMenuItemStat(
                            maMon,
                            names.getOrDefault(maMon, maMon),
                            asLong(row, 1),
                            asBigDecimal(row, 2),
                            asBigDecimal(row, 3));
                })
                .sorted(Comparator.comparing(TopMenuItemStat::totalOrders, Comparator.reverseOrder())
                        .thenComparing(TopMenuItemStat::totalQuantity, Comparator.reverseOrder()))
                .limit(topN)
                .toList();
    }

    public List<LeastSellingMenuItemStat> getLeastSellingMenuItems(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTopLimit(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        Map<String, MenuSalesSnapshot> salesByMenu = new HashMap<>();
        for (Object[] row : cthdRepository.summarizeMenuSalesBetween(fromDateTime, toDateTimeExclusive)) {
            String maMon = asString(row, 0);
            if (maMon.isBlank()) {
                continue;
            }
            salesByMenu.put(maMon, new MenuSalesSnapshot(
                    asLong(row, 1),
                    asBigDecimal(row, 2),
                    asBigDecimal(row, 3)));
        }

        return menuRepository.findAll().stream()
                .sorted(Comparator.comparing(MenuEntity::getTenMon, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(MenuEntity::getMaMon, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(menu -> {
                    MenuSalesSnapshot snapshot = salesByMenu.getOrDefault(menu.getMaMon(), MenuSalesSnapshot.EMPTY);
                    return new LeastSellingMenuItemStat(
                            menu.getMaMon(),
                            menu.getTenMon(),
                            snapshot.totalOrders(),
                            snapshot.totalQuantity(),
                            snapshot.estimatedRevenue());
                })
                .sorted(Comparator.comparing(LeastSellingMenuItemStat::totalOrders)
                        .thenComparing(LeastSellingMenuItemStat::totalQuantity)
                        .thenComparing(LeastSellingMenuItemStat::estimatedRevenue)
                        .thenComparing(LeastSellingMenuItemStat::tenMon, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(topN)
                .toList();
    }

    public MenuSalesTrendResult getMenuSalesTrend(String menuRef, Integer days) {
        MenuLookupResult lookupResult = resolveMenu(menuRef);
        if (!lookupResult.matched()) {
            return new MenuSalesTrendResult(
                    false,
                    lookupResult.ambiguous(),
                    lookupResult.message(),
                    null,
                    lookupResult.candidates(),
                    null,
                    null,
                    List.of());
        }

        int windowDays = sanitizeDays(days);
        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LinkedHashMap<LocalDate, DailySalesAccumulator> buckets = new LinkedHashMap<>();
        for (int i = 0; i < windowDays; i++) {
            LocalDate date = fromDate.plusDays(i);
            buckets.put(date, new DailySalesAccumulator());
        }

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();
        for (Object[] row : cthdRepository.summarizeMenuDailySalesByMaMonBetween(
                fromDateTime,
                toDateTimeExclusive,
                lookupResult.menu().getMaMon())) {
            LocalDate date = asLocalDate(row, 0);
            DailySalesAccumulator acc = buckets.get(date);
            if (acc == null) {
                continue;
            }
            acc.totalOrders += asLong(row, 1);
            acc.totalQuantity = acc.totalQuantity.add(asBigDecimal(row, 2));
            acc.estimatedRevenue = acc.estimatedRevenue.add(asBigDecimal(row, 3));
        }

        List<MenuSalesTrendItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, DailySalesAccumulator> entry : buckets.entrySet()) {
            DailySalesAccumulator acc = entry.getValue();
            items.add(new MenuSalesTrendItem(
                    entry.getKey(),
                    acc.totalOrders,
                    acc.totalQuantity,
                    acc.estimatedRevenue));
        }

        return new MenuSalesTrendResult(
                true,
                false,
                "OK",
                toLookupCandidate(lookupResult.menu()),
                List.of(),
                fromDate,
                toDate,
                items);
    }

    public MenuSalesComparisonResult compareMenuSales(String menuRefA, String menuRefB, Integer days) {
        int windowDays = sanitizeDays(days);

        MenuLookupResult lookupA = resolveMenu(menuRefA);
        MenuLookupResult lookupB = resolveMenu(menuRefB);
        if (!lookupA.matched() || !lookupB.matched()) {
            boolean ambiguous = lookupA.ambiguous() || lookupB.ambiguous();
            String message = buildLookupFailureMessage(lookupA, lookupB);
            return new MenuSalesComparisonResult(
                    false,
                    ambiguous,
                    message,
                    lookupA.menu() == null ? null : toLookupCandidate(lookupA.menu()),
                    lookupB.menu() == null ? null : toLookupCandidate(lookupB.menu()),
                    lookupA.candidates(),
                    lookupB.candidates(),
                    windowDays,
                    null,
                    null,
                    0L,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO);
        }

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);
        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        MenuSalesSummary summaryA = toSalesSummary(
                lookupA.menu(),
                cthdRepository.summarizeMenuSalesByMaMonBetween(fromDateTime, toDateTimeExclusive, lookupA.menu().getMaMon()));
        MenuSalesSummary summaryB = toSalesSummary(
                lookupB.menu(),
                cthdRepository.summarizeMenuSalesByMaMonBetween(fromDateTime, toDateTimeExclusive, lookupB.menu().getMaMon()));

        return new MenuSalesComparisonResult(
                true,
                false,
                "OK",
                toLookupCandidate(lookupA.menu()),
                toLookupCandidate(lookupB.menu()),
                List.of(),
                List.of(),
                windowDays,
                summaryA,
                summaryB,
                summaryA.totalOrders() - summaryB.totalOrders(),
                summaryA.totalQuantity().subtract(summaryB.totalQuantity()),
                summaryA.estimatedRevenue().subtract(summaryB.estimatedRevenue()));
    }

    public MenuDailySalesSummaryResult getMenuDailySalesSummary(Integer days) {
        int windowDays = sanitizeDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LinkedHashMap<LocalDate, DailySalesAccumulator> buckets = new LinkedHashMap<>();
        for (int i = 0; i < windowDays; i++) {
            LocalDate date = fromDate.plusDays(i);
            buckets.put(date, new DailySalesAccumulator());
        }

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        for (Object[] row : cthdRepository.summarizeMenuDailySalesBetween(fromDateTime, toDateTimeExclusive)) {
            LocalDate date = asLocalDate(row, 0);
            DailySalesAccumulator acc = buckets.get(date);
            if (acc == null) {
                continue;
            }
            acc.totalOrders += asLong(row, 1);
            acc.totalQuantity = acc.totalQuantity.add(asBigDecimal(row, 2));
            acc.estimatedRevenue = acc.estimatedRevenue.add(asBigDecimal(row, 3));
        }

        List<MenuDailySalesItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, DailySalesAccumulator> entry : buckets.entrySet()) {
            DailySalesAccumulator acc = entry.getValue();
            items.add(new MenuDailySalesItem(
                    entry.getKey(),
                    acc.totalOrders,
                    acc.totalQuantity,
                    acc.estimatedRevenue));
        }

        return new MenuDailySalesSummaryResult(fromDate, toDate, items);
    }

    public MenuPrepTimeOverviewResult getMenuPrepTimeOverview() {
        Object[] row = menuRepository.summarizePrepTimeStats();
        long availableCount = asLong(row, 3);
        long missingCount = menuRepository.countByThoiGianLamIsNull();

        return new MenuPrepTimeOverviewResult(
                asBigDecimal(row, 0).setScale(2, RoundingMode.HALF_UP),
                asInt(row, 1),
                asInt(row, 2),
                availableCount,
                missingCount);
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
                                candidates.stream().limit(MAX_LOOKUP_CANDIDATES).map(this::toLookupCandidate).toList());
                    }
                    return MenuLookupResult.matched(candidates.get(0));
                });
    }

    private MenuSalesSummary toSalesSummary(MenuEntity menu, Object[] row) {
        return new MenuSalesSummary(
                menu.getMaMon(),
                menu.getTenMon(),
                asLong(row, 0),
                asBigDecimal(row, 1),
                asBigDecimal(row, 2));
    }

    private MenuLookupCandidate toLookupCandidate(MenuEntity menu) {
        return new MenuLookupCandidate(menu.getMaMon(), menu.getTenMon());
    }

    private MenuItemResult toMenuItemResult(MenuEntity menu) {
        return new MenuItemResult(menu.getMaMon(), menu.getTenMon(), menu.getGia(), menu.getThoiGianLam());
    }

    private String buildLookupFailureMessage(MenuLookupResult lookupA, MenuLookupResult lookupB) {
        if (!lookupA.matched() && !lookupB.matched()) {
            return "Khong the xac dinh ca hai mon. Mon A: " + lookupA.message() + " Mon B: " + lookupB.message();
        }
        if (!lookupA.matched()) {
            return "Khong the xac dinh mon A. " + lookupA.message();
        }
        return "Khong the xac dinh mon B. " + lookupB.message();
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

    private int sanitizeFindLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_FIND_LIMIT;
        }
        return Math.min(limit, MAX_FIND_LIMIT);
    }

    private int sanitizeReadLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_READ_LIMIT;
        }
        return Math.min(limit, MAX_READ_LIMIT);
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

    private int asInt(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return 0;
        }
        Object value = row[index];
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString());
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

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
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

    private record MenuSalesSnapshot(
            long totalOrders,
            BigDecimal totalQuantity,
            BigDecimal estimatedRevenue) {
        private static final MenuSalesSnapshot EMPTY = new MenuSalesSnapshot(0L, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static class DailySalesAccumulator {
        long totalOrders;
        BigDecimal totalQuantity = BigDecimal.ZERO;
        BigDecimal estimatedRevenue = BigDecimal.ZERO;
    }

    public record MenuItemResult(String maMon, String tenMon, BigDecimal gia, Integer thoiGianLam) {
    }

    public record MenuItemDetailResult(
            boolean found,
            boolean ambiguous,
            String message,
            MenuItemResult item,
            List<MenuLookupCandidate> candidates) {
    }

    public record MenuPriceRangeListResult(
            boolean found,
            String message,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int limit,
            long total,
            List<MenuItemResult> items) {
    }

    public record MenuOverviewResult(
            long totalItems,
            BigDecimal avgPrice,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            long missingPrepTimeCount) {
    }

    public record PriceRankedMenuItem(
            String maMon,
            String tenMon,
            BigDecimal gia) {
    }

    public record MenuPriceExtremesResult(
            int limit,
            List<PriceRankedMenuItem> highestPricedItems,
            List<PriceRankedMenuItem> lowestPricedItems) {
    }

    public record MenuPriceBandItem(
            String label,
            BigDecimal fromPrice,
            BigDecimal toPrice,
            long itemCount) {
    }

    public record TopMenuItemStat(
            String maMon,
            String tenMon,
            long totalOrders,
            BigDecimal totalQuantity,
            BigDecimal estimatedRevenue) {
    }

    public record LeastSellingMenuItemStat(
            String maMon,
            String tenMon,
            long totalOrders,
            BigDecimal totalQuantity,
            BigDecimal estimatedRevenue) {
    }

    public record MenuLookupCandidate(
            String maMon,
            String tenMon) {
    }

    public record MenuSalesTrendItem(
            LocalDate date,
            long totalOrders,
            BigDecimal totalQuantity,
            BigDecimal estimatedRevenue) {
    }

    public record MenuSalesTrendResult(
            boolean found,
            boolean ambiguous,
            String message,
            MenuLookupCandidate matchedMenu,
            List<MenuLookupCandidate> candidates,
            LocalDate fromDate,
            LocalDate toDate,
            List<MenuSalesTrendItem> items) {
    }

    public record MenuSalesSummary(
            String maMon,
            String tenMon,
            long totalOrders,
            BigDecimal totalQuantity,
            BigDecimal estimatedRevenue) {
    }

    public record MenuSalesComparisonResult(
            boolean found,
            boolean ambiguous,
            String message,
            MenuLookupCandidate matchedMenuA,
            MenuLookupCandidate matchedMenuB,
            List<MenuLookupCandidate> candidatesA,
            List<MenuLookupCandidate> candidatesB,
            int days,
            MenuSalesSummary summaryA,
            MenuSalesSummary summaryB,
            long orderGap,
            BigDecimal quantityGap,
            BigDecimal revenueGap) {
    }

    public record MenuDailySalesItem(
            LocalDate date,
            long totalOrders,
            BigDecimal totalQuantity,
            BigDecimal estimatedRevenue) {
    }

    public record MenuDailySalesSummaryResult(
            LocalDate fromDate,
            LocalDate toDate,
            List<MenuDailySalesItem> items) {
    }

    public record MenuPrepTimeOverviewResult(
            BigDecimal avgMinutes,
            int minMinutes,
            int maxMinutes,
            long availableCount,
            long missingCount) {
    }
}
