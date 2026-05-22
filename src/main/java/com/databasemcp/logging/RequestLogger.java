package com.databasemcp.logging;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RequestLogger {

    private static final Logger LOGGER = LoggerFactory.getLogger("database-mcp.request");

    private final String toolName;
    private final String clientIp;
    private final String dbHost;
    private long startNanos;

    public RequestLogger(String toolName, String clientIp, String dbHost) {
        this.toolName = toolName;
        this.clientIp = clientIp == null ? "unknown" : clientIp;
        this.dbHost = dbHost == null ? "unknown" : dbHost;
    }

    public RequestLogger start(Map<String, Object> params) {
        this.startNanos = System.nanoTime();
        LOGGER.info("[{}] REQUEST START | ip={} | db_host={} | params={}",
                toolName, clientIp, dbHost, sanitizeMap(params));
        return this;
    }

    public RequestLogger success(String resultSummary) {
        LOGGER.info("[{}] SUCCESS | ip={} | db_host={} | elapsed={}ms{}",
                toolName, clientIp, dbHost, elapsedMillis(), formatSummary(resultSummary));
        return this;
    }

    public RequestLogger error(Exception exception) {
        LOGGER.error("[{}] ERROR | ip={} | db_host={} | elapsed={}ms | error_type={} | error={}",
                toolName, clientIp, dbHost, elapsedMillis(), exception.getClass().getSimpleName(), exception.getMessage());
        return this;
    }

    private long elapsedMillis() {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private String formatSummary(String resultSummary) {
        return resultSummary == null || resultSummary.isBlank() ? "" : " | " + resultSummary;
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> params) {
        Map<String, Object> sanitized = new LinkedHashMap<>();
        params.forEach((key, value) -> sanitized.put(key, sanitizeValue(key, value)));
        return sanitized;
    }

    private Object sanitizeValue(String key, Object value) {
        String lowerKey = key.toLowerCase();
        if (lowerKey.contains("password") || lowerKey.contains("secret") || lowerKey.contains("token")) {
            return "***";
        }
        if (value instanceof String text && text.length() > 200) {
            return text.substring(0, 200) + "...";
        }
        return value;
    }
}
