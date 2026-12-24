package payments.bridge;

import java.util.Optional;

/** Converts the body of a provider notification. Empty when it is not relevant for payments. */
@FunctionalInterface
public interface EventMapper {

    Optional<PaymentEvent> map(String body);
}
