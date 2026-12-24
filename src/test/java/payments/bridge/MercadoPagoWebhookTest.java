package payments.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import payments.bridge.PaymentEvent.Type;

class MercadoPagoWebhookTest {

    private final MercadoPagoEventMapper mapper = new MercadoPagoEventMapper();

    @Test
    void acceptsANotificationThatMatchesTheOrder() {
        assertTrue(verify(notification("order.processed", "processed", "150.00"), "processed", "150.00"));
    }

    @Test
    void rejectsAPaymentThatNeverHappened() {
        assertFalse(verify(notification("order.processed", "processed", "150.00"), "created", "150.00"));
    }

    @Test
    void rejectsAnAlteredAmount() {
        assertFalse(verify(notification("order.processed", "processed", "999.00"), "processed", "150.00"));
    }

    @Test
    void rejectsAnUnknownOrder() {
        var verifier = new MercadoPagoOrderVerifier(id -> Optional.empty());
        assertFalse(verifier.isAuthentic(request(notification("order.processed", "processed", "150.00"))));
    }

    @Test
    void doesNotRequestAnUnsafeOrderId() {
        var verifier = new MercadoPagoOrderVerifier(id -> fail("The API must not be called"));
        String body = notification("order.processed", "processed", "150.00").replace("ORDTST1", "../users/me");
        assertFalse(verifier.isAuthentic(request(body)));
    }

    @Test
    void mapsEachOrderStatus() {
        assertEquals(event("order.processed", Type.APPROVED), map("order.processed", "processed"));
        assertEquals(event("order.refunded", Type.REFUNDED), map("order.refunded", "refunded"));
        assertEquals(event("order.canceled", Type.CANCELED), map("order.canceled", "canceled"));
        assertEquals(Optional.empty(), map("order.expired", "expired"));
    }

    @Test
    void rejectsAnActionThatContradictsTheStatus() {
        assertThrows(IllegalArgumentException.class, () -> map("order.processed", "canceled"));
    }

    private Optional<PaymentEvent> map(String action, String status) {
        return mapper.map(notification(action, status, "150.50"));
    }

    private static Optional<PaymentEvent> event(String action, Type type) {
        return Optional.of(new PaymentEvent("ORDTST1:" + action, "mercadopago", type, "ORDTST1", 15050, "ARS"));
    }

    private static boolean verify(String body, String realStatus, String realAmount) {
        String order = notification("", realStatus, realAmount);
        return new MercadoPagoOrderVerifier(id -> Optional.of(Json.parse(order).path("data")))
                .isAuthentic(request(body));
    }

    private static WebhookRequest request(String body) {
        return new WebhookRequest(Map.of(), body);
    }

    private static String notification(String action, String status, String amount) {
        return """
                {"action":"%s","type":"order","data":{"id":"ORDTST1","status":"%s","total_amount":"%s"}}"""
                .formatted(action, status, amount);
    }
}
