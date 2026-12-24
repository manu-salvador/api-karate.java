package payments.support;

import java.nio.charset.StandardCharsets;

/** Checks the text inside a payment QR, which follows the EMVCo standard. */
public final class QrCode {

    /** Field 63 (checksum), length 04. The four hexadecimal digits after it are the checksum. */
    private static final String CHECKSUM_FIELD = "6304";

    private QrCode() {
    }

    public static boolean hasValidChecksum(String data) {
        int checksumStart = data.length() - 4;
        if (checksumStart < CHECKSUM_FIELD.length()
                || !data.startsWith(CHECKSUM_FIELD, checksumStart - CHECKSUM_FIELD.length())) {
            return false;
        }
        String expected = "%04X".formatted(crc16(data.substring(0, checksumStart)));
        return expected.equalsIgnoreCase(data.substring(checksumStart));
    }

    /** CRC-16/CCITT-FALSE, the algorithm required by EMVCo. */
    private static int crc16(String text) {
        int crc = 0xFFFF;
        for (byte value : text.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (value & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
            }
            crc &= 0xFFFF;
        }
        return crc;
    }
}
