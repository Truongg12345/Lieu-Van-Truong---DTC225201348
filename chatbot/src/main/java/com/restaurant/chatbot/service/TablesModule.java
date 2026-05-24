package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.BanEntity;
import com.restaurant.chatbot.model.HoaDonEntity;
import com.restaurant.chatbot.repository.BanRepository;
import com.restaurant.chatbot.repository.HoaDonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class TablesModule {

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 31;

    private static final String BILL_PAID = "Đã trả";
    private static final String BILL_UNPAID = "Chưa trả";

    private final BanRepository banRepository;
    private final HoaDonRepository hoaDonRepository;

    public TablesOverviewResult getTablesOverview() {
        EnumMap<TableStatusCategory, Long> statusCounts = new EnumMap<>(TableStatusCategory.class);
        for (TableStatusCategory category : TableStatusCategory.values()) {
            statusCounts.put(category, 0L);
        }

        long total = 0L;
        for (Object[] row : banRepository.countByStatus()) {
            String rawStatus = row != null && row.length > 0 && row[0] != null ? row[0].toString() : "";
            long count = toLong(row, 1);
            Optional<TableStatusCategory> category = normalizeTableStatus(rawStatus);
            category.ifPresent(c -> statusCounts.put(c, statusCounts.get(c) + count));
            total += count;
        }

        long available = statusCounts.get(TableStatusCategory.AVAILABLE);
        long occupied = statusCounts.get(TableStatusCategory.OCCUPIED);

        Map<String, Long> breakdown = new LinkedHashMap<>();
        breakdown.put(TableStatusCategory.AVAILABLE.name(), available);
        breakdown.put(TableStatusCategory.OCCUPIED.name(), occupied);

        double availableRatio = total == 0 ? 0D : (double) available / total;
        return new TablesOverviewResult(total, available, occupied, availableRatio, breakdown);
    }

    public TableStatusDetailResult getTableStatusDetail(Integer soBan) {
        Optional<BanEntity> tableOpt = banRepository.findById(soBan);
        if (tableOpt.isEmpty()) {
            return new TableStatusDetailResult(
                    soBan,
                    null,
                    null,
                    true,
                    "Không tìm thấy bàn " + soBan);
        }

        BanEntity table = tableOpt.get();
        String rawStatus = table.getTrangThai();
        Optional<TableStatusCategory> category = normalizeTableStatus(rawStatus);

        boolean attention = category.isEmpty();
        String normalizedStatus = category.map(Enum::name).orElse(null);
        String message = switch (normalizedStatus == null ? "" : normalizedStatus) {
            case "AVAILABLE" -> "Bàn sẵn sàng phục vụ.";
            case "OCCUPIED" -> "Bàn đang phục vụ.";
            default -> "Trạng thái bàn không nằm trong bộ giá trị chuẩn của CSDL.";
        };

        return new TableStatusDetailResult(
                table.getSoBan(),
                rawStatus,
                normalizedStatus,
                attention,
                message);
    }

    public List<Integer> getAvailableTables() {
        return banRepository.findAll()
                .stream()
                .filter(x -> normalizeTableStatus(x.getTrangThai()).orElse(null) == TableStatusCategory.AVAILABLE)
                .map(BanEntity::getSoBan)
                .sorted()
                .toList();
    }

    public List<TableStatusDetailResult> getBusyTables() {
        return banRepository.findAll()
                .stream()
                .filter(x -> normalizeTableStatus(x.getTrangThai()).orElse(null) == TableStatusCategory.OCCUPIED)
                .sorted(Comparator.comparing(BanEntity::getSoBan))
                .map(x -> new TableStatusDetailResult(
                        x.getSoBan(),
                        x.getTrangThai(),
                        TableStatusCategory.OCCUPIED.name(),
                        false,
                        "Bàn đang phục vụ."))
                .toList();
    }

    public List<AttentionTableItem> getAttentionTables() {
        return banRepository.findAll()
                .stream()
                .map(table -> toAttentionTable(table.getSoBan(), table.getTrangThai()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .sorted(Comparator.comparing(AttentionTableItem::soBan))
                .toList();
    }

    public TablesDailySummaryResult getTablesDailySummary(Integer days) {
        int windowDays = sanitizeDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        List<HoaDonEntity> bills = hoaDonRepository.findByNgayHDBetween(fromDateTime, toDateTimeExclusive);

        LinkedHashMap<LocalDate, DailyAccumulator> byDate = new LinkedHashMap<>();
        for (int i = 0; i < windowDays; i++) {
            LocalDate date = fromDate.plusDays(i);
            byDate.put(date, new DailyAccumulator());
        }

        for (HoaDonEntity bill : bills) {
            if (bill == null || bill.getNgayHD() == null) {
                continue;
            }
            LocalDate date = bill.getNgayHD().toLocalDate();
            DailyAccumulator acc = byDate.get(date);
            if (acc == null) {
                continue;
            }

            acc.totalBills++;
            if (bill.getSoBan() != null) {
                acc.distinctTables.add(bill.getSoBan());
            }

            String status = safeTrim(bill.getTrangThai());
            if (BILL_UNPAID.equals(status)) {
                acc.openBills++;
            }
            if (BILL_PAID.equals(status)) {
                acc.paidBills++;
            }
        }

        List<TablesDailyItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, DailyAccumulator> entry : byDate.entrySet()) {
            DailyAccumulator acc = entry.getValue();
            items.add(new TablesDailyItem(
                    entry.getKey(),
                    acc.totalBills,
                    acc.distinctTables.size(),
                    acc.openBills,
                    acc.paidBills));
        }

        return new TablesDailySummaryResult(fromDate, toDate, items);
    }

    Optional<TableStatusCategory> normalizeTableStatus(String rawStatus) {
        String status = safeTrim(rawStatus);
        return TableStatusCategory.fromDisplayName(status); // Cực kì gọn gàng và sạch sẽ
    }

    private Optional<AttentionTableItem> toAttentionTable(Integer soBan, String rawStatus) {
        if (normalizeTableStatus(rawStatus).isPresent()) {
            return Optional.empty();
        }
        return Optional.of(new AttentionTableItem(
                soBan,
                rawStatus,
                null,
                "Trạng thái bàn không nằm trong 2 giá trị chuẩn: Có thể sử dụng / Đang được sử dụng."));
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

    private long toLong(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return 0L;
        }
        Object value = row[index];
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private static class DailyAccumulator {
        long totalBills;
        long openBills;
        long paidBills;
        Set<Integer> distinctTables = new java.util.HashSet<>();
    }

    public enum TableStatusCategory {
        AVAILABLE("Có thể sử dụng"),
        OCCUPIED("Đang được sử dụng");

        private final String displayName;

        TableStatusCategory(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static Optional<TableStatusCategory> fromDisplayName(String text) {
            for (TableStatusCategory b : TableStatusCategory.values()) {
                if (b.displayName.equalsIgnoreCase(text)) {
                    return Optional.of(b);
                }
            }
            return Optional.empty();
        }
    }

    public record TablesOverviewResult(
            long total,
            long available,
            long occupied,
            double availableRatio,
            Map<String, Long> statusBreakdown) {
    }

    public record TableStatusDetailResult(
            Integer soBan,
            String rawStatus,
            String normalizedStatus,
            boolean attentionFlag,
            String message) {
    }

    public record AttentionTableItem(
            Integer soBan,
            String rawStatus,
            String normalizedStatus,
            String reason) {
    }

    public record TablesDailyItem(
            LocalDate date,
            long totalBills,
            long distinctTablesUsed,
            long openBills,
            long paidBills) {
    }

    public record TablesDailySummaryResult(
            LocalDate fromDate,
            LocalDate toDate,
            List<TablesDailyItem> items) {
    }
}