package payments.bridge;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Checks the Stripe-Signature header: an HMAC-SHA256 of "timestamp.body". */
public final class StripeSignatureVerifier implements WebhookVerifier {

    private static final Duration TOLERANCE = Duration.ofMinutes(5);
    private static final String ALGORITHM = "HmacSHA256";

    private final String secret;
    private final Clock clock;

    public StripeSignatureVerifier(String secret, Clock clock) {
        this.secret = secret;
        this.clock = clock;
    }

    @Override
    public boolean isAuthentic(WebhookRequest request) {
        String timestamp = "";
        List<String> signatures = new ArrayList<>();
        for (String part : request.header("Stripe-Signature").split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && pair[0].equals("t")) {
                timestamp = pair[1];
            } else if (pair.length == 2 && pair[0].equals("v1")) {
                signatures.add(pair[1]); // there can be two while the secret is being rotated
            }
        }
        if (!isRecent(timestamp)) {
            return false;
        }
        byte[] expected = sign(timestamp + "." + request.body()).getBytes(StandardCharsets.UTF_8);
        return signatures.stream()
                .anyMatch(received -> MessageDigest.isEqual(expected, received.getBytes(StandardCharsets.UTF_8)));
    }

    /** Old notifications are rejected so that a captured one cannot be sent again later. */
    private boolean isRecent(String timestamp) {
        if (!timestamp.matches("[0-9]{1,12}")) {
            return false;
        }
        long age = Math.abs(clock.instant().getEpochSecond() - Long.parseLong(timestamp));
        return age <= TOLERANCE.toSeconds();
    }

    private String sign(String content) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHM + " is not available", e);
        }
    }
}
