package payments.runners;

import org.junit.jupiter.api.Test;

class SmokeTest {

    @Test
    void smoke() {
        KarateSuite.run("@smoke", "~@manual");
    }
}
