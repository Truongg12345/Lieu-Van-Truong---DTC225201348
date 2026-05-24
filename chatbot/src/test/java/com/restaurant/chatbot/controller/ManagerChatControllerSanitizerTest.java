package com.restaurant.chatbot.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ManagerChatControllerSanitizerTest {

    @Test
    void sanitizeToPlainText_shouldRemoveMarkdownSyntax() {
        String markdown = """
                ## Tong quan
                - Doanh thu: **1200000**
                - Xem [chi tiet](https://example.com)
                > Ghi chu quan trong
                """;

        String plain = ManagerChatController.sanitizeToPlainText(markdown);

        assertFalse(plain.contains("#"));
        assertFalse(plain.contains("**"));
        assertFalse(plain.contains("["));
        assertFalse(plain.contains("]("));
        assertFalse(plain.contains(">"));
        assertEquals("Tong quan\nDoanh thu: 1200000\nXem chi tiet\nGhi chu quan trong", plain);
    }

    @Test
    void sanitizeToPlainText_shouldKeepRegularText() {
        String plain = ManagerChatController.sanitizeToPlainText("Tong quan: doanh thu on dinh\nCanh bao: khong co");

        assertEquals("Tong quan: doanh thu on dinh\nCanh bao: khong co", plain);
    }

    @Test
    void sanitizeToPlainText_shouldReturnBlank_whenInputContainsOnlyMarkdownArtifacts() {
        String plain = ManagerChatController.sanitizeToPlainText("```json\n{\"a\":1}\n```\n###\n- ");

        assertEquals("", plain);
    }
}
