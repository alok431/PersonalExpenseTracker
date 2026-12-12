package com.expense.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads application settings from config.properties or environment variables.
 */
public final class Config {
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = new FileInputStream("config.properties")) {
            PROPS.load(in);
        } catch (IOException ignored) {
            // Fall back to defaults / environment variables if config.properties is absent.
        }
    }

    private Config() {}

    public static String get(String key, String defaultValue) {
        String envKey = key.toUpperCase().replace('.', '_');
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String propVal = PROPS.getProperty(key);
        return (propVal != null && !propVal.isBlank()) ? propVal.trim() : defaultValue;
    }

    public static int getInt(String key, int defaultValue) {
        String val = get(key, "");
        if (val.isEmpty()) return defaultValue;
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
