package com.restaurant.chatbot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RestaurantManagerTools {

    private final TablesModule tablesModule;
    private final BillingModule billingModule;
    private final KitchenModule kitchenModule;
    private final MenuModule menuModule;
    private final InventoryModule inventoryModule;
    private final StaffModule staffModule;

    // --- Tables Module ---

    @Tool(name = "get_available_tables", description = "Lấy danh sách các bàn trống có thể sử dụng")
    public List<Integer> getAvailableTables() {
        log.info(">>> Đang gọi Tool: [get_available_tables] - Lấy danh sách bàn trống");
        return tablesModule.getAvailableTables();
    }

    @Tool(name = "get_table_status", description = "Kiểm tra trạng thái của một bàn theo số bàn")
    public String getTableStatus(
            @ToolParam(description = "Số bàn cần kiểm tra, ví dụ 1, 2, 3") Integer soBan) {
        log.info(">>> Đang gọi Tool: [get_table_status] - Số bàn: {}", soBan);
        TablesModule.TableStatusDetailResult detail = tablesModule.getTableStatusDetail(soBan);
        if (detail.rawStatus() == null) {
            return detail.message();
        }
        return "Bàn " + detail.soBan() + ": " + detail.rawStatus();
    }

    @Tool(name = "get_tables_overview", description = "Tổng quan tình trạng toàn bộ các bàn")
    public TablesModule.TablesOverviewResult getTablesOverview() {
        log.info(">>> Đang gọi Tool: [get_tables_overview]");
        return tablesModule.getTablesOverview();
    }

    @Tool(name = "get_busy_tables", description = "Danh sách các bàn đang có khách")
    public List<TablesModule.TableStatusDetailResult> getBusyTables() {
        log.info(">>> Đang gọi Tool: [get_busy_tables]");
        return tablesModule.getBusyTables();
    }

    @Tool(name = "get_attention_tables", description = "Danh sách các bàn có trạng thái bất thường cần chú ý")
    public List<TablesModule.AttentionTableItem> getAttentionTables() {
        log.info(">>> Đang gọi Tool: [get_attention_tables]");
        return tablesModule.getAttentionTables();
    }

    @Tool(name = "get_tables_daily_summary", description = "Thống kê tình hình sử dụng bàn theo ngày")
    public TablesModule.TablesDailySummaryResult getTablesDailySummary(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_tables_daily_summary] - Số ngày: {}", days);
        return tablesModule.getTablesDailySummary(days);
    }

    // --- Billing Module ---

    @Tool(name = "get_open_bill_by_table", description = "Lấy hóa đơn chưa thanh toán của một bàn")
    public BillingModule.OpenBillResult getOpenBillByTable(
            @ToolParam(description = "Số bàn cần tra cứu hóa đơn") Integer soBan) {
        log.info(">>> Đang gọi Tool: [get_open_bill_by_table] - Số bàn: {}", soBan);
        return billingModule.getOpenBillByTable(soBan);
    }

    @Tool(name = "get_today_revenue", description = "Tính tổng doanh thu đã thanh toán trong ngày")
    public BigDecimal getTodayRevenue() {
        log.info(">>> Đang gọi Tool: [get_today_revenue]");
        return billingModule.getTodayRevenue();
    }

    @Tool(name = "get_billing_overview", description = "Tổng quan hóa đơn và doanh thu trong ngày hôm nay")
    public BillingModule.BillingOverviewResult getBillingOverview() {
        log.info(">>> Đang gọi Tool: [get_billing_overview]");
        return billingModule.getBillingOverview();
    }

    @Tool(name = "get_billing_daily_summary", description = "Thống kê số lượng hóa đơn và doanh thu theo ngày")
    public BillingModule.BillingDailySummaryResult getBillingDailySummary(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_billing_daily_summary] - Số ngày: {}", days);
        return billingModule.getBillingDailySummary(days);
    }

    @Tool(name = "get_top_tables_by_revenue", description = "Danh sách các bàn mang lại doanh thu cao nhất")
    public List<BillingModule.TableRevenueItem> getTopTablesByRevenue(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng bàn cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_top_tables_by_revenue] - Số ngày: {}, Limit: {}", days, limit);
        return billingModule.getTopTablesByRevenue(days, limit);
    }

    @Tool(name = "get_average_paid_bill_amount", description = "Tính giá trị trung bình của các hóa đơn đã thanh toán")
    public BillingModule.AverageBillResult getAveragePaidBillAmount(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_average_paid_bill_amount] - Số ngày: {}", days);
        return billingModule.getAveragePaidBillAmount(days);
    }

    @Tool(name = "get_today_paid_bill_extremes", description = "Hóa đơn đã trả lớn nhất và nhỏ nhất trong ngày")
    public BillingModule.TodayPaidBillExtremesResult getTodayPaidBillExtremes() {
        log.info(">>> Đang gọi Tool: [get_today_paid_bill_extremes]");
        return billingModule.getTodayPaidBillExtremes();
    }

    @Tool(name = "get_today_bill_count", description = "Tổng số hóa đơn trong ngày")
    public BillingModule.TodayBillCountResult getTodayBillCount() {
        log.info(">>> Đang gọi Tool: [get_today_bill_count]");
        return billingModule.getTodayBillCount();
    }

    @Tool(name = "get_bill_detail", description = "Lấy thông tin chi tiết của một hóa đơn")
    public BillingModule.BillDetailResult getBillDetail(
            @ToolParam(description = "Số hóa đơn cần tra cứu") Integer soHd) {
        log.info(">>> Đang gọi Tool: [get_bill_detail] - Số HĐ: {}", soHd);
        return billingModule.getBillDetail(soHd);
    }

    @Tool(name = "list_today_bills", description = "Danh sách hóa đơn trong ngày theo trạng thái")
    public BillingModule.TodayBillsListResult listTodayBills(
            @ToolParam(description = "Bộ lọc trạng thái: ALL, PAID, UNPAID") String status,
            @ToolParam(description = "Số lượng kết quả tối đa, mặc định 20") Integer limit) {
        log.info(">>> Đang gọi Tool: [list_today_bills] - Trạng thái: {}, Limit: {}", status, limit);
        return billingModule.listTodayBills(status, limit);
    }

    // --- Kitchen Module ---

    @Tool(name = "get_kitchen_overview", description = "Tổng quan tình trạng các đơn đang chế biến tại bếp")
    public KitchenModule.KitchenOverviewResult getKitchenOverview() {
        log.info(">>> Đang gọi Tool: [get_kitchen_overview]");
        return kitchenModule.getKitchenOverview();
    }

    @Tool(name = "get_kitchen_active_queue", description = "Danh sách các món đang được chế biến")
    public List<KitchenModule.KitchenQueueItem> getKitchenActiveQueue() {
        log.info(">>> Đang gọi Tool: [get_kitchen_active_queue]");
        return kitchenModule.getKitchenActiveQueue();
    }

    @Tool(name = "get_kitchen_queue_by_table", description = "Danh sách món đang chế biến của một bàn")
    public KitchenModule.KitchenQueueByTableResult getKitchenQueueByTable(
            @ToolParam(description = "Số bàn cần lọc queue bếp") Integer soBan) {
        log.info(">>> Đang gọi Tool: [get_kitchen_queue_by_table] - Số bàn: {}", soBan);
        return kitchenModule.getKitchenQueueByTable(soBan);
    }

    @Tool(name = "get_kitchen_daily_summary", description = "Thống kê hiệu suất làm việc của bếp theo ngày")
    public KitchenModule.KitchenDailySummaryResult getKitchenDailySummary(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_kitchen_daily_summary] - Số ngày: {}", days);
        return kitchenModule.getKitchenDailySummary(days);
    }

    @Tool(name = "get_top_kitchen_items", description = "Danh sách các món được yêu cầu chế biến nhiều nhất")
    public List<KitchenModule.KitchenItemStat> getTopKitchenItems(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng món cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_top_kitchen_items] - Số ngày: {}, Limit: {}", days, limit);
        return kitchenModule.getTopKitchenItems(days, limit);
    }

    @Tool(name = "get_kitchen_table_load", description = "Danh sách các bàn có lượng món chờ chế biến cao nhất")
    public List<KitchenModule.KitchenTableLoadItem> getKitchenTableLoad(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng bàn cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_kitchen_table_load] - Số ngày: {}, Limit: {}", days, limit);
        return kitchenModule.getKitchenTableLoad(days, limit);
    }

    @Tool(name = "get_kitchen_average_prep_time", description = "Thời gian chế biến trung bình của các món tính bằng phút")
    public KitchenModule.KitchenAveragePrepResult getKitchenAveragePrepTime(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_kitchen_average_prep_time] - Số ngày: {}", days);
        return kitchenModule.getKitchenAveragePrepTime(days);
    }

    // --- Menu Module ---

    @Tool(name = "find_menu_items", description = "Tìm kiếm thông tin món ăn trong thực đơn theo từ khóa")
    public List<MenuModule.MenuItemResult> findMenuItems(
            @ToolParam(description = "Từ khóa tên món ăn cần tìm") String keyword) {
        log.info(">>> Đang gọi Tool: [find_menu_items] - Từ khóa: {}", keyword);
        return menuModule.findMenuItems(keyword, null, null, 10);
    }

    @Tool(name = "get_menu_item_detail", description = "Lấy thông tin chi tiết của một món theo mã hoặc tên")
    public MenuModule.MenuItemDetailResult getMenuItemDetail(
            @ToolParam(description = "Mã món hoặc tên món cần tra cứu") String menuRef) {
        log.info(">>> Đang gọi Tool: [get_menu_item_detail] - Tham chiếu: {}", menuRef);
        return menuModule.getMenuItemDetail(menuRef);
    }

    @Tool(name = "list_menu_items_by_price_range", description = "Liệt kê món ăn theo khoảng giá")
    public MenuModule.MenuPriceRangeListResult listMenuItemsByPriceRange(
            @ToolParam(description = "Giá tối thiểu, để null nếu không lọc") BigDecimal minPrice,
            @ToolParam(description = "Giá tối đa, để null nếu không lọc") BigDecimal maxPrice,
            @ToolParam(description = "Số lượng kết quả tối đa, mặc định 20") Integer limit) {
        log.info(">>> Đang gọi Tool: [list_menu_items_by_price_range] - Min: {}, Max: {}, Limit: {}", minPrice,
                maxPrice, limit);
        return menuModule.listMenuItemsByPriceRange(minPrice, maxPrice, limit);
    }

    @Tool(name = "get_menu_overview", description = "Tổng quan thông tin thực đơn hiện tại")
    public MenuModule.MenuOverviewResult getMenuOverview() {
        log.info(">>> Đang gọi Tool: [get_menu_overview]");
        return menuModule.getMenuOverview();
    }

    @Tool(name = "get_menu_total_items", description = "Tổng số món trong menu hiện tại")
    public long getMenuTotalItems() {
        log.info(">>> Đang gọi Tool: [get_menu_total_items]");
        return menuModule.getMenuTotalItems();
    }

    @Tool(name = "get_menu_price_extremes", description = "Top món giá cao nhất và rẻ nhất")
    public MenuModule.MenuPriceExtremesResult getMenuPriceExtremes(
            @ToolParam(description = "Số lượng món cần lấy mỗi nhóm, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_menu_price_extremes] - Limit: {}", limit);
        return menuModule.getMenuPriceExtremes(limit);
    }

    @Tool(name = "get_menu_price_bands", description = "Thống kê số món theo các dải giá")
    public List<MenuModule.MenuPriceBandItem> getMenuPriceBands() {
        log.info(">>> Đang gọi Tool: [get_menu_price_bands]");
        return menuModule.getMenuPriceBands();
    }

    @Tool(name = "get_top_selling_menu_items", description = "Danh sách các món bán chạy nhất trong khoảng thời gian")
    public List<MenuModule.TopMenuItemStat> getTopSellingMenuItems(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng món cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_top_selling_menu_items] - Số ngày: {}, Limit: {}", days, limit);
        return menuModule.getTopSellingMenuItems(days, limit);
    }

    @Tool(name = "get_least_selling_menu_items", description = "Danh sách các món bán ít nhất, bao gồm cả món chưa bán")
    public List<MenuModule.LeastSellingMenuItemStat> getLeastSellingMenuItems(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng món cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_least_selling_menu_items] - Số ngày: {}, Limit: {}", days, limit);
        return menuModule.getLeastSellingMenuItems(days, limit);
    }

    @Tool(name = "get_menu_sales_trend", description = "Xu hướng doanh số theo ngày của một món")
    public MenuModule.MenuSalesTrendResult getMenuSalesTrend(
            @ToolParam(description = "Mã món hoặc tên món cần xem xu hướng") String menuRef,
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_menu_sales_trend] - Tham chiếu: {}, Số ngày: {}", menuRef, days);
        return menuModule.getMenuSalesTrend(menuRef, days);
    }

    @Tool(name = "compare_menu_sales", description = "So sánh doanh số hai món trong cùng khoảng thời gian")
    public MenuModule.MenuSalesComparisonResult compareMenuSales(
            @ToolParam(description = "Mã món hoặc tên món A") String menuRefA,
            @ToolParam(description = "Mã món hoặc tên món B") String menuRefB,
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [compare_menu_sales] - Món A: {}, Món B: {}, Số ngày: {}", menuRefA, menuRefB,
                days);
        return menuModule.compareMenuSales(menuRefA, menuRefB, days);
    }

    @Tool(name = "get_menu_daily_sales_summary", description = "Thống kê doanh số món theo ngày")
    public MenuModule.MenuDailySalesSummaryResult getMenuDailySalesSummary(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_menu_daily_sales_summary] - Số ngày: {}", days);
        return menuModule.getMenuDailySalesSummary(days);
    }

    @Tool(name = "get_menu_prep_time_overview", description = "Tổng quan thời gian chế biến của thực đơn")
    public MenuModule.MenuPrepTimeOverviewResult getMenuPrepTimeOverview() {
        log.info(">>> Đang gọi Tool: [get_menu_prep_time_overview]");
        return menuModule.getMenuPrepTimeOverview();
    }

    // --- Inventory Module ---

    @Tool(name = "get_inventory_status", description = "Tra cứu tình trạng tồn kho hiện tại của một sản phẩm")
    public InventoryModule.InventoryStatusResult getInventoryStatus(
            @ToolParam(description = "Tên sản phẩm hoặc nguyên liệu trong kho") String tenSanPham) {
        log.info(">>> Đang gọi Tool: [get_inventory_status] - Sản phẩm: {}", tenSanPham);
        return inventoryModule.getInventoryStatus(tenSanPham);
    }

    @Tool(name = "list_inventory_items", description = "Liệt kê nguyên liệu trong kho theo bộ lọc cơ bản")
    public InventoryModule.InventoryItemsListResult listInventoryItems(
            @ToolParam(description = "Từ khóa tên nguyên liệu, để trống nếu không lọc") String keyword,
            @ToolParam(description = "Chỉ lấy nguyên liệu dưới ngưỡng cảnh báo nếu true") Boolean lowStockOnly,
            @ToolParam(description = "Số lượng kết quả tối đa, mặc định 20") Integer limit) {
        log.info(">>> Đang gọi Tool: [list_inventory_items] - Từ khóa: {}, LowStockOnly: {}, Limit: {}", keyword,
                lowStockOnly, limit);
        return inventoryModule.listInventoryItems(keyword, lowStockOnly, limit);
    }

    @Tool(name = "get_inventory_item_detail", description = "Lấy chi tiết một nguyên liệu theo lookup hybrid")
    public InventoryModule.InventoryItemDetailResult getInventoryItemDetail(
            @ToolParam(description = "Tên nguyên liệu cần tra cứu") String ingredientRef) {
        log.info(">>> Đang gọi Tool: [get_inventory_item_detail] - Tham chiếu: {}", ingredientRef);
        return inventoryModule.getInventoryItemDetail(ingredientRef);
    }

    @Tool(name = "get_low_stock_items", description = "Lấy danh sách các sản phẩm có tồn kho dưới ngưỡng cảnh báo")
    public List<InventoryModule.InventoryAlertItem> getLowStockItems() {
        log.info(">>> Đang gọi Tool: [get_low_stock_items]");
        return inventoryModule.getLowStockItems();
    }

    @Tool(name = "get_inventory_overview", description = "Tổng quan tình hình tồn kho và các cảnh báo hiện tại")
    public InventoryModule.InventoryOverviewResult getInventoryOverview() {
        log.info(">>> Đang gọi Tool: [get_inventory_overview]");
        return inventoryModule.getInventoryOverview();
    }

    @Tool(name = "get_inventory_daily_demand_summary", description = "Thống kê nhu cầu sử dụng nguyên liệu theo ngày")
    public InventoryModule.InventoryDailyDemandSummaryResult getInventoryDailyDemandSummary(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_inventory_daily_demand_summary] - Số ngày: {}", days);
        return inventoryModule.getInventoryDailyDemandSummary(days);
    }

    @Tool(name = "get_top_demand_items", description = "Danh sách các món có nhu cầu tiêu thụ cao nhất")
    public List<InventoryModule.DemandItemStat> getTopDemandItems(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng món cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_top_demand_items] - Số ngày: {}, Limit: {}", days, limit);
        return inventoryModule.getTopDemandItems(days, limit);
    }

    @Tool(name = "get_menu_ingredients", description = "Lấy công thức nguyên liệu của một món và đối chiếu tồn kho")
    public InventoryModule.MenuIngredientsResult getMenuIngredients(
            @ToolParam(description = "Mã món hoặc tên món cần tra cứu") String menuRef) {
        log.info(">>> Đang gọi Tool: [get_menu_ingredients] - Tham chiếu: {}", menuRef);
        return inventoryModule.getMenuIngredients(menuRef);
    }

    @Tool(name = "compare_menu_ingredients", description = "So sánh nguyên liệu giữa hai món và cảnh báo thiếu kho")
    public InventoryModule.MenuIngredientsComparisonResult compareMenuIngredients(
            @ToolParam(description = "Mã món hoặc tên món A") String menuRefA,
            @ToolParam(description = "Mã món hoặc tên món B") String menuRefB) {
        log.info(">>> Đang gọi Tool: [compare_menu_ingredients] - Món A: {}, Món B: {}", menuRefA, menuRefB);
        return inventoryModule.compareMenuIngredients(menuRefA, menuRefB);
    }

    @Tool(name = "get_ingredient_demand_trend", description = "Xu hướng nhu cầu tiêu thụ nguyên liệu theo ngày")
    public InventoryModule.IngredientDemandTrendResult getIngredientDemandTrend(
            @ToolParam(description = "Tên nguyên liệu cần tra cứu") String ingredientRef,
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days) {
        log.info(">>> Đang gọi Tool: [get_ingredient_demand_trend] - Nguyên liệu: {}, Số ngày: {}", ingredientRef,
                days);
        return inventoryModule.getIngredientDemandTrend(ingredientRef, days);
    }

    @Tool(name = "get_ingredient_stock_risk_report", description = "Báo cáo nguy cơ thiếu nguyên liệu theo tốc độ tiêu thụ")
    public InventoryModule.IngredientStockRiskReportResult getIngredientStockRiskReport(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 7") Integer days,
            @ToolParam(description = "Số lượng nguyên liệu rủi ro cần lấy, mặc định 5") Integer limit) {
        log.info(">>> Đang gọi Tool: [get_ingredient_stock_risk_report] - Số ngày: {}, Limit: {}", days, limit);
        return inventoryModule.getIngredientStockRiskReport(days, limit);
    }

    @Tool(name = "get_inventory_alert_overview", description = "Tổng hợp các cảnh báo tồn kho theo mức độ nghiêm trọng")
    public InventoryModule.InventoryAlertOverviewResult getInventoryAlertOverview() {
        log.info(">>> Đang gọi Tool: [get_inventory_alert_overview]");
        return inventoryModule.getInventoryAlertOverview();
    }

    // --- Staff Module ---

    @Tool(name = "get_staff_overview", description = "Tổng quan nhân sự hệ thống")
    public StaffModule.StaffOverviewResult getStaffOverview() {
        log.info(">>> Đang gọi Tool: [get_staff_overview]");
        return staffModule.getStaffOverview();
    }

    @Tool(name = "get_staff_by_role", description = "Thống kê nhân sự theo chức vụ")
    public List<StaffModule.StaffRoleItem> getStaffByRole() {
        log.info(">>> Đang gọi Tool: [get_staff_by_role]");
        return staffModule.getStaffByRole();
    }

    @Tool(name = "get_staff_worktype_overview", description = "Tổng quan full-time, part-time và dữ liệu chưa xác định")
    public StaffModule.StaffWorkTypeOverviewResult getStaffWorkTypeOverview() {
        log.info(">>> Đang gọi Tool: [get_staff_worktype_overview]");
        return staffModule.getFulltimeParttimeOverview();
    }

    @Tool(name = "get_staff_tenure_overview", description = "Thống kê thâm niên nhân sự theo nhóm")
    public StaffModule.StaffTenureOverviewResult getStaffTenureOverview() {
        log.info(">>> Đang gọi Tool: [get_staff_tenure_overview]");
        return staffModule.getStaffTenureOverview();
    }

    @Tool(name = "get_staff_new_hires_summary", description = "Thống kê nhân sự mới theo khoảng ngày gần nhất")
    public StaffModule.StaffNewHiresSummaryResult getStaffNewHiresSummary(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 30") Integer days) {
        log.info(">>> Đang gọi Tool: [get_staff_new_hires_summary] - Số ngày: {}", days);
        return staffModule.getNewHiresSummary(days);
    }

    @Tool(name = "find_staff", description = "Tìm kiếm nhân sự theo tên, mã, chức vụ và loại hợp đồng")
    public List<StaffModule.StaffItem> findStaff(
            @ToolParam(description = "Từ khóa tìm nhân sự theo mã, tên hoặc chức vụ") String keyword,
            @ToolParam(description = "Chức vụ cần lọc, để trống nếu không lọc") String role,
            @ToolParam(description = "Lọc full-time true, false hoặc để null") Boolean fulltime,
            @ToolParam(description = "Số lượng kết quả tối đa, mặc định 10") Integer limit) {
        log.info(">>> Đang gọi Tool: [find_staff] - Từ khóa: {}, Chức vụ: {}, Fulltime: {}, Limit: {}", keyword, role,
                fulltime, limit);
        return staffModule.findStaff(keyword, role, fulltime, limit);
    }

    @Tool(name = "list_staff_basic", description = "Danh sách nhân sự cơ bản theo vai trò và loại hợp đồng")
    public List<StaffModule.StaffBasicItem> listStaffBasic(
            @ToolParam(description = "Chức vụ cần lọc, để trống nếu không lọc") String role,
            @ToolParam(description = "Lọc full-time true, false hoặc để null") Boolean fulltime,
            @ToolParam(description = "Số lượng kết quả tối đa, mặc định 20") Integer limit) {
        log.info(">>> Đang gọi Tool: [list_staff_basic] - Chức vụ: {}, Fulltime: {}, Limit: {}", role, fulltime, limit);
        return staffModule.listStaffBasic(role, fulltime, limit);
    }

    @Tool(name = "get_staff_profile", description = "Lấy hồ sơ nhân viên theo mã hoặc tên, ẩn thông tin nhạy cảm")
    public StaffModule.StaffProfileResult getStaffProfile(
            @ToolParam(description = "Mã nhân viên hoặc tên nhân viên cần tra cứu") String staffRef) {
        log.info(">>> Đang gọi Tool: [get_staff_profile] - Tham chiếu: {}", staffRef);
        return staffModule.getStaffProfile(staffRef);
    }

    @Tool(name = "get_staff_summary_report", description = "Báo cáo tổng hợp nhân sự theo khoảng ngày")
    public StaffModule.StaffSummaryReportResult getStaffSummaryReport(
            @ToolParam(description = "Số ngày gần nhất cần thống kê, mặc định 30") Integer days) {
        log.info(">>> Đang gọi Tool: [get_staff_summary_report] - Số ngày: {}", days);
        return staffModule.getStaffSummaryReport(days);
    }
}