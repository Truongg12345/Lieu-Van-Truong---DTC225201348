package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "TAIKHOAN")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaiKhoanEntity {
    @Id
    @Column(name = "ID")
    private String id;

    @Column(name = "MatKhau")
    private String matKhau;

    @Column(name = "Quyen")
    private String quyen;

    @Column(name = "MaNV")
    private String maNV;

    @Lob
    @Column(name = "AnhDaiDien")
    private byte[] anhDaiDien;
}
