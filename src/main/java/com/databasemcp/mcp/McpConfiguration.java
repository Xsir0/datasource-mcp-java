package com.databasemcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.servlet.Servlet;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpConfiguration {

    @Bean
    public McpJsonMapper mcpJsonMapper(ObjectMapper objectMapper) {
        return new JacksonMcpJsonMapper(objectMapper);
    }

    @Bean
    public HttpServletStreamableServerTransportProvider mcpTransportProvider(McpJsonMapper jsonMapper) {
        return HttpServletStreamableServerTransportProvider.builder()
                .mcpEndpoint("/mcp")
                .jsonMapper(jsonMapper)
                .build();
    }

    @Bean
    public ServletRegistrationBean<Servlet> mcpServlet(HttpServletStreamableServerTransportProvider transportProvider) {
        ServletRegistrationBean<Servlet> registrationBean = new ServletRegistrationBean<>(transportProvider, "/mcp");
        registrationBean.setLoadOnStartup(1);
        return registrationBean;
    }

    @Bean(destroyMethod = "close")
    public McpSyncServer mcpServer(
            HttpServletStreamableServerTransportProvider transportProvider,
            McpToolService toolService,
            McpJsonMapper jsonMapper
    ) {
        return McpServer.sync(transportProvider)
                .serverInfo("database-mcp", "4.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .toolCall(tool("get_datasources", "获取已配置的数据源列表", emptyObjectSchema(), jsonMapper),
                        (exchange, request) -> toolService.call(toolService::getDatasources))
                .toolCall(tool("get_databases", "获取指定数据源的数据库列表", objectSchema(
                                Map.of("datasource_name", property("datasource_name", "string", "数据源名称")),
                                List.of("datasource_name")), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.getDatabases(request.arguments())))
                .toolCall(tool("get_tables", "获取指定数据库的表和视图", objectSchema(
                                Map.of(
                                        "datasource_name", property("datasource_name", "string", "数据源名称"),
                                        "database_name", property("database_name", "string", "数据库名称，可选")
                                ),
                                List.of("datasource_name")), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.getTables(request.arguments())))
                .toolCall(tool("get_table_columns", "获取表结构信息", objectSchema(
                                Map.of(
                                        "datasource_name", property("datasource_name", "string", "数据源名称"),
                                        "database_name", property("database_name", "string", "数据库名称，可选"),
                                        "table_name", property("table_name", "string", "表名")
                                ),
                                List.of("datasource_name", "table_name")), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.getColumns(request.arguments())))
                .toolCall(tool("get_table_indexes", "获取表索引信息", objectSchema(
                                Map.of(
                                        "datasource_name", property("datasource_name", "string", "数据源名称"),
                                        "database_name", property("database_name", "string", "数据库名称，可选"),
                                        "table_name", property("table_name", "string", "表名")
                                ),
                                List.of("datasource_name", "table_name")), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.getIndexes(request.arguments())))
                .toolCall(tool("get_table_foreign_keys", "获取表外键关系", objectSchema(
                                Map.of(
                                        "datasource_name", property("datasource_name", "string", "数据源名称"),
                                        "database_name", property("database_name", "string", "数据库名称，可选"),
                                        "table_name", property("table_name", "string", "表名")
                                ),
                                List.of("datasource_name", "table_name")), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.getForeignKeys(request.arguments())))
                .toolCall(tool("get_table_stats", "获取表统计信息", objectSchema(
                                Map.of(
                                        "datasource_name", property("datasource_name", "string", "数据源名称"),
                                        "database_name", property("database_name", "string", "数据库名称，可选"),
                                        "table_name", property("table_name", "string", "表名")
                                ),
                                List.of("datasource_name", "table_name")), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.getStats(request.arguments())))
                .toolCall(tool("query_table_paginated", "分页查询表数据", querySchema(), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.queryTablePaginated(request.arguments())))
                .toolCall(tool("execute_sql", "安全执行只读 SQL", executeSchema(), jsonMapper),
                        (exchange, request) -> toolService.call(() -> toolService.executeSql(request.arguments())))
                .build();
    }

    private McpSchema.Tool tool(
            String name,
            String description,
            Map<String, Object> inputSchema,
            McpJsonMapper jsonMapper
    ) {
        return McpSchema.Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(jsonMapper, toJson(jsonMapper, inputSchema))
                .build();
    }

    private Map<String, Object> emptyObjectSchema() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of());
        return schema;
    }

    private Map<String, Object> objectSchema(Map<String, Object> properties, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        if (required != null && !required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }

    private Map<String, Object> property(String name, String type, String description) {
        Map<String, Object> property = new LinkedHashMap<>();
        property.put("type", type);
        property.put("description", description);
        return property;
    }

    private Map<String, Object> querySchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("datasource_name", property("datasource_name", "string", "数据源名称"));
        properties.put("database_name", property("database_name", "string", "数据库名称，可选"));
        properties.put("table_name", property("table_name", "string", "表名"));
        properties.put("columns", property("columns", "string", "查询列，默认 *"));
        properties.put("order_by", property("order_by", "string", "排序字段，如 id DESC"));
        properties.put("page", property("page", "integer", "页码"));
        properties.put("page_size", property("page_size", "integer", "每页条数"));
        properties.put("where", whereSchema());
        return objectSchema(properties, List.of("datasource_name", "table_name"));
    }

    private Map<String, Object> whereSchema() {
        Map<String, Object> valueProperty = new LinkedHashMap<>();
        valueProperty.put("description", "比较值");

        Map<String, Object> item = objectSchema(Map.of(
                "column", property("column", "string", "列名"),
                "operator", property("operator", "string", "操作符"),
                "value", valueProperty
        ), List.of("column", "operator"));

        Map<String, Object> property = new LinkedHashMap<>();
        property.put("type", "array");
        property.put("items", item);
        property.put("description", "WHERE 条件列表");
        return property;
    }

    private Map<String, Object> executeSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("datasource_name", property("datasource_name", "string", "数据源名称"));
        properties.put("database_name", property("database_name", "string", "数据库名称，可选"));
        properties.put("sql", property("sql", "string", "只读 SQL"));

        Map<String, Object> paramsProperty = new LinkedHashMap<>();
        paramsProperty.put("type", "array");
        paramsProperty.put("description", "参数化查询参数");
        properties.put("params", paramsProperty);
        return objectSchema(properties, List.of("datasource_name", "sql"));
    }

    private String toJson(McpJsonMapper jsonMapper, Map<String, Object> value) {
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (IOException ex) {
            throw new IllegalStateException("无法序列化 MCP input schema", ex);
        }
    }
}
