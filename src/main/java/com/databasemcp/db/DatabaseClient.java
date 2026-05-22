package com.databasemcp.db;

import com.databasemcp.config.model.DataSourceConfig;
import com.databasemcp.exception.QueryExecutionException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SingleColumnRowMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DatabaseClient {

    private static final Logger SQL_LOGGER = LoggerFactory.getLogger("database-mcp.sql");

    private final String datasourceName;
    private final String databaseName;
    private final DataSourceConfig config;
    private final JdbcTemplate jdbcTemplate;

    public DatabaseClient(String datasourceName, String databaseName, DataSourceConfig config, JdbcTemplate jdbcTemplate) {
        this.datasourceName = datasourceName;
        this.databaseName = databaseName;
        this.config = config;
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> queryForList(String sql, List<Object> params) {
        long startNanos = System.nanoTime();
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, params.toArray());
            logSqlSuccess(sql, params, startNanos, "rows=" + rows.size());
            return rows;
        } catch (DataAccessException ex) {
            logSqlError(sql, params, startNanos, ex);
            throw new QueryExecutionException("查询执行失败 [" + datasourceInfo() + "]: " + rootMessage(ex), ex);
        }
    }

    public Object queryForScalar(String sql, List<Object> params) {
        long startNanos = System.nanoTime();
        try {
            Object value = jdbcTemplate.queryForObject(sql, params.toArray(), new SingleColumnRowMapper<>());
            logSqlSuccess(sql, params, startNanos, "scalar");
            return value;
        } catch (DataAccessException ex) {
            logSqlError(sql, params, startNanos, ex);
            throw new QueryExecutionException("查询执行失败 [" + datasourceInfo() + "]: " + rootMessage(ex), ex);
        }
    }

    public String host() {
        return config.host();
    }

    public String dbType() {
        return config.type().value();
    }

    public String datasourceInfo() {
        return datasourceName + "(" + dbType() + ":" + config.host() + ")/" + databaseName;
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage() == null ? throwable.getMessage() : current.getMessage();
    }

    private void logSqlSuccess(String sql, List<Object> params, long startNanos, String summary) {
        SQL_LOGGER.info("SQL SUCCESS | datasource={} | elapsed={}ms | {} | sql={} | params={}",
                datasourceInfo(), elapsedMillis(startNanos), summary, normalizeSql(sql), sanitizeParams(params));
    }

    private void logSqlError(String sql, List<Object> params, long startNanos, DataAccessException ex) {
        SQL_LOGGER.error("SQL ERROR | datasource={} | elapsed={}ms | error={} | sql={} | params={}",
                datasourceInfo(), elapsedMillis(startNanos), rootMessage(ex), normalizeSql(sql), sanitizeParams(params), ex);
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private String normalizeSql(String sql) {
        return sql == null ? "" : sql.replaceAll("\\s+", " ").trim();
    }

    private List<Object> sanitizeParams(List<Object> params) {
        if (params == null || params.isEmpty()) {
            return List.of();
        }
        return params.stream().map(this::sanitizeValue).collect(Collectors.toList());
    }

    private Object sanitizeValue(Object value) {
        if (value instanceof String text && text.length() > 200) {
            return text.substring(0, 200) + "...";
        }
        return value;
    }
}
