package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "CHITIETNHAP")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChiTietNhapEntity {
    @Id
    @Column(name = "MaNhap")
    private String maNhap;

    @Column(name = "TenSanPham")
    private String tenSanPham;

    @Column(name = "DonVi")
    private String donVi;

    @Column(name = "DonGia")
    private BigDecimal donGia;

    @Column(name = "SoLuong")
    private Double soLuong;

    @Column(name = "NgayNhap")
    private LocalDateTime ngayNhap;

    @Column(name = "NguonNhap")
    private String nguonNhap;

    @Column(name = "LienLac")
    private String lienLac;
}
