package com.databasemcp.config.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record AppConfig(
        Map<String, DataSourceConfig> datasources,
        LoggingConfig logging,
        ServerConfig server,
        HealthCheckConfig healthCheck
) {

    public AppConfig {
        datasources = Collections.unmodifiableMap(new LinkedHashMap<>(datasources));
    }
}
