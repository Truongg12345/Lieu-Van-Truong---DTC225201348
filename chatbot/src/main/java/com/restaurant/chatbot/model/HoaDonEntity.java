package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "HOADON")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HoaDonEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "SoHD")
    private Integer soHd;

    @Column(name = "TriGia")
    private BigDecimal triGia;

    @Column(name = "MaNV")
    private String maNV;

    @Column(name = "SoBan")
    private Integer soBan;

    @Column(name = "NgayHD")
    private LocalDateTime ngayHD;

    @Column(name = "TrangThai")
    private String trangThai;
}