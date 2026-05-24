package com.restaurant.chatbot.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantManagerToolsStaffFacadeTest {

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
    void staffTools_shouldDelegateAndReturnStructuredObjects() {
        StaffModule.StaffOverviewResult overview = new StaffModule.StaffOverviewResult(10, 6, 3, 1, 1);
        List<StaffModule.StaffRoleItem> roles = List.of(new StaffModule.StaffRoleItem("Phuc vu", 4));
        StaffModule.StaffWorkTypeOverviewResult workType = new StaffModule.StaffWorkTypeOverviewResult(6, 3, 1);
        StaffModule.StaffTenureOverviewResult tenure = new StaffModule.StaffTenureOverviewResult(2, 5, 2, 1);
        StaffModule.StaffNewHiresSummaryResult newHires = new StaffModule.StaffNewHiresSummaryResult(
                LocalDate.now().minusDays(29), LocalDate.now(), 1, List.of());
        List<StaffModule.StaffItem> found = List.of(
                new StaffModule.StaffItem("NV01", "A", "Phuc vu", true, LocalDate.now().minusMonths(3), 3L)
        );
        List<StaffModule.StaffBasicItem> basic = List.of(
                new StaffModule.StaffBasicItem("NV01", "A", "Phuc vu", true, LocalDate.now().minusMonths(3), 3L)
        );
        StaffModule.StaffProfileResult profile = new StaffModule.StaffProfileResult(
                true, false, "OK",
                new StaffModule.StaffLookupCandidate("NV01", "A", "Phuc vu"),
                List.of(),
                new StaffModule.StaffProfile("NV01", "A", "Phuc vu", true, LocalDate.now().minusMonths(3), 3L, "***123", 1998, true)
        );
        StaffModule.StaffSummaryReportResult summary = new StaffModule.StaffSummaryReportResult(
                30,
                LocalDate.now().minusDays(29),
                LocalDate.now(),
                overview,
                roles,
                workType,
                tenure,
                newHires
        );

        when(staffModule.getStaffOverview()).thenReturn(overview);
        when(staffModule.getStaffByRole()).thenReturn(roles);
        when(staffModule.getFulltimeParttimeOverview()).thenReturn(workType);
        when(staffModule.getStaffTenureOverview()).thenReturn(tenure);
        when(staffModule.getNewHiresSummary(30)).thenReturn(newHires);
        when(staffModule.findStaff("nv", "Phuc vu", true, 10)).thenReturn(found);
        when(staffModule.listStaffBasic("Phuc vu", true, 20)).thenReturn(basic);
        when(staffModule.getStaffProfile("NV01")).thenReturn(profile);
        when(staffModule.getStaffSummaryReport(30)).thenReturn(summary);

        assertEquals(overview, tools.getStaffOverview());
        assertEquals(roles, tools.getStaffByRole());
        assertEquals(workType, tools.getStaffWorkTypeOverview());
        assertEquals(tenure, tools.getStaffTenureOverview());
        assertEquals(newHires, tools.getStaffNewHiresSummary(30));
        assertEquals(found, tools.findStaff("nv", "Phuc vu", true, 10));
        assertEquals(basic, tools.listStaffBasic("Phuc vu", true, 20));
        assertEquals(profile, tools.getStaffProfile("NV01"));
        assertEquals(summary, tools.getStaffSummaryReport(30));

        verify(staffModule).getStaffOverview();
        verify(staffModule).getStaffByRole();
        verify(staffModule).getFulltimeParttimeOverview();
        verify(staffModule).getStaffTenureOverview();
        verify(staffModule).getNewHiresSummary(30);
        verify(staffModule).findStaff("nv", "Phuc vu", true, 10);
        verify(staffModule).listStaffBasic("Phuc vu", true, 20);
        verify(staffModule).getStaffProfile("NV01");
        verify(staffModule).getStaffSummaryReport(30);
    }
}
