package payments.bridge;

import java.util.Map;
import java.util.TreeMap;

/** A notification as received. The body stays untouched because signatures are computed over it. */
public record WebhookRequest(Map<String, String> headers, String body) {

    public WebhookRequest {
        Map<String, String> ignoringCase = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        ignoringCase.putAll(headers);
        headers = ignoringCase;
    }

    public String header(String name) {
        return headers.getOrDefault(name, "");
    }
}
