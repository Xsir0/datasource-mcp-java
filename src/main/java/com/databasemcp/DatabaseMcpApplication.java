package com.databasemcp;

import com.databasemcp.bootstrap.BootstrapConfig;
import com.databasemcp.bootstrap.ConfigBootstrap;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class DatabaseMcpApplication {

    public static void main(String[] args) {
        BootstrapConfig bootstrapConfig = ConfigBootstrap.load();

        SpringApplication application = new SpringApplication(DatabaseMcpApplication.class);
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("app.config.path", bootstrapConfig.configPath().toString());
        defaults.put("server.port", bootstrapConfig.serverPort());
        defaults.put("server.address", bootstrapConfig.serverHost());
        defaults.put("logging.file.name", bootstrapConfig.loggingFile());
        defaults.put("logging.level.root", bootstrapConfig.loggingLevel());
        application.setDefaultProperties(defaults);
        application.run(args);
    }
}
