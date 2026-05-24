package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.NhanVienEntity;
import com.restaurant.chatbot.repository.NhanVienRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
public class StaffModule {

    private static final int DEFAULT_NEW_HIRE_DAYS = 30;
    private static final int MAX_NEW_HIRE_DAYS = 365;
    private static final int DEFAULT_FIND_LIMIT = 10;
    private static final int MAX_FIND_LIMIT = 50;
    private static final int DEFAULT_BASIC_LIMIT = 20;
    private static final int MAX_BASIC_LIMIT = 50;
    private static final int MAX_LOOKUP_CANDIDATES = 10;

    public static final String UNKNOWN_ROLE = "UNKNOWN";

    private final NhanVienRepository nhanVienRepository;

    public StaffOverviewResult getStaffOverview() {
        long total = nhanVienRepository.count();

        long fulltimeCount = 0L;
        long parttimeCount = 0L;
        long unknownTypeCount = 0L;

        for (Object[] row : nhanVienRepository.summarizeByWorkType()) {
            Boolean fulltime = asBoolean(row, 0);
            long count = asLong(row, 1);
            if (fulltime == null) {
                unknownTypeCount += count;
            } else if (fulltime) {
                fulltimeCount += count;
            } else {
                parttimeCount += count;
            }
        }

        long unknownRoleCount = 0L;
        for (Object[] row : nhanVienRepository.summarizeByRole()) {
            String role = normalizeRole(asString(row, 0));
            long count = asLong(row, 1);
            if (UNKNOWN_ROLE.equals(role)) {
                unknownRoleCount += count;
            }
        }

        return new StaffOverviewResult(total, fulltimeCount, parttimeCount, unknownTypeCount, unknownRoleCount);
    }

    public List<StaffRoleItem> getStaffByRole() {
        return nhanVienRepository.summarizeByRole().stream()
                .map(row -> new StaffRoleItem(normalizeRole(asString(row, 0)), asLong(row, 1)))
                .sorted(Comparator.comparing(StaffRoleItem::count, Comparator.reverseOrder())
                        .thenComparing(StaffRoleItem::role))
                .toList();
    }

    public StaffWorkTypeOverviewResult getFulltimeParttimeOverview() {
        long fulltimeCount = 0L;
        long parttimeCount = 0L;
        long unknownTypeCount = 0L;

        for (Object[] row : nhanVienRepository.summarizeByWorkType()) {
            Boolean fulltime = asBoolean(row, 0);
            long count = asLong(row, 1);
            if (fulltime == null) {
                unknownTypeCount += count;
            } else if (fulltime) {
                fulltimeCount += count;
            } else {
                parttimeCount += count;
            }
        }

        return new StaffWorkTypeOverviewResult(fulltimeCount, parttimeCount, unknownTypeCount);
    }

    public StaffTenureOverviewResult getStaffTenureOverview() {
        long under6Months = 0L;
        long from6To24Months = 0L;
        long over24Months = 0L;
        long unknownTenureCount = 0L;

        LocalDate today = LocalDate.now();
        for (NhanVienEntity item : nhanVienRepository.findAll()) {
            Long tenureMonths = toTenureMonths(item.getNgayVaoLam(), today);
            if (tenureMonths == null) {
                unknownTenureCount++;
            } else if (tenureMonths < 6) {
                under6Months++;
            } else if (tenureMonths <= 24) {
                from6To24Months++;
            } else {
                over24Months++;
            }
        }

        return new StaffTenureOverviewResult(under6Months, from6To24Months, over24Months, unknownTenureCount);
    }

