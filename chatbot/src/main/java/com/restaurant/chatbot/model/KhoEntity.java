package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "KHO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KhoEntity {
    @Id
    @Column(name = "TenSanPham")
    private String tenSanPham;

    @Column(name = "TonDu")
    private Double tonDu;

    @Column(name = "DonVi")
    private String donVi;

    @Column(name = "DonGia")
    private BigDecimal donGia;

    @Column(name = "Xoa")
    private Boolean xoa;
}

