package com.restaurant.chatbot.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.restaurant.chatbot.model.KhoEntity;

import java.util.List;
import java.util.Optional;

public interface KhoRepository extends JpaRepository<KhoEntity, String> {
    Optional<KhoEntity> findByTenSanPhamIgnoreCase(String tenSanPham);

    List<KhoEntity> findByXoaFalseOrXoaIsNull();

    @org.springframework.data.jpa.repository.Query("""
            SELECT COUNT(k)
            FROM KhoEntity k
            WHERE k.xoa = false OR k.xoa IS NULL
            """)
    long countActiveItems();

    @org.springframework.data.jpa.repository.Query("""
            SELECT COALESCE(SUM(COALESCE(k.tonDu, 0) * COALESCE(k.donGia, 0)), 0)
            FROM KhoEntity k
            WHERE k.xoa = false OR k.xoa IS NULL
            """)
    java.math.BigDecimal sumEstimatedStockValue();
}
