package com.restaurant.chatbot.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.restaurant.chatbot.model.TaiKhoanEntity;

public interface TaiKhoanRepository extends JpaRepository<TaiKhoanEntity, String> {

}
