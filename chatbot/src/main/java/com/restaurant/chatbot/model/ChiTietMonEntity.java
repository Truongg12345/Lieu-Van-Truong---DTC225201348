package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "CHITIETMON")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChiTietMonEntity {
    @EmbeddedId
    private ChiTietMonId id;

    @Column(name = "SoLuong")
    private Double soLuong;
}
