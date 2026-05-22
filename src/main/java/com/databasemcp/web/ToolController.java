package com.databasemcp.web;

import com.databasemcp.config.AppConfigService;
import com.databasemcp.config.model.DataSourceConfig;
import com.databasemcp.exception.ForbiddenSqlException;
import com.databasemcp.logging.RequestLogger;
import com.databasemcp.model.PaginatedQueryRequest;
import com.databasemcp.model.SqlExecuteRequest;
import com.databasemcp.service.HealthCheckService;
import com.databasemcp.service.MetadataService;
import com.databasemcp.service.QueryService;
import com.databasemcp.service.SqlExecutionService;
import com.databasemcp.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
public class ToolController {

    private final AppConfigService configService;
    private final MetadataService metadataService;
    private final QueryService queryService;
    private final SqlExecutionService sqlExecutionService;
    private final HealthCheckService healthCheckService;

    public ToolController(
            AppConfigService configService,
            MetadataService metadataService,
            QueryService queryService,
            SqlExecutionService sqlExecutionService,
            HealthCheckService healthCheckService
    ) {
        this.configService = configService;
        this.metadataService = metadataService;
        this.queryService = queryService;
        this.sqlExecutionService = sqlExecutionService;
        this.healthCheckService = healthCheckService;
    }

    @GetMapping("/tools/datasources")
    public ResponseEntity<Map<String, Object>> getDatasources(HttpServletRequest request) {
        RequestLogger logger = new RequestLogger("get_datasources", ClientIpUtil.resolve(request), "config");
        logger.start(Map.of());
        try {
            Map<String, Object> result = metadataService.getDatasources();
            @SuppressWarnings("unchecked")
            java.util.List<Map<String, Object>> datasources = (java.util.List<Map<String, Object>>) result.get("datasources");
            datasources.forEach(info -> info.put("status", healthCheckService.statusFor(String.valueOf(info.get("name")))));
            logger.success("count=" + datasources.size());
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            logger.error(ex);
            throw ex;
        }
    }

    @GetMapping("/tools/databases")
    public ResponseEntity<Map<String, Object>> getDatabases(
            HttpServletRequest request,
            @RequestParam("datasource_name") String datasourceName
    ) {
        DataSourceConfig dataSourceConfig = configService.requireDatasource(datasourceName);
        RequestLogger logger = new RequestLogger("get_databases", ClientIpUtil.resolve(request), dataSourceConfig.host());
        logger.start(params("datasource_name", datasourceName));
        try {
            Map<String, Object> result = metadataService.getDatabases(datasourceName);
            logger.success("count=" + result.get("count"));
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            logger.error(ex);
            throw ex;
        }
    }

    @GetMapping("/tools/tables")
    public ResponseEntity<Map<String, Object>> getTables(
            HttpServletRequest request,
            @RequestParam("datasource_name") String datasourceName,
            @RequestParam(value = "database_name", required = false) String databaseName
    ) {
        DataSourceConfig dataSourceConfig = configService.requireDatasource(datasourceName);
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        RequestLogger logger = new RequestLogger("get_tables", ClientIpUtil.resolve(request), dataSourceConfig.host());
        logger.start(params("datasource_name", datasourceName, "database_name", actualDatabaseName));
        try {
            Map<String, Object> result = metadataService.getTables(datasourceName, actualDatabaseName);
            logger.success("count=" + result.get("count"));
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            logger.error(ex);
            throw ex;
        }
    }

    @GetMapping("/tools/columns")
    public ResponseEntity<Map<String, Object>> getColumns(
            HttpServletRequest request,
            @RequestParam("datasource_name") String datasourceName,
            @RequestParam(value = "database_name", required = false) String databaseName,
            @RequestParam("table_name") String tableName
    ) {
        return metadataCall("get_table_columns", request, datasourceName, databaseName, tableName,
                () -> metadataService.getTableColumns(datasourceName,
                        configService.requireDatasource(datasourceName).actualDatabaseName(databaseName), tableName));
    }

    @GetMapping("/tools/indexes")
    public ResponseEntity<Map<String, Object>> getIndexes(
            HttpServletRequest request,
            @RequestParam("datasource_name") String datasourceName,
            @RequestParam(value = "database_name", required = false) String databaseName,
            @RequestParam("table_name") String tableName
    ) {
        return metadataCall("get_table_indexes", request, datasourceName, databaseName, tableName,
                () -> metadataService.getTableIndexes(datasourceName,
                        configService.requireDatasource(datasourceName).actualDatabaseName(databaseName), tableName));
    }

