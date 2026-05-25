package com.restaurant.chatbot.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RestaurantTopicGuardTest {

    private final RestaurantTopicGuard guard = new RestaurantTopicGuard();

    @Test
    void classifyTopic_shouldReturnOnTopic_whenMessageIsClearlyRestaurantDomain() {
        RestaurantTopicGuard.TopicDecision decision = guard.classifyTopic("Cho toi xem tinh trang ban va doanh thu hom nay");

        assertEquals(RestaurantTopicGuard.TopicDecision.ON_TOPIC, decision);
    }

    @Test
    void classifyTopic_shouldReturnOffTopic_whenMessageIsClearlyOutsideDomain() {
        RestaurantTopicGuard.TopicDecision decision = guard.classifyTopic("Thoi tiet hom nay o Ha Noi nhu the nao?");

        assertEquals(RestaurantTopicGuard.TopicDecision.OFF_TOPIC, decision);
    }

    @Test
    void classifyTopic_shouldReturnAmbiguous_whenMessageIsNearDomainButMissingEntities() {
        RestaurantTopicGuard.TopicDecision decision = guard.classifyTopic("Cho toi tong quan hom nay");

        assertEquals(RestaurantTopicGuard.TopicDecision.AMBIGUOUS, decision);
    }

    @Test
    void classifyTopic_shouldHandleDiacriticsAndNoise() {
        String message = "   T\u00ccNH   TR\u1ea0NG   B\u1ebeP   v\u00e0   t\u1ed3n kho  ? ";
        RestaurantTopicGuard.TopicDecision decision = guard.classifyTopic(message);

        assertEquals(RestaurantTopicGuard.TopicDecision.ON_TOPIC, decision);
    }
}
