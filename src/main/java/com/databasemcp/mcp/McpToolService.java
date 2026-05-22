package com.databasemcp.mcp;

import com.databasemcp.exception.AppException;
import com.databasemcp.model.PaginatedQueryRequest;
import com.databasemcp.model.SqlExecuteRequest;
import com.databasemcp.service.MetadataService;
import com.databasemcp.service.QueryService;
import com.databasemcp.service.SqlExecutionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class McpToolService {

    private final MetadataService metadataService;
    private final QueryService queryService;
    private final SqlExecutionService sqlExecutionService;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public McpToolService(
            MetadataService metadataService,
            QueryService queryService,
            SqlExecutionService sqlExecutionService,
            ObjectMapper objectMapper,
            Validator validator
    ) {
        this.metadataService = metadataService;
        this.queryService = queryService;
        this.sqlExecutionService = sqlExecutionService;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    public McpSchema.CallToolResult call(CheckedSupplier supplier) {
        try {
            return toResult(supplier.get());
        } catch (Exception ex) {
            return toResultUnchecked(errorBody(ex));
        }
    }

    public Map<String, Object> getDatasources() {
        return metadataService.getDatasources();
    }

    public Map<String, Object> getDatabases(Map<String, Object> arguments) {
        return metadataService.getDatabases(requireString(arguments, "datasource_name"));
    }

    public Map<String, Object> getTables(Map<String, Object> arguments) {
        return metadataService.getTables(
                requireString(arguments, "datasource_name"),
                optionalString(arguments, "database_name")
        );
    }

    public Map<String, Object> getColumns(Map<String, Object> arguments) {
        return metadataService.getTableColumns(
                requireString(arguments, "datasource_name"),
                optionalString(arguments, "database_name"),
                requireString(arguments, "table_name")
        );
    }

    public Map<String, Object> getIndexes(Map<String, Object> arguments) {
        return metadataService.getTableIndexes(
                requireString(arguments, "datasource_name"),
                optionalString(arguments, "database_name"),
                requireString(arguments, "table_name")
        );
    }

    public Map<String, Object> getForeignKeys(Map<String, Object> arguments) {
        return metadataService.getTableForeignKeys(
                requireString(arguments, "datasource_name"),
                optionalString(arguments, "database_name"),
                requireString(arguments, "table_name")
        );
    }

    public Map<String, Object> getStats(Map<String, Object> arguments) {
        return metadataService.getTableStats(
                requireString(arguments, "datasource_name"),
                optionalString(arguments, "database_name"),
                requireString(arguments, "table_name")
        );
    }

    public Map<String, Object> queryTablePaginated(Map<String, Object> arguments) {
        PaginatedQueryRequest request = convertAndValidate(arguments, PaginatedQueryRequest.class);
        return queryService.queryTablePaginated(request);
    }

    public Map<String, Object> executeSql(Map<String, Object> arguments) {
        SqlExecuteRequest request = convertAndValidate(arguments, SqlExecuteRequest.class);
        return sqlExecutionService.execute(request);
    }

    private McpSchema.CallToolResult toResult(Object payload) throws JsonProcessingException {
        String json = objectMapper.writeValueAsString(payload);
        return McpSchema.CallToolResult.builder()
                .textContent(java.util.List.of(json))
                .isError(false)
                .build();
    }

    private McpSchema.CallToolResult toResultUnchecked(Object payload) {
        try {
            return toResult(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("序列化 MCP 响应失败", ex);
        }
    }

    private Map<String, Object> errorBody(Exception ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("error", ex.getMessage());
        if (ex instanceof AppException appException) {
            body.put("error_code", appException.getErrorCode());
        } else {
            body.put("error_code", "INTERNAL_ERROR");
            body.put("error_type", ex.getClass().getSimpleName());
        }
        return body;
    }

    private String requireString(Map<String, Object> arguments, String key) {
        String value = optionalString(arguments, key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("缺少必需参数: " + key);
        }
        return value;
    }

    private String optionalString(Map<String, Object> arguments, String key) {
        Object value = arguments == null ? null : arguments.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private <T> T convertAndValidate(Map<String, Object> arguments, Class<T> type) {
        T request = objectMapper.convertValue(arguments, type);
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException(violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.joining("; ")));
        }
        return request;
    }

    @FunctionalInterface
    public interface CheckedSupplier {
        Object get() throws Exception;
    }
}
