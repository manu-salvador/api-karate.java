package payments.bridge;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.Optional;
import payments.bridge.PaymentEvent.Type;

public final class MercadoPagoEventMapper implements EventMapper {

    /** Notifications do not include the currency; accounts from Argentina only operate in pesos. */
    private static final String CURRENCY = "ARS";

    @Override
    public Optional<PaymentEvent> map(String body) {
        JsonNode notification = Json.parse(body);
        String action = Json.text(notification, "action");
        return switch (action) {
            case "order.processed" -> Optional.of(toEvent(notification, action, "processed", Type.APPROVED));
            case "order.refunded" -> Optional.of(toEvent(notification, action, "refunded", Type.REFUNDED));
            case "order.canceled" -> Optional.of(toEvent(notification, action, "canceled", Type.CANCELED));
            default -> Optional.empty();
        };
    }

    private static PaymentEvent toEvent(JsonNode notification, String action, String status, Type type) {
        JsonNode order = notification.path("data");
        // The status is what gets verified against the API, so the action must match it.
        if (!status.equals(Json.text(order, "status"))) {
            throw new IllegalArgumentException("The action does not match the order status");
        }
        String orderId = Json.text(order, "id");
        return new PaymentEvent(
                orderId + ":" + action, // notifications have no identifier of their own
                "mercadopago",
                type,
                orderId,
                toMinorUnits(Json.text(order, "total_amount")),
                CURRENCY);
    }

    private static long toMinorUnits(String amount) {
        try {
            return new BigDecimal(amount).movePointRight(2).longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("Invalid amount");
        }
    }
}
