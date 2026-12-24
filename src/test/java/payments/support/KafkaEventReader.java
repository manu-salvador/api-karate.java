package payments.support;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;

/** Reads the events of a payment. They arrive a moment after the request, so it waits for them. */
public final class KafkaEventReader {

    private static final Duration POLL = Duration.ofMillis(200);
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    private final String servers;
    private final String topic;

    public KafkaEventReader(String servers, String topic) {
        this.servers = servers;
        this.topic = topic;
    }

    public List<String> waitForEvents(String paymentId, int expected) {
        return waitForEvents(paymentId, expected, DEFAULT_TIMEOUT);
    }

    /** Returns the events in order once the expected number arrives, or fails after the timeout. */
    public List<String> waitForEvents(String paymentId, int expected, Duration timeout) {
        List<String> found = new ArrayList<>();
        long deadline = System.nanoTime() + timeout.toNanos();
        try (Consumer<String, String> consumer = newConsumer(timeout)) {
            // Reading everything, without a consumer group, lets the tests run in parallel.
            List<TopicPartition> partitions = consumer.partitionsFor(topic).stream()
                    .map(info -> new TopicPartition(topic, info.partition()))
                    .toList();
            consumer.assign(partitions);
            consumer.seekToBeginning(partitions);
            while (found.size() < expected && System.nanoTime() < deadline) {
                consumer.poll(POLL).forEach(message -> {
                    if (paymentId.equals(message.key())) {
                        found.add(message.value());
                    }
                });
            }
        }
        if (found.size() < expected) {
            throw new AssertionError("Expected %d event(s) of %s in %s, but %d arrived in %d s"
                    .formatted(expected, paymentId, topic, found.size(), timeout.toSeconds()));
        }
        return found;
    }

    private Consumer<String, String> newConsumer(Duration timeout) {
        return new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, servers,
                ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, (int) timeout.toMillis(),
                ConsumerConfig.REQUEST_TIMEOUT_MS_CONFIG, (int) timeout.toMillis()),
                new StringDeserializer(), new StringDeserializer());
    }
}
