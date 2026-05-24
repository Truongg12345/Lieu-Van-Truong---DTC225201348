package com.restaurant.chatbot.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Component
public class RestaurantTopicGuard {

    private static final List<String> DOMAIN_ENTITIES = List.of(
            "nha hang", "quan an", "restaurant",
            "ban", "so ban", "ban trong", "dat ban",
            "menu", "mon", "ma mon", "gia mon",
            "hoa don", "bill", "thanh toan", "doanh thu",
            "kho", "ton kho", "nguyen lieu", "nhap hang",
            "bep", "che bien", "don cho", "phuc vu",
            "nhan vien", "ca lam", "cham cong", "quan ly");

    private static final List<String> DOMAIN_INTENTS = List.of(
            "tong quan", "dashboard", "tinh trang", "canh bao", "qua tai",
            "bao cao", "thong ke", "bao nhieu", "liet ke", "xem", "kiem tra");

    private static final List<String> OUT_OF_DOMAIN_SIGNALS = List.of(
            "thoi tiet", "bong da", "chung khoan", "bitcoin", "crypto",
            "lap trinh", "viet code", "toan hoc", "vat ly", "hoa hoc",
            "lich su", "dia ly", "du lich", "phim", "am nhac", "game");

    public TopicDecision classifyTopic(String message) {
        if (message == null || message.isBlank()) {
            return TopicDecision.OFF_TOPIC;
        }

        String normalized = normalize(message);
        if (normalized.isBlank()) {
            return TopicDecision.OFF_TOPIC;
        }

        int entityHits = countHits(normalized, DOMAIN_ENTITIES);
        int intentHits = countHits(normalized, DOMAIN_INTENTS);
        int outHits = countHits(normalized, OUT_OF_DOMAIN_SIGNALS);

        boolean hasRestaurantAnchor = containsAny(normalized, List.of("nha hang", "quan an", "restaurant"));
        boolean clearOnTopic = entityHits >= 2
                || (entityHits >= 1 && intentHits >= 1)
                || (hasRestaurantAnchor && (entityHits >= 1 || intentHits >= 1));

        if (clearOnTopic && outHits == 0) {
            return TopicDecision.ON_TOPIC;
        }

        if (outHits >= 2 && entityHits == 0 && !hasRestaurantAnchor) {
            return TopicDecision.OFF_TOPIC;
        }
        if (outHits >= 1 && entityHits == 0 && intentHits == 0 && !hasRestaurantAnchor) {
            return TopicDecision.OFF_TOPIC;
        }

        if (entityHits == 0 && intentHits == 0) {
            return TopicDecision.OFF_TOPIC;
        }

        return TopicDecision.AMBIGUOUS;
    }

    public boolean isRestaurantTopic(String message) {
        return classifyTopic(message) == TopicDecision.ON_TOPIC;
    }

    private int countHits(String text, List<String> keywords) {
        int hits = 0;
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                hits++;
            }
        }
        return hits;
    }

    private boolean containsAny(String text, List<String> keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String value) {
        String lowered = value.toLowerCase(Locale.ROOT).trim();
        String noDiacritics = Normalizer.normalize(lowered, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('\u0111', 'd');
        return noDiacritics
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public enum TopicDecision {
        ON_TOPIC,
        AMBIGUOUS,
        OFF_TOPIC
    }
}
