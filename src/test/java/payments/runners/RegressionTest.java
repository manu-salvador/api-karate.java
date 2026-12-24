package payments.runners;

import org.junit.jupiter.api.Test;

class RegressionTest {

    @Test
    void regression() {
        KarateSuite.run("~@manual");
    }
}
