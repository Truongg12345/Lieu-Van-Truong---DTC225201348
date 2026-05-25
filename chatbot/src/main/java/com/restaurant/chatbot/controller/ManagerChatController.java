package com.restaurant.chatbot.controller;

import com.restaurant.chatbot.service.RestaurantManagerTools;
import com.restaurant.chatbot.service.RestaurantTopicGuard;
import jakarta.validation.Valid;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/manager/chat")
public class ManagerChatController {

    private static final String OFF_TOPIC_MSG = "Chỉ hỗ trợ những câu hỏi liên quan đến quản lý nhà hàng.";

    private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[(.*?)\\]\\(.*?\\)");
    private static final Pattern HEADING_AND_QUOTE = Pattern.compile("^\\s*[#>]+[ \\t]*", Pattern.MULTILINE);
    private static final Pattern MULTIPLE_NEWLINES = Pattern.compile("\\n{3,}");
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("[ \\t]{2,}");

    private final ChatClient chatClient;
    private final RestaurantManagerTools restaurantManagerTools;
    private final RestaurantTopicGuard topicGuard;

    public ManagerChatController(ChatClient.Builder chatClientBuilder,
            RestaurantManagerTools restaurantManagerTools,
            RestaurantTopicGuard topicGuard) {
        this.restaurantManagerTools = restaurantManagerTools;
        this.topicGuard = topicGuard;
        this.chatClient = chatClientBuilder.build();
    }

    @PostMapping
    public ChatDtos.ChatResponse chat(@Valid @RequestBody ChatDtos.ChatRequest request) {
        RestaurantTopicGuard.TopicDecision decision = topicGuard.classifyTopic(request.message());

        if (decision == RestaurantTopicGuard.TopicDecision.OFF_TOPIC) {
            return ChatDtos.ChatResponse.error("OFF_TOPIC", OFF_TOPIC_MSG);
        }

        String rawAnswer = fetchRawAnswer(request.message());

        if (rawAnswer == null || rawAnswer.isBlank()) {
            return ChatDtos.ChatResponse.error("EMPTY_ANSWER", "Không nhận được phản hồi từ AI.");
        }

        if ("ERROR_OFF_TOPIC".equalsIgnoreCase(rawAnswer.trim())) {
            return ChatDtos.ChatResponse.error("OFF_TOPIC", OFF_TOPIC_MSG);
        }

        String answer = sanitizeToPlainText(rawAnswer);
        if (answer.isBlank()) {
            return ChatDtos.ChatResponse.error("EMPTY_ANSWER", "Không nhận được phản hồi hợp lệ từ AI.");
        }

        return ChatDtos.ChatResponse.ok(answer);
    }

    String fetchRawAnswer(String message) {
        return chatClient.prompt()
                .system("""
                        Bạn là trợ lý AI quản lý nhà hàng chuyên nghiệp.

                        QUY TẮC NGHIỆP VỤ:
                        1. Chỉ trả lời câu hỏi về quản lý nhà hàng (bàn, món ăn, kho, doanh thu, nhân viên).
                        2. Ưu tiên gọi tools để lấy dữ liệu thực tế.
                        3. KHÔNG tự suy đoán hoặc bịa ra số liệu. Nếu không thấy dữ liệu từ tool, hãy báo: "Không có dữ liệu phù hợp trong hệ thống."
                        4. Nếu câu hỏi của người dùng chưa rõ ràng, hãy lịch sự yêu cầu họ cung cấp thêm thông tin để bạn hỗ trợ chính xác hơn.
                        5. Nếu câu hỏi hoàn toàn không liên quan đến nhà hàng, trả về đúng chuỗi: ERROR_OFF_TOPIC

                        QUY TẮC ĐỊNH DẠNG (Cho WPF hiển thị):
                        - Trả lời bằng tiếng Việt CÓ DẤU đầy đủ.
                        - TUYỆT ĐỐI KHÔNG dùng Markdown (*, **, #, `, >).
                        - Dùng xuống dòng (\\n) để chia ý. Dùng "- " để liệt kê.
                        - Các mục chính viết IN HOA kèm dấu hai chấm (ví dụ: TỔNG QUAN:, CHI TIẾT:).
                        """)
                .user(message)
                .tools(restaurantManagerTools)
                .call()
                .content();
    }

    static String sanitizeToPlainText(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }

        String text = input.replace("\r\n", "\n").replace("\r", "\n");
        text = MARKDOWN_LINK.matcher(text).replaceAll("$1");
        text = HEADING_AND_QUOTE.matcher(text).replaceAll("");
        text = text.replace("**", "")
                .replace("__", "")
                .replace("~~", "")
                .replace("`", "")
                .replace("*", "");
        text = MULTIPLE_SPACES.matcher(text).replaceAll(" ");
        text = MULTIPLE_NEWLINES.matcher(text).replaceAll("\n\n");

        return text.trim();
    }
}