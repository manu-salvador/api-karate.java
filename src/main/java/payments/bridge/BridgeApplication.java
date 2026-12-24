package payments.bridge;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import payments.config.EnvConfig;

/** Starts the bridge with the settings of the selected environment. */
public final class BridgeApplication {

    private BridgeApplication() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        String environment = EnvConfig.selectedEnvironment();
        EnvConfig config = EnvConfig.load(environment);
        int port = Integer.parseInt(config.get("BRIDGE_PORT"));
        String topic = config.get("KAFKA_TOPIC");

        // try-with-resources also closes the producer when the port is already in use.
        try (var publisher = new KafkaEventPublisher(config.get("KAFKA_BOOTSTRAP_SERVERS"), topic);
                var server = createServer(port, config, config.get("STRIPE_WEBHOOK_SECRET"), publisher)) {
            publisher.connect();
            server.start();
            System.out.printf("Bridge ready (%s): http://127.0.0.1:%d/webhooks -> %s%n",
                    environment, server.port(), topic);
            Thread.currentThread().join(); // keep running until it is stopped
        }
    }

    /** Connects each provider with its verifier and its mapper. Use port 0 to get any free port. */
    public static WebhookServer createServer(
            int port, EnvConfig config, String stripeWebhookSecret, EventPublisher publisher) throws IOException {
        var stripe = new WebhookProcessor(
                new StripeSignatureVerifier(stripeWebhookSecret, Clock.systemUTC()),
                new StripeEventMapper(),
                publisher);
        var mercadoPago = new WebhookProcessor(
                new MercadoPagoOrderVerifier(new MercadoPagoOrderClient(
                        config.get("MERCADOPAGO_BASE_URL"), config.get("MERCADOPAGO_ACCESS_TOKEN"))),
                new MercadoPagoEventMapper(),
                publisher);
        return new WebhookServer(port, Map.of("stripe", stripe, "mercadopago", mercadoPago));
    }
}
