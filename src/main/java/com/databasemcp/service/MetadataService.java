package com.databasemcp.service;

import com.databasemcp.config.AppConfigService;
import com.databasemcp.config.model.DatabaseType;
import com.databasemcp.db.DataSourceRegistry;
import com.databasemcp.db.DatabaseClient;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class MetadataService {

    private final AppConfigService configService;
    private final DataSourceRegistry dataSourceRegistry;

    public MetadataService(AppConfigService configService, DataSourceRegistry dataSourceRegistry) {
        this.configService = configService;
        this.dataSourceRegistry = dataSourceRegistry;
    }

    public Map<String, Object> getDatasources() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasources", configService.getDatasourcesInfo());
        result.put("count", configService.getDatasources().size());
        return result;
    }

    public Map<String, Object> getDatabases(String datasourceName) {
        DatabaseClient client = dataSourceRegistry.getClient(datasourceName, null);
        DatabaseType databaseType = configService.requireDatasource(datasourceName).type();

        String sql = databaseType == DatabaseType.SQLSERVER
                ? """
                SELECT
                    name AS database_name,
                    state_desc AS status
                FROM sys.databases
                WHERE state = 0
                ORDER BY name
                """
                : """
                SELECT
                    schema_name AS database_name
                FROM information_schema.schemata
                WHERE schema_name NOT IN ('information_schema', 'mysql', 'performance_schema', 'sys')
                ORDER BY schema_name
                """;

        List<Map<String, Object>> rows = client.queryForList(sql, List.of());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasource", datasourceName);
        result.put("db_type", databaseType.value());
        result.put("databases", rows);
        result.put("count", rows.size());
        return result;
    }

    public Map<String, Object> getTables(String datasourceName, String databaseName) {
        var dataSourceConfig = configService.requireDatasource(datasourceName);
        DatabaseType databaseType = dataSourceConfig.type();
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        DatabaseClient client = dataSourceRegistry.getClient(datasourceName, actualDatabaseName);

        String sql = databaseType == DatabaseType.SQLSERVER
                ? """
                SELECT
                    t.name AS table_name,
                    SCHEMA_NAME(t.schema_id) AS schema_name,
                    t.type_desc AS table_type,
                    ep.value AS description
                FROM sys.tables t
                LEFT JOIN sys.extended_properties ep
                    ON t.object_id = ep.major_id
                    AND ep.minor_id = 0
                    AND ep.name = 'MS_Description'
                UNION ALL
                SELECT
                    v.name AS table_name,
                    SCHEMA_NAME(v.schema_id) AS schema_name,
                    'VIEW' AS table_type,
                    ep.value AS description
                FROM sys.views v
                LEFT JOIN sys.extended_properties ep
                    ON v.object_id = ep.major_id
                    AND ep.minor_id = 0
                    AND ep.name = 'MS_Description'
                ORDER BY schema_name, table_name
                """
                : """
                SELECT
                    table_name AS table_name,
                    table_schema AS schema_name,
                    table_type AS table_type,
                    table_comment AS description
                FROM information_schema.tables
                WHERE table_schema = ?
                ORDER BY table_name
                """;

        List<Object> params = databaseType == DatabaseType.SQLSERVER ? List.of() : List.of(actualDatabaseName);
        List<Map<String, Object>> rows = client.queryForList(sql, params);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasource", datasourceName);
        result.put("db_type", databaseType.value());
        result.put("database", actualDatabaseName);
        result.put("tables", rows);
        result.put("count", rows.size());
        return result;
    }

    public Map<String, Object> getTableColumns(String datasourceName, String databaseName, String tableName) {
        var dataSourceConfig = configService.requireDatasource(datasourceName);
        DatabaseType databaseType = dataSourceConfig.type();
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        DatabaseClient client = dataSourceRegistry.getClient(datasourceName, actualDatabaseName);

        String sql = databaseType == DatabaseType.SQLSERVER
                ? """
                SELECT
                    c.name AS column_name,
                    t.name AS data_type,
                    c.max_length,
                    c.precision,
                    c.scale,
                    c.is_nullable,
                    dc.definition AS default_value,
                    ep.value AS description,
                    CASE WHEN pk.column_id IS NOT NULL THEN 1 ELSE 0 END AS is_primary_key
                FROM sys.columns c
                INNER JOIN sys.types t
                    ON c.user_type_id = t.user_type_id
                INNER JOIN sys.tables tb
                    ON c.object_id = tb.object_id
                LEFT JOIN sys.default_constraints dc
                    ON c.default_object_id = dc.object_id
                LEFT JOIN sys.extended_properties ep
                    ON c.object_id = ep.major_id
                    AND c.column_id = ep.minor_id
                    AND ep.name = 'MS_Description'
                LEFT JOIN (
                    SELECT ic.object_id, ic.column_id
                    FROM sys.indexes i
                    INNER JOIN sys.index_columns ic
                        ON i.object_id = ic.object_id AND i.index_id = ic.index_id
                    WHERE i.is_primary_key = 1
                ) pk
                    ON c.object_id = pk.object_id AND c.column_id = pk.column_id
                WHERE tb.name = ?
                ORDER BY c.column_id
                """
                : """
                SELECT
                    column_name AS column_name,
                    data_type AS data_type,
                    character_maximum_length AS max_length,
                    numeric_precision AS precision,
                    numeric_scale AS scale,
                    is_nullable AS is_nullable,
                    column_default AS default_value,
                    column_comment AS description,
                    CASE WHEN column_key = 'PRI' THEN 1 ELSE 0 END AS is_primary_key
                FROM information_schema.columns
                WHERE table_schema = ? AND table_name = ?
                ORDER BY ordinal_position
                """;

        List<Object> params = databaseType == DatabaseType.SQLSERVER
                ? List.of(tableName)
                : List.of(actualDatabaseName, tableName);
        List<Map<String, Object>> rows = client.queryForList(sql, params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasource", datasourceName);
        result.put("db_type", databaseType.value());
        result.put("database", actualDatabaseName);
        result.put("table", tableName);
        result.put("columns", rows);
        result.put("count", rows.size());
        return result;
    }

    public Map<String, Object> getTableIndexes(String datasourceName, String databaseName, String tableName) {
        var dataSourceConfig = configService.requireDatasource(datasourceName);
        DatabaseType databaseType = dataSourceConfig.type();
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        DatabaseClient client = dataSourceRegistry.getClient(datasourceName, actualDatabaseName);

        String sql = databaseType == DatabaseType.SQLSERVER
                ? """
                SELECT
                    i.name AS index_name,
                    i.type_desc AS index_type,
                    i.is_unique,
                    i.is_primary_key,
                    STRING_AGG(c.name, ', ') WITHIN GROUP (ORDER BY ic.key_ordinal) AS columns
                FROM sys.indexes i
                INNER JOIN sys.tables t
                    ON i.object_id = t.object_id
                INNER JOIN sys.index_columns ic
                    ON i.object_id = ic.object_id AND i.index_id = ic.index_id
                INNER JOIN sys.columns c
                    ON ic.object_id = c.object_id AND ic.column_id = c.column_id
                WHERE t.name = ?
                AND i.type > 0
                GROUP BY i.name, i.type_desc, i.is_unique, i.is_primary_key
                ORDER BY i.is_primary_key DESC, i.name
                """
                : """
                SELECT
                    index_name AS index_name,
                    CASE WHEN non_unique = 0 THEN 'UNIQUE' ELSE 'NONUNIQUE' END AS index_type,
                    CASE WHEN non_unique = 0 THEN 1 ELSE 0 END AS is_unique,
                    CASE WHEN index_name = 'PRIMARY' THEN 1 ELSE 0 END AS is_primary_key,
                    GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns
                FROM information_schema.statistics
                WHERE table_schema = ? AND table_name = ?
                GROUP BY index_name, non_unique
                ORDER BY is_primary_key DESC, index_name
                """;

        List<Object> params = databaseType == DatabaseType.SQLSERVER
                ? List.of(tableName)
                : List.of(actualDatabaseName, tableName);
        List<Map<String, Object>> rows = client.queryForList(sql, params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasource", datasourceName);
        result.put("db_type", databaseType.value());
        result.put("database", actualDatabaseName);
        result.put("table", tableName);
        result.put("indexes", rows);
        result.put("count", rows.size());
        return result;
    }

    public Map<String, Object> getTableForeignKeys(String datasourceName, String databaseName, String tableName) {
        var dataSourceConfig = configService.requireDatasource(datasourceName);
        DatabaseType databaseType = dataSourceConfig.type();
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        DatabaseClient client = dataSourceRegistry.getClient(datasourceName, actualDatabaseName);

        String sql = databaseType == DatabaseType.SQLSERVER
                ? """
                SELECT
                    fk.name AS constraint_name,
                    OBJECT_NAME(fk.parent_object_id) AS table_name,
                    c1.name AS column_name,
                    OBJECT_NAME(fk.referenced_object_id) AS referenced_table,
                    c2.name AS referenced_column
                FROM sys.foreign_keys fk
                INNER JOIN sys.foreign_key_columns fkc
                    ON fk.object_id = fkc.constraint_object_id
                INNER JOIN sys.columns c1
                    ON fkc.parent_object_id = c1.object_id AND fkc.parent_column_id = c1.column_id
                INNER JOIN sys.columns c2
                    ON fkc.referenced_object_id = c2.object_id AND fkc.referenced_column_id = c2.column_id
                WHERE OBJECT_NAME(fk.parent_object_id) = ?
                   OR OBJECT_NAME(fk.referenced_object_id) = ?
                ORDER BY fk.name
                """
                : """
                SELECT
                    constraint_name AS constraint_name,
                    table_name AS table_name,
                    column_name AS column_name,
                    referenced_table_name AS referenced_table,
                    referenced_column_name AS referenced_column
                FROM information_schema.key_column_usage
                WHERE table_schema = ?
                  AND (table_name = ? OR referenced_table_name = ?)
                  AND referenced_table_name IS NOT NULL
                ORDER BY constraint_name
                """;

        List<Object> params = databaseType == DatabaseType.SQLSERVER
                ? List.of(tableName, tableName)
                : List.of(actualDatabaseName, tableName, tableName);
        List<Map<String, Object>> rows = client.queryForList(sql, params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasource", datasourceName);
        result.put("db_type", databaseType.value());
        result.put("database", actualDatabaseName);
        result.put("table", tableName);
        result.put("foreign_keys", rows);
        result.put("count", rows.size());
        return result;
    }

    public Map<String, Object> getTableStats(String datasourceName, String databaseName, String tableName) {
        var dataSourceConfig = configService.requireDatasource(datasourceName);
        DatabaseType databaseType = dataSourceConfig.type();
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        DatabaseClient client = dataSourceRegistry.getClient(datasourceName, actualDatabaseName);

        String sql = databaseType == DatabaseType.SQLSERVER
                ? """
                SELECT
                    t.name AS table_name,
                    SCHEMA_NAME(t.schema_id) AS schema_name,
                    p.rows AS row_count,
                    SUM(a.total_pages) * 8 AS total_space_kb,
                    SUM(a.used_pages) * 8 AS used_space_kb,
                    SUM(a.data_pages) * 8 AS data_space_kb
                FROM sys.tables t
                INNER JOIN sys.indexes i
                    ON t.object_id = i.object_id
                INNER JOIN sys.partitions p
                    ON i.object_id = p.object_id AND i.index_id = p.index_id
                INNER JOIN sys.allocation_units a
                    ON p.partition_id = a.container_id
                WHERE t.name = ?
                AND i.type <= 1
                GROUP BY t.name, SCHEMA_NAME(t.schema_id), p.rows
                """
                : """
                SELECT
                    table_name AS table_name,
                    table_rows AS row_count,
                    data_length AS data_space_bytes,
                    index_length AS index_space_bytes,
                    data_length + index_length AS total_space_bytes
                FROM information_schema.tables
                WHERE table_schema = ? AND table_name = ?
                """;

        List<Object> params = databaseType == DatabaseType.SQLSERVER
                ? List.of(tableName)
                : List.of(actualDatabaseName, tableName);
        List<Map<String, Object>> rows = client.queryForList(sql, params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("datasource", datasourceName);
        result.put("db_type", databaseType.value());
        result.put("database", actualDatabaseName);
        result.put("table", tableName);
        result.put("stats", rows.isEmpty() ? null : rows.get(0));
        return result;
    }
}
