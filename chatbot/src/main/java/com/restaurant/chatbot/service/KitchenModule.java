package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.CheBienEntity;
import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.CheBienRepository;
import com.restaurant.chatbot.repository.CthdRepository;
import com.restaurant.chatbot.repository.MenuRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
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
public class KitchenModule {

    static final String KITCHEN_IN_PROGRESS = "Đang chế biến";
    static final String KITCHEN_DONE = "XONG";

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 31;
    private static final int DEFAULT_TOP_LIMIT = 5;
    private static final int MAX_TOP_LIMIT = 20;

    private final CheBienRepository cheBienRepository;
    private final MenuRepository menuRepository;
    private final CthdRepository cthdRepository;

    public KitchenOverviewResult getKitchenOverview() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(1);

        long inProgress = 0L;
        long done = 0L;
        long unknown = 0L;

        for (Object[] row : cheBienRepository.summarizeStatusBetween(start, end)) {
            String status = asString(row, 0);
            long count = asLong(row, 1);
            if (KITCHEN_IN_PROGRESS.equals(status)) {
                inProgress += count;
            } else if (KITCHEN_DONE.equals(status)) {
                done += count;
            } else {
                unknown += count;
            }
        }

        long total = inProgress + done + unknown;
        double inProgressRatio = total == 0 ? 0D : (double) inProgress / total;
        return new KitchenOverviewResult(total, inProgress, done, unknown, inProgressRatio);
    }

    public List<KitchenQueueItem> getKitchenActiveQueue() {
        List<CheBienEntity> all = cheBienRepository.findAll();
        List<CheBienEntity> inProgressItems = all.stream()
                .filter(x -> KITCHEN_IN_PROGRESS.equals(safeTrim(x.getTrangThai())))
                .sorted(Comparator.comparing(CheBienEntity::getNgayCB, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Map<String, String> menuNameMap = resolveMenuNames(inProgressItems.stream()
                .map(CheBienEntity::getMaMon)
                .filter(x -> x != null && !x.isBlank())
                .collect(Collectors.toSet()));

        return inProgressItems.stream()
                .map(x -> new KitchenQueueItem(
                        x.getMaDatDon(),
                        x.getSoBan(),
                        x.getMaMon(),
                        menuNameMap.getOrDefault(x.getMaMon(), x.getMaMon()),
                        x.getSoLuong(),
                        x.getNgayCB(),
                        x.getTrangThai()))
                .toList();
    }

    public KitchenQueueByTableResult getKitchenQueueByTable(Integer soBan) {
        if (soBan == null) {
            return new KitchenQueueByTableResult(null, 0L, List.of());
        }
        List<KitchenQueueItem> items = getKitchenActiveQueue().stream()
                .filter(item -> soBan.equals(item.soBan()))
                .toList();
        return new KitchenQueueByTableResult(soBan, items.size(), items);
    }

    public KitchenDailySummaryResult getKitchenDailySummary(Integer days) {
        int windowDays = sanitizeDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LinkedHashMap<LocalDate, DailyAccumulator> buckets = new LinkedHashMap<>();
        for (int i = 0; i < windowDays; i++) {
            LocalDate d = fromDate.plusDays(i);
            buckets.put(d, new DailyAccumulator());
        }

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        List<CheBienEntity> records = cheBienRepository.findByNgayCBBetween(fromDateTime, toDateTimeExclusive);
        for (CheBienEntity record : records) {
            if (record == null || record.getNgayCB() == null) {
                continue;
            }
            LocalDate date = record.getNgayCB().toLocalDate();
            DailyAccumulator acc = buckets.get(date);
            if (acc == null) {
                continue;
            }

            acc.total++;
            String status = safeTrim(record.getTrangThai());
            if (KITCHEN_IN_PROGRESS.equals(status)) {
                acc.inProgress++;
            } else if (KITCHEN_DONE.equals(status)) {
                acc.done++;
            } else {
                acc.unknown++;
            }
        }

        List<KitchenDailyItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, DailyAccumulator> entry : buckets.entrySet()) {
            DailyAccumulator acc = entry.getValue();
            items.add(new KitchenDailyItem(entry.getKey(), acc.total, acc.inProgress, acc.done, acc.unknown));
        }

        return new KitchenDailySummaryResult(fromDate, toDate, items);
    }

    public List<KitchenItemStat> getTopKitchenItems(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTopLimit(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        List<Object[]> rows = cheBienRepository.summarizeByMaMonBetween(fromDateTime, toDateTimeExclusive);
        Set<String> maMonSet = rows.stream()
                .map(row -> asString(row, 0))
                .filter(x -> !x.isBlank())
                .collect(Collectors.toSet());

        Map<String, String> menuNameMap = resolveMenuNames(maMonSet);
        Map<String, Double> avgQtyMap = resolveAverageQuantityByMaMon(maMonSet);

        return rows.stream()
                .map(row -> {
                    String maMon = asString(row, 0);
                    long totalOrders = asLong(row, 1);
                    BigDecimal totalQuantity = asBigDecimal(row, 2);

                    if (BigDecimal.ZERO.compareTo(totalQuantity) == 0 && maMon != null) {
                        double avgQty = avgQtyMap.getOrDefault(maMon, 1D);
                        totalQuantity = BigDecimal.valueOf(avgQty)
                                .multiply(BigDecimal.valueOf(totalOrders))
                                .setScale(2, RoundingMode.HALF_UP);
                    }

                    return new KitchenItemStat(
                            maMon,
                            menuNameMap.getOrDefault(maMon, maMon),
                            totalOrders,
                            totalQuantity);
                })
                .sorted(Comparator.comparing(KitchenItemStat::totalOrders).reversed())
                .limit(topN)
                .toList();
    }

    public List<KitchenTableLoadItem> getKitchenTableLoad(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTopLimit(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        List<CheBienEntity> records = cheBienRepository.findByNgayCBBetween(fromDateTime, toDateTimeExclusive);

        Map<Integer, TableAccumulator> byTable = new HashMap<>();
        for (CheBienEntity record : records) {
            if (record == null || record.getSoBan() == null) {
                continue;
            }
            TableAccumulator acc = byTable.computeIfAbsent(record.getSoBan(), key -> new TableAccumulator());
            acc.totalOrders++;
            if (KITCHEN_IN_PROGRESS.equals(safeTrim(record.getTrangThai()))) {
                acc.inProgressOrders++;
            }
        }

        return byTable.entrySet().stream()
                .map(e -> new KitchenTableLoadItem(e.getKey(), e.getValue().totalOrders, e.getValue().inProgressOrders))
                .sorted(Comparator.comparing(KitchenTableLoadItem::totalOrders).reversed())
                .limit(topN)
                .toList();
    }

    public KitchenAveragePrepResult getKitchenAveragePrepTime(Integer days) {
        int windowDays = sanitizeDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();
        LocalDateTime now = LocalDateTime.now();

        List<CheBienEntity> records = cheBienRepository.findByNgayCBBetween(fromDateTime, toDateTimeExclusive);

        long sampleSize = 0L;
        long totalMinutes = 0L;

        for (CheBienEntity record : records) {
            if (record == null || record.getNgayCB() == null) {
                continue;
            }
            if (!KITCHEN_IN_PROGRESS.equals(safeTrim(record.getTrangThai()))) {
                continue;
            }
            long minutes = Math.max(0L, Duration.between(record.getNgayCB(), now).toMinutes());
            totalMinutes += minutes;
            sampleSize++;
        }

        BigDecimal averageMinutes = sampleSize == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(totalMinutes)
                .divide(BigDecimal.valueOf(sampleSize), 2, RoundingMode.HALF_UP);

        return new KitchenAveragePrepResult(windowDays, averageMinutes, sampleSize);
    }

    private Map<String, String> resolveMenuNames(Set<String> maMonSet) {
        if (maMonSet.isEmpty()) {
            return Map.of();
        }
        return menuRepository.findByMaMonIn(new ArrayList<>(maMonSet)).stream()
                .collect(Collectors.toMap(MenuEntity::getMaMon, MenuEntity::getTenMon, (a, b) -> a));
    }

    private Map<String, Double> resolveAverageQuantityByMaMon(Set<String> maMonSet) {
        if (maMonSet.isEmpty()) {
            return Map.of();
        }
        Map<String, Double> result = new HashMap<>();
        for (Object[] row : cthdRepository.averageQuantityByMaMon(new ArrayList<>(maMonSet))) {
            String maMon = asString(row, 0);
            double avgQty = 0D;
            if (row != null && row.length > 1 && row[1] != null) {
                Object value = row[1];
                if (value instanceof Number number) {
                    avgQty = number.doubleValue();
                } else {
                    avgQty = Double.parseDouble(value.toString());
                }
            }
            if (maMon != null && !maMon.isBlank()) {
                result.put(maMon, avgQty);
            }
        }
        return result;
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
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

    private static class DailyAccumulator {
        long total;
        long inProgress;
        long done;
        long unknown;
    }

    private static class TableAccumulator {
        long totalOrders;
        long inProgressOrders;
    }

    public record KitchenOverviewResult(
            long total,
            long inProgress,
            long done,
            long unknown,
            double inProgressRatio) {
    }

    public record KitchenQueueItem(
            Long maDatDon,
            Integer soBan,
            String maMon,
            String tenMon,
            Integer soLuong,
            LocalDateTime ngayCB,
            String trangThai) {
    }

    public record KitchenQueueByTableResult(
            Integer soBan,
            long count,
            List<KitchenQueueItem> items) {
    }

    public record KitchenDailyItem(
            LocalDate date,
            long total,
            long inProgress,
            long done,
            long unknown) {
    }

    public record KitchenDailySummaryResult(
            LocalDate fromDate,
            LocalDate toDate,
            List<KitchenDailyItem> items) {
    }

    public record KitchenItemStat(
            String maMon,
            String tenMon,
            long totalOrders,
            BigDecimal totalQuantity) {
    }

    public record KitchenTableLoadItem(
            Integer soBan,
            long totalOrders,
            long inProgressOrders) {
    }

    public record KitchenAveragePrepResult(
            int days,
            BigDecimal averageMinutes,
            long sampleSize) {
    }
}
