package payments.runners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.karatelabs.core.Runner;
import io.karatelabs.core.SuiteResult;
import io.qameta.allure.karate.AllureKarate;
import payments.support.EnvConfig;

/** Runs the features that match the given tags and reports them to Allure. */
final class KarateSuite {

    private static final int THREADS = 4;

    private KarateSuite() {
    }

    static void run(String... tags) {
        String environment = EnvConfig.selectedEnvironment();
        EnvConfig.load(environment); // fail before running anything if the environment is unknown

        SuiteResult result = Runner.builder()
                .path("classpath:payments")
                .tags(tags)
                .karateEnv(environment)
                .outputDir("target/karate-reports")
                .listener(new AllureKarate())
                .parallel(THREADS);

        assertTrue(result.getScenarioCount() > 0, "No scenarios matched the tags");
        assertEquals(0, result.getScenarioFailedCount(), () -> String.join("\n", result.getErrors()));
    }
}
