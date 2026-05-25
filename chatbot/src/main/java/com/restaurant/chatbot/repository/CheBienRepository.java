package com.restaurant.chatbot.repository;

import com.restaurant.chatbot.model.CheBienEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface CheBienRepository extends JpaRepository<CheBienEntity, Long> {
    List<CheBienEntity> findByNgayCBBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT c.trangThai, COUNT(c)
            FROM CheBienEntity c
            WHERE c.ngayCB >= :from
              AND c.ngayCB < :to
            GROUP BY c.trangThai
            """)
    List<Object[]> summarizeStatusBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT c.maMon, COUNT(c), COALESCE(SUM(c.soLuong), 0)
            FROM CheBienEntity c
            WHERE c.ngayCB >= :from
              AND c.ngayCB < :to
            GROUP BY c.maMon
            """)
    List<Object[]> summarizeByMaMonBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT c.soBan, COUNT(c)
            FROM CheBienEntity c
            WHERE c.ngayCB >= :from
              AND c.ngayCB < :to
              AND c.soBan IS NOT NULL
            GROUP BY c.soBan
            """)
    List<Object[]> summarizeByTableBetween(LocalDateTime from, LocalDateTime to);
}
