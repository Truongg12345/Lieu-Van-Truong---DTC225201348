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
class RestaurantManagerToolsInventoryFacadeTest {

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
    void legacyInventoryTools_shouldDelegateToInventoryModule() {
        InventoryModule.InventoryStatusResult status = new InventoryModule.InventoryStatusResult(
                true, "Thit bo", 4D, "kg", new BigDecimal("100000"), new BigDecimal("400000"), "OK");
        List<InventoryModule.InventoryAlertItem> low = List.of(
                new InventoryModule.InventoryAlertItem("Thit bo", 4D, "kg", InventoryModule.Severity.CRITICAL, 5D, "Ton kho rat thap, can nhap gap")
        );

        when(inventoryModule.getInventoryStatus("Thit bo")).thenReturn(status);
        when(inventoryModule.getLowStockItems()).thenReturn(low);

        assertEquals(status, tools.getInventoryStatus("Thit bo"));
        assertEquals(low, tools.getLowStockItems());
        verify(inventoryModule).getInventoryStatus("Thit bo");
        verify(inventoryModule).getLowStockItems();
    }

    @Test
    void newInventoryTools_shouldReturnStructuredObjects() {
        InventoryModule.InventoryOverviewResult overview = new InventoryModule.InventoryOverviewResult(
                20, 4, 2, 1, new BigDecimal("2000000"));
        InventoryModule.InventoryItemsListResult listResult = new InventoryModule.InventoryItemsListResult(
                "thit",
                true,
                20,
                1L,
                List.of(new InventoryModule.InventoryBasicItem(
                        "Thit bo",
                        3D,
                        "kg",
                        new BigDecimal("100000"),
                        new BigDecimal("300000.00"),
                        InventoryModule.Severity.CRITICAL)));
        InventoryModule.InventoryItemDetailResult detail = new InventoryModule.InventoryItemDetailResult(
                true,
                false,
                "OK",
                new InventoryModule.IngredientLookupCandidate("Thit bo", "kg"),
                List.of(),
                new InventoryModule.InventoryBasicItem(
                        "Thit bo",
                        3D,
                        "kg",
                        new BigDecimal("100000"),
                        new BigDecimal("300000.00"),
                        InventoryModule.Severity.CRITICAL));
        InventoryModule.InventoryDailyDemandSummaryResult daily = new InventoryModule.InventoryDailyDemandSummaryResult(
                LocalDate.now().minusDays(2), LocalDate.now(), List.of());
        List<InventoryModule.DemandItemStat> top = List.of(
                new InventoryModule.DemandItemStat("M1", "Pho", 8L, new BigDecimal("20"))
        );
        InventoryModule.InventoryAlertOverviewResult alerts = new InventoryModule.InventoryAlertOverviewResult(
                2, 1, 1, List.of());
        InventoryModule.MenuIngredientsResult ingredients = new InventoryModule.MenuIngredientsResult(
                true, false, "OK",
                new InventoryModule.MenuLookupCandidate("M1", "Pho"),
                List.of(),
                List.of());
        InventoryModule.MenuIngredientsComparisonResult compareIngredients = new InventoryModule.MenuIngredientsComparisonResult(
                true, false, "OK",
                new InventoryModule.MenuLookupCandidate("M1", "Pho"),
                new InventoryModule.MenuLookupCandidate("M2", "Com"),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of());
        InventoryModule.IngredientDemandTrendResult trend = new InventoryModule.IngredientDemandTrendResult(
                true, false, "OK",
                new InventoryModule.IngredientLookupCandidate("Thit bo", "kg"),
                List.of(),
                LocalDate.now().minusDays(2),
                LocalDate.now(),
                List.of());
        InventoryModule.IngredientStockRiskReportResult risk = new InventoryModule.IngredientStockRiskReportResult(
                LocalDate.now().minusDays(6),
                LocalDate.now(),
                7,
                List.of());

        when(inventoryModule.getInventoryOverview()).thenReturn(overview);
        when(inventoryModule.listInventoryItems("thit", true, 20)).thenReturn(listResult);
        when(inventoryModule.getInventoryItemDetail("Thit bo")).thenReturn(detail);
        when(inventoryModule.getInventoryDailyDemandSummary(7)).thenReturn(daily);
        when(inventoryModule.getTopDemandItems(7, 5)).thenReturn(top);
        when(inventoryModule.getMenuIngredients("M1")).thenReturn(ingredients);
        when(inventoryModule.compareMenuIngredients("M1", "M2")).thenReturn(compareIngredients);
        when(inventoryModule.getIngredientDemandTrend("Thit bo", 7)).thenReturn(trend);
        when(inventoryModule.getIngredientStockRiskReport(7, 5)).thenReturn(risk);
        when(inventoryModule.getInventoryAlertOverview()).thenReturn(alerts);

        assertEquals(overview, tools.getInventoryOverview());
        assertEquals(listResult, tools.listInventoryItems("thit", true, 20));
        assertEquals(detail, tools.getInventoryItemDetail("Thit bo"));
        assertEquals(daily, tools.getInventoryDailyDemandSummary(7));
        assertEquals(top, tools.getTopDemandItems(7, 5));
        assertEquals(ingredients, tools.getMenuIngredients("M1"));
        assertEquals(compareIngredients, tools.compareMenuIngredients("M1", "M2"));
        assertEquals(trend, tools.getIngredientDemandTrend("Thit bo", 7));
        assertEquals(risk, tools.getIngredientStockRiskReport(7, 5));
        assertEquals(alerts, tools.getInventoryAlertOverview());
    }
}
