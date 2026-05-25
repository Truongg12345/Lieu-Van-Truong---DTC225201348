package com.restaurant.chatbot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChiTietMonId implements Serializable {
    @Column(name = "MaMon")
    private String maMon;

    @Column(name = "TenNL")
    private String tenNL;
}