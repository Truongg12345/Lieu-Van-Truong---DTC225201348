package com.restaurant.chatbot.repository;

import com.restaurant.chatbot.model.BanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BanRepository extends JpaRepository<BanEntity, Integer> {
    List<BanEntity> findByTrangThai(String trangThai);

    @Query("SELECT b.trangThai, COUNT(b) FROM BanEntity b GROUP BY b.trangThai")
    List<Object[]> countByStatus();
}
