package com.restaurant.chatbot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CthdId implements Serializable {
    @Column(name = "SoHD")
    private Integer soHd;

    @Column(name = "MaMon")
    private String maMon;
}