package payments.runners;

import org.junit.jupiter.api.Test;

/** Not named "Test" on purpose: it only runs when requested with -Dtest=ManualRun. */
class ManualRun {

    @Test
    void manual() {
        KarateSuite.run("@manual");
    }
}
