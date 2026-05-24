package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "BAN")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BanEntity {
    @Id
    @Column(name = "SoBan")
    private Integer soBan;

    @Column(name = "TrangThai")
    private String trangThai;
}
