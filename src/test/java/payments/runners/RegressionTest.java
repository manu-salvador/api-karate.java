package payments.runners;

import org.junit.jupiter.api.Test;
import payments.config.EnvConfig;
import payments.support.EventPipeline;

class RegressionTest {

    @Test
    void regression() throws Exception {
        try (var pipeline = EventPipeline.start(EnvConfig.load(EnvConfig.selectedEnvironment()))) {
            KarateSuite.run("~@manual");
        }
    }
}