    public StaffNewHiresSummaryResult getNewHiresSummary(Integer days) {
        int windowDays = sanitizeNewHireDays(days);

        LocalDate toDate = LocalDate.now();
        LocalDate fromDate = toDate.minusDays(windowDays - 1L);

        List<StaffItem> items = nhanVienRepository.findByNgayVaoLamBetween(fromDate, toDate).stream()
                .sorted(Comparator.comparing(NhanVienEntity::getNgayVaoLam, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(NhanVienEntity::getMaNV))
                .map(this::toStaffItem)
                .toList();

        return new StaffNewHiresSummaryResult(fromDate, toDate, items.size(), items);
    }

    public List<StaffItem> findStaff(String keyword, String role, Boolean fulltime, Integer limit) {
        int topN = sanitizeFindLimit(limit);
        String normalizedRole = normalizeQueryRole(role);

        return nhanVienRepository.search(keyword, normalizedRole, fulltime).stream()
                .sorted(Comparator.comparing(NhanVienEntity::getTenNV, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(NhanVienEntity::getMaNV))
                .limit(topN)
                .map(this::toStaffItem)
                .toList();
    }

    public List<StaffBasicItem> listStaffBasic(String role, Boolean fulltime, Integer limit) {
        int topN = sanitizeBasicLimit(limit);
        String normalizedRole = normalizeQueryRole(role);

        return nhanVienRepository.search(null, normalizedRole, fulltime).stream()
                .sorted(Comparator.comparing(NhanVienEntity::getTenNV, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(NhanVienEntity::getMaNV))
                .limit(topN)
                .map(this::toStaffBasicItem)
                .toList();
    }

    public StaffProfileResult getStaffProfile(String staffRef) {
        StaffLookupResult lookupResult = resolveStaff(staffRef);
        if (!lookupResult.matched()) {
            return new StaffProfileResult(
                    false,
                    lookupResult.ambiguous(),
                    lookupResult.message(),
                    null,
                    lookupResult.candidates(),
                    null);
        }

        NhanVienEntity item = lookupResult.staff();
        return new StaffProfileResult(
                true,
                false,
                "OK",
                toLookupCandidate(item),
                List.of(),
                toStaffProfile(item));
    }

    public StaffSummaryReportResult getStaffSummaryReport(Integer days) {
        int windowDays = sanitizeNewHireDays(days);
        StaffNewHiresSummaryResult newHires = getNewHiresSummary(windowDays);
        return new StaffSummaryReportResult(
                windowDays,
                newHires.fromDate(),
                newHires.toDate(),
                getStaffOverview(),
                getStaffByRole(),
                getFulltimeParttimeOverview(),
                getStaffTenureOverview(),
                newHires);
    }

    private StaffLookupResult resolveStaff(String staffRef) {
        String normalized = safeTrim(staffRef);
        if (normalized.isEmpty()) {
            return StaffLookupResult.notFound("Ban can cung cap ma hoac ten nhan vien.");
        }

        return nhanVienRepository.findByMaNVIgnoreCase(normalized)
                .map(StaffLookupResult::matched)
                .orElseGet(() -> {
                    List<NhanVienEntity> candidates = nhanVienRepository.findByTenNVContainingIgnoreCase(normalized).stream()
                            .sorted(Comparator.comparing(NhanVienEntity::getTenNV, Comparator.nullsLast(String::compareToIgnoreCase))
                                    .thenComparing(NhanVienEntity::getMaNV))
                            .toList();
                    if (candidates.isEmpty()) {
                        return StaffLookupResult.notFound("Khong tim thay nhan vien phu hop trong he thong.");
                    }
                    if (candidates.size() > 1) {
                        return StaffLookupResult.ambiguous(
                                "Co nhieu nhan vien khop voi yeu cau, vui long chi ro ma nhan vien.",
                                candidates.stream().limit(MAX_LOOKUP_CANDIDATES).map(this::toLookupCandidate).toList());
                    }
                    return StaffLookupResult.matched(candidates.get(0));
                });
    }

    private StaffLookupCandidate toLookupCandidate(NhanVienEntity item) {
        return new StaffLookupCandidate(item.getMaNV(), item.getTenNV(), normalizeRole(item.getChucVu()));
    }

    private StaffProfile toStaffProfile(NhanVienEntity item) {
        return new StaffProfile(
                item.getMaNV(),
                item.getTenNV(),
                normalizeRole(item.getChucVu()),
                item.getFulltime(),
                item.getNgayVaoLam(),
                toTenureMonths(item.getNgayVaoLam(), LocalDate.now()),
                maskPhone(item.getSdt()),
                item.getNgaySinh() == null ? null : item.getNgaySinh().getYear(),
                !safeTrim(item.getDiaChi()).isEmpty());
    }

    private StaffItem toStaffItem(NhanVienEntity item) {
        LocalDate today = LocalDate.now();
        Long tenureMonths = toTenureMonths(item.getNgayVaoLam(), today);

        return new StaffItem(
                item.getMaNV(),
                item.getTenNV(),
                normalizeRole(item.getChucVu()),
                item.getFulltime(),
                item.getNgayVaoLam(),
                tenureMonths);
    }

    private StaffBasicItem toStaffBasicItem(NhanVienEntity item) {
        LocalDate today = LocalDate.now();
        Long tenureMonths = toTenureMonths(item.getNgayVaoLam(), today);
        return new StaffBasicItem(
                item.getMaNV(),
                item.getTenNV(),
                normalizeRole(item.getChucVu()),
                item.getFulltime(),
                item.getNgayVaoLam(),
                tenureMonths);
    }

    private String maskPhone(String phone) {
        String trimmed = safeTrim(phone);
        if (trimmed.isEmpty()) {
            return null;
        }
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() <= 3) {
            return "***";
        }
        return "***" + digits.substring(digits.length() - 3);
    }

    private String normalizeRole(String value) {
        String trimmed = safeTrim(value);
        if (trimmed.isEmpty()) {
            return UNKNOWN_ROLE;
        }
        return trimmed;
    }

    private String normalizeQueryRole(String value) {
        String trimmed = safeTrim(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Long toTenureMonths(LocalDate ngayVaoLam, LocalDate today) {
        if (ngayVaoLam == null) {
            return null;
        }
        long months = ChronoUnit.MONTHS.between(ngayVaoLam, today);
        return Math.max(months, 0L);
    }

    private int sanitizeNewHireDays(Integer days) {
        if (days == null || days <= 0) {
            return DEFAULT_NEW_HIRE_DAYS;
        }
        return Math.min(days, MAX_NEW_HIRE_DAYS);
    }

    private int sanitizeFindLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_FIND_LIMIT;
        }
        return Math.min(limit, MAX_FIND_LIMIT);
    }

    private int sanitizeBasicLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_BASIC_LIMIT;
        }
        return Math.min(limit, MAX_BASIC_LIMIT);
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

    private Boolean asBoolean(Object[] row, int index) {
        if (row == null || row.length <= index || row[index] == null) {
            return null;
        }
        Object value = row[index];
        if (value instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(value.toString());
    }

    private record StaffLookupResult(
            boolean matched,
            boolean ambiguous,
            String message,
            NhanVienEntity staff,
            List<StaffLookupCandidate> candidates) {
        private static StaffLookupResult matched(NhanVienEntity staff) {
            return new StaffLookupResult(true, false, "OK", staff, List.of());
        }

        private static StaffLookupResult notFound(String message) {
            return new StaffLookupResult(false, false, message, null, List.of());
        }

        private static StaffLookupResult ambiguous(String message, List<StaffLookupCandidate> candidates) {
            return new StaffLookupResult(false, true, message, null, candidates);
        }
    }

    public record StaffOverviewResult(
            long total,
            long fulltimeCount,
            long parttimeCount,
            long unknownTypeCount,
            long unknownRoleCount) {
    }

    public record StaffRoleItem(String role, long count) {
    }

    public record StaffWorkTypeOverviewResult(
            long fulltimeCount,
            long parttimeCount,
            long unknownTypeCount) {
    }

    public record StaffTenureOverviewResult(
            long under6Months,
            long from6To24Months,
            long over24Months,
            long unknownTenureCount) {
    }

    public record StaffNewHiresSummaryResult(
            LocalDate fromDate,
            LocalDate toDate,
            long count,
            List<StaffItem> items) {
    }

    public record StaffItem(
            String maNV,
            String tenNV,
            String chucVu,
            Boolean fulltime,
            LocalDate ngayVaoLam,
            Long tenureMonths) {
    }

    public record StaffBasicItem(
            String maNV,
            String tenNV,
            String chucVu,
            Boolean fulltime,
            LocalDate ngayVaoLam,
            Long tenureMonths) {
    }

    public record StaffLookupCandidate(
            String maNV,
            String tenNV,
            String chucVu) {
    }

    public record StaffProfile(
            String maNV,
            String tenNV,
            String chucVu,
            Boolean fulltime,
            LocalDate ngayVaoLam,
            Long tenureMonths,
            String maskedPhone,
            Integer birthYear,
            boolean hasAddressInfo) {
    }

    public record StaffProfileResult(
            boolean found,
            boolean ambiguous,
            String message,
            StaffLookupCandidate matchedStaff,
            List<StaffLookupCandidate> candidates,
            StaffProfile profile) {
    }

    public record StaffSummaryReportResult(
            int days,
            LocalDate fromDate,
            LocalDate toDate,
            StaffOverviewResult overview,
            List<StaffRoleItem> byRole,
            StaffWorkTypeOverviewResult workTypeOverview,
            StaffTenureOverviewResult tenureOverview,
            StaffNewHiresSummaryResult newHiresSummary) {
    }
}
