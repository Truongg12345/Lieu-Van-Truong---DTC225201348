package com.restaurant.chatbot.service;

import com.restaurant.chatbot.model.BanEntity;
import com.restaurant.chatbot.model.HoaDonEntity;
import com.restaurant.chatbot.repository.BanRepository;
import com.restaurant.chatbot.repository.HoaDonRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TablesModuleTest {

    @Mock
    private BanRepository banRepository;

    @Mock
    private HoaDonRepository hoaDonRepository;

    @InjectMocks
    private TablesModule tablesModule;

    @Test
    void normalizeTableStatus_shouldMapExactDbValuesOnly() {
        TablesModule.TableStatusCategory available = tablesModule.normalizeTableStatus("C\u00f3 th\u1ec3 s\u1eed d\u1ee5ng").orElseThrow();
        TablesModule.TableStatusCategory occupied = tablesModule.normalizeTableStatus("\u0110ang \u0111\u01b0\u1ee3c s\u1eed d\u1ee5ng").orElseThrow();

        assertEquals(TablesModule.TableStatusCategory.AVAILABLE, available);
        assertEquals(TablesModule.TableStatusCategory.OCCUPIED, occupied);
        assertTrue(tablesModule.normalizeTableStatus("Bao tri").isEmpty());
    }

    @Test
    void getTablesOverview_shouldReturnAvailableAndOccupiedOnlyInBreakdown() {
        when(banRepository.countByStatus()).thenReturn(List.of(
                new Object[]{"C\u00f3 th\u1ec3 s\u1eed d\u1ee5ng", 3L},
                new Object[]{"\u0110ang \u0111\u01b0\u1ee3c s\u1eed d\u1ee5ng", 2L},
                new Object[]{"Bao tri", 1L}
        ));

        TablesModule.TablesOverviewResult result = tablesModule.getTablesOverview();

        assertEquals(6L, result.total());
        assertEquals(3L, result.available());
        assertEquals(2L, result.occupied());
        assertEquals(3D / 6D, result.availableRatio());
        assertEquals(2, result.statusBreakdown().size());
        assertEquals(3L, result.statusBreakdown().get("AVAILABLE"));
        assertEquals(2L, result.statusBreakdown().get("OCCUPIED"));
    }

    @Test
    void getAttentionTables_shouldReturnOnlyNonStandardTables() {
        when(banRepository.findAll()).thenReturn(List.of(
                BanEntity.builder().soBan(1).trangThai("C\u00f3 th\u1ec3 s\u1eed d\u1ee5ng").build(),
                BanEntity.builder().soBan(2).trangThai("\u0110ang \u0111\u01b0\u1ee3c s\u1eed d\u1ee5ng").build(),
                BanEntity.builder().soBan(3).trangThai("Bao tri").build()
        ));

        List<TablesModule.AttentionTableItem> result = tablesModule.getAttentionTables();

        assertEquals(1, result.size());
        assertEquals(3, result.get(0).soBan());
        assertNull(result.get(0).normalizedStatus());
    }

    @Test
    void getTablesDailySummary_shouldUseExactBillStatuses() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        HoaDonEntity billTodayOpen = HoaDonEntity.builder()
                .soHd(1)
                .soBan(1)
                .ngayHD(today.atTime(10, 0))
                .trangThai("Ch\u01b0a tr\u1ea3")
                .build();
        HoaDonEntity billTodayPaid = HoaDonEntity.builder()
                .soHd(2)
                .soBan(1)
                .ngayHD(today.atTime(11, 0))
                .trangThai("\u0110\u00e3 tr\u1ea3")
                .build();
        HoaDonEntity billYesterdayPaid = HoaDonEntity.builder()
                .soHd(3)
                .soBan(2)
                .ngayHD(yesterday.atTime(19, 0))
                .trangThai("\u0110\u00e3 tr\u1ea3")
                .build();

        when(hoaDonRepository.findByNgayHDBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(billTodayOpen, billTodayPaid, billYesterdayPaid));

        TablesModule.TablesDailySummaryResult summary = tablesModule.getTablesDailySummary(3);

        assertEquals(3, summary.items().size());

        TablesModule.TablesDailyItem todayItem = summary.items().stream()
                .filter(x -> x.date().equals(today))
                .findFirst()
                .orElseThrow();
        assertEquals(2L, todayItem.totalBills());
        assertEquals(1L, todayItem.distinctTablesUsed());
        assertEquals(1L, todayItem.openBills());
        assertEquals(1L, todayItem.paidBills());

        TablesModule.TablesDailyItem yesterdayItem = summary.items().stream()
                .filter(x -> x.date().equals(yesterday))
                .findFirst()
                .orElseThrow();
        assertEquals(1L, yesterdayItem.totalBills());
        assertEquals(1L, yesterdayItem.distinctTablesUsed());
        assertEquals(0L, yesterdayItem.openBills());
        assertEquals(1L, yesterdayItem.paidBills());

        LocalDate twoDaysAgo = today.minusDays(2);
        TablesModule.TablesDailyItem twoDaysAgoItem = summary.items().stream()
                .filter(x -> x.date().equals(twoDaysAgo))
                .findFirst()
                .orElseThrow();
        assertTrue(twoDaysAgoItem.totalBills() == 0L && twoDaysAgoItem.distinctTablesUsed() == 0L);
    }
}
