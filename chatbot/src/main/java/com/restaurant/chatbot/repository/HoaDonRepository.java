package com.restaurant.chatbot.repository;

import com.restaurant.chatbot.model.HoaDonEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HoaDonRepository extends JpaRepository<HoaDonEntity, Integer> {
    @Query("""
            SELECT h
            FROM HoaDonEntity h
            WHERE h.soBan = :soBan
              AND h.trangThai = :trangThai
            ORDER BY h.soHd DESC
            """)
    Optional<HoaDonEntity> findTopBySoBanAndTrangThaiOrderBySoHdDesc(Integer soBan, String trangThai);

    List<HoaDonEntity> findBySoBanOrderBySoHdDesc(Integer soBan);

    List<HoaDonEntity> findByNgayHDBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT h.trangThai, COUNT(h), COALESCE(SUM(h.triGia), 0)
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
            GROUP BY h.trangThai
            """)
    List<Object[]> summarizeStatusBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT h.soBan, COUNT(h), COALESCE(SUM(h.triGia), 0)
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
              AND h.trangThai = :paidStatus
              AND h.soBan IS NOT NULL
            GROUP BY h.soBan
            ORDER BY COALESCE(SUM(h.triGia), 0) DESC
            """)
    List<Object[]> summarizePaidRevenueByTableBetween(LocalDateTime from, LocalDateTime to, String paidStatus);

    @Query("""
            SELECT AVG(h.triGia), COUNT(h)
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
              AND h.trangThai = :paidStatus
              AND h.triGia IS NOT NULL
            """)
    Object[] averagePaidBillAmountBetween(LocalDateTime from, LocalDateTime to, String paidStatus);

    @Query("""
            SELECT h
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
              AND h.trangThai = :paidStatus
              AND h.triGia IS NOT NULL
            ORDER BY h.triGia DESC, h.soHd DESC
            """)
    List<HoaDonEntity> findPaidBillsBetweenOrderByTriGiaDesc(
            LocalDateTime from,
            LocalDateTime to,
            String paidStatus,
            Pageable pageable);

    @Query("""
            SELECT h
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
              AND h.trangThai = :paidStatus
              AND h.triGia IS NOT NULL
            ORDER BY h.triGia ASC, h.soHd ASC
            """)
    List<HoaDonEntity> findPaidBillsBetweenOrderByTriGiaAsc(
            LocalDateTime from,
            LocalDateTime to,
            String paidStatus,
            Pageable pageable);

    @Query("""
            SELECT COUNT(h)
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
            """)
    long countByNgayHDBetweenExclusive(LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT h
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
              AND (:status IS NULL OR h.trangThai = :status)
            ORDER BY h.ngayHD DESC, h.soHd DESC
            """)
    List<HoaDonEntity> findByNgayHDBetweenAndOptionalStatus(
            LocalDateTime from,
            LocalDateTime to,
            String status,
            Pageable pageable);

    @Query("""
            SELECT COUNT(h)
            FROM HoaDonEntity h
            WHERE h.ngayHD >= :from
              AND h.ngayHD < :to
              AND (:status IS NULL OR h.trangThai = :status)
            """)
    long countByNgayHDBetweenAndOptionalStatus(LocalDateTime from, LocalDateTime to, String status);

    @Query(value = "SELECT SUM(TriGia) FROM HOADON WHERE CAST(NgayHD AS date) = CAST(GETDATE() AS date) AND TrangThai = N'\u0110\u00e3 tr\u1ea3'", nativeQuery = true)
    BigDecimal sumTodayRevenue();
}
