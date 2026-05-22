package com.databasemcp.config.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record DataSourceConfig(
        String name,
        DatabaseType type,
        String host,
        int port,
        String username,
        String password,
        String dbName,
        String desc,
        String driver,
        boolean encrypt,
        boolean trustCert,
        String charset,
        Map<String, Object> extra
) {

    public DataSourceConfig {
        extra = extra == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(extra));
    }

    public String actualDatabaseName(String requestedDatabaseName) {
        String resolved = requestedDatabaseName == null || requestedDatabaseName.isBlank() ? dbName : requestedDatabaseName;
        if (type == DatabaseType.SQLSERVER && (resolved == null || resolved.isBlank())) {
            throw new IllegalStateException("SQL Server 数据源必须指定 dbName: " + name);
        }
        return resolved;
    }

    public DataSourceConfig withDatabaseName(String databaseName) {
        return new DataSourceConfig(
                name,
                type,
                host,
                port,
                username,
                password,
                actualDatabaseName(databaseName),
                desc,
                driver,
                encrypt,
                trustCert,
                charset,
                extra
        );
    }

    public Map<String, Object> toInfoMap() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", name);
        info.put("type", type.value());
        info.put("dbName", dbName);
        info.put("desc", desc);
        return info;
    }
}
