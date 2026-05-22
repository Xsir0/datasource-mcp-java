package com.databasemcp.config.model;

public enum DatabaseType {
    SQLSERVER,
    MYSQL;

    public static DatabaseType fromValue(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return SQLSERVER;
        }

        return switch (rawValue.trim().toLowerCase()) {
            case "sqlserver" -> SQLSERVER;
            case "mysql" -> MYSQL;
            default -> throw new IllegalArgumentException("不支持的数据库类型: " + rawValue);
        };
    }

    public String value() {
        return name().toLowerCase();
    }
}