    @GetMapping("/tools/foreign-keys")
    public ResponseEntity<Map<String, Object>> getForeignKeys(
            HttpServletRequest request,
            @RequestParam("datasource_name") String datasourceName,
            @RequestParam(value = "database_name", required = false) String databaseName,
            @RequestParam("table_name") String tableName
    ) {
        return metadataCall("get_table_foreign_keys", request, datasourceName, databaseName, tableName,
                () -> metadataService.getTableForeignKeys(datasourceName,
                        configService.requireDatasource(datasourceName).actualDatabaseName(databaseName), tableName));
    }

    @GetMapping("/tools/stats")
    public ResponseEntity<Map<String, Object>> getStats(
            HttpServletRequest request,
            @RequestParam("datasource_name") String datasourceName,
            @RequestParam(value = "database_name", required = false) String databaseName,
            @RequestParam("table_name") String tableName
    ) {
        return metadataCall("get_table_stats", request, datasourceName, databaseName, tableName,
                () -> metadataService.getTableStats(datasourceName,
                        configService.requireDatasource(datasourceName).actualDatabaseName(databaseName), tableName));
    }

    @PostMapping("/tools/query")
    public ResponseEntity<Map<String, Object>> query(
            HttpServletRequest request,
            @Valid @RequestBody PaginatedQueryRequest body
    ) {
        DataSourceConfig dataSourceConfig = configService.requireDatasource(body.getDatasourceName());
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(body.getDatabaseName());
        RequestLogger logger = new RequestLogger("query_table_paginated", ClientIpUtil.resolve(request), dataSourceConfig.host());
        logger.start(params(
                "datasource_name", body.getDatasourceName(),
                "database_name", actualDatabaseName,
                "table_name", body.getTableName(),
                "page", body.getPage(),
                "page_size", body.getPageSize()
        ));
        body.setDatabaseName(actualDatabaseName);
        try {
            Map<String, Object> result = queryService.queryTablePaginated(body);
            logger.success("rows=" + ((java.util.List<?>) result.get("data")).size() + ", total=" + result.get("total"));
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            logger.error(ex);
            throw ex;
        }
    }

    @PostMapping("/tools/execute")
    public ResponseEntity<Map<String, Object>> execute(
            HttpServletRequest request,
            @Valid @RequestBody SqlExecuteRequest body
    ) {
        DataSourceConfig dataSourceConfig = configService.requireDatasource(body.getDatasourceName());
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(body.getDatabaseName());
        RequestLogger logger = new RequestLogger("execute_sql", ClientIpUtil.resolve(request), dataSourceConfig.host());
        logger.start(params(
                "datasource_name", body.getDatasourceName(),
                "database_name", actualDatabaseName,
                "sql", body.getSql() != null && body.getSql().length() > 200 ? body.getSql().substring(0, 200) + "..." : body.getSql()
        ));
        body.setDatabaseName(actualDatabaseName);
        try {
            Map<String, Object> result = sqlExecutionService.execute(body);
            logger.success("rows=" + result.get("row_count"));
            return ResponseEntity.ok(result);
        } catch (ForbiddenSqlException ex) {
            logger.error(ex);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("error", ex.getMessage());
            result.put("error_code", ex.getErrorCode());
            result.put("sanitized_sql", ex.getSanitizedSql());
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            logger.error(ex);
            throw ex;
        }
    }

    private ResponseEntity<Map<String, Object>> metadataCall(
            String toolName,
            HttpServletRequest request,
            String datasourceName,
            String databaseName,
            String tableName,
            MetadataSupplier supplier
    ) {
        DataSourceConfig dataSourceConfig = configService.requireDatasource(datasourceName);
        String actualDatabaseName = dataSourceConfig.actualDatabaseName(databaseName);
        RequestLogger logger = new RequestLogger(toolName, ClientIpUtil.resolve(request), dataSourceConfig.host());
        logger.start(params("datasource_name", datasourceName, "database_name", actualDatabaseName, "table_name", tableName));
        try {
            Map<String, Object> result = supplier.get();
            Object count = result.get("count");
            logger.success(count == null ? null : "count=" + count);
            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            logger.error(ex);
            throw ex;
        }
    }

    private Map<String, Object> params(Object... keyValues) {
        Map<String, Object> params = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length - 1; index += 2) {
            Object value = keyValues[index + 1];
            if (value != null) {
                params.put(String.valueOf(keyValues[index]), value);
            }
        }
        return params;
    }

    @FunctionalInterface
    private interface MetadataSupplier {
        Map<String, Object> get();
    }
}
