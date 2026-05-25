package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.NhanVienEntity;
import com.restaurant.chatbot.repository.NhanVienRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffModuleTest {

    @Mock
    private NhanVienRepository nhanVienRepository;

    @InjectMocks
    private StaffModule staffModule;

    @Test
    void getStaffOverview_shouldCalculateHeadcountAndUnknowns() {
        when(nhanVienRepository.count()).thenReturn(5L);
        when(nhanVienRepository.summarizeByWorkType()).thenReturn(List.of(
                new Object[]{true, 2L},
                new Object[]{false, 2L},
                new Object[]{null, 1L}
        ));
        when(nhanVienRepository.summarizeByRole()).thenReturn(List.of(
                new Object[]{"Phuc vu", 4L},
                new Object[]{null, 1L}
        ));

        StaffModule.StaffOverviewResult result = staffModule.getStaffOverview();

        assertEquals(5L, result.total());
        assertEquals(2L, result.fulltimeCount());
        assertEquals(2L, result.parttimeCount());
        assertEquals(1L, result.unknownTypeCount());
        assertEquals(1L, result.unknownRoleCount());
    }

    @Test
    void getStaffByRole_shouldNormalizeUnknownAndSort() {
        when(nhanVienRepository.summarizeByRole()).thenReturn(List.of(
                new Object[]{null, 1L},
                new Object[]{"Bep", 3L},
                new Object[]{"Phuc vu", 3L}
        ));

        List<StaffModule.StaffRoleItem> result = staffModule.getStaffByRole();

        assertEquals(3, result.size());
        assertEquals("Bep", result.get(0).role());
        assertEquals("Phuc vu", result.get(1).role());
        assertEquals("UNKNOWN", result.get(2).role());
    }

    @Test
    void getFulltimeParttimeOverview_shouldHandleNullWorkType() {
        when(nhanVienRepository.summarizeByWorkType()).thenReturn(List.of(
                new Object[]{true, 3L},
                new Object[]{false, 1L},
                new Object[]{null, 2L}
        ));

        StaffModule.StaffWorkTypeOverviewResult result = staffModule.getFulltimeParttimeOverview();

        assertEquals(3L, result.fulltimeCount());
        assertEquals(1L, result.parttimeCount());
        assertEquals(2L, result.unknownTypeCount());
    }

    @Test
    void getStaffTenureOverview_shouldBucketBy3GroupsAndUnknown() {
        LocalDate now = LocalDate.now();
        when(nhanVienRepository.findAll()).thenReturn(List.of(
                NhanVienEntity.builder().maNV("A").ngayVaoLam(now.minusMonths(3)).build(),
                NhanVienEntity.builder().maNV("B").ngayVaoLam(now.minusMonths(8)).build(),
                NhanVienEntity.builder().maNV("C").ngayVaoLam(now.minusMonths(30)).build(),
                NhanVienEntity.builder().maNV("D").ngayVaoLam(null).build()
        ));

        StaffModule.StaffTenureOverviewResult result = staffModule.getStaffTenureOverview();

        assertEquals(1L, result.under6Months());
        assertEquals(1L, result.from6To24Months());
        assertEquals(1L, result.over24Months());
        assertEquals(1L, result.unknownTenureCount());
    }

    @Test
    void getNewHiresSummary_shouldUseDateRangeAndClamp() {
        LocalDate now = LocalDate.now();
        when(nhanVienRepository.findByNgayVaoLamBetween(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(
                NhanVienEntity.builder().maNV("NV01").tenNV("A").chucVu("Phuc vu").fulltime(true).ngayVaoLam(now.minusDays(2)).build()
        ));

        StaffModule.StaffNewHiresSummaryResult result = staffModule.getNewHiresSummary(999);

        assertEquals(now.minusDays(364), result.fromDate());
        assertEquals(now, result.toDate());
        assertEquals(1L, result.count());
        assertEquals("NV01", result.items().get(0).maNV());
    }

    @Test
    void findStaff_shouldFilterSortAndLimit() {
        LocalDate now = LocalDate.now();
        when(nhanVienRepository.search("nv", "Phuc vu", true)).thenReturn(List.of(
                NhanVienEntity.builder().maNV("NV02").tenNV("B").chucVu("Phuc vu").fulltime(true).ngayVaoLam(now.minusMonths(5)).build(),
                NhanVienEntity.builder().maNV("NV01").tenNV("A").chucVu("Phuc vu").fulltime(true).ngayVaoLam(now.minusMonths(3)).build()
        ));

        List<StaffModule.StaffItem> result = staffModule.findStaff("nv", "Phuc vu", true, 1);

        assertEquals(1, result.size());
        assertEquals("NV01", result.get(0).maNV());
        assertEquals("Phuc vu", result.get(0).chucVu());
    }

    @Test
    void listStaffBasic_shouldFilterAndUseDefaultLimit20() {
        LocalDate now = LocalDate.now();
        when(nhanVienRepository.search(null, "Phuc vu", true)).thenReturn(List.of(
                NhanVienEntity.builder().maNV("NV02").tenNV("B").chucVu("Phuc vu").fulltime(true).ngayVaoLam(now.minusMonths(5)).build(),
                NhanVienEntity.builder().maNV("NV01").tenNV("A").chucVu("Phuc vu").fulltime(true).ngayVaoLam(now.minusMonths(3)).build()
        ));

        List<StaffModule.StaffBasicItem> result = staffModule.listStaffBasic("Phuc vu", true, null);

        assertEquals(2, result.size());
        assertEquals("NV01", result.get(0).maNV());
    }

    @Test
    void getStaffProfile_shouldResolveByCodeAndHideSensitiveFields() {
        LocalDate now = LocalDate.now();
        when(nhanVienRepository.findByMaNVIgnoreCase("NV01")).thenReturn(Optional.of(
                NhanVienEntity.builder()
                        .maNV("NV01")
                        .tenNV("Nguyen Van A")
                        .chucVu("Phuc vu")
                        .fulltime(true)
                        .ngaySinh(LocalDate.of(1998, 5, 10))
                        .ngayVaoLam(now.minusMonths(6))
                        .sdt("0909123123")
                        .diaChi("1 Tran Hung Dao")
                        .build()
        ));

        StaffModule.StaffProfileResult result = staffModule.getStaffProfile("NV01");

        assertEquals(true, result.found());
        assertEquals(false, result.ambiguous());
        assertEquals("***123", result.profile().maskedPhone());
        assertEquals(1998, result.profile().birthYear());
        assertEquals(true, result.profile().hasAddressInfo());
    }

    @Test
    void getStaffProfile_shouldReturnAmbiguousWhenNameMatchesMany() {
        when(nhanVienRepository.findByMaNVIgnoreCase("an")).thenReturn(Optional.empty());
        when(nhanVienRepository.findByTenNVContainingIgnoreCase("an")).thenReturn(List.of(
                NhanVienEntity.builder().maNV("NV01").tenNV("An").chucVu("Bep").build(),
                NhanVienEntity.builder().maNV("NV02").tenNV("An").chucVu("Phuc vu").build()
        ));

        StaffModule.StaffProfileResult result = staffModule.getStaffProfile("an");

        assertEquals(false, result.found());
        assertEquals(true, result.ambiguous());
        assertEquals(2, result.candidates().size());
    }

    @Test
    void getStaffSummaryReport_shouldAggregateOverviewRoleAndNewHires() {
        LocalDate now = LocalDate.now();
        when(nhanVienRepository.count()).thenReturn(3L);
        when(nhanVienRepository.summarizeByWorkType()).thenReturn(List.of(
                new Object[]{true, 2L},
                new Object[]{false, 1L}
        ));
        when(nhanVienRepository.summarizeByRole()).thenReturn(List.of(
                new Object[]{"Phuc vu", 2L},
                new Object[]{"Bep", 1L}
        ));
        when(nhanVienRepository.findAll()).thenReturn(List.of(
                NhanVienEntity.builder().maNV("A").ngayVaoLam(now.minusMonths(2)).build(),
                NhanVienEntity.builder().maNV("B").ngayVaoLam(now.minusMonths(10)).build(),
                NhanVienEntity.builder().maNV("C").ngayVaoLam(now.minusMonths(30)).build()
        ));
        when(nhanVienRepository.findByNgayVaoLamBetween(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(
                NhanVienEntity.builder().maNV("NV01").tenNV("A").chucVu("Phuc vu").fulltime(true).ngayVaoLam(now.minusDays(2)).build()
        ));

        StaffModule.StaffSummaryReportResult result = staffModule.getStaffSummaryReport(30);

        assertEquals(30, result.days());
        assertEquals(3L, result.overview().total());
        assertEquals(2, result.byRole().size());
        assertEquals(1L, result.newHiresSummary().count());
    }
}
