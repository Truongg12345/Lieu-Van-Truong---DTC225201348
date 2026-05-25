package com.restaurant.chatbot.controller;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Getter;

public class ChatDtos {

    public record ChatRequest(
            @NotBlank(message = "message khong duoc de trong")
            String message
    ) {
    }

    @Getter
    @Builder
    public static class ChatResponse {
        private boolean success;
        private String answer;
        private String errorCode;
        private String errorMessage;

        public static ChatResponse ok(String answer) {
            return ChatResponse.builder()
                    .success(true)
                    .answer(answer)
                    .build();
        }

        public static ChatResponse error(String code, String message) {
            return ChatResponse.builder()
                    .success(false)
                    .errorCode(code)
                    .errorMessage(message)
                    .build();
        }
    }
}
