package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.CthdEntity;
import com.restaurant.chatbot.model.CthdId;
import com.restaurant.chatbot.model.HoaDonEntity;
import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.CthdRepository;
import com.restaurant.chatbot.repository.HoaDonRepository;
import com.restaurant.chatbot.repository.MenuRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillingModuleTest {

    @Mock
    private HoaDonRepository hoaDonRepository;

    @Mock
    private CthdRepository cthdRepository;

    @Mock
    private MenuRepository menuRepository;

    @InjectMocks
    private BillingModule billingModule;

    @Test
    void getOpenBillByTable_shouldReturnOnlyUnpaidBill() {
        HoaDonEntity bill = HoaDonEntity.builder().soHd(101).soBan(5).trangThai("Ch\u01b0a tr\u1ea3").build();
        when(hoaDonRepository.findTopBySoBanAndTrangThaiOrderBySoHdDesc(5, "Ch\u01b0a tr\u1ea3"))
                .thenReturn(Optional.of(bill));

        BillingModule.OpenBillResult result = billingModule.getOpenBillByTable(5);

        assertTrue(result.found());
        assertEquals(101, result.soHd());
    }

    @Test
    void getBillingOverview_shouldAggregatePaidUnpaidAndUnknown() {
        when(hoaDonRepository.summarizeStatusBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"\u0110\u00e3 tr\u1ea3", 3L, new BigDecimal("900000")},
                        new Object[]{"Ch\u01b0a tr\u1ea3", 2L, new BigDecimal("400000")},
                        new Object[]{"Khac", 1L, new BigDecimal("100000")}
                ));

        BillingModule.BillingOverviewResult result = billingModule.getBillingOverview();

        assertEquals(6L, result.totalBillsToday());
        assertEquals(3L, result.paidBillsToday());
        assertEquals(2L, result.unpaidBillsToday());
        assertEquals(1L, result.unknownBillsToday());
        assertEquals(new BigDecimal("900000"), result.revenuePaidToday());
        assertEquals(new BigDecimal("400000"), result.unpaidAmountToday());
    }

    @Test
    void getBillingDailySummary_shouldFillMissingDays() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        HoaDonEntity b1 = HoaDonEntity.builder().soHd(1).soBan(1).ngayHD(today.atTime(10, 0)).trangThai("\u0110\u00e3 tr\u1ea3").triGia(new BigDecimal("100000")).build();
        HoaDonEntity b2 = HoaDonEntity.builder().soHd(2).soBan(1).ngayHD(today.atTime(11, 0)).trangThai("Ch\u01b0a tr\u1ea3").triGia(new BigDecimal("200000")).build();
        HoaDonEntity b3 = HoaDonEntity.builder().soHd(3).soBan(2).ngayHD(yesterday.atTime(19, 0)).trangThai("\u0110\u00e3 tr\u1ea3").triGia(new BigDecimal("150000")).build();

        when(hoaDonRepository.findByNgayHDBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(b1, b2, b3));

        BillingModule.BillingDailySummaryResult summary = billingModule.getBillingDailySummary(3);

        assertEquals(3, summary.items().size());
        BillingModule.BillingDailyItem todayItem = summary.items().stream().filter(x -> x.date().equals(today)).findFirst().orElseThrow();
        assertEquals(2L, todayItem.totalBills());
        assertEquals(1L, todayItem.paidBills());
        assertEquals(1L, todayItem.unpaidBills());
        assertEquals(new BigDecimal("100000"), todayItem.revenuePaid());
    }

    @Test
    void getTopTablesByRevenue_shouldReturnSortedTop() {
        when(hoaDonRepository.summarizePaidRevenueByTableBetween(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class)))
                .thenReturn(List.of(
                        new Object[]{3, 2L, new BigDecimal("500000")},
                        new Object[]{1, 3L, new BigDecimal("900000")},
                        new Object[]{2, 1L, new BigDecimal("300000")}
                ));

        List<BillingModule.TableRevenueItem> top = billingModule.getTopTablesByRevenue(7, 2);

        assertEquals(2, top.size());
        assertEquals(1, top.get(0).soBan());
        assertEquals(3, top.get(1).soBan());
    }

    @Test
    void getAveragePaidBillAmount_shouldReturnAverageAndCount() {
        when(hoaDonRepository.averagePaidBillAmountBetween(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class)))
                .thenReturn(new Object[]{new BigDecimal("250000"), 4L});

        BillingModule.AverageBillResult result = billingModule.getAveragePaidBillAmount(7);

        assertEquals(new BigDecimal("250000"), result.averagePaidBillAmount());
        assertEquals(4L, result.paidBillCount());
    }

    @Test
    void getTodayPaidBillExtremes_shouldReturnMaxAndMinPaidBillInDay() {
        HoaDonEntity max = HoaDonEntity.builder()
                .soHd(10)
                .soBan(2)
                .triGia(new BigDecimal("900000"))
                .ngayHD(LocalDate.now().atTime(12, 0))
                .build();
        HoaDonEntity min = HoaDonEntity.builder()
                .soHd(7)
                .soBan(1)
                .triGia(new BigDecimal("120000"))
                .ngayHD(LocalDate.now().atTime(10, 0))
                .build();

        when(hoaDonRepository.findPaidBillsBetweenOrderByTriGiaDesc(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(List.of(max));
        when(hoaDonRepository.findPaidBillsBetweenOrderByTriGiaAsc(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(List.of(min));

        BillingModule.TodayPaidBillExtremesResult result = billingModule.getTodayPaidBillExtremes();

        assertEquals(true, result.found());
        assertEquals(10, result.maxPaidBillToday().soHd());
        assertEquals(7, result.minPaidBillToday().soHd());
    }

    @Test
    void getTodayPaidBillExtremes_shouldReturnNotFoundWhenNoPaidBillToday() {
        when(hoaDonRepository.findPaidBillsBetweenOrderByTriGiaDesc(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(List.of());
        when(hoaDonRepository.findPaidBillsBetweenOrderByTriGiaAsc(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(List.of());

        BillingModule.TodayPaidBillExtremesResult result = billingModule.getTodayPaidBillExtremes();

        assertEquals(false, result.found());
        assertEquals("Khong co hoa don da tra trong ngay.", result.message());
    }

    @Test
    void getTodayBillCount_shouldReturnAllStatusesCountInDay() {
        when(hoaDonRepository.countByNgayHDBetweenExclusive(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(14L);

        BillingModule.TodayBillCountResult result = billingModule.getTodayBillCount();

        assertEquals(LocalDate.now(), result.date());
        assertEquals(14L, result.totalBills());
    }

    @Test
    void getBillDetail_shouldReturnHeaderAndItemsWithEstimatedLineTotal() {
        HoaDonEntity bill = HoaDonEntity.builder()
                .soHd(101)
                .soBan(5)
                .maNV("NV01")
                .ngayHD(LocalDate.now().atTime(9, 0))
                .trangThai("Da tra")
                .triGia(new BigDecimal("230000"))
                .build();
        when(hoaDonRepository.findById(101)).thenReturn(Optional.of(bill));
        when(cthdRepository.findBySoHd(101)).thenReturn(List.of(
                CthdEntity.builder().id(new CthdId(101, "M1")).soLuong(2).build(),
                CthdEntity.builder().id(new CthdId(101, "M2")).soLuong(1).build()
        ));
        when(menuRepository.findByMaMonIn(any())).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho").gia(new BigDecimal("100000")).build(),
                MenuEntity.builder().maMon("M2").tenMon("Tra da").gia(new BigDecimal("30000")).build()
        ));

        BillingModule.BillDetailResult result = billingModule.getBillDetail(101);

        assertEquals(true, result.found());
        assertEquals(101, result.billHeader().soHd());
        assertEquals(2, result.items().size());
        assertEquals(new BigDecimal("200000"), result.items().get(0).lineTotal());
    }

    @Test
    void getBillDetail_shouldReturnNotFoundWhenUnknownBill() {
        when(hoaDonRepository.findById(999)).thenReturn(Optional.empty());

        BillingModule.BillDetailResult result = billingModule.getBillDetail(999);

        assertEquals(false, result.found());
        assertEquals(0, result.items().size());
    }

    @Test
    void listTodayBills_shouldMapPaidStatusAndClampLimit() {
        HoaDonEntity paid = HoaDonEntity.builder()
                .soHd(1)
                .soBan(1)
                .maNV("NV01")
                .ngayHD(LocalDate.now().atTime(10, 0))
                .trangThai("Da tra")
                .triGia(new BigDecimal("100000"))
                .build();
        when(hoaDonRepository.findByNgayHDBetweenAndOptionalStatus(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(BillingModule.BILL_PAID),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(List.of(paid));
        when(hoaDonRepository.countByNgayHDBetweenAndOptionalStatus(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(BillingModule.BILL_PAID)))
                .thenReturn(1L);

        BillingModule.TodayBillsListResult result = billingModule.listTodayBills("paid", 99);

        assertEquals("PAID", result.statusFilter());
        assertEquals(50, result.limit());
        assertEquals(1L, result.total());
        assertEquals(1, result.items().size());
    }

    @Test
    void listTodayBills_shouldDefaultAllWhenStatusNull() {
        when(hoaDonRepository.findByNgayHDBetweenAndOptionalStatus(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                isNull(),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(List.of());
        when(hoaDonRepository.countByNgayHDBetweenAndOptionalStatus(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                isNull()))
                .thenReturn(0L);

        BillingModule.TodayBillsListResult result = billingModule.listTodayBills(null, null);

        assertEquals("ALL", result.statusFilter());
        assertEquals(20, result.limit());
        verify(hoaDonRepository).findByNgayHDBetweenAndOptionalStatus(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                isNull(),
                any(org.springframework.data.domain.Pageable.class));
    }
}
