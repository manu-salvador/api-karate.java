package payments.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class QrCodeTest {

    private static final String PAYLOAD = "00020101021243650016com.mercadolibre020130636b43e9c82-6fda-4f75-9e34-3a8e1a20c090"
            + "5011000711111115204970053030325802AR5909Test Test6004CABA6304";

    @Test
    void acceptsAQrWithItsOwnChecksum() {
        assertTrue(QrCode.hasValidChecksum(PAYLOAD + "D8FF"));
    }

    @Test
    void rejectsAnAlteredQr() {
        assertFalse(QrCode.hasValidChecksum(PAYLOAD.replace("CABA", "CABB") + "D8FF"));
    }

    @Test
    void rejectsTextWithoutAChecksum() {
        assertFalse(QrCode.hasValidChecksum("not a payment qr"));
        assertFalse(QrCode.hasValidChecksum(""));
    }
}
