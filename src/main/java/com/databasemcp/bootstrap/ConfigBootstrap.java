package com.databasemcp.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

public final class ConfigBootstrap {

    private static final String DEFAULT_CONFIG_PATH = "config.yaml";

    private ConfigBootstrap() {
    }

    public static BootstrapConfig load() {
        Path configPath = resolveConfigPath();
        Map<String, Object> root = loadYaml(configPath);
        Map<String, Object> server = asMap(root.get("server"));
        Map<String, Object> logging = asMap(root.get("logging"));

        return new BootstrapConfig(
                configPath,
                getInt(server, "port", 8000),
                getString(server, "host", "0.0.0.0"),
                getString(logging, "file", "logs/mcp.log"),
                getString(logging, "level", "INFO")
        );
    }

    private static Path resolveConfigPath() {
        String systemPath = System.getProperty("app.config.path");
        if (hasText(systemPath)) {
            return Paths.get(systemPath);
        }

        String envPath = System.getenv("APP_CONFIG_PATH");
        if (!hasText(envPath)) {
            envPath = System.getenv("CONFIG_PATH");
        }
        if (hasText(envPath)) {
            return Paths.get(envPath);
        }

        return Paths.get(DEFAULT_CONFIG_PATH);
    }

    private static Map<String, Object> loadYaml(Path configPath) {
        if (!Files.exists(configPath)) {
            return Collections.emptyMap();
        }

        Yaml yaml = new Yaml();
        try (InputStream inputStream = Files.newInputStream(configPath)) {
            Object raw = yaml.load(inputStream);
            if (raw instanceof Map<?, ?> rawMap) {
                return normalizeMap(rawMap);
            }
            return Collections.emptyMap();
        } catch (IOException ex) {
            throw new IllegalStateException("无法读取配置文件: " + configPath, ex);
        }
    }

    private static Map<String, Object> asMap(Object raw) {
        if (raw instanceof Map<?, ?> rawMap) {
            return normalizeMap(rawMap);
        }
        return Collections.emptyMap();
    }

    private static Map<String, Object> normalizeMap(Map<?, ?> rawMap) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        rawMap.forEach((key, value) -> normalized.put(String.valueOf(key), value));
        return normalized;
    }

    private static String getString(Map<String, Object> values, String key, String defaultValue) {
        Object value = values.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    private static int getInt(Map<String, Object> values, String key, int defaultValue) {
        Object value = values.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
