package payments.bridge;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import java.util.function.Function;

/**
 * Mercado Pago does not sign QR notifications, so their content cannot be trusted.
 * The order is requested to the API, and the notification is accepted only if both agree.
 */
public final class MercadoPagoOrderVerifier implements WebhookVerifier {

    private final Function<String, Optional<JsonNode>> orderFinder;

    public MercadoPagoOrderVerifier(Function<String, Optional<JsonNode>> orderFinder) {
        this.orderFinder = orderFinder;
    }

    @Override
    public boolean isAuthentic(WebhookRequest request) {
        JsonNode notified = Json.parse(request.body()).path("data");
        String orderId = notified.path("id").asText();
        if (!orderId.matches("ORD[A-Z0-9]+")) { // it becomes part of a URL
            return false;
        }
        return orderFinder.apply(orderId)
                .filter(order -> agree(order, notified, "id"))
                .filter(order -> agree(order, notified, "status"))
                .filter(order -> agree(order, notified, "total_amount"))
                .isPresent();
    }

    private static boolean agree(JsonNode order, JsonNode notified, String field) {
        return order.path(field).isTextual() && order.path(field).equals(notified.path(field));
    }
}
