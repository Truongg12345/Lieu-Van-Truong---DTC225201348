package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.CthdEntity;
import com.restaurant.chatbot.model.CthdId;
import com.restaurant.chatbot.model.HoaDonEntity;
import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.CthdRepository;
import com.restaurant.chatbot.repository.HoaDonRepository;
import com.restaurant.chatbot.repository.MenuRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class BillingModule {

    static final String BILL_PAID = "Đã trả";
    static final String BILL_UNPAID = "Chưa trả";

    private static final int DEFAULT_DAYS = 7;
    private static final int MAX_DAYS = 31;
    private static final int DEFAULT_TOP_TABLES = 5;
    private static final int MAX_TOP_TABLES = 20;
    private static final int DEFAULT_LIST_LIMIT = 20;
    private static final int MAX_LIST_LIMIT = 50;

    private final HoaDonRepository hoaDonRepository;
    private final CthdRepository cthdRepository;
    private final MenuRepository menuRepository;

    public OpenBillResult getOpenBillByTable(Integer soBan) {
        Optional<HoaDonEntity> bill = hoaDonRepository.findTopBySoBanAndTrangThaiOrderBySoHdDesc(soBan, BILL_UNPAID);
        if (bill.isEmpty()) {
            return new OpenBillResult(false, soBan, null, "Không có hóa đơn chưa trả");
        }
        HoaDonEntity hd = bill.get();
        return new OpenBillResult(true, soBan, hd.getSoHd(), "OK");
    }

    public BigDecimal getTodayRevenue() {
        BigDecimal value = hoaDonRepository.sumTodayRevenue();
        return value == null ? BigDecimal.ZERO : value;
    }

    public BillingOverviewResult getBillingOverview() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(1);

        long paidBillsToday = 0L;
        long unpaidBillsToday = 0L;
        long unknownBillsToday = 0L;
        BigDecimal revenuePaidToday = BigDecimal.ZERO;
        BigDecimal unpaidAmountToday = BigDecimal.ZERO;

        for (Object[] row : hoaDonRepository.summarizeStatusBetween(start, end)) {
            String status = asString(row, 0);
            long count = asLong(row, 1);
            BigDecimal amount = asBigDecimal(row, 2);

            if (BILL_PAID.equals(status)) {
                paidBillsToday += count;
                revenuePaidToday = revenuePaidToday.add(amount);
            } else if (BILL_UNPAID.equals(status)) {
                unpaidBillsToday += count;
                unpaidAmountToday = unpaidAmountToday.add(amount);
            } else {
                unknownBillsToday += count;
            }
        }

        long totalBillsToday = paidBillsToday + unpaidBillsToday + unknownBillsToday;

        return new BillingOverviewResult(
                totalBillsToday,
                paidBillsToday,
                unpaidBillsToday,
                unknownBillsToday,
                revenuePaidToday,
                unpaidAmountToday);
    }

    public BillingDailySummaryResult getBillingDailySummary(Integer days) {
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

        List<HoaDonEntity> bills = hoaDonRepository.findByNgayHDBetween(fromDateTime, toDateTimeExclusive);
        for (HoaDonEntity bill : bills) {
            if (bill == null || bill.getNgayHD() == null) {
                continue;
            }

            LocalDate date = bill.getNgayHD().toLocalDate();
            DailyAccumulator acc = buckets.get(date);
            if (acc == null) {
                continue;
            }

            acc.totalBills++;
            String status = safeTrim(bill.getTrangThai());
            if (BILL_PAID.equals(status)) {
                acc.paidBills++;
                if (bill.getTriGia() != null) {
                    acc.revenuePaid = acc.revenuePaid.add(bill.getTriGia());
                }
            } else if (BILL_UNPAID.equals(status)) {
                acc.unpaidBills++;
            } else {
                acc.unknownBills++;
            }
        }

        List<BillingDailyItem> items = new ArrayList<>();
        for (Map.Entry<LocalDate, DailyAccumulator> entry : buckets.entrySet()) {
            DailyAccumulator acc = entry.getValue();
            items.add(new BillingDailyItem(
                    entry.getKey(),
                    acc.totalBills,
                    acc.paidBills,
                    acc.unpaidBills,
                    acc.unknownBills,
                    acc.revenuePaid));
        }

        return new BillingDailySummaryResult(fromDate, toDate, items);
    }

    public List<TableRevenueItem> getTopTablesByRevenue(Integer days, Integer limit) {
        int windowDays = sanitizeDays(days);
        int topN = sanitizeTop(limit);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        return hoaDonRepository.summarizePaidRevenueByTableBetween(fromDateTime, toDateTimeExclusive, BILL_PAID)
                .stream()
                .map(row -> new TableRevenueItem(
                        (Integer) row[0],
                        asLong(row, 1),
                        asBigDecimal(row, 2)))
                .sorted(Comparator.comparing(TableRevenueItem::revenuePaid).reversed())
                .limit(topN)
                .toList();
    }

    public AverageBillResult getAveragePaidBillAmount(Integer days) {
        int windowDays = sanitizeDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        LocalDateTime fromDateTime = fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate.plusDays(1).atStartOfDay();

        Object[] row = hoaDonRepository.averagePaidBillAmountBetween(fromDateTime, toDateTimeExclusive, BILL_PAID);

        BigDecimal avg = BigDecimal.ZERO;
        long paidBillCount = 0L;

        if (row != null) {
            if (row.length > 0 && row[0] != null) {
                avg = asBigDecimal(row[0]);
            }
            if (row.length > 1 && row[1] != null) {
                paidBillCount = asLong(row[1]);
            }
        }

        return new AverageBillResult(windowDays, avg, paidBillCount);
    }

    public TodayPaidBillExtremesResult getTodayPaidBillExtremes() {
        LocalDateTime from = LocalDate.now().atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        PageRequest topOne = PageRequest.of(0, 1);

        List<HoaDonEntity> maxBills = hoaDonRepository.findPaidBillsBetweenOrderByTriGiaDesc(from, to, BILL_PAID, topOne);
        List<HoaDonEntity> minBills = hoaDonRepository.findPaidBillsBetweenOrderByTriGiaAsc(from, to, BILL_PAID, topOne);

        if (maxBills.isEmpty() || minBills.isEmpty()) {
            return new TodayPaidBillExtremesResult(
                    false,
                    "Khong co hoa don da tra trong ngay.",
                    null,
                    null);
        }

        return new TodayPaidBillExtremesResult(
                true,
                "OK",
                toBillAmountItem(maxBills.get(0)),
                toBillAmountItem(minBills.get(0)));
    }

    public TodayBillCountResult getTodayBillCount() {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        long count = hoaDonRepository.countByNgayHDBetweenExclusive(from, to);
        return new TodayBillCountResult(today, count);
    }

    public BillDetailResult getBillDetail(Integer soHd) {
        if (soHd == null) {
            return new BillDetailResult(false, "So hoa don khong hop le.", null, List.of());
        }

        Optional<HoaDonEntity> bill = hoaDonRepository.findById(soHd);
        if (bill.isEmpty()) {
            return new BillDetailResult(false, "Khong tim thay hoa don phu hop.", null, List.of());
        }

        HoaDonEntity header = bill.get();
        List<CthdEntity> details = cthdRepository.findBySoHd(soHd);

        Set<String> maMons = details.stream()
                .map(CthdEntity::getId)
                .filter(id -> id != null && safeTrim(id.getMaMon()).length() > 0)
                .map(CthdId::getMaMon)
                .collect(Collectors.toSet());
        Map<String, MenuEntity> menuByCode = maMons.isEmpty()
                ? Map.of()
                : menuRepository.findByMaMonIn(List.copyOf(maMons)).stream()
                        .collect(Collectors.toMap(MenuEntity::getMaMon, item -> item, (a, b) -> a));

        List<BillDetailLineItem> items = details.stream()
                .map(item -> toBillDetailLineItem(item, menuByCode))
                .toList();

        return new BillDetailResult(
                true,
                "OK",
                new BillHeader(
                        header.getSoHd(),
                        header.getSoBan(),
                        header.getMaNV(),
                        header.getNgayHD(),
                        header.getTrangThai(),
                        header.getTriGia()),
                items);
    }

    public TodayBillsListResult listTodayBills(String status, Integer limit) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.atStartOfDay();
        LocalDateTime to = from.plusDays(1);

        BillStatusFilter statusFilter = normalizeStatusFilter(status);
        int topN = sanitizeListLimit(limit);
        PageRequest pageRequest = PageRequest.of(0, topN);

        List<HoaDonEntity> rows = hoaDonRepository.findByNgayHDBetweenAndOptionalStatus(
                from,
                to,
                statusFilter.statusValue(),
                pageRequest);
        long total = hoaDonRepository.countByNgayHDBetweenAndOptionalStatus(from, to, statusFilter.statusValue());

        List<TodayBillItem> items = rows.stream()
                .map(this::toTodayBillItem)
                .toList();

        return new TodayBillsListResult(
                today,
                statusFilter.label(),
                topN,
                total,
                items);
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

    private int sanitizeTop(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_TOP_TABLES;
        }
        return Math.min(limit, MAX_TOP_TABLES);
    }

    private int sanitizeListLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIST_LIMIT;
        }
        return Math.min(limit, MAX_LIST_LIMIT);
    }

    private BillStatusFilter normalizeStatusFilter(String status) {
        String normalized = safeTrim(status).toUpperCase();
        if (normalized.isEmpty() || "ALL".equals(normalized)) {
            return new BillStatusFilter("ALL", null);
        }
        if ("PAID".equals(normalized)) {
            return new BillStatusFilter("PAID", BILL_PAID);
        }
        if ("UNPAID".equals(normalized)) {
            return new BillStatusFilter("UNPAID", BILL_UNPAID);
        }
        return new BillStatusFilter("ALL", null);
    }

    private BillDetailLineItem toBillDetailLineItem(CthdEntity item, Map<String, MenuEntity> menuByCode) {
        if (item == null || item.getId() == null) {
            return new BillDetailLineItem(null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        String maMon = item.getId().getMaMon();
        int soLuong = item.getSoLuong() == null ? 0 : item.getSoLuong();
        MenuEntity menu = menuByCode.get(maMon);
        BigDecimal donGia = menu == null || menu.getGia() == null ? BigDecimal.ZERO : menu.getGia();
        BigDecimal lineTotal = donGia.multiply(BigDecimal.valueOf(soLuong));

        return new BillDetailLineItem(
                maMon,
                menu == null ? maMon : menu.getTenMon(),
                soLuong,
                donGia,
                lineTotal);
    }

    private TodayBillItem toTodayBillItem(HoaDonEntity item) {
        return new TodayBillItem(
                item.getSoHd(),
                item.getSoBan(),
                item.getMaNV(),
                item.getNgayHD(),
                item.getTrangThai(),
                item.getTriGia() == null ? BigDecimal.ZERO : item.getTriGia());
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
        return asLong(row[index]);
    }

    private long asLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private BigDecimal asBigDecimal(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return BigDecimal.ZERO;
        }
        return asBigDecimal(row[index]);
    }

    private BigDecimal asBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return new BigDecimal(value.toString());
    }

    private BillAmountItem toBillAmountItem(HoaDonEntity bill) {
        if (bill == null) {
            return null;
        }
        return new BillAmountItem(
                bill.getSoHd(),
                bill.getSoBan(),
                bill.getTriGia() == null ? BigDecimal.ZERO : bill.getTriGia(),
                bill.getNgayHD());
    }

    private record BillStatusFilter(String label, String statusValue) {
    }

    private static class DailyAccumulator {
        long totalBills;
        long paidBills;
        long unpaidBills;
        long unknownBills;
        BigDecimal revenuePaid = BigDecimal.ZERO;
    }

    public record OpenBillResult(boolean found, Integer soBan, Integer soHd, String message) {
    }

    public record BillingOverviewResult(
            long totalBillsToday,
            long paidBillsToday,
            long unpaidBillsToday,
            long unknownBillsToday,
            BigDecimal revenuePaidToday,
            BigDecimal unpaidAmountToday) {
    }

    public record BillingDailyItem(
            LocalDate date,
            long totalBills,
            long paidBills,
            long unpaidBills,
            long unknownBills,
            BigDecimal revenuePaid) {
    }

    public record BillingDailySummaryResult(
            LocalDate fromDate,
            LocalDate toDate,
            List<BillingDailyItem> items) {
    }

    public record TableRevenueItem(
            Integer soBan,
            long paidBills,
            BigDecimal revenuePaid) {
    }

    public record AverageBillResult(
            int days,
            BigDecimal averagePaidBillAmount,
            long paidBillCount) {
    }

    public record BillAmountItem(
            Integer soHd,
            Integer soBan,
            BigDecimal triGia,
            LocalDateTime ngayHD) {
    }

    public record TodayPaidBillExtremesResult(
            boolean found,
            String message,
            BillAmountItem maxPaidBillToday,
            BillAmountItem minPaidBillToday) {
    }

    public record TodayBillCountResult(
            LocalDate date,
            long totalBills) {
    }

    public record BillHeader(
            Integer soHd,
            Integer soBan,
            String maNV,
            LocalDateTime ngayHD,
            String trangThai,
            BigDecimal triGia) {
    }

    public record BillDetailLineItem(
            String maMon,
            String tenMon,
            Integer soLuong,
            BigDecimal donGia,
            BigDecimal lineTotal) {
    }

    public record BillDetailResult(
            boolean found,
            String message,
            BillHeader billHeader,
            List<BillDetailLineItem> items) {
    }

    public record TodayBillItem(
            Integer soHd,
            Integer soBan,
            String maNV,
            LocalDateTime ngayHD,
            String trangThai,
            BigDecimal triGia) {
    }

    public record TodayBillsListResult(
            LocalDate date,
            String statusFilter,
            int limit,
            long total,
            List<TodayBillItem> items) {
    }
}
