package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.CheBienEntity;
import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.CheBienRepository;
import com.restaurant.chatbot.repository.CthdRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KitchenModuleTest {

    @Mock
    private CheBienRepository cheBienRepository;

    @Mock
    private MenuRepository menuRepository;

    @Mock
    private CthdRepository cthdRepository;

    @InjectMocks
    private KitchenModule kitchenModule;

    @Test
    void getKitchenOverview_shouldUseStrictStatuses() {
        when(cheBienRepository.summarizeStatusBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"\u0110ang ch\u1ebf bi\u1ebfn", 3L},
                        new Object[]{"XONG", 2L},
                        new Object[]{"Khac", 1L}
                ));

        KitchenModule.KitchenOverviewResult result = kitchenModule.getKitchenOverview();

        assertEquals(6L, result.total());
        assertEquals(3L, result.inProgress());
        assertEquals(2L, result.done());
        assertEquals(1L, result.unknown());
    }

    @Test
    void getKitchenQueueByTable_shouldReturnOnlyInProgressForGivenTable() {
        LocalDateTime now = LocalDateTime.now();
        when(cheBienRepository.findAll()).thenReturn(List.of(
                CheBienEntity.builder().maDatDon(1L).soBan(2).maMon("M1").soLuong(1).ngayCB(now.minusMinutes(10)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build(),
                CheBienEntity.builder().maDatDon(2L).soBan(2).maMon("M2").soLuong(1).ngayCB(now.minusMinutes(8)).trangThai("XONG").build(),
                CheBienEntity.builder().maDatDon(3L).soBan(3).maMon("M3").soLuong(1).ngayCB(now.minusMinutes(5)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build()
        ));
        when(menuRepository.findByMaMonIn(any(List.class))).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho").build(),
                MenuEntity.builder().maMon("M3").tenMon("Com").build()
        ));

        KitchenModule.KitchenQueueByTableResult result = kitchenModule.getKitchenQueueByTable(2);

        assertEquals(2, result.soBan());
        assertEquals(1L, result.count());
        assertEquals("M1", result.items().get(0).maMon());
    }

    @Test
    void getKitchenDailySummary_shouldFillMissingDays() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        CheBienEntity c1 = CheBienEntity.builder().maDatDon(1L).maMon("M1").soBan(1).soLuong(1)
                .ngayCB(today.atTime(10, 0)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build();
        CheBienEntity c2 = CheBienEntity.builder().maDatDon(2L).maMon("M2").soBan(1).soLuong(1)
                .ngayCB(today.atTime(11, 0)).trangThai("XONG").build();
        CheBienEntity c3 = CheBienEntity.builder().maDatDon(3L).maMon("M1").soBan(2).soLuong(1)
                .ngayCB(yesterday.atTime(19, 0)).trangThai("Khac").build();

        when(cheBienRepository.findByNgayCBBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(c1, c2, c3));

        KitchenModule.KitchenDailySummaryResult summary = kitchenModule.getKitchenDailySummary(3);

        assertEquals(3, summary.items().size());
        KitchenModule.KitchenDailyItem todayItem = summary.items().stream().filter(x -> x.date().equals(today)).findFirst().orElseThrow();
        assertEquals(2L, todayItem.total());
        assertEquals(1L, todayItem.inProgress());
        assertEquals(1L, todayItem.done());

        KitchenModule.KitchenDailyItem yesterdayItem = summary.items().stream().filter(x -> x.date().equals(yesterday)).findFirst().orElseThrow();
        assertEquals(1L, yesterdayItem.total());
        assertEquals(1L, yesterdayItem.unknown());

        KitchenModule.KitchenDailyItem twoDaysAgoItem = summary.items().stream().filter(x -> x.date().equals(today.minusDays(2))).findFirst().orElseThrow();
        assertEquals(0L, twoDaysAgoItem.total());
    }

    @Test
    void getTopKitchenItems_shouldSortByTotalOrdersDesc() {
        when(cheBienRepository.summarizeByMaMonBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"M1", 5L, new BigDecimal("5")},
                        new Object[]{"M2", 2L, new BigDecimal("2")},
                        new Object[]{"M3", 3L, BigDecimal.ZERO}
                ));
        when(menuRepository.findByMaMonIn(any(List.class)))
                .thenReturn(List.of(
                        MenuEntity.builder().maMon("M1").tenMon("Pho").build(),
                        MenuEntity.builder().maMon("M2").tenMon("Com").build(),
                        MenuEntity.builder().maMon("M3").tenMon("Bun").build()
                ));
        when(cthdRepository.averageQuantityByMaMon(any(List.class)))
                .thenReturn(List.<Object[]>of(new Object[]{"M3", 2D}));

        List<KitchenModule.KitchenItemStat> result = kitchenModule.getTopKitchenItems(7, 3);

        assertEquals(3, result.size());
        assertEquals("M1", result.get(0).maMon());
        assertEquals("M3", result.get(1).maMon());
        assertEquals(new BigDecimal("6.00"), result.get(1).totalQuantity());
    }

    @Test
    void getKitchenTableLoad_shouldRankByTotalOrders() {
        LocalDateTime now = LocalDateTime.now();
        when(cheBienRepository.findByNgayCBBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        CheBienEntity.builder().soBan(1).ngayCB(now.minusHours(1)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build(),
                        CheBienEntity.builder().soBan(1).ngayCB(now.minusHours(2)).trangThai("XONG").build(),
                        CheBienEntity.builder().soBan(2).ngayCB(now.minusHours(1)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build()
                ));

        List<KitchenModule.KitchenTableLoadItem> result = kitchenModule.getKitchenTableLoad(7, 2);

        assertEquals(2, result.size());
        assertEquals(1, result.get(0).soBan());
        assertEquals(2L, result.get(0).totalOrders());
        assertEquals(1L, result.get(0).inProgressOrders());
    }

    @Test
    void getKitchenAveragePrepTime_shouldReturnAverageAndSampleSize() {
        LocalDateTime now = LocalDateTime.now();
        when(cheBienRepository.findByNgayCBBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        CheBienEntity.builder().ngayCB(now.minusMinutes(10)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build(),
                        CheBienEntity.builder().ngayCB(now.minusMinutes(20)).trangThai("\u0110ang ch\u1ebf bi\u1ebfn").build(),
                        CheBienEntity.builder().ngayCB(now.minusMinutes(30)).trangThai("XONG").build()
                ));

        KitchenModule.KitchenAveragePrepResult result = kitchenModule.getKitchenAveragePrepTime(7);

        assertEquals(2L, result.sampleSize());
        assertTrue(result.averageMinutes().compareTo(new BigDecimal("15")) >= 0);
        assertTrue(result.averageMinutes().compareTo(new BigDecimal("16")) < 0);
    }
}
