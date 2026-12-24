package payments.bridge;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Function;

/** Requests orders to the Mercado Pago API. Empty when the order does not exist. */
public final class MercadoPagoOrderClient implements Function<String, Optional<JsonNode>> {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final String baseUrl;
    private final String accessToken;

    public MercadoPagoOrderClient(String baseUrl, String accessToken) {
        this.baseUrl = baseUrl;
        this.accessToken = accessToken;
    }

    @Override
    public Optional<JsonNode> apply(String orderId) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/orders/" + orderId))
                .header("Authorization", "Bearer " + accessToken)
                .timeout(TIMEOUT)
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            return switch (response.statusCode()) {
                case 200 -> Optional.of(Json.parse(response.body()));
                case 404 -> Optional.empty();
                default -> throw new IllegalStateException(
                        "Mercado Pago answered " + response.statusCode() + " for order " + orderId);
            };
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while requesting order " + orderId, e);
        }
    }
}
