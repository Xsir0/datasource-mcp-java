package com.databasemcp.db;

import com.databasemcp.config.model.DataSourceConfig;
import com.databasemcp.config.model.DatabaseType;
import java.util.Properties;
import java.util.StringJoiner;

public final class JdbcUrlFactory {

    private JdbcUrlFactory() {
    }

    public static String buildJdbcUrl(DataSourceConfig config, String requestedDatabaseName) {
        String databaseName = config.actualDatabaseName(requestedDatabaseName);
        if (config.type() == DatabaseType.SQLSERVER) {
            return "jdbc:sqlserver://%s:%d;databaseName=%s;encrypt=%s;trustServerCertificate=%s;loginTimeout=30;"
                    .formatted(config.host(), config.port(), databaseName, config.encrypt(), config.trustCert());
        }

        StringJoiner query = new StringJoiner("&");
        query.add("serverTimezone=UTC");
        query.add("allowPublicKeyRetrieval=true");
        query.add("useSSL=false");

        // Connector/J 8.0.26+ defaults to UTF-8/utf8mb4, so keep the URL clean for that common case.
        if (config.charset() != null
                && !config.charset().isBlank()
                && !"utf8mb4".equalsIgnoreCase(config.charset())) {
            query.add("characterEncoding=" + config.charset());
        }

        return "jdbc:mysql://%s:%d/%s?%s"
                .formatted(config.host(), config.port(), databaseName, query);
    }

    public static String driverClassName(DataSourceConfig config) {
        return config.type() == DatabaseType.SQLSERVER
                ? "com.microsoft.sqlserver.jdbc.SQLServerDriver"
                : "com.mysql.cj.jdbc.Driver";
    }

    public static Properties connectionProperties(DataSourceConfig config, int timeoutSeconds) {
        Properties properties = new Properties();
        properties.setProperty("user", config.username());
        properties.setProperty("password", config.password());
        if (config.type() == DatabaseType.MYSQL) {
            properties.setProperty("connectTimeout", String.valueOf(timeoutSeconds * 1000));
            properties.setProperty("socketTimeout", String.valueOf(timeoutSeconds * 1000));
        }
        config.extra().forEach((key, value) -> {
            if (value != null) {
                properties.setProperty(key, String.valueOf(value));
            }
        });
        return properties;
    }
}
