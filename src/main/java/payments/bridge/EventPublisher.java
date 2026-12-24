package payments.bridge;

/** Delivers an event. It must throw if the delivery could not be confirmed. */
@FunctionalInterface
public interface EventPublisher {

    void publish(PaymentEvent event);
}
