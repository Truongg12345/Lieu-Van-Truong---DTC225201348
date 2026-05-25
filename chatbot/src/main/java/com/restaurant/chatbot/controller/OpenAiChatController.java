package com.restaurant.chatbot.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class OpenAiChatController {

    private final ChatClient chatClient;

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        String answer = chatClient.prompt()
                .system("Ban la tro ly nha hang. Tra loi ngan gon, dung trong tam.")
                .user(request.message())
                .call()
                .content();

        return new ChatResponse(answer == null ? "" : answer);
    }

    public record ChatRequest(@NotBlank(message = "message khong duoc de trong") String message) {
    }

    public record ChatResponse(String answer) {
    }
}

@Configuration
class OpenAiChatClientConfig {

    @Bean
    ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }
}

