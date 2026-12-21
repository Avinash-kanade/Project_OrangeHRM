package com.orangehrm.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Loads framework configuration from {@code config.properties}.
 * Any key can be overridden via JVM system properties (e.g. {@code -Dheadless=true}).
 */
public final class ConfigReader {

    private static final String CONFIG_FILE = "config.properties";
    private static final Properties PROPERTIES = new Properties();

    static {
        loadProperties();
    }

    private ConfigReader() {
    }

    private static void loadProperties() {
        try (InputStream stream = ConfigReader.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (stream != null) {
                PROPERTIES.load(stream);
                return;
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + CONFIG_FILE + " from classpath", e);
        }

        Path fallbackPath = Path.of("src", "test", "resources", CONFIG_FILE);
        if (Files.exists(fallbackPath)) {
            try (InputStream stream = Files.newInputStream(fallbackPath)) {
                PROPERTIES.load(stream);
                return;
            } catch (IOException e) {
                throw new IllegalStateException("Failed to load " + fallbackPath, e);
            }
        }

        throw new IllegalStateException("Could not locate " + CONFIG_FILE + " on classpath or at " + fallbackPath);
    }

    public static String get(String key) {
        String systemValue = System.getProperty(key);
        if (systemValue != null && !systemValue.isBlank()) {
            return systemValue.trim();
        }
        String value = PROPERTIES.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing configuration key: " + key);
        }
        return value.trim();
    }

    public static String get(String key, String defaultValue) {
        String systemValue = System.getProperty(key);
        if (systemValue != null && !systemValue.isBlank()) {
            return systemValue.trim();
        }
        String value = PROPERTIES.getProperty(key);
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        return Boolean.parseBoolean(get(key, String.valueOf(defaultValue)));
    }

    public static int getInt(String key, int defaultValue) {
        return Integer.parseInt(get(key, String.valueOf(defaultValue)));
    }

    public static double getDouble(String key, double defaultValue) {
        return Double.parseDouble(get(key, String.valueOf(defaultValue)));
    }
}
