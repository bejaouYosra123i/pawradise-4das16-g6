package com.pawradise.lostandfoundservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RescueReferralEventSerializationTest {

    private static final List<String> CONSUMER_FIELDS = List.of(
            "reportId", "animalType", "breed", "color", "description", "photoUrl",
            "city", "locationAddress", "reporterName", "reporterPhone", "injured", "requestedAt");

    @Autowired
    private MessageConverter jsonMessageConverter;

    @Test
    void serializesAllFieldsExpectedByAnimalRescueConsumer() {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 27, 9, 30, 15);
        RescueReferralEvent event = new RescueReferralEvent(
                42L,                       // foundReportId (legacy field)
                7L,                        // animalId
                "DOG",                     // animalType
                "Alice",                   // reporterName
                "0550000000",              // reporterPhone
                "Bleeding paw",            // description
                "/lost-found/api/uploads/photo.jpg", // photoUrl
                "Tunis (36.8, 10.1)",      // locationAddress
                "CRITICAL",                // urgencyLevel
                85,                        // urgencyScore
                List.of("severe injury keywords (+25)"), // urgencyReasons
                36.8,                      // latitude
                10.1,                      // longitude
                LocalDate.of(2026, 12, 26),// foundDate
                42L,                       // reportId
                "Labrador",                // breed
                "Golden",                  // color
                "Tunis",                   // city
                true,                      // injured
                requestedAt);              // requestedAt

        Message message = jsonMessageConverter.toMessage(event, new MessageProperties());
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        JsonNode root = JsonMapper.builder().build().readTree(json);

        for (String field : CONSUMER_FIELDS) {
            assertThat(root.has(field)).as("JSON must contain field '%s' in %s", field, json).isTrue();
        }
        assertThat(root.get("reportId").asLong()).isEqualTo(42L);
        assertThat(root.get("animalType").asString()).isEqualTo("DOG");
        assertThat(root.get("breed").asString()).isEqualTo("Labrador");
        assertThat(root.get("color").asString()).isEqualTo("Golden");
        assertThat(root.get("city").asString()).isEqualTo("Tunis");
        assertThat(root.get("injured").asBoolean()).isTrue();
        assertThat(root.get("requestedAt").asString()).isEqualTo("2026-12-27T09:30:15");

        // animal-rescue-service uses TypePrecedence.INFERRED, so its listener ignores the
        // producer's __TypeId__ header and deserializes into the consumer's own record type.
        message.getMessageProperties().getHeaders().keySet().removeIf(key -> key.startsWith("__TypeId__"));
        message.getMessageProperties().setInferredArgumentType(ConsumerRescueReferralEvent.class);
        Object decoded = jsonMessageConverter.fromMessage(message);
        assertThat(decoded).isInstanceOf(ConsumerRescueReferralEvent.class);
        ConsumerRescueReferralEvent consumerEvent = (ConsumerRescueReferralEvent) decoded;
        assertThat(consumerEvent.reportId()).isEqualTo(42L);
        assertThat(consumerEvent.animalType()).isEqualTo("DOG");
        assertThat(consumerEvent.breed()).isEqualTo("Labrador");
        assertThat(consumerEvent.color()).isEqualTo("Golden");
        assertThat(consumerEvent.description()).isEqualTo("Bleeding paw");
        assertThat(consumerEvent.photoUrl()).isEqualTo("/lost-found/api/uploads/photo.jpg");
        assertThat(consumerEvent.city()).isEqualTo("Tunis");
        assertThat(consumerEvent.locationAddress()).isEqualTo("Tunis (36.8, 10.1)");
        assertThat(consumerEvent.reporterName()).isEqualTo("Alice");
        assertThat(consumerEvent.reporterPhone()).isEqualTo("0550000000");
        assertThat(consumerEvent.injured()).isTrue();
        assertThat(consumerEvent.requestedAt()).isEqualTo(requestedAt);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ConsumerRescueReferralEvent(
            Long reportId,
            String animalType,
            String breed,
            String color,
            String description,
            String photoUrl,
            String city,
            String locationAddress,
            String reporterName,
            String reporterPhone,
            Boolean injured,
            LocalDateTime requestedAt
    ) {}
}
