package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.ChiTietMonEntity;
import com.restaurant.chatbot.model.ChiTietMonId;
import com.restaurant.chatbot.model.KhoEntity;
import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.ChiTietMonRepository;
import com.restaurant.chatbot.repository.CthdRepository;
import com.restaurant.chatbot.repository.KhoRepository;
import com.restaurant.chatbot.repository.MenuRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryModuleTest {

    @Mock
    private KhoRepository khoRepository;

    @Mock
    private CthdRepository cthdRepository;

    @Mock
    private MenuRepository menuRepository;

    @Mock
    private ChiTietMonRepository chiTietMonRepository;

    @InjectMocks
    private InventoryModule inventoryModule;

    @Test
    void getInventoryStatus_shouldReturnFoundAndEstimatedValue() {
        KhoEntity item = KhoEntity.builder()
                .tenSanPham("Thit bo")
                .tonDu(4D)
                .donVi("kg")
                .donGia(new BigDecimal("100000"))
                .build();
        when(khoRepository.findByTenSanPhamIgnoreCase("Thit bo")).thenReturn(Optional.of(item));

        InventoryModule.InventoryStatusResult result = inventoryModule.getInventoryStatus("Thit bo");

        assertTrue(result.found());
        assertEquals(new BigDecimal("400000.00"), result.estimatedValue());
    }

    @Test
    void listInventoryItems_shouldSupportKeywordLowStockAndClampLimit() {
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("Thit bo").tonDu(3D).donVi("kg").donGia(new BigDecimal("100000")).build(),
                KhoEntity.builder().tenSanPham("Thit heo").tonDu(20D).donVi("kg").donGia(new BigDecimal("80000")).build(),
                KhoEntity.builder().tenSanPham("Rau").tonDu(2D).donVi("kg").donGia(new BigDecimal("20000")).build()
        ));

        InventoryModule.InventoryItemsListResult result = inventoryModule.listInventoryItems("thit", true, 99);

        assertEquals(50, result.limit());
        assertEquals(1L, result.total());
        assertEquals("Thit bo", result.items().get(0).tenSanPham());
    }

    @Test
    void getInventoryItemDetail_shouldResolveAndReturnDetail() {
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("Duong").tonDu(6D).donVi("kg").donGia(new BigDecimal("15000")).build()
        ));
        when(khoRepository.findByTenSanPhamIgnoreCase("Duong")).thenReturn(Optional.of(
                KhoEntity.builder().tenSanPham("Duong").tonDu(6D).donVi("kg").donGia(new BigDecimal("15000")).build()
        ));

        InventoryModule.InventoryItemDetailResult result = inventoryModule.getInventoryItemDetail("duong");

        assertTrue(result.found());
        assertFalse(result.ambiguous());
        assertEquals("Duong", result.item().tenSanPham());
    }

    @Test
    void getLowStockItems_shouldUseGlobalThresholdBelow10() {
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("A").tonDu(9D).donVi("kg").build(),
                KhoEntity.builder().tenSanPham("B").tonDu(10D).donVi("chai").build(),
                KhoEntity.builder().tenSanPham("C").tonDu(2D).donVi("goi").build()
        ));

        List<InventoryModule.InventoryAlertItem> result = inventoryModule.getLowStockItems();

        assertEquals(2, result.size());
        assertEquals("A", result.get(0).tenSanPham());
        assertEquals("C", result.get(1).tenSanPham());
    }

    @Test
    void getInventoryOverview_shouldCalculateBucketsAndValue() {
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("A").tonDu(8D).build(),
                KhoEntity.builder().tenSanPham("B").tonDu(4D).build(),
                KhoEntity.builder().tenSanPham("C").tonDu(0D).build(),
                KhoEntity.builder().tenSanPham("D").tonDu(12D).build()
        ));
        when(khoRepository.sumEstimatedStockValue()).thenReturn(new BigDecimal("1200000"));

        InventoryModule.InventoryOverviewResult result = inventoryModule.getInventoryOverview();

        assertEquals(4L, result.totalItems());
        assertEquals(1L, result.lowStockItems());
        assertEquals(1L, result.criticalItems());
        assertEquals(1L, result.outOfStockItems());
        assertEquals(new BigDecimal("1200000"), result.totalEstimatedValue());
    }

    @Test
    void getInventoryDailyDemandSummary_shouldFillMissingDays() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        when(cthdRepository.summarizeDailyDemandBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{Date.valueOf(yesterday), 2L, new BigDecimal("5")},
                        new Object[]{Date.valueOf(today), 3L, new BigDecimal("9")}
                ));

        InventoryModule.InventoryDailyDemandSummaryResult result = inventoryModule.getInventoryDailyDemandSummary(3);

        assertEquals(3, result.items().size());
        InventoryModule.InventoryDailyDemandItem todayItem = result.items().stream()
                .filter(x -> x.date().equals(today)).findFirst().orElseThrow();
        assertEquals(3L, todayItem.totalOrders());
        assertEquals(new BigDecimal("9"), todayItem.totalQuantity());

        InventoryModule.InventoryDailyDemandItem twoDaysAgoItem = result.items().stream()
                .filter(x -> x.date().equals(today.minusDays(2))).findFirst().orElseThrow();
        assertEquals(0L, twoDaysAgoItem.totalOrders());
    }

    @Test
    void getTopDemandItems_shouldSortByTotalOrdersDesc() {
        when(cthdRepository.summarizeTopDemandItemsBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"M1", 5L, new BigDecimal("10")},
                        new Object[]{"M2", 2L, new BigDecimal("4")},
                        new Object[]{"M3", 3L, new BigDecimal("7")}
                ));
        when(menuRepository.findByMaMonIn(any(List.class))).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho").build(),
                MenuEntity.builder().maMon("M2").tenMon("Com").build(),
                MenuEntity.builder().maMon("M3").tenMon("Bun").build()
        ));

        List<InventoryModule.DemandItemStat> result = inventoryModule.getTopDemandItems(7, 3);

        assertEquals(3, result.size());
        assertEquals("M1", result.get(0).maMon());
        assertEquals("M3", result.get(1).maMon());
        assertEquals("M2", result.get(2).maMon());
    }

    @Test
    void getMenuIngredients_shouldResolveByCodeAndFlagShortage() {
        when(menuRepository.findByMaMonIgnoreCase("M1"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M1").tenMon("Pho bo").build()));
        when(chiTietMonRepository.findByIdMaMon("M1")).thenReturn(List.of(
                ChiTietMonEntity.builder().id(new ChiTietMonId("M1", "Thit bo")).soLuong(1.0).build(),
                ChiTietMonEntity.builder().id(new ChiTietMonId("M1", "Banh pho")).soLuong(0.3).build()
        ));
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("Thit bo").tonDu(0.5).donVi("kg").build(),
                KhoEntity.builder().tenSanPham("Banh pho").tonDu(10D).donVi("kg").build()
        ));

        InventoryModule.MenuIngredientsResult result = inventoryModule.getMenuIngredients("M1");

        assertEquals(true, result.found());
        assertEquals(2, result.items().size());
        assertEquals(true, result.items().stream().anyMatch(InventoryModule.MenuIngredientItem::shortage));
    }

    @Test
    void compareMenuIngredients_shouldReturnCommonOnlyAAndWarnings() {
        when(menuRepository.findByMaMonIgnoreCase("M1"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M1").tenMon("Pho bo").build()));
        when(menuRepository.findByMaMonIgnoreCase("M2"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M2").tenMon("Pho ga").build()));
        when(chiTietMonRepository.findByIdMaMon("M1")).thenReturn(List.of(
                ChiTietMonEntity.builder().id(new ChiTietMonId("M1", "Thit bo")).soLuong(1.0).build(),
                ChiTietMonEntity.builder().id(new ChiTietMonId("M1", "Banh pho")).soLuong(0.3).build()
        ));
        when(chiTietMonRepository.findByIdMaMon("M2")).thenReturn(List.of(
                ChiTietMonEntity.builder().id(new ChiTietMonId("M2", "Thit bo")).soLuong(0.4).build(),
                ChiTietMonEntity.builder().id(new ChiTietMonId("M2", "Hanh la")).soLuong(0.1).build()
        ));
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("Thit bo").tonDu(0.2).donVi("kg").build(),
                KhoEntity.builder().tenSanPham("Banh pho").tonDu(10D).donVi("kg").build(),
                KhoEntity.builder().tenSanPham("Hanh la").tonDu(1D).donVi("kg").build()
        ));

        InventoryModule.MenuIngredientsComparisonResult result = inventoryModule.compareMenuIngredients("M1", "M2");

        assertEquals(true, result.found());
        assertEquals(1, result.commonIngredients().size());
        assertEquals(1, result.onlyInMenuA().size());
        assertEquals(1, result.onlyInMenuB().size());
        assertEquals(1, result.shortageWarnings().size());
    }

    @Test
    void getIngredientDemandTrend_shouldReturnAmbiguousWhenManyIngredientCandidates() {
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("Bot mi").donVi("kg").build(),
                KhoEntity.builder().tenSanPham("Bot nang").donVi("kg").build()
        ));

        InventoryModule.IngredientDemandTrendResult result = inventoryModule.getIngredientDemandTrend("bot", 7);

        assertEquals(false, result.found());
        assertEquals(true, result.ambiguous());
        assertEquals(2, result.candidates().size());
    }

    @Test
    void getIngredientDemandTrend_shouldFillMissingDaysWhenResolved() {
        LocalDate today = LocalDate.now();
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("Thit bo").donVi("kg").build()
        ));
        when(chiTietMonRepository.summarizeIngredientDailyDemandBetween(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class)))
                .thenReturn(List.<Object[]>of(new Object[]{Date.valueOf(today), 2L, new BigDecimal("3.5")}));

        InventoryModule.IngredientDemandTrendResult result = inventoryModule.getIngredientDemandTrend("Thit bo", 3);

        assertEquals(true, result.found());
        assertEquals(3, result.items().size());
        assertEquals(new BigDecimal("3.5"), result.items().stream()
                .filter(x -> x.date().equals(today)).findFirst().orElseThrow().estimatedUsage());
    }

    @Test
    void getIngredientStockRiskReport_shouldSortBySeverityThenDemand() {
        when(chiTietMonRepository.summarizeIngredientDemandBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"A", 4L, new BigDecimal("20")},
                        new Object[]{"B", 3L, new BigDecimal("5")}
                ));
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("A").tonDu(0D).donVi("kg").build(),
                KhoEntity.builder().tenSanPham("B").tonDu(20D).donVi("kg").build()
        ));

        InventoryModule.IngredientStockRiskReportResult result = inventoryModule.getIngredientStockRiskReport(7, 5);

        assertEquals(2, result.items().size());
        assertEquals("A", result.items().get(0).tenNguyenLieu());
        assertEquals(InventoryModule.StockRiskLevel.OUT_OF_STOCK, result.items().get(0).riskLevel());
    }

    @Test
    void getInventoryAlertOverview_shouldClassifyWarningCriticalOutOfStock() {
        when(khoRepository.findByXoaFalseOrXoaIsNull()).thenReturn(List.of(
                KhoEntity.builder().tenSanPham("A").tonDu(9D).donVi("kg").build(),
                KhoEntity.builder().tenSanPham("B").tonDu(5D).donVi("chai").build(),
                KhoEntity.builder().tenSanPham("C").tonDu(0D).donVi("goi").build(),
                KhoEntity.builder().tenSanPham("D").tonDu(14D).donVi("goi").build()
        ));

        InventoryModule.InventoryAlertOverviewResult result = inventoryModule.getInventoryAlertOverview();

        assertEquals(1L, result.warningCount());
        assertEquals(1L, result.criticalCount());
        assertEquals(1L, result.outOfStockCount());
        assertEquals(3, result.items().size());
    }
}
