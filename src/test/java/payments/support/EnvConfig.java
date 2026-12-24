package payments.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings of one environment. Values come from the .env.&lt;environment&gt; file;
 * system environment variables win, so CI can inject them without any file.
 */
public final class EnvConfig {

    public static final String DEFAULT_ENVIRONMENT = "int";
    private static final List<String> ENVIRONMENTS = List.of("int", "uat");

    private final String environment;
    private final Map<String, String> values;

    private EnvConfig(String environment, Map<String, String> values) {
        this.environment = environment;
        this.values = values;
    }

    /** Environment selected with -Dkarate.env, or "int" when none is given. */
    public static String selectedEnvironment() {
        String selected = System.getProperty("karate.env");
        return selected == null || selected.isBlank() ? DEFAULT_ENVIRONMENT : selected;
    }

    public static EnvConfig load(String environment) {
        return load(environment, Path.of(""), System.getenv());
    }

    static EnvConfig load(String environment, Path directory, Map<String, String> systemVariables) {
        if (!ENVIRONMENTS.contains(environment)) {
            throw new IllegalArgumentException(
                    "Unknown environment '" + environment + "'. Use one of " + ENVIRONMENTS);
        }
        Map<String, String> values = readFile(directory.resolve(".env." + environment));
        values.putAll(systemVariables);
        return new EnvConfig(environment, values);
    }

    /** Returns the value, or fails naming the missing variable. Never prints values. */
    public String get(String name) {
        String value = values.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing variable " + name + " for environment '" + environment
                    + "'. Set it in .env." + environment + " or as a system environment variable");
        }
        return value;
    }

    /** Stripe key, rejected unless it belongs to test mode. */
    public String stripeSecretKey() {
        String key = get("STRIPE_SECRET_KEY");
        if (!key.startsWith("sk_test_")) {
            throw new IllegalStateException("STRIPE_SECRET_KEY must be a test key (sk_test_...)");
        }
        return key;
    }

    private static Map<String, String> readFile(Path file) {
        Map<String, String> values = new HashMap<>();
        if (!Files.exists(file)) {
            return values;
        }
        try {
            for (String line : Files.readAllLines(file)) {
                int separator = line.indexOf('=');
                if (line.isBlank() || line.startsWith("#") || separator < 1) {
                    continue;
                }
                values.put(line.substring(0, separator).trim(), line.substring(separator + 1).trim());
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + file, e);
        }
        return values;
    }
}
