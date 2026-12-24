package payments.bridge;

/** Decides whether a notification really comes from the provider. */
@FunctionalInterface
public interface WebhookVerifier {

    boolean isAuthentic(WebhookRequest request);
}
