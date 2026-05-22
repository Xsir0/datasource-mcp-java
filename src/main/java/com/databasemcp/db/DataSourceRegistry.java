package com.databasemcp.db;

import com.databasemcp.config.AppConfigService;
import com.databasemcp.config.model.DataSourceConfig;
import com.databasemcp.exception.QueryExecutionException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DataSourceRegistry {

    private final AppConfigService configService;
    private final Map<String, HikariDataSource> pools = new ConcurrentHashMap<>();

    public DataSourceRegistry(AppConfigService configService) {
        this.configService = configService;
    }

    public DatabaseClient getClient(String datasourceName, String requestedDatabaseName) {
        DataSourceConfig baseConfig = configService.requireDatasource(datasourceName);
        String actualDatabaseName = baseConfig.actualDatabaseName(requestedDatabaseName);
        HikariDataSource dataSource = pools.computeIfAbsent(poolKey(datasourceName, actualDatabaseName),
                key -> createDataSource(baseConfig, actualDatabaseName));
        return new DatabaseClient(
                datasourceName,
                actualDatabaseName,
                baseConfig,
                new JdbcTemplate(dataSource)
        );
    }

    @PreDestroy
    public void closeAll() {
        pools.values().forEach(HikariDataSource::close);
        pools.clear();
    }

    private HikariDataSource createDataSource(DataSourceConfig config, String databaseName) {
        try {
            HikariConfig hikariConfig = new HikariConfig();
            hikariConfig.setPoolName(config.name() + "-" + databaseName);
            hikariConfig.setDriverClassName(JdbcUrlFactory.driverClassName(config));
            hikariConfig.setJdbcUrl(JdbcUrlFactory.buildJdbcUrl(config, databaseName));
            hikariConfig.setUsername(config.username());
            hikariConfig.setPassword(config.password());
            hikariConfig.setMaximumPoolSize(5);
            hikariConfig.setMinimumIdle(1);
            hikariConfig.setAutoCommit(true);
            hikariConfig.setConnectionTimeout(30_000);
            hikariConfig.setValidationTimeout(5_000);
            hikariConfig.setConnectionTestQuery("SELECT 1");
            Properties driverProperties = JdbcUrlFactory.connectionProperties(config, 30);
            driverProperties.remove("user");
            driverProperties.remove("password");
            hikariConfig.setDataSourceProperties(driverProperties);
            return new HikariDataSource(hikariConfig);
        } catch (Exception ex) {
            throw new QueryExecutionException("连接池初始化失败 [" + config.name() + "]: " + ex.getMessage(), ex);
        }
    }

    private String poolKey(String datasourceName, String databaseName) {
        return datasourceName + ":" + databaseName;
    }
}
