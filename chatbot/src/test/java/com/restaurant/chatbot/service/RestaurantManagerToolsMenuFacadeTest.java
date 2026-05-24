package com.restaurant.chatbot.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantManagerToolsMenuFacadeTest {

    @Mock
    private TablesModule tablesModule;

    @Mock
    private BillingModule billingModule;

    @Mock
    private KitchenModule kitchenModule;

    @Mock
    private MenuModule menuModule;

    @Mock
    private InventoryModule inventoryModule;

    @Mock
    private StaffModule staffModule;

    @InjectMocks
    private RestaurantManagerTools tools;

    @Test
    void findMenuItems_shouldDelegateAndKeepCompatibility() {
        List<MenuModule.MenuItemResult> expected = List.of(
                new MenuModule.MenuItemResult("M1", "Pho", new BigDecimal("50000"), 10)
        );
        when(menuModule.findMenuItems("pho", null, null, 10)).thenReturn(expected);

        List<MenuModule.MenuItemResult> result = tools.findMenuItems("pho");

        assertEquals(expected, result);
        verify(menuModule).findMenuItems("pho", null, null, 10);
    }

    @Test
    void newMenuTools_shouldReturnStructuredObjects() {
        MenuModule.MenuOverviewResult overview = new MenuModule.MenuOverviewResult(
                20, new BigDecimal("65000.00"), new BigDecimal("30000"), new BigDecimal("150000"), 2);
        MenuModule.MenuPriceExtremesResult extremes = new MenuModule.MenuPriceExtremesResult(
                5,
                List.of(new MenuModule.PriceRankedMenuItem("M9", "Tom hum", new BigDecimal("450000"))),
                List.of(new MenuModule.PriceRankedMenuItem("M8", "Tra da", new BigDecimal("5000")))
        );
        List<MenuModule.MenuPriceBandItem> bands = List.of(
                new MenuModule.MenuPriceBandItem("LOW", BigDecimal.ZERO, new BigDecimal("50000"), 5)
        );
        List<MenuModule.TopMenuItemStat> top = List.of(
                new MenuModule.TopMenuItemStat("M1", "Pho", 10, new BigDecimal("15"), new BigDecimal("750000"))
        );
        MenuModule.MenuDailySalesSummaryResult daily = new MenuModule.MenuDailySalesSummaryResult(
                LocalDate.now().minusDays(2), LocalDate.now(), List.of());
        MenuModule.MenuPrepTimeOverviewResult prep = new MenuModule.MenuPrepTimeOverviewResult(
                new BigDecimal("12.50"), 8, 20, 12, 2);
        List<MenuModule.LeastSellingMenuItemStat> least = List.of(
                new MenuModule.LeastSellingMenuItemStat("M9", "Tra da", 0, BigDecimal.ZERO, BigDecimal.ZERO)
        );
        MenuModule.MenuItemDetailResult detail = new MenuModule.MenuItemDetailResult(
                true,
                false,
                "OK",
                new MenuModule.MenuItemResult("M1", "Pho", new BigDecimal("50000"), 10),
                List.of());
        MenuModule.MenuPriceRangeListResult range = new MenuModule.MenuPriceRangeListResult(
                true,
                "OK",
                new BigDecimal("30000"),
                new BigDecimal("70000"),
                20,
                1L,
                List.of(new MenuModule.MenuItemResult("M1", "Pho", new BigDecimal("50000"), 10)));
        MenuModule.MenuSalesTrendResult trend = new MenuModule.MenuSalesTrendResult(
                true, false, "OK",
                new MenuModule.MenuLookupCandidate("M1", "Pho"),
                List.of(),
                LocalDate.now().minusDays(6),
                LocalDate.now(),
                List.of());
        MenuModule.MenuSalesComparisonResult compare = new MenuModule.MenuSalesComparisonResult(
                true, false, "OK",
                new MenuModule.MenuLookupCandidate("M1", "Pho"),
                new MenuModule.MenuLookupCandidate("M2", "Com"),
                List.of(),
                List.of(),
                7,
                new MenuModule.MenuSalesSummary("M1", "Pho", 5L, new BigDecimal("10"), new BigDecimal("500000")),
                new MenuModule.MenuSalesSummary("M2", "Com", 2L, new BigDecimal("3"), new BigDecimal("150000")),
                3L,
                new BigDecimal("7"),
                new BigDecimal("350000"));

        when(menuModule.getMenuOverview()).thenReturn(overview);
        when(menuModule.getMenuItemDetail("M1")).thenReturn(detail);
        when(menuModule.listMenuItemsByPriceRange(new BigDecimal("30000"), new BigDecimal("70000"), 20)).thenReturn(range);
        when(menuModule.getMenuTotalItems()).thenReturn(20L);
        when(menuModule.getMenuPriceExtremes(5)).thenReturn(extremes);
        when(menuModule.getMenuPriceBands()).thenReturn(bands);
        when(menuModule.getTopSellingMenuItems(7, 5)).thenReturn(top);
        when(menuModule.getLeastSellingMenuItems(7, 5)).thenReturn(least);
        when(menuModule.getMenuSalesTrend("M1", 7)).thenReturn(trend);
        when(menuModule.compareMenuSales("M1", "M2", 7)).thenReturn(compare);
        when(menuModule.getMenuDailySalesSummary(7)).thenReturn(daily);
        when(menuModule.getMenuPrepTimeOverview()).thenReturn(prep);

        assertEquals(overview, tools.getMenuOverview());
        assertEquals(detail, tools.getMenuItemDetail("M1"));
        assertEquals(range, tools.listMenuItemsByPriceRange(new BigDecimal("30000"), new BigDecimal("70000"), 20));
        assertEquals(20L, tools.getMenuTotalItems());
        assertEquals(extremes, tools.getMenuPriceExtremes(5));
        assertEquals(bands, tools.getMenuPriceBands());
        assertEquals(top, tools.getTopSellingMenuItems(7, 5));
        assertEquals(least, tools.getLeastSellingMenuItems(7, 5));
        assertEquals(trend, tools.getMenuSalesTrend("M1", 7));
        assertEquals(compare, tools.compareMenuSales("M1", "M2", 7));
        assertEquals(daily, tools.getMenuDailySalesSummary(7));
        assertEquals(prep, tools.getMenuPrepTimeOverview());
    }
}
