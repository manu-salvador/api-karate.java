package payments.bridge;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StripeSignatureVerifierTest {

    private static final long SIGNED_AT = 1_700_000_000L;
    private static final String BODY = "{\"id\":\"evt_1\",\"type\":\"payment_intent.succeeded\"}";
    // Calculated outside this project, so the test does not compare the code with itself.
    private static final String SIGNATURE = "9e6d37ffd2760d8107499e0118ddaa72005c6e6877157f119f6242d21c7f4a56";
    private static final String HEADER = "t=" + SIGNED_AT + ",v1=" + SIGNATURE;

    @Test
    void acceptsASignedNotification() {
        assertTrue(verify("whsec_test_only", HEADER, BODY, 10));
    }

    @Test
    void acceptsAnyValidSignatureWhileTheSecretIsRotated() {
        String header = "t=" + SIGNED_AT + ",v1=" + "0".repeat(64) + ",v1=" + SIGNATURE + ",v0=ignored";
        assertTrue(verify("whsec_test_only", header, BODY, 10));
    }

    @Test
    void rejectsAnAlteredBody() {
        assertFalse(verify("whsec_test_only", HEADER, BODY.replace("evt_1", "evt_2"), 10));
    }

    @Test
    void rejectsAnotherSecret() {
        assertFalse(verify("whsec_other", HEADER, BODY, 10));
    }

    @Test
    void rejectsAnOldNotification() {
        assertTrue(verify("whsec_test_only", HEADER, BODY, 300));
        assertFalse(verify("whsec_test_only", HEADER, BODY, 301));
    }

    @Test
    void rejectsAMissingOrMalformedHeader() {
        assertFalse(verify("whsec_test_only", "", BODY, 10));
        assertFalse(verify("whsec_test_only", "t=now,v1=" + SIGNATURE, BODY, 10));
        assertFalse(verify("whsec_test_only", "t=" + SIGNED_AT, BODY, 10));
    }

    private static boolean verify(String secret, String header, String body, long secondsLater) {
        Clock clock = Clock.fixed(Instant.ofEpochSecond(SIGNED_AT + secondsLater), ZoneOffset.UTC);
        return new StripeSignatureVerifier(secret, clock)
                .isAuthentic(new WebhookRequest(Map.of("stripe-signature", header), body));
    }
}
