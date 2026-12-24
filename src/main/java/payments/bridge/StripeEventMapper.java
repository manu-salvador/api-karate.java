package payments.bridge;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;
import java.util.Optional;
import payments.bridge.PaymentEvent.Type;

public final class StripeEventMapper implements EventMapper {

    @Override
    public Optional<PaymentEvent> map(String body) {
        JsonNode event = Json.parse(body);
        JsonNode object = event.path("data").path("object");
        return switch (Json.text(event, "type")) {
            case "payment_intent.succeeded" ->
                    Optional.of(toEvent(event, object, Type.APPROVED, "id", "amount_received"));
            case "payment_intent.payment_failed" ->
                    Optional.of(toEvent(event, object, Type.FAILED, "id", "amount"));
            // A refund can also be created as pending: it only counts once the money is returned.
            case "refund.created" -> "succeeded".equals(object.path("status").asText())
                    ? Optional.of(toEvent(event, object, Type.REFUNDED, "payment_intent", "amount"))
                    : Optional.empty();
            default -> Optional.empty();
        };
    }

    private static PaymentEvent toEvent(
            JsonNode event, JsonNode object, Type type, String paymentField, String amountField) {
        return new PaymentEvent(
                Json.text(event, "id"),
                "stripe",
                type,
                Json.text(object, paymentField),
                Json.wholeNumber(object, amountField),
                Json.text(object, "currency").toUpperCase(Locale.ROOT));
    }
}
