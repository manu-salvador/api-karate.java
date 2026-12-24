package payments.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import payments.bridge.BridgeApplication;
import payments.bridge.KafkaEventPublisher;
import payments.bridge.WebhookServer;
import payments.config.EnvConfig;

/**
 * Everything between a real payment and its Kafka event: the Stripe CLI, which brings the
 * notifications to this computer, and the bridge that publishes them.
 */
public final class EventPipeline implements AutoCloseable {

    private static final String BRIDGE_URL = "bridge.url";
    static final String STRIPE_WEBHOOK_SECRET = "bridge.stripe.webhook.secret";

    private static final long START_TIMEOUT_SECONDS = 60;
    private static final Path CLI_LOG = Path.of("target", "stripe-cli.log");

    private final KafkaEventPublisher publisher;
    private WebhookServer bridge;
    private Process stripeCli;

    private EventPipeline(KafkaEventPublisher publisher) {
        this.publisher = publisher;
    }

    public static EventPipeline start(EnvConfig config) throws IOException, InterruptedException {
        String stripeKey = config.stripeSecretKey();
        var publisher = new KafkaEventPublisher(config.get("KAFKA_BOOTSTRAP_SERVERS"), config.get("KAFKA_TOPIC"));
        var pipeline = new EventPipeline(publisher);
        try {
            publisher.connect();
            String webhookSecret = readWebhookSecret(stripeKey);
            pipeline.startBridge(config, webhookSecret);
            pipeline.startStripeCli(stripeKey, webhookSecret);
            return pipeline;
        } catch (IOException | InterruptedException | RuntimeException e) {
            pipeline.close();
            throw e;
        }
    }

    @Override
    public void close() {
        if (stripeCli != null) {
            stripeCli.destroy();
        }
        if (bridge != null) {
            bridge.close();
        }
        publisher.close();
        System.clearProperty(BRIDGE_URL);
        System.clearProperty(STRIPE_WEBHOOK_SECRET);
    }

    private void startBridge(EnvConfig config, String webhookSecret) throws IOException {
        bridge = BridgeApplication.createServer(0, config, webhookSecret, publisher);
        bridge.start();
        System.setProperty(BRIDGE_URL, "http://127.0.0.1:" + bridge.port() + "/webhooks");
        System.setProperty(STRIPE_WEBHOOK_SECRET, webhookSecret);
    }

    private void startStripeCli(String stripeKey, String webhookSecret) throws IOException, InterruptedException {
        stripeCli = stripe(stripeKey, "listen", "--skip-update", "--color", "off",
                "--events", "payment_intent.succeeded,payment_intent.payment_failed,refund.created",
                "--forward-to", System.getProperty(BRIDGE_URL) + "/stripe");
        Runtime.getRuntime().addShutdownHook(new Thread(stripeCli::destroy));

        var ready = new CountDownLatch(1);
        Files.createDirectories(CLI_LOG.getParent());
        Files.deleteIfExists(CLI_LOG);
        Thread.ofVirtual().start(() -> copyOutput(webhookSecret, ready));
        if (!ready.await(START_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            throw new IllegalStateException("The Stripe CLI is not listening. See " + CLI_LOG);
        }
    }

    /** Keeps the output as evidence, without the secret that the Stripe CLI prints on it. */
    private void copyOutput(String webhookSecret, CountDownLatch ready) {
        try (BufferedReader output = stripeCli.inputReader(); var log = Files.newBufferedWriter(CLI_LOG)) {
            for (String line = output.readLine(); line != null; line = output.readLine()) {
                log.write(line.replace(webhookSecret, "***"));
                log.newLine();
                log.flush();
                if (line.contains("Ready!")) {
                    ready.countDown();
                }
            }
        } catch (IOException e) {
            if (stripeCli.isAlive()) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static String readWebhookSecret(String stripeKey) throws IOException, InterruptedException {
        Process process = stripe(stripeKey, "listen", "--print-secret", "--skip-update");
        if (!process.waitFor(START_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroy();
            throw new IllegalStateException("The Stripe CLI did not answer");
        }
        // The output is not included in the error because it could contain credentials.
        return process.inputReader().lines()
                .map(String::trim)
                .filter(line -> line.startsWith("whsec_"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "The Stripe CLI did not return a webhook secret (exit code " + process.exitValue() + ")"));
    }

    /** The key travels as a variable: as an argument, any program could read it. */
    private static Process stripe(String stripeKey, String... arguments) throws IOException {
        var command = new ArrayList<>(List.of("stripe"));
        command.addAll(List.of(arguments));
        var builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().put("STRIPE_API_KEY", stripeKey);
        try {
            return builder.start();
        } catch (IOException e) {
            throw new IOException("The Stripe CLI is needed for this suite: https://docs.stripe.com/stripe-cli", e);
        }
    }
}
