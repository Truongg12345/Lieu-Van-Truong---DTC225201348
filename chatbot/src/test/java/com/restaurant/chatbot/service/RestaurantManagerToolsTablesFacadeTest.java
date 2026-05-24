package com.restaurant.chatbot.service;

import com.restaurant.chatbot.repository.HoaDonRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantManagerToolsTablesFacadeTest {

    @Mock
    private HoaDonRepository hoaDonRepository;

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
    void getAvailableTables_shouldDelegateToTablesModule() {
        when(tablesModule.getAvailableTables()).thenReturn(List.of(1, 3, 5));

        List<Integer> result = tools.getAvailableTables();

        assertEquals(List.of(1, 3, 5), result);
        verify(tablesModule).getAvailableTables();
    }

    @Test
    void getTableStatus_shouldKeepBackwardCompatibleString() {
        when(tablesModule.getTableStatusDetail(2)).thenReturn(new TablesModule.TableStatusDetailResult(
                2,
                "\u0110ang \u0111\u01b0\u1ee3c s\u1eed d\u1ee5ng",
                "OCCUPIED",
                false,
                "Ban dang phuc vu."
        ));

        String result = tools.getTableStatus(2);

        assertEquals(true, result.startsWith("B"));
        assertEquals(true, result.contains(": \u0110ang \u0111\u01b0\u1ee3c s\u1eed d\u1ee5ng"));
    }

    @Test
    void getOpenBillByTable_shouldUseExactUnpaidStatus() {
        BillingModule.OpenBillResult expected = new BillingModule.OpenBillResult(true, 9, 1001, "OK");
        when(billingModule.getOpenBillByTable(9)).thenReturn(expected);

        BillingModule.OpenBillResult result = tools.getOpenBillByTable(9);

        assertEquals(true, result.found());
        assertEquals(1001, result.soHd());
        verify(billingModule).getOpenBillByTable(9);
    }

    @Test
    void getTablesTools_shouldReturnStructuredObjects() {
        TablesModule.TablesOverviewResult overview = new TablesModule.TablesOverviewResult(
                10,
                4,
                5,
                0.4,
                Map.of("AVAILABLE", 4L)
        );
        TablesModule.TablesDailySummaryResult daily = new TablesModule.TablesDailySummaryResult(
                LocalDate.now().minusDays(2),
                LocalDate.now(),
                List.of()
        );

        when(tablesModule.getTablesOverview()).thenReturn(overview);
        when(tablesModule.getBusyTables()).thenReturn(List.of());
        when(tablesModule.getAttentionTables()).thenReturn(List.of());
        when(tablesModule.getTablesDailySummary(7)).thenReturn(daily);

        assertEquals(overview, tools.getTablesOverview());
        assertEquals(daily, tools.getTablesDailySummary(7));
        assertEquals(List.of(), tools.getBusyTables());
        assertEquals(List.of(), tools.getAttentionTables());
    }
}
