package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.MenuEntity;
import com.restaurant.chatbot.repository.CthdRepository;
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
class MenuModuleTest {

    @Mock
    private MenuRepository menuRepository;

    @Mock
    private CthdRepository cthdRepository;

    @InjectMocks
    private MenuModule menuModule;

    @Test
    void findMenuItems_shouldFilterByKeywordRangeAndLimit() {
        when(menuRepository.search("pho", new BigDecimal("30000"), new BigDecimal("70000")))
                .thenReturn(List.of(
                        MenuEntity.builder().maMon("M1").tenMon("Pho bo").gia(new BigDecimal("50000")).thoiGianLam(10).build(),
                        MenuEntity.builder().maMon("M2").tenMon("Pho ga").gia(new BigDecimal("45000")).thoiGianLam(8).build()
                ));

        List<MenuModule.MenuItemResult> result = menuModule.findMenuItems("pho", new BigDecimal("30000"), new BigDecimal("70000"), 1);

        assertEquals(1, result.size());
        assertEquals("M1", result.get(0).maMon());
        assertEquals(10, result.get(0).thoiGianLam());
    }

    @Test
    void getMenuItemDetail_shouldResolveByCode() {
        when(menuRepository.findByMaMonIgnoreCase("M1"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M1").tenMon("Pho").gia(new BigDecimal("50000")).thoiGianLam(10).build()));

        MenuModule.MenuItemDetailResult result = menuModule.getMenuItemDetail("M1");

        assertTrue(result.found());
        assertFalse(result.ambiguous());
        assertEquals("M1", result.item().maMon());
    }

    @Test
    void getMenuItemDetail_shouldReturnAmbiguousForDuplicateNames() {
        when(menuRepository.findByMaMonIgnoreCase("pho")).thenReturn(Optional.empty());
        when(menuRepository.findByTenMonContainingIgnoreCase("pho")).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho bo").build(),
                MenuEntity.builder().maMon("M2").tenMon("Pho ga").build()
        ));

        MenuModule.MenuItemDetailResult result = menuModule.getMenuItemDetail("pho");

        assertFalse(result.found());
        assertTrue(result.ambiguous());
        assertEquals(2, result.candidates().size());
    }

    @Test
    void listMenuItemsByPriceRange_shouldReturnInvalidRangeWhenMinGreaterThanMax() {
        MenuModule.MenuPriceRangeListResult result = menuModule.listMenuItemsByPriceRange(
                new BigDecimal("70000"),
                new BigDecimal("30000"),
                null);

        assertFalse(result.found());
        assertEquals(0L, result.total());
        assertEquals(20, result.limit());
    }

