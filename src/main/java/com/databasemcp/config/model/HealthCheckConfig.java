package com.databasemcp.config.model;

public record HealthCheckConfig(
        boolean enabled,
        int intervalMinutes,
        int timeoutSeconds
) {
}
