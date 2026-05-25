package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "MENU")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuEntity {
    @Id
    @Column(name = "MaMon")
    private String maMon;

    @Column(name = "TenMon")
    private String tenMon;

    @Column(name = "Gia")
    private BigDecimal gia;

    @Lob
    @Column(name = "AnhMonAn")
    private byte[] anhMonAn;

    @Column(name = "ThoiGianLam")
    private Integer thoiGianLam;
}