    @Test
    void listMenuItemsByPriceRange_shouldUseDefaultLimit20AndFilterRange() {
        when(menuRepository.search(null, new BigDecimal("30000"), new BigDecimal("50000"))).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("A").gia(new BigDecimal("40000")).thoiGianLam(5).build(),
                MenuEntity.builder().maMon("M2").tenMon("B").gia(new BigDecimal("45000")).thoiGianLam(7).build()
        ));

        MenuModule.MenuPriceRangeListResult result = menuModule.listMenuItemsByPriceRange(
                new BigDecimal("30000"),
                new BigDecimal("50000"),
                null);

        assertTrue(result.found());
        assertEquals(20, result.limit());
        assertEquals(2L, result.total());
    }

    @Test
    void getMenuOverview_shouldReturnPriceAndMissingPrepStats() {
        when(menuRepository.count()).thenReturn(10L);
        when(menuRepository.countByThoiGianLamIsNull()).thenReturn(2L);
        when(menuRepository.summarizePriceStats()).thenReturn(new Object[]{new BigDecimal("55000"), new BigDecimal("30000"), new BigDecimal("120000")});

        MenuModule.MenuOverviewResult result = menuModule.getMenuOverview();

        assertEquals(10L, result.totalItems());
        assertEquals(new BigDecimal("55000.00"), result.avgPrice());
        assertEquals(new BigDecimal("30000"), result.minPrice());
        assertEquals(new BigDecimal("120000"), result.maxPrice());
        assertEquals(2L, result.missingPrepTimeCount());
    }

    @Test
    void getMenuTotalItems_shouldDelegateCount() {
        when(menuRepository.count()).thenReturn(12L);

        long result = menuModule.getMenuTotalItems();

        assertEquals(12L, result);
    }

    @Test
    void getMenuPriceExtremes_shouldFilterNullSortAndClampLimit() {
        when(menuRepository.findAll()).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho").gia(new BigDecimal("50000")).build(),
                MenuEntity.builder().maMon("M2").tenMon("Com").gia(new BigDecimal("75000")).build(),
                MenuEntity.builder().maMon("M3").tenMon("Bun").gia(new BigDecimal("75000")).build(),
                MenuEntity.builder().maMon("M4").tenMon("Tra da").gia(new BigDecimal("5000")).build(),
                MenuEntity.builder().maMon("M5").tenMon("Khong gia").gia(null).build()
        ));

        MenuModule.MenuPriceExtremesResult result = menuModule.getMenuPriceExtremes(99);

        assertEquals(20, result.limit());
        assertEquals(4, result.highestPricedItems().size());
        assertEquals("M3", result.highestPricedItems().get(0).maMon());
        assertEquals("M2", result.highestPricedItems().get(1).maMon());
        assertEquals("M4", result.lowestPricedItems().get(0).maMon());
        assertEquals("M1", result.lowestPricedItems().get(1).maMon());
    }

    @Test
    void getMenuPriceBands_shouldGroupStableBands() {
        when(menuRepository.findAll()).thenReturn(List.of(
                MenuEntity.builder().gia(new BigDecimal("40000")).build(),
                MenuEntity.builder().gia(new BigDecimal("50000")).build(),
                MenuEntity.builder().gia(new BigDecimal("75000")).build(),
                MenuEntity.builder().gia(new BigDecimal("180000")).build(),
                MenuEntity.builder().gia(new BigDecimal("250000")).build()
        ));

        List<MenuModule.MenuPriceBandItem> result = menuModule.getMenuPriceBands();

        assertEquals(4, result.size());
        assertEquals(2L, result.get(0).itemCount());
        assertEquals(1L, result.get(1).itemCount());
        assertEquals(1L, result.get(2).itemCount());
        assertEquals(1L, result.get(3).itemCount());
    }

    @Test
    void getTopSellingMenuItems_shouldReturnSortedByOrdersDesc() {
        when(cthdRepository.summarizeTopSellingMenuItemsBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"M2", 2L, new BigDecimal("4"), new BigDecimal("120000")},
                        new Object[]{"M1", 5L, new BigDecimal("8"), new BigDecimal("400000")},
                        new Object[]{"M3", 3L, new BigDecimal("5"), new BigDecimal("200000")}
                ));
        when(menuRepository.findByMaMonIn(any(List.class))).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho").build(),
                MenuEntity.builder().maMon("M2").tenMon("Com").build(),
                MenuEntity.builder().maMon("M3").tenMon("Bun").build()
        ));

        List<MenuModule.TopMenuItemStat> result = menuModule.getTopSellingMenuItems(7, 2);

        assertEquals(2, result.size());
        assertEquals("M1", result.get(0).maMon());
        assertEquals("M3", result.get(1).maMon());
    }

    @Test
    void getLeastSellingMenuItems_shouldIncludeZeroSalesAndSortAscending() {
        when(menuRepository.findAll()).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho").build(),
                MenuEntity.builder().maMon("M2").tenMon("Com").build(),
                MenuEntity.builder().maMon("M3").tenMon("Bun").build()
        ));
        when(cthdRepository.summarizeMenuSalesBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{"M1", 5L, new BigDecimal("10"), new BigDecimal("500000")},
                        new Object[]{"M2", 1L, new BigDecimal("2"), new BigDecimal("90000")}
                ));

        List<MenuModule.LeastSellingMenuItemStat> result = menuModule.getLeastSellingMenuItems(7, 3);

        assertEquals(3, result.size());
        assertEquals("M3", result.get(0).maMon());
        assertEquals("M2", result.get(1).maMon());
        assertEquals("M1", result.get(2).maMon());
    }

    @Test
    void getMenuSalesTrend_shouldResolveByCodeAndFillMissingDays() {
        LocalDate today = LocalDate.now();
        when(menuRepository.findByMaMonIgnoreCase("M1"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M1").tenMon("Pho").build()));
        when(cthdRepository.summarizeMenuDailySalesByMaMonBetween(any(LocalDateTime.class), any(LocalDateTime.class), any(String.class)))
                .thenReturn(List.<Object[]>of(new Object[]{Date.valueOf(today), 2L, new BigDecimal("4"), new BigDecimal("200000")}));

        MenuModule.MenuSalesTrendResult result = menuModule.getMenuSalesTrend("M1", 2);

        assertEquals(true, result.found());
        assertEquals(false, result.ambiguous());
        assertEquals(2, result.items().size());
    }

    @Test
    void getMenuSalesTrend_shouldReturnAmbiguousWhenNameMatchesMany() {
        when(menuRepository.findByMaMonIgnoreCase("pho")).thenReturn(Optional.empty());
        when(menuRepository.findByTenMonContainingIgnoreCase("pho")).thenReturn(List.of(
                MenuEntity.builder().maMon("M1").tenMon("Pho bo").build(),
                MenuEntity.builder().maMon("M2").tenMon("Pho ga").build()
        ));

        MenuModule.MenuSalesTrendResult result = menuModule.getMenuSalesTrend("pho", 7);

        assertEquals(false, result.found());
        assertEquals(true, result.ambiguous());
        assertEquals(2, result.candidates().size());
    }

    @Test
    void compareMenuSales_shouldCompareTwoResolvedMenus() {
        when(menuRepository.findByMaMonIgnoreCase("M1"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M1").tenMon("Pho").build()));
        when(menuRepository.findByMaMonIgnoreCase("M2"))
                .thenReturn(Optional.of(MenuEntity.builder().maMon("M2").tenMon("Com").build()));
        when(cthdRepository.summarizeMenuSalesByMaMonBetween(any(LocalDateTime.class), any(LocalDateTime.class), org.mockito.ArgumentMatchers.eq("M1")))
                .thenReturn(new Object[]{5L, new BigDecimal("10"), new BigDecimal("500000")});
        when(cthdRepository.summarizeMenuSalesByMaMonBetween(any(LocalDateTime.class), any(LocalDateTime.class), org.mockito.ArgumentMatchers.eq("M2")))
                .thenReturn(new Object[]{2L, new BigDecimal("3"), new BigDecimal("150000")});

        MenuModule.MenuSalesComparisonResult result = menuModule.compareMenuSales("M1", "M2", 7);

        assertEquals(true, result.found());
        assertEquals(3L, result.orderGap());
        assertEquals(new BigDecimal("7"), result.quantityGap());
        assertEquals(new BigDecimal("350000"), result.revenueGap());
    }

    @Test
    void getMenuDailySalesSummary_shouldFillMissingDays() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        when(cthdRepository.summarizeMenuDailySalesBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(
                        new Object[]{Date.valueOf(yesterday), 2L, new BigDecimal("5"), new BigDecimal("220000")},
                        new Object[]{Date.valueOf(today), 1L, new BigDecimal("2"), new BigDecimal("100000")}
                ));

        MenuModule.MenuDailySalesSummaryResult result = menuModule.getMenuDailySalesSummary(3);

        assertEquals(3, result.items().size());
        MenuModule.MenuDailySalesItem todayItem = result.items().stream().filter(x -> x.date().equals(today)).findFirst().orElseThrow();
        assertEquals(1L, todayItem.totalOrders());
        assertEquals(new BigDecimal("2"), todayItem.totalQuantity());
        assertEquals(new BigDecimal("100000"), todayItem.estimatedRevenue());
    }

    @Test
    void getMenuPrepTimeOverview_shouldReturnAvgMinMaxAndMissing() {
        when(menuRepository.summarizePrepTimeStats()).thenReturn(new Object[]{12.5D, 8, 20, 5L});
        when(menuRepository.countByThoiGianLamIsNull()).thenReturn(3L);

        MenuModule.MenuPrepTimeOverviewResult result = menuModule.getMenuPrepTimeOverview();

        assertEquals(new BigDecimal("12.50"), result.avgMinutes());
        assertEquals(8, result.minMinutes());
        assertEquals(20, result.maxMinutes());
        assertEquals(5L, result.availableCount());
        assertEquals(3L, result.missingCount());
    }
}
