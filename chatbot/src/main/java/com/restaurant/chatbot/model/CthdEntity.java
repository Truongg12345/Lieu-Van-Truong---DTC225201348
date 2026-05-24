package com.restaurant.chatbot.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "CTHD")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CthdEntity {
    @EmbeddedId
    private CthdId id;

    @Column(name = "SoLuong")
    private Integer soLuong;
}