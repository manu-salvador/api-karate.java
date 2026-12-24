package payments.bridge;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

/** Publishes events as JSON and waits until Kafka confirms them. */
public final class KafkaEventPublisher implements EventPublisher, AutoCloseable {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final Producer<String, String> producer;
    private final String topic;

    public KafkaEventPublisher(String servers, String topic) {
        this.topic = topic;
        this.producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, servers,
                ProducerConfig.ACKS_CONFIG, "all",
                ProducerConfig.MAX_BLOCK_MS_CONFIG, TIMEOUT.toMillis(),
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, (int) TIMEOUT.toMillis(),
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, (int) TIMEOUT.multipliedBy(2).toMillis()),
                new StringSerializer(), new StringSerializer());
    }

    /** Connects now, so the first event does not have to wait, and fails if Kafka is not available. */
    public void connect() {
        producer.partitionsFor(topic);
    }

    @Override
    public void publish(PaymentEvent event) {
        // Messages with the same key keep the order in which they were published.
        var message = new ProducerRecord<>(topic, event.paymentId(), Json.write(event));
        try {
            producer.send(message).get(TIMEOUT.multipliedBy(3).toSeconds(), TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Kafka did not confirm the event " + event.eventId(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing " + event.eventId(), e);
        }
    }

    @Override
    public void close() {
        producer.close(TIMEOUT);
    }
}
