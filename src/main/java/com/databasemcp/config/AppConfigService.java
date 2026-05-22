package com.databasemcp.config;

import com.databasemcp.config.model.AppConfig;
import com.databasemcp.config.model.DataSourceConfig;
import com.databasemcp.config.model.DatabaseType;
import com.databasemcp.config.model.HealthCheckConfig;
import com.databasemcp.config.model.LoggingConfig;
import com.databasemcp.config.model.ServerConfig;
import com.databasemcp.exception.DatasourceNotFoundException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

@Service
public class AppConfigService {

    private final Path configPath;
    private volatile AppConfig config;

    public AppConfigService(@Value("${app.config.path:config.yaml}") String configPath) {
        this.configPath = Paths.get(configPath);
    }

    @PostConstruct
    public void load() {
        this.config = readConfig();
    }

    public AppConfig getConfig() {
        return config;
    }

    public Map<String, DataSourceConfig> getDatasources() {
        return config.datasources();
    }

    public DataSourceConfig requireDatasource(String datasourceName) {
        DataSourceConfig config = getDatasources().get(datasourceName);
        if (config == null) {
            throw new DatasourceNotFoundException(datasourceName);
        }
        return config;
    }

    public List<Map<String, Object>> getDatasourcesInfo() {
        List<Map<String, Object>> infos = new ArrayList<>();
        for (DataSourceConfig dataSourceConfig : getDatasources().values()) {
            infos.add(dataSourceConfig.toInfoMap());
        }
        return infos;
    }

    public HealthCheckConfig getHealthCheckConfig() {
        return config.healthCheck();
    }

    public String describeDatasources() {
        if (getDatasources().isEmpty()) {
            return "暂无配置的数据源";
        }

        StringBuilder builder = new StringBuilder("已配置的数据源:\n");
        for (DataSourceConfig dataSourceConfig : getDatasources().values()) {
            builder.append("- ")
                    .append(dataSourceConfig.name())
                    .append(" (")
                    .append(dataSourceConfig.type().value())
                    .append(")");
            if (hasText(dataSourceConfig.desc())) {
                builder.append(" - ").append(dataSourceConfig.desc());
            }
            builder.append("，默认数据库: ").append(dataSourceConfig.dbName()).append('\n');
        }
        return builder.toString().trim();
    }

    private AppConfig readConfig() {
        if (!Files.exists(configPath)) {
            throw new IllegalStateException("配置文件不存在: " + configPath.toAbsolutePath());
        }

        Yaml yaml = new Yaml();
        try (InputStream inputStream = Files.newInputStream(configPath)) {
            Object raw = yaml.load(inputStream);
            if (!(raw instanceof Map<?, ?> rawMap)) {
                throw new IllegalStateException("配置文件格式错误：缺少 datasources 配置");
            }
            Map<String, Object> root = normalizeMap(rawMap);
            Map<String, Object> datasourcesRaw = asMap(root.get("datasources"));
            if (datasourcesRaw.isEmpty()) {
                throw new IllegalStateException("配置文件格式错误：缺少 datasources 配置");
            }

            Map<String, DataSourceConfig> datasources = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : datasourcesRaw.entrySet()) {
                datasources.put(entry.getKey(), parseDatasource(entry.getKey(), asMap(entry.getValue())));
            }

            LoggingConfig loggingConfig = parseLogging(asMap(root.get("logging")));
            ServerConfig serverConfig = parseServer(asMap(root.get("server")));
            HealthCheckConfig healthCheckConfig = parseHealthCheck(asMap(root.get("health_check")));
            return new AppConfig(datasources, loggingConfig, serverConfig, healthCheckConfig);
        } catch (IOException ex) {
            throw new IllegalStateException("读取配置文件失败: " + configPath.toAbsolutePath(), ex);
        }
    }

    private DataSourceConfig parseDatasource(String name, Map<String, Object> values) {
        DatabaseType databaseType = DatabaseType.fromValue(getString(values, "type", "sqlserver"));
        String dbName = getString(values, "dbName", "");
        if (databaseType == DatabaseType.SQLSERVER && !hasText(dbName)) {
            throw new IllegalStateException("SQL Server 数据源必须显式配置 dbName: " + name);
        }
        Map<String, Object> extra = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (!List.of("type", "host", "port", "username", "password", "driver", "dbName",
                    "desc", "encrypt", "trust_cert", "charset").contains(entry.getKey())) {
                extra.put(entry.getKey(), entry.getValue());
            }
        }

        return new DataSourceConfig(
                name,
                databaseType,
                getString(values, "host", "localhost"),
                getInt(values, "port", databaseType == DatabaseType.SQLSERVER ? 1433 : 3306),
                getString(values, "username", databaseType == DatabaseType.SQLSERVER ? "sa" : "root"),
                getString(values, "password", ""),
                dbName,
                getString(values, "desc", ""),
                getString(values, "driver", "ODBC Driver 17 for SQL Server"),
                getBoolean(values, "encrypt", true),
                getBoolean(values, "trust_cert", true),
                getString(values, "charset", "utf8mb4"),
                extra
        );
    }

    private LoggingConfig parseLogging(Map<String, Object> values) {
        return new LoggingConfig(
                getString(values, "level", "INFO"),
                getString(values, "file", "logs/mcp.log"),
                getString(values, "max_size", "10MB"),
                getInt(values, "backup_count", 5)
        );
    }

    private ServerConfig parseServer(Map<String, Object> values) {
        return new ServerConfig(
                getInt(values, "port", 8000),
                getString(values, "host", "0.0.0.0")
        );
    }

    private HealthCheckConfig parseHealthCheck(Map<String, Object> values) {
        return new HealthCheckConfig(
                getBoolean(values, "enabled", true),
                getInt(values, "interval_minutes", 10),
                getInt(values, "timeout_seconds", 5)
        );
    }

    private static Map<String, Object> asMap(Object raw) {
        if (raw instanceof Map<?, ?> rawMap) {
            return normalizeMap(rawMap);
        }
        return Collections.emptyMap();
    }

    private static Map<String, Object> normalizeMap(Map<?, ?> rawMap) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        rawMap.forEach((key, value) -> normalized.put(String.valueOf(key), value));
        return normalized;
    }

    private static String getString(Map<String, Object> values, String key, String defaultValue) {
        Object value = values.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }

    private static int getInt(Map<String, Object> values, String key, int defaultValue) {
        Object value = values.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static boolean getBoolean(Map<String, Object> values, String key, boolean defaultValue) {
        Object value = values.get(key);
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text && hasText(text)) {
            return Boolean.parseBoolean(text.trim());
        }
        return defaultValue;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
