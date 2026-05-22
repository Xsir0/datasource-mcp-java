package com.databasemcp.service;

import com.databasemcp.config.AppConfigService;
import com.databasemcp.config.model.DataSourceConfig;
import com.databasemcp.config.model.HealthCheckConfig;
import com.databasemcp.db.DataSourceRegistry;
import com.databasemcp.db.JdbcUrlFactory;
import jakarta.annotation.PreDestroy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
public class HealthCheckService {

    private static final Logger LOGGER = LoggerFactory.getLogger("database-mcp.startup");
    private static final Logger SQL_LOGGER = LoggerFactory.getLogger("database-mcp.sql");

    private final AppConfigService configService;
    private final DataSourceRegistry dataSourceRegistry;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "database-health-checker");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, HealthStatus> healthCache = new ConcurrentHashMap<>();

    public HealthCheckService(AppConfigService configService, DataSourceRegistry dataSourceRegistry) {
        this.configService = configService;
        this.dataSourceRegistry = dataSourceRegistry;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        warmUpAllAtStartup();
        HealthCheckConfig config = configService.getHealthCheckConfig();
        if (!config.enabled()) {
            return;
        }
        scheduler.scheduleAtFixedRate(this::safeCheckAll,
                config.intervalMinutes(), config.intervalMinutes(), TimeUnit.MINUTES);
    }

    public Map<String, Object> statusFor(String datasourceName) {
        HealthStatus status = healthCache.get(datasourceName);
        if (status == null) {
            Map<String, Object> unknown = new LinkedHashMap<>();
            unknown.put("status", "unknown");
            unknown.put("message", "尚未检测");
            unknown.put("latency_ms", 0);
            unknown.put("last_check", null);
            unknown.put("check_count", 0);
            unknown.put("error_count", 0);
            return unknown;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", status.status());
        result.put("message", status.message());
        result.put("latency_ms", status.latencyMs());
        result.put("last_check", status.lastCheck().toString());
        result.put("check_count", status.checkCount());
        result.put("error_count", status.errorCount());
        return result;
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }

    private void safeCheckAll() {
        try {
            checkAll(false);
        } catch (Exception ex) {
            LOGGER.error("定时数据库健康检测执行失败: {}", ex.getMessage(), ex);
        }
    }

    private void warmUpAllAtStartup() {
        LOGGER.info("开始初始化 {} 个数据源连接", configService.getDatasources().size());
        checkAll(true);
    }

    private void checkAll(boolean startupPhase) {
        for (Map.Entry<String, DataSourceConfig> entry : configService.getDatasources().entrySet()) {
            healthCache.put(entry.getKey(), checkSingle(entry.getKey(), entry.getValue(), healthCache.get(entry.getKey()), startupPhase));
        }
    }

    private HealthStatus checkSingle(
            String datasourceName,
            DataSourceConfig config,
            HealthStatus previous,
            boolean startupPhase
    ) {
        if (startupPhase) {
            return warmUpSingle(datasourceName, config, previous);
        }

        HealthCheckConfig healthCheckConfig = configService.getHealthCheckConfig();
        long startNanos = System.nanoTime();
        int checkCount = previous == null ? 1 : previous.checkCount() + 1;
        int errorCount = previous == null ? 0 : previous.errorCount();

        try {
            Class.forName(JdbcUrlFactory.driverClassName(config));
            try (Connection connection = DriverManager.getConnection(
                    JdbcUrlFactory.buildJdbcUrl(config, config.dbName()),
                    JdbcUrlFactory.connectionProperties(config, healthCheckConfig.timeoutSeconds()));
                 Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(healthCheckConfig.timeoutSeconds());
                statement.execute("SELECT 1");
            }
            double latencyMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            SQL_LOGGER.info("SQL SUCCESS | datasource={}({}:{})/{} | elapsed={}ms | scalar | sql=SELECT 1 | params=[]",
                    datasourceName, config.type().value(), config.host(), config.dbName(),
                    elapsedMillis(startNanos));
            return new HealthStatus("ok", "连接正常", latencyMs, Instant.now(), checkCount, errorCount);
        } catch (Exception ex) {
            double latencyMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            SQL_LOGGER.error("SQL ERROR | datasource={}({}:{})/{} | elapsed={}ms | error={} | sql=SELECT 1 | params=[]",
                    datasourceName, config.type().value(), config.host(), config.dbName(),
                    elapsedMillis(startNanos), ex.getMessage(), ex);
            return new HealthStatus("error", "连接失败: " + ex.getMessage(), latencyMs, Instant.now(), checkCount, errorCount + 1);
        }
    }

    private HealthStatus warmUpSingle(String datasourceName, DataSourceConfig config, HealthStatus previous) {
        long startNanos = System.nanoTime();
        int checkCount = previous == null ? 1 : previous.checkCount() + 1;
        int errorCount = previous == null ? 0 : previous.errorCount();
        String databaseName = null;

        try {
            databaseName = config.actualDatabaseName(null);
            dataSourceRegistry.getClient(datasourceName, databaseName).queryForScalar("SELECT 1", List.of());
            double latencyMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            LOGGER.info("数据源初始化成功 | datasource={} | db_type={} | host={} | database={} | latency_ms={}",
                    datasourceName, config.type().value(), config.host(), databaseName, String.format("%.2f", latencyMs));
            return new HealthStatus("ok", "连接正常", latencyMs, Instant.now(), checkCount, errorCount);
        } catch (Exception ex) {
            double latencyMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            LOGGER.error("数据源初始化失败 | datasource={} | db_type={} | host={} | database={} | latency_ms={} | error={}",
                    datasourceName, config.type().value(), config.host(), databaseName, String.format("%.2f", latencyMs),
                    ex.getMessage(), ex);
            return new HealthStatus("error", "连接失败: " + ex.getMessage(), latencyMs, Instant.now(), checkCount, errorCount + 1);
        }
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private record HealthStatus(
            String status,
            String message,
            double latencyMs,
            Instant lastCheck,
            int checkCount,
            int errorCount
    ) {
    }
}
