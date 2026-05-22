package com.databasemcp.service;

import com.databasemcp.config.AppConfigService;
import com.databasemcp.config.model.DatabaseType;
import com.databasemcp.db.DataSourceRegistry;
import com.databasemcp.db.DatabaseClient;
import com.databasemcp.model.PaginatedQueryRequest;
import com.databasemcp.util.SqlIdentifierUtil;
import com.databasemcp.util.SqlValidator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class QueryService {

    private final AppConfigService configService;
    private final DataSourceRegistry dataSourceRegistry;

    public QueryService(AppConfigService configService, DataSourceRegistry dataSourceRegistry) {
        this.configService = configService;
        this.dataSourceRegistry = dataSourceRegistry;
    }

    public Map<String, Object> queryTablePaginated(PaginatedQueryRequest request) {
        DatabaseType databaseType = configService.requireDatasource(request.getDatasourceName()).type();
        String databaseName = configService.requireDatasource(request.getDatasourceName())
                .actualDatabaseName(request.getDatabaseName());
        DatabaseClient client = dataSourceRegistry.getClient(request.getDatasourceName(), databaseName);

        String table = SqlIdentifierUtil.quoteQualifiedIdentifier(request.getTableName(), databaseType);
        String columns = SqlIdentifierUtil.sanitizeColumnSelection(request.getColumns(), databaseType);
        SqlValidator.WhereClause whereClause = SqlValidator.buildWhereClause(request.getWhere(), databaseType);
        String orderByClause = SqlIdentifierUtil.sanitizeOrderBy(request.getOrderBy(), databaseType);

        if (databaseType == DatabaseType.SQLSERVER) {
            return querySqlServer(client, table, columns, whereClause, orderByClause, request.getPage(), request.getPageSize());
        }
        return queryMySql(client, table, columns, whereClause, orderByClause, request.getPage(), request.getPageSize());
    }

    private Map<String, Object> querySqlServer(
            DatabaseClient client,
            String table,
            String columns,
            SqlValidator.WhereClause whereClause,
            String orderByClause,
            int page,
            int pageSize
    ) {
        int offset = (page - 1) * pageSize;
        String resolvedOrderBy = orderByClause.isBlank() ? "ORDER BY (SELECT 0)" : orderByClause;
        String countSql = "SELECT COUNT(*) FROM " + table + " " + whereClause.clause();
        String dataSql = """
                SELECT * FROM (
                    SELECT %s, ROW_NUMBER() OVER (%s) AS __row_num
                    FROM %s
                    %s
                ) AS t
                WHERE __row_num > ? AND __row_num <= ?
                """.formatted(columns, resolvedOrderBy, table, whereClause.clause());

        long total = toLong(client.queryForScalar(countSql, whereClause.params()));
        List<Object> params = new ArrayList<>(whereClause.params());
        params.add(offset);
        params.add(offset + pageSize);
        List<Map<String, Object>> rows = client.queryForList(dataSql, params);
        rows.forEach(row -> row.remove("__row_num"));
        return paginatedResult("sqlserver", table, page, pageSize, total, rows);
    }

    private Map<String, Object> queryMySql(
            DatabaseClient client,
            String table,
            String columns,
            SqlValidator.WhereClause whereClause,
            String orderByClause,
            int page,
            int pageSize
    ) {
        int offset = (page - 1) * pageSize;
        String resolvedOrderBy = orderByClause.isBlank() ? "" : " " + orderByClause;
        String countSql = "SELECT COUNT(*) FROM " + table + " " + whereClause.clause();
        String dataSql = "SELECT " + columns + " FROM " + table + " "
                + whereClause.clause() + resolvedOrderBy + " LIMIT ? OFFSET ?";

        long total = toLong(client.queryForScalar(countSql, whereClause.params()));
        List<Object> params = new ArrayList<>(whereClause.params());
        params.add(pageSize);
        params.add(offset);
        List<Map<String, Object>> rows = client.queryForList(dataSql, params);
        return paginatedResult("mysql", table, page, pageSize, total, rows);
    }

    private Map<String, Object> paginatedResult(
            String dbType,
            String table,
            int page,
            int pageSize,
            long total,
            List<Map<String, Object>> rows
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("db_type", dbType);
        result.put("table", table);
        result.put("page", page);
        result.put("page_size", pageSize);
        result.put("total", total);
        result.put("total_pages", total == 0 ? 0 : (total + pageSize - 1) / pageSize);
        result.put("data", rows);
        return result;
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }
}
