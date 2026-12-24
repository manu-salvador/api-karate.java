package payments.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnvConfigTest {

    @TempDir
    Path directory;

    @Test
    void readsTheFileOfTheSelectedEnvironment() throws IOException {
        Files.writeString(directory.resolve(".env.int"), "KAFKA_TOPIC=payments.int\n");
        Files.writeString(directory.resolve(".env.uat"), "# comment\n\nKAFKA_TOPIC=payments.uat\n");

        assertEquals("payments.uat", EnvConfig.load("uat", directory, Map.of()).get("KAFKA_TOPIC"));
    }

    @Test
    void systemVariablesOverrideTheFile() throws IOException {
        Files.writeString(directory.resolve(".env.int"), "KAFKA_TOPIC=from-file\n");

        EnvConfig config = EnvConfig.load("int", directory, Map.of("KAFKA_TOPIC", "from-system"));

        assertEquals("from-system", config.get("KAFKA_TOPIC"));
    }

    @Test
    void rejectsAnUnknownEnvironment() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> EnvConfig.load("prod", directory, Map.of()));

        assertTrue(error.getMessage().contains("prod"));
    }

    @Test
    void namesTheMissingVariable() {
        EnvConfig config = EnvConfig.load("int", directory, Map.of("KAFKA_TOPIC", ""));

        var error = assertThrows(IllegalStateException.class, () -> config.get("KAFKA_TOPIC"));

        assertTrue(error.getMessage().contains("KAFKA_TOPIC"));
    }

    @Test
    void rejectsALiveStripeKeyWithoutPrintingIt() {
        EnvConfig config = EnvConfig.load("int", directory, Map.of("STRIPE_SECRET_KEY", "sk_live_example"));

        var error = assertThrows(IllegalStateException.class, config::stripeSecretKey);

        assertFalse(error.getMessage().contains("sk_live_example"));
    }
}
