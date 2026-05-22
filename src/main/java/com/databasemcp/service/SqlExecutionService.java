package com.databasemcp.service;

import com.databasemcp.config.AppConfigService;
import com.databasemcp.config.model.DatabaseType;
import com.databasemcp.db.DataSourceRegistry;
import com.databasemcp.db.DatabaseClient;
import com.databasemcp.model.SqlExecuteRequest;
import com.databasemcp.util.SqlValidator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class SqlExecutionService {

    private static final Pattern SELECT_TOP_PATTERN = Pattern.compile("(?is)^\\s*SELECT\\s+TOP\\s+(\\d+)\\s+");

    private final AppConfigService configService;
    private final DataSourceRegistry dataSourceRegistry;

    public SqlExecutionService(AppConfigService configService, DataSourceRegistry dataSourceRegistry) {
        this.configService = configService;
        this.dataSourceRegistry = dataSourceRegistry;
    }

    public Map<String, Object> execute(SqlExecuteRequest request) {
        DatabaseType databaseType = configService.requireDatasource(request.getDatasourceName()).type();
        String databaseName = configService.requireDatasource(request.getDatasourceName())
                .actualDatabaseName(request.getDatabaseName());
        DatabaseClient client = dataSourceRegistry.getClient(request.getDatasourceName(), databaseName);

        String sanitizedSql = SqlValidator.validateReadOnlySql(request.getSql());
        String executableSql = databaseType == DatabaseType.MYSQL ? convertSqlForMySql(sanitizedSql) : sanitizedSql;
        List<Object> params = request.getParams() == null ? List.of() : request.getParams();
        List<Map<String, Object>> rows = client.queryForList(executableSql, params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("db_type", databaseType.value());
        result.put("row_count", rows.size());
        result.put("data", rows);
        return result;
    }

    private String convertSqlForMySql(String sql) {
        String converted = sql.replaceAll("(?i)\\bISNULL\\s*\\(", "IFNULL(")
                .replaceAll("(?i)\\bGETDATE\\s*\\(\\s*\\)", "NOW()");

        Matcher matcher = SELECT_TOP_PATTERN.matcher(converted);
        if (matcher.find()) {
            String topN = matcher.group(1);
            converted = matcher.replaceFirst("SELECT ");
            converted = converted + " LIMIT " + topN;
        }
        return converted;
    }
}
