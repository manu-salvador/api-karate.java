package payments.bridge;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Receives notifications at POST /webhooks/{provider}. It only listens on this computer. */
public final class WebhookServer implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(WebhookServer.class.getName());
    private static final String PATH = "/webhooks/";

    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, WebhookProcessor> processors;

    /** Use port 0 to get any free port. */
    public WebhookServer(int port, Map<String, WebhookProcessor> processors) throws IOException {
        this.processors = Map.copyOf(processors);
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext(PATH, this::handle);
        server.setExecutor(executor);
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.close();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String provider = exchange.getRequestURI().getPath().substring(PATH.length());
            WebhookProcessor processor = processors.get(provider);
            if (processor == null) {
                respond(exchange, 404, "unknown_provider");
            } else if (!exchange.getRequestMethod().equals("POST")) {
                respond(exchange, 405, "method_not_allowed");
            } else {
                process(exchange, provider, processor);
            }
        }
    }

    private void process(HttpExchange exchange, String provider, WebhookProcessor processor) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> headers = new HashMap<>();
        exchange.getRequestHeaders().forEach((name, values) -> headers.put(name, String.join(",", values)));
        try {
            WebhookProcessor.Result result = processor.process(new WebhookRequest(headers, body));
            int status = result == WebhookProcessor.Result.REJECTED ? 401 : 200;
            respond(exchange, status, result.name().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            respond(exchange, 400, "invalid_notification");
        } catch (RuntimeException e) {
            // Not a 2xx, so the provider sends it again.
            LOG.log(System.Logger.Level.ERROR, "Could not process a notification from " + provider, e);
            respond(exchange, 503, "try_again");
        }
    }

    private static void respond(HttpExchange exchange, int status, String result) throws IOException {
        byte[] body = "{\"result\":\"%s\"}".formatted(result).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
