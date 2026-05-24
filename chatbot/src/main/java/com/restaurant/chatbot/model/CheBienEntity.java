package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "CHEBIEN")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheBienEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaDatDon")
    private Long maDatDon;

    @Column(name = "MaMon")
    private String maMon;

    @Column(name = "SoBan")
    private Integer soBan;

    @Column(name = "SoLuong")
    private Integer soLuong;

    @Column(name = "NgayCB")
    private LocalDateTime ngayCB;

    @Column(name = "TrangThai")
    private String trangThai;
}
