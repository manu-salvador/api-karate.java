package payments.bridge;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Verifies, converts and publishes the notifications of one provider, each of them only once. */
public final class WebhookProcessor {

    public enum Result { PUBLISHED, DUPLICATE, IGNORED, REJECTED }

    private final WebhookVerifier verifier;
    private final EventMapper mapper;
    private final EventPublisher publisher;

    /** Kept in memory: enough for one test run. A real gateway would need shared storage. */
    private final Set<String> publishedEvents = ConcurrentHashMap.newKeySet();

    public WebhookProcessor(WebhookVerifier verifier, EventMapper mapper, EventPublisher publisher) {
        this.verifier = verifier;
        this.mapper = mapper;
        this.publisher = publisher;
    }

    public Result process(WebhookRequest request) {
        if (!verifier.isAuthentic(request)) {
            return Result.REJECTED;
        }
        Optional<PaymentEvent> event = mapper.map(request.body());
        if (event.isEmpty()) {
            return Result.IGNORED;
        }
        String eventId = event.get().eventId();
        if (!publishedEvents.add(eventId)) {
            return Result.DUPLICATE;
        }
        try {
            publisher.publish(event.get());
        } catch (RuntimeException e) {
            publishedEvents.remove(eventId); // let the provider's retry through
            throw e;
        }
        return Result.PUBLISHED;
    }
}
