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
class RestaurantManagerToolsBillingFacadeTest {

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
    void getOpenBillByTable_shouldDelegateAndKeepCompatibility() {
        BillingModule.OpenBillResult expected = new BillingModule.OpenBillResult(true, 5, 101, "OK");
        when(billingModule.getOpenBillByTable(5)).thenReturn(expected);

        BillingModule.OpenBillResult result = tools.getOpenBillByTable(5);

        assertEquals(expected, result);
        verify(billingModule).getOpenBillByTable(5);
    }

    @Test
    void getTodayRevenue_shouldDelegate() {
        when(billingModule.getTodayRevenue()).thenReturn(new BigDecimal("900000"));

        BigDecimal result = tools.getTodayRevenue();

        assertEquals(new BigDecimal("900000"), result);
    }

    @Test
    void getBillingTools_shouldReturnStructuredRecords() {
        BillingModule.BillingOverviewResult overview = new BillingModule.BillingOverviewResult(
                10, 6, 3, 1, new BigDecimal("1200000"), new BigDecimal("300000"));
        BillingModule.BillingDailySummaryResult daily = new BillingModule.BillingDailySummaryResult(
                LocalDate.now().minusDays(2),
                LocalDate.now(),
                List.of()
        );
        List<BillingModule.TableRevenueItem> top = List.of(new BillingModule.TableRevenueItem(1, 3, new BigDecimal("900000")));
        BillingModule.AverageBillResult avg = new BillingModule.AverageBillResult(7, new BigDecimal("250000"), 4);
        BillingModule.TodayPaidBillExtremesResult extremes = new BillingModule.TodayPaidBillExtremesResult(
                true,
                "OK",
                new BillingModule.BillAmountItem(10, 1, new BigDecimal("900000"), LocalDate.now().atStartOfDay()),
                new BillingModule.BillAmountItem(11, 2, new BigDecimal("120000"), LocalDate.now().atStartOfDay())
        );
        BillingModule.TodayBillCountResult count = new BillingModule.TodayBillCountResult(LocalDate.now(), 18L);
        BillingModule.BillDetailResult detail = new BillingModule.BillDetailResult(
                true,
                "OK",
                new BillingModule.BillHeader(10, 1, "NV01", LocalDate.now().atStartOfDay(), "Da tra", new BigDecimal("900000")),
                List.of(new BillingModule.BillDetailLineItem("M1", "Pho", 2, new BigDecimal("100000"), new BigDecimal("200000"))));
        BillingModule.TodayBillsListResult todayBills = new BillingModule.TodayBillsListResult(
                LocalDate.now(),
                "ALL",
                20,
                1L,
                List.of(new BillingModule.TodayBillItem(10, 1, "NV01", LocalDate.now().atStartOfDay(), "Da tra", new BigDecimal("900000"))));

        when(billingModule.getBillingOverview()).thenReturn(overview);
        when(billingModule.getBillingDailySummary(7)).thenReturn(daily);
        when(billingModule.getTopTablesByRevenue(7, 5)).thenReturn(top);
        when(billingModule.getAveragePaidBillAmount(7)).thenReturn(avg);
        when(billingModule.getTodayPaidBillExtremes()).thenReturn(extremes);
        when(billingModule.getTodayBillCount()).thenReturn(count);
        when(billingModule.getBillDetail(10)).thenReturn(detail);
        when(billingModule.listTodayBills("ALL", 20)).thenReturn(todayBills);

        assertEquals(overview, tools.getBillingOverview());
        assertEquals(daily, tools.getBillingDailySummary(7));
        assertEquals(top, tools.getTopTablesByRevenue(7, 5));
        assertEquals(avg, tools.getAveragePaidBillAmount(7));
        assertEquals(extremes, tools.getTodayPaidBillExtremes());
        assertEquals(count, tools.getTodayBillCount());
        assertEquals(detail, tools.getBillDetail(10));
        assertEquals(todayBills, tools.listTodayBills("ALL", 20));
    }

    @Test
    void getTableTools_shouldRemainAvailable() {
        TablesModule.TablesOverviewResult tablesOverview = new TablesModule.TablesOverviewResult(
                10, 4, 6, 0.4, Map.of("AVAILABLE", 4L, "OCCUPIED", 6L));
        when(tablesModule.getTablesOverview()).thenReturn(tablesOverview);

        assertEquals(tablesOverview, tools.getTablesOverview());
    }
}
