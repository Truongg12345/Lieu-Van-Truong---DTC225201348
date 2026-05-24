package com.restaurant.chatbot.repository;

import com.restaurant.chatbot.model.ChiTietMonEntity;
import com.restaurant.chatbot.model.ChiTietMonId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface ChiTietMonRepository extends JpaRepository<ChiTietMonEntity, ChiTietMonId> {

    List<ChiTietMonEntity> findByIdMaMon(String maMon);

    @Query("""
            SELECT DISTINCT c.id.tenNL
            FROM ChiTietMonEntity c
            WHERE LOWER(c.id.tenNL) LIKE CONCAT('%', LOWER(:keyword), '%')
            ORDER BY c.id.tenNL
            """)
    List<String> findDistinctIngredientNamesByKeyword(String keyword);

    @Query("""
            SELECT DISTINCT c.id.tenNL
            FROM ChiTietMonEntity c
            ORDER BY c.id.tenNL
            """)
    List<String> findDistinctIngredientNames();

    @Query(value = """
            SELECT CAST(h.NgayHD AS date) AS billDate,
                   COUNT(DISTINCT c.SoHD) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(ct.SoLuong, 0)), 0) AS estimatedUsage
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            JOIN CHITIETMON ct ON ct.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
              AND LOWER(ct.TenNL) = LOWER(:ingredient)
            GROUP BY CAST(h.NgayHD AS date)
            ORDER BY CAST(h.NgayHD AS date)
            """, nativeQuery = true)
    List<Object[]> summarizeIngredientDailyDemandBetween(LocalDateTime from, LocalDateTime to, String ingredient);

    @Query(value = """
            SELECT ct.TenNL,
                   COUNT(DISTINCT c.SoHD) AS totalOrders,
                   COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(ct.SoLuong, 0)), 0) AS estimatedUsage
            FROM CTHD c
            JOIN HOADON h ON h.SoHD = c.SoHD
            JOIN CHITIETMON ct ON ct.MaMon = c.MaMon
            WHERE h.NgayHD >= :from
              AND h.NgayHD < :to
            GROUP BY ct.TenNL
            ORDER BY COALESCE(SUM(COALESCE(c.SoLuong, 0) * COALESCE(ct.SoLuong, 0)), 0) DESC
            """, nativeQuery = true)
    List<Object[]> summarizeIngredientDemandBetween(LocalDateTime from, LocalDateTime to);
}
