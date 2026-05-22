package com.databasemcp.config.model;

public record LoggingConfig(
        String level,
        String file,
        String maxSize,
        int backupCount
) {
}
