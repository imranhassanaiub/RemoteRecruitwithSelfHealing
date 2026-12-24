package utils;

import java.io.InputStream;
import java.util.Properties;

public class ConfigReader {

    private static final Properties properties = new Properties();

    static {
        try (InputStream is =
                     ConfigReader.class.getClassLoader()
                             .getResourceAsStream("config.properties")) {

            if (is == null) {
                throw new RuntimeException("config.properties not found");
            }
            properties.load(is);

        } catch (Exception e) {
            throw new RuntimeException("Failed to load config.properties", e);
        }
    }

    public static boolean isHealingEnabled() {
        return Boolean.parseBoolean(
                properties.getProperty("healing.enabled", "false"));
    }

    public static String getAiUrl() {
        return required("ai.url");
    }

    public static String getAiModel() {
        return required("ai.model");
    }

    public static int getAiMaxHtmlChars() {
        return Integer.parseInt(required("ai.max.html.chars"));
    }

    /** Name of the environment variable holding the API key. */
    public static String getAiKeyEnv() {
        return required("ai.key.env");
    }

    /** The key comes only from the environment, so it can never be committed. */
    public static String getAiKey() {
        String key = System.getenv(getAiKeyEnv());
        return key == null ? "" : key.trim();
    }

    private static String required(String name) {
        String value = properties.getProperty(name, "").trim();
        if (value.isEmpty()) {
            throw new IllegalStateException("Missing in config.properties: " + name);
        }
        return value;
    }
}
