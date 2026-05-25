package com.restaurant.chatbot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.restaurant.chatbot.model.MenuEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface MenuRepository extends JpaRepository<MenuEntity, String> {
    @Query("SELECT m FROM MenuEntity m " +
           "WHERE (:keyword IS NULL OR :keyword = '' OR LOWER(m.tenMon) LIKE CONCAT('%', LOWER(:keyword), '%')) " +
           "AND (:minPrice IS NULL OR m.gia >= :minPrice) " +
           "AND (:maxPrice IS NULL OR m.gia <= :maxPrice)")
    List<MenuEntity> search(@Param("keyword") String keyword,
                            @Param("minPrice") BigDecimal minPrice,
                            @Param("maxPrice") BigDecimal maxPrice);

    List<MenuEntity> findByMaMonIn(List<String> maMons);

    Optional<MenuEntity> findByMaMonIgnoreCase(String maMon);

    List<MenuEntity> findByTenMonContainingIgnoreCase(String tenMon);

    long countByThoiGianLamIsNull();

    @Query("""
            SELECT AVG(m.gia), MIN(m.gia), MAX(m.gia)
            FROM MenuEntity m
            WHERE m.gia IS NOT NULL
            """)
    Object[] summarizePriceStats();

    @Query("""
            SELECT AVG(m.thoiGianLam), MIN(m.thoiGianLam), MAX(m.thoiGianLam), COUNT(m.thoiGianLam)
            FROM MenuEntity m
            WHERE m.thoiGianLam IS NOT NULL
            """)
    Object[] summarizePrepTimeStats();
}
