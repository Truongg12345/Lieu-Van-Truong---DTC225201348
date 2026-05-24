package com.restaurant.chatbot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.restaurant.chatbot.model.NhanVienEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface NhanVienRepository extends JpaRepository<NhanVienEntity, String> {

    @Query("""
            SELECT n.chucVu, COUNT(n)
            FROM NhanVienEntity n
            GROUP BY n.chucVu
            """)
    List<Object[]> summarizeByRole();

    @Query("""
            SELECT n.fulltime, COUNT(n)
            FROM NhanVienEntity n
            GROUP BY n.fulltime
            """)
    List<Object[]> summarizeByWorkType();

    List<NhanVienEntity> findByNgayVaoLamBetween(LocalDate fromDate, LocalDate toDate);

    Optional<NhanVienEntity> findByMaNVIgnoreCase(String maNV);

    List<NhanVienEntity> findByTenNVContainingIgnoreCase(String tenNV);

    @Query("""
            SELECT n
            FROM NhanVienEntity n
            WHERE (:keyword IS NULL OR :keyword = '' OR
                   LOWER(n.maNV) LIKE CONCAT('%', LOWER(:keyword), '%') OR
                   LOWER(n.tenNV) LIKE CONCAT('%', LOWER(:keyword), '%') OR
                   LOWER(COALESCE(n.chucVu, '')) LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND (:role IS NULL OR :role = '' OR LOWER(COALESCE(n.chucVu, '')) = LOWER(:role))
              AND (:fulltime IS NULL OR n.fulltime = :fulltime)
            """)
    List<NhanVienEntity> search(
            @Param("keyword") String keyword,
            @Param("role") String role,
            @Param("fulltime") Boolean fulltime);
}
