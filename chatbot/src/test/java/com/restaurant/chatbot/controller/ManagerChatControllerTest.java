package com.restaurant.chatbot.controller;

import com.restaurant.chatbot.service.RestaurantManagerTools;
import com.restaurant.chatbot.service.RestaurantTopicGuard;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;

class ManagerChatControllerTest {

    private final ChatClient.Builder chatClientBuilder = mock(ChatClient.Builder.class);
    private final RestaurantManagerTools restaurantManagerTools = mock(RestaurantManagerTools.class);
    private final RestaurantTopicGuard topicGuard = new RestaurantTopicGuard();

    @Test
    void chat_shouldReturnOffTopicError_whenGuardClassifiesOffTopic() {
        ManagerChatController controller = new ManagerChatController(chatClientBuilder, restaurantManagerTools, topicGuard) {
            @Override
            String fetchRawAnswer(String message) {
                fail("fetchRawAnswer should not be called for OFF_TOPIC");
                return "";
            }
        };

        ChatDtos.ChatResponse response = controller.chat(new ChatDtos.ChatRequest("Thoi tiet hom nay the nao?"));

        assertFalse(response.isSuccess());
        assertEquals("OFF_TOPIC", response.getErrorCode());
        assertEquals("Chi ho tro cau hoi lien quan den quan ly nha hang.", response.getErrorMessage());
    }

    @Test
    void chat_shouldReturnClarificationText_whenGuardClassifiesAmbiguous() {
        ManagerChatController controller = new ManagerChatController(chatClientBuilder, restaurantManagerTools, topicGuard) {
            @Override
            String fetchRawAnswer(String message) {
                fail("fetchRawAnswer should not be called for AMBIGUOUS");
                return "";
            }
        };

        ChatDtos.ChatResponse response = controller.chat(new ChatDtos.ChatRequest("Cho toi tong quan hom nay"));

        assertTrue(response.isSuccess());
        assertEquals("Cau hoi chua ro pham vi nha hang. Vui long neu ro ban, bep, hoa don, doanh thu, kho hoac nhan su de toi ho tro chinh xac.", response.getAnswer());
    }

    @Test
    void chat_shouldSanitizeMarkdownToPlainText_whenOnTopic() {
        ManagerChatController controller = new ManagerChatController(chatClientBuilder, restaurantManagerTools, topicGuard) {
            @Override
            String fetchRawAnswer(String message) {
                return "## Tong quan\n- Doanh thu: **1500000**\n- Xem [chi tiet](https://example.com)";
            }
        };

        ChatDtos.ChatResponse response = controller.chat(new ChatDtos.ChatRequest("Cho toi tinh trang ban va doanh thu hom nay"));

        assertTrue(response.isSuccess());
        assertEquals("Tong quan\nDoanh thu: 1500000\nXem chi tiet", response.getAnswer());
    }

    @Test
    void chat_shouldMapModelOffTopicSignalToError() {
        ManagerChatController controller = new ManagerChatController(chatClientBuilder, restaurantManagerTools, topicGuard) {
            @Override
            String fetchRawAnswer(String message) {
                return "ERROR_OFF_TOPIC";
            }
        };

        ChatDtos.ChatResponse response = controller.chat(new ChatDtos.ChatRequest("Cho toi xem doanh thu hom nay"));

        assertFalse(response.isSuccess());
        assertEquals("OFF_TOPIC", response.getErrorCode());
    }

    @Test
    void chat_shouldReturnEmptyAnswerError_whenSanitizedTextBecomesBlank() {
        ManagerChatController controller = new ManagerChatController(chatClientBuilder, restaurantManagerTools, topicGuard) {
            @Override
            String fetchRawAnswer(String message) {
                return "```json\n{\"a\":1}\n```";
            }
        };

        ChatDtos.ChatResponse response = controller.chat(new ChatDtos.ChatRequest("Cho toi xem doanh thu hom nay"));

        assertFalse(response.isSuccess());
        assertEquals("EMPTY_ANSWER", response.getErrorCode());
        assertEquals("Khong nhan duoc phan hoi hop le tu AI.", response.getErrorMessage());
    }
}
