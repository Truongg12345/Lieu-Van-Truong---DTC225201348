package com.restaurant.chatbot.repository;

import com.restaurant.chatbot.model.CthdEntity;
import com.restaurant.chatbot.model.CthdId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface CthdRepository extends JpaRepository<CthdEntity, CthdId> {
    @Query("""
            SELECT c
            FROM CthdEntity c
            WHERE c.id.soHd = :soHd
            ORDER BY c.id.maMon
            """)
    List<CthdEntity> findBySoHd(Integer soHd);

    @Query("""
            SELECT c.id.maMon, COALESCE(AVG(c.soLuong), 0)
            FROM CthdEntity c
            WHERE c.id.maMon IN :maMons
            GROUP BY c.id.maMon
            """)
    List<Object[]> averageQuantityByMaMon(List<String> maMons);

    @Query(value = """
            SELECT CAST(h.NgayHD AS date) AS billDate,
                   COUNT(DISTINCT c.SoHD) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) AS totalQuantity
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
            GROUP BY CAST(h.NgayHD AS date)
            ORDER BY CAST(h.NgayHD AS date)
            """, nativeQuery = true)
    List<Object[]> summarizeDailyDemandBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT c.id.maMon, COUNT(c), COALESCE(SUM(c.soLuong), 0)
            FROM CthdEntity c
            JOIN HoaDonEntity h ON h.soHd = c.id.soHd
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
            GROUP BY c.id.maMon
            ORDER BY COUNT(c) DESC, COALESCE(SUM(c.soLuong), 0) DESC
            """)
    List<Object[]> summarizeTopDemandItemsBetween(LocalDateTime from, LocalDateTime to);

    @Query(value = """
            SELECT c.MaMon,
                   COUNT(*) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) AS totalQuantity,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(m.Gia, 0)), 0) AS estimatedRevenue
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            LEFT JOIN MENU m ON m.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
            GROUP BY c.MaMon
            ORDER BY COUNT(*) DESC, COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) DESC
            """, nativeQuery = true)
    List<Object[]> summarizeTopSellingMenuItemsBetween(LocalDateTime from, LocalDateTime to);

    @Query(value = """
            SELECT c.MaMon,
                   COUNT(*) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) AS totalQuantity,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(m.Gia, 0)), 0) AS estimatedRevenue
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            LEFT JOIN MENU m ON m.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
            GROUP BY c.MaMon
            """, nativeQuery = true)
    List<Object[]> summarizeMenuSalesBetween(LocalDateTime from, LocalDateTime to);

    @Query(value = """
            SELECT CAST(h.NgayHD AS date) AS billDate,
                   COUNT(*) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) AS totalQuantity,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(m.Gia, 0)), 0) AS estimatedRevenue
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            LEFT JOIN MENU m ON m.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
              AND c.MaMon = :maMon
            GROUP BY CAST(h.NgayHD AS date)
            ORDER BY CAST(h.NgayHD AS date)
            """, nativeQuery = true)
    List<Object[]> summarizeMenuDailySalesByMaMonBetween(LocalDateTime from, LocalDateTime to, String maMon);

    @Query(value = """
            SELECT COUNT(*) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) AS totalQuantity,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(m.Gia, 0)), 0) AS estimatedRevenue
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            LEFT JOIN MENU m ON m.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
              AND c.MaMon = :maMon
            """, nativeQuery = true)
    Object[] summarizeMenuSalesByMaMonBetween(LocalDateTime from, LocalDateTime to, String maMon);

    @Query(value = """
            SELECT CAST(h.NgayHD AS date) AS billDate,
                   COUNT(*) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0)), 0) AS totalQuantity,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(m.Gia, 0)), 0) AS estimatedRevenue
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            LEFT JOIN MENU m ON m.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
            GROUP BY CAST(h.NgayHD AS date)
            ORDER BY CAST(h.NgayHD AS date)
            """, nativeQuery = true)
    List<Object[]> summarizeMenuDailySalesBetween(LocalDateTime from, LocalDateTime to);
}
