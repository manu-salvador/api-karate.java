package payments.support;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Signs sample notifications as Stripe does. The features never see the secret. */
public final class StripeSigner {

    private StripeSigner() {
    }

    /** Value of the Stripe-Signature header for the body. */
    public static String sign(String body) throws GeneralSecurityException {
        return sign(body, System.getProperty(EventPipeline.STRIPE_WEBHOOK_SECRET));
    }

    /** The same header, but signed by someone who does not know the secret. */
    public static String forge(String body) throws GeneralSecurityException {
        return sign(body, "whsec_forged");
    }

    private static String sign(String body, String secret) throws GeneralSecurityException {
        long timestamp = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] signature = mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(signature);
    }
}
