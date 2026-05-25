package com.restaurant.chatbot.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantManagerToolsKitchenFacadeTest {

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
    void getKitchenOverview_shouldDelegate() {
        KitchenModule.KitchenOverviewResult expected = new KitchenModule.KitchenOverviewResult(10, 3, 6, 1, 0.3);
        when(kitchenModule.getKitchenOverview()).thenReturn(expected);

        KitchenModule.KitchenOverviewResult result = tools.getKitchenOverview();

        assertEquals(expected, result);
        verify(kitchenModule).getKitchenOverview();
    }

    @Test
    void getKitchenTools_shouldReturnStructuredObjects() {
        List<KitchenModule.KitchenQueueItem> queue = List.of(
                new KitchenModule.KitchenQueueItem(1L, 2, "M1", "Pho", 1, LocalDate.now().atStartOfDay(), "\u0110ang ch\u1ebf bi\u1ebfn")
        );
        KitchenModule.KitchenQueueByTableResult queueByTable = new KitchenModule.KitchenQueueByTableResult(2, 1L, queue);
        KitchenModule.KitchenDailySummaryResult daily = new KitchenModule.KitchenDailySummaryResult(
                LocalDate.now().minusDays(2),
                LocalDate.now(),
                List.of()
        );
        List<KitchenModule.KitchenItemStat> topItems = List.of(
                new KitchenModule.KitchenItemStat("M1", "Pho", 8L, new BigDecimal("8"))
        );
        List<KitchenModule.KitchenTableLoadItem> tableLoad = List.of(
                new KitchenModule.KitchenTableLoadItem(1, 6L, 2L)
        );
        KitchenModule.KitchenAveragePrepResult avg = new KitchenModule.KitchenAveragePrepResult(7, new BigDecimal("12.50"), 4L);

        when(kitchenModule.getKitchenActiveQueue()).thenReturn(queue);
        when(kitchenModule.getKitchenQueueByTable(2)).thenReturn(queueByTable);
        when(kitchenModule.getKitchenDailySummary(7)).thenReturn(daily);
        when(kitchenModule.getTopKitchenItems(7, 5)).thenReturn(topItems);
        when(kitchenModule.getKitchenTableLoad(7, 5)).thenReturn(tableLoad);
        when(kitchenModule.getKitchenAveragePrepTime(7)).thenReturn(avg);

        assertEquals(queue, tools.getKitchenActiveQueue());
        assertEquals(queueByTable, tools.getKitchenQueueByTable(2));
        assertEquals(daily, tools.getKitchenDailySummary(7));
        assertEquals(topItems, tools.getTopKitchenItems(7, 5));
        assertEquals(tableLoad, tools.getKitchenTableLoad(7, 5));
        assertEquals(avg, tools.getKitchenAveragePrepTime(7));
    }

    @Test
    void existingModules_shouldRemainAvailable() {
        TablesModule.TablesOverviewResult tablesOverview = new TablesModule.TablesOverviewResult(
                10, 4, 6, 0.4, Map.of("AVAILABLE", 4L, "OCCUPIED", 6L));
        when(tablesModule.getTablesOverview()).thenReturn(tablesOverview);

        assertEquals(tablesOverview, tools.getTablesOverview());
    }
}
