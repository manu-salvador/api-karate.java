package payments.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import payments.bridge.PaymentEvent.Type;
import payments.config.EnvConfig;
import payments.support.KafkaEventReader;

class KafkaEventPublisherTest {

    @Test
    @Tag("kafka")
    void publishesTheEventsOfAPaymentInOrder() {
        EnvConfig config = EnvConfig.load(EnvConfig.selectedEnvironment());
        String servers = config.get("KAFKA_BOOTSTRAP_SERVERS");
        String topic = config.get("KAFKA_TOPIC");
        String paymentId = "test-" + UUID.randomUUID();

        try (var publisher = new KafkaEventPublisher(servers, topic)) {
            publisher.publish(new PaymentEvent("evt_1", "stripe", Type.APPROVED, paymentId, 2500, "USD"));
            publisher.publish(new PaymentEvent("evt_2", "stripe", Type.REFUNDED, paymentId, 1000, "USD"));
        }

        var events = new KafkaEventReader(servers, topic).waitForEvents(paymentId, 2, Duration.ofSeconds(15));
        assertEquals(2, events.size());
        assertEquals(Json.parse("""
                {"eventId":"evt_1","provider":"stripe","type":"APPROVED",
                 "paymentId":"%s","amountMinor":2500,"currency":"USD"}""".formatted(paymentId)),
                Json.parse(events.get(0)));
        assertEquals("REFUNDED", Json.parse(events.get(1)).path("type").asText());
    }

    @Test
    void failsWhenKafkaIsNotAvailable() {
        try (var publisher = new KafkaEventPublisher("localhost:1", "payments.test")) {
            var event = new PaymentEvent("evt_1", "stripe", Type.APPROVED, "pi_1", 2500, "USD");
            assertThrows(IllegalStateException.class, () -> publisher.publish(event));
        }
    }
}
