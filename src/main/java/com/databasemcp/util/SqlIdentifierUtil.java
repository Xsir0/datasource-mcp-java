package com.databasemcp.util;

import com.databasemcp.config.model.DatabaseType;
import com.databasemcp.exception.BadRequestException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SqlIdentifierUtil {

    private static final Pattern IDENTIFIER_PART = Pattern.compile("[A-Za-z0-9_]+");
    private static final Pattern COLUMN_PATTERN = Pattern.compile(
            "(?i)^([A-Za-z0-9_$.]+|\\*)(?:\\s+AS\\s+([A-Za-z0-9_]+)|\\s+([A-Za-z0-9_]+))?$");
    private static final Pattern ORDER_PATTERN = Pattern.compile(
            "(?i)^([A-Za-z0-9_$.]+)(?:\\s+(ASC|DESC))?$");

    private SqlIdentifierUtil() {
    }

    public static String quoteQualifiedIdentifier(String identifier, DatabaseType databaseType) {
        if (identifier == null || identifier.isBlank()) {
            throw new BadRequestException("标识符不能为空");
        }
        if (containsUnsafeToken(identifier)) {
            throw new BadRequestException("标识符包含非法字符: " + identifier);
        }

        String[] parts = identifier.trim().split("\\.");
        List<String> quoted = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!IDENTIFIER_PART.matcher(trimmed).matches()) {
                throw new BadRequestException("标识符格式非法: " + identifier);
            }
            quoted.add(quoteSimple(trimmed, databaseType));
        }
        return String.join(".", quoted);
    }

    public static String sanitizeColumnSelection(String columns, DatabaseType databaseType) {
        if (columns == null || columns.isBlank() || "*".equals(columns.trim())) {
            return "*";
        }

        List<String> sanitized = new ArrayList<>();
        for (String rawColumn : columns.split(",")) {
            Matcher matcher = COLUMN_PATTERN.matcher(rawColumn.trim());
            if (!matcher.matches()) {
                throw new BadRequestException("非法 columns 参数: " + rawColumn);
            }

            String base = matcher.group(1);
            if ("*".equals(base)) {
                sanitized.add("*");
                continue;
            }

            String expression = quoteQualifiedIdentifier(base, databaseType);
            String alias = matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            if (alias != null && !alias.isBlank()) {
                expression = expression + " AS " + quoteSimple(alias.trim(), databaseType);
            }
            sanitized.add(expression);
        }
        return String.join(", ", sanitized);
    }

    public static String sanitizeOrderBy(String orderBy, DatabaseType databaseType) {
        if (orderBy == null || orderBy.isBlank()
                || "string".equalsIgnoreCase(orderBy.trim())
                || "none".equalsIgnoreCase(orderBy.trim())) {
            return "";
        }

        List<String> clauses = new ArrayList<>();
        for (String rawOrder : orderBy.split(",")) {
            Matcher matcher = ORDER_PATTERN.matcher(rawOrder.trim());
            if (!matcher.matches()) {
                throw new BadRequestException("非法 order_by 参数: " + rawOrder);
            }

            String column = quoteQualifiedIdentifier(matcher.group(1), databaseType);
            String direction = matcher.group(2);
            clauses.add(direction == null ? column : column + " " + direction.toUpperCase());
        }

        return "ORDER BY " + String.join(", ", clauses);
    }

    private static String quoteSimple(String identifierPart, DatabaseType databaseType) {
        return switch (databaseType) {
            case SQLSERVER -> "[" + identifierPart.replace("]", "]]") + "]";
            case MYSQL -> "`" + identifierPart.replace("`", "``") + "`";
        };
    }

    private static boolean containsUnsafeToken(String value) {
        return value.contains(";") || value.contains("--") || value.contains("/*") || value.contains("*/");
    }
}
