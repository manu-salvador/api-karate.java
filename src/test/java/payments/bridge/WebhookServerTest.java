package payments.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import payments.bridge.PaymentEvent.Type;

/** Exercises the HTTP contract with simple stand-ins for the provider and for Kafka. */
class WebhookServerTest {

    private final List<String> published = new CopyOnWriteArrayList<>();
    private final AtomicBoolean brokerDown = new AtomicBoolean();
    private WebhookServer server;

    @BeforeEach
    void startServer() throws IOException {
        EventMapper mapper = body -> switch (body) {
            case "irrelevant" -> Optional.empty();
            case "malformed" -> throw new IllegalArgumentException("malformed");
            default -> Optional.of(new PaymentEvent(body, "test", Type.APPROVED, "p1", 100, "USD"));
        };
        EventPublisher publisher = event -> {
            if (brokerDown.get()) {
                throw new IllegalStateException("The broker is down (expected in this test)");
            }
            published.add(event.eventId());
        };
        WebhookVerifier verifier = request -> request.header("X-Signature").equals("valid");
        server = new WebhookServer(0, Map.of("test", new WebhookProcessor(verifier, mapper, publisher)));
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.close();
    }

    @Test
    void publishesARepeatedNotificationOnlyOnce() throws Exception {
        assertEquals("200 published", post("test", "valid", "evt_1"));
        assertEquals("200 duplicate", post("test", "valid", "evt_1"));
        assertEquals("200 published", post("test", "valid", "evt_2"));
        assertEquals(List.of("evt_1", "evt_2"), published);
    }

    @Test
    void neverPublishesAnUnverifiedNotification() throws Exception {
        assertEquals("401 rejected", post("test", "forged", "evt_1"));
        assertEquals(List.of(), published);
    }

    @Test
    void answersIrrelevantAndMalformedNotifications() throws Exception {
        assertEquals("200 ignored", post("test", "valid", "irrelevant"));
        assertEquals("400 invalid_notification", post("test", "valid", "malformed"));
        assertEquals("404 unknown_provider", post("other", "valid", "evt_1"));
        assertEquals(List.of(), published);
    }

    @Test
    void acceptsTheRetryAfterAFailedDelivery() throws Exception {
        brokerDown.set(true);
        assertEquals("503 try_again", post("test", "valid", "evt_1"));
        brokerDown.set(false);
        assertEquals("200 published", post("test", "valid", "evt_1"));
        assertEquals(List.of("evt_1"), published);
    }

    private String post(String provider, String signature, String body) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + server.port() + "/webhooks/" + provider);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("X-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        return response.statusCode() + " " + Json.parse(response.body()).path("result").asText();
    }
}
