package payments.bridge;

/**
 * A payment change, in the same format for every provider.
 *
 * @param eventId     identifies the notification, so that repeated ones can be discarded
 * @param paymentId   identifier of the payment at the provider
 * @param amountMinor amount in the smallest unit of the currency (cents)
 */
public record PaymentEvent(
        String eventId, String provider, Type type, String paymentId, long amountMinor, String currency) {

    public enum Type { APPROVED, FAILED, REFUNDED, CANCELED }
}
