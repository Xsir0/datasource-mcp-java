package com.databasemcp.util;

import com.databasemcp.config.model.DatabaseType;
import com.databasemcp.exception.BadRequestException;
import com.databasemcp.exception.ForbiddenSqlException;
import com.databasemcp.model.WhereConditionRequest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class SqlValidator {

    private static final Set<String> FORBIDDEN_KEYWORDS = Set.of(
            "DROP", "TRUNCATE", "DELETE", "ALTER", "CREATE",
            "EXEC", "EXECUTE", "SP_", "XP_", "SHUTDOWN",
            "RESTORE", "BACKUP", "KILL", "DENY", "REVOKE",
            "INSERT", "UPDATE", "GRANT", "RECONFIGURE",
            "DISABLE", "ENABLE", "MERGE", "COMMIT", "ROLLBACK",
            "SAVE", "USE", "SET", "PRINT", "RAISERROR", "WAITFOR",
            "OPENROWSET", "OPENDATASOURCE", "OPENQUERY", "OPENXML"
    );

    private static final Set<String> ALLOWED_OPERATORS = Set.of(
            "=", "!=", ">", "<", ">=", "<=", "LIKE", "IN", "IS NULL", "IS NOT NULL", "BETWEEN"
    );

    private SqlValidator() {
    }

    public static String validateReadOnlySql(String sql) {
        String sanitized = removeComments(sql);
        if (sanitized.isBlank()) {
            throw new ForbiddenSqlException("SQL 语句为空", "EMPTY_SQL", "****");
        }

        String upperSql = sanitized.toUpperCase();
        for (String keyword : FORBIDDEN_KEYWORDS) {
            Pattern pattern = Pattern.compile("\\b" + Pattern.quote(keyword) + "\\b");
            if (pattern.matcher(upperSql).find()) {
                throw new ForbiddenSqlException(
                        "SQL 语句包含禁止的关键字: " + keyword,
                        "FORBIDDEN_KEYWORD",
                        "****"
                );
            }
        }

        String firstWord = upperSql.split("\\s+")[0];
        if (!"SELECT".equals(firstWord) && !"WITH".equals(firstWord)) {
            throw new ForbiddenSqlException(
                    "只允许执行 SELECT 查询语句，当前语句以 '" + firstWord + "' 开头",
                    "NOT_READONLY",
                    "****"
            );
        }

        if (upperSql.contains(" INTO ")) {
            throw new ForbiddenSqlException("禁止使用 INTO 关键字创建临时表", "INTO_FORBIDDEN", "****");
        }

        return sanitized;
    }

    public static WhereClause buildWhereClause(List<WhereConditionRequest> conditions, DatabaseType databaseType) {
        if (conditions == null || conditions.isEmpty()) {
            return new WhereClause("", List.of());
        }

        List<String> clauses = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        for (WhereConditionRequest condition : conditions) {
            String column = SqlIdentifierUtil.quoteQualifiedIdentifier(condition.getColumn(), databaseType);
            String operator = condition.getOperator() == null ? "=" : condition.getOperator().trim().toUpperCase();
            if (!ALLOWED_OPERATORS.contains(operator)) {
                throw new BadRequestException("不支持的操作符: " + operator);
            }

            Object value = condition.getValue();
            switch (operator) {
                case "IS NULL", "IS NOT NULL" -> clauses.add(column + " " + operator);
                case "IN" -> {
                    List<Object> values = toList(value);
                    if (values.isEmpty()) {
                        throw new BadRequestException("IN 运算符至少需要一个值");
                    }
                    clauses.add(column + " IN (" + "?,".repeat(values.size()).replaceAll(",$", "") + ")");
                    params.addAll(values);
                }
                case "BETWEEN" -> {
                    List<Object> values = toList(value);
                    if (values.size() != 2) {
                        throw new BadRequestException("BETWEEN 运算符需要提供两个值");
                    }
                    clauses.add(column + " BETWEEN ? AND ?");
                    params.addAll(values);
                }
                default -> {
                    clauses.add(column + " " + operator + " ?");
                    params.add(value);
                }
            }
        }

        return new WhereClause("WHERE " + String.join(" AND ", clauses), params);
    }

    public static String removeComments(String sql) {
        if (sql == null) {
            return "";
        }
        String withoutLineComments = sql.replaceAll("--[^\\n]*", "");
        return withoutLineComments.replaceAll("/\\*.*?\\*/", "").trim();
    }

    private static List<Object> toList(Object value) {
        List<Object> values = new ArrayList<>();
        if (value instanceof Collection<?> collection) {
            values.addAll(collection);
            return values;
        }
        if (value != null) {
            values.add(value);
        }
        return values;
    }

    public record WhereClause(String clause, List<Object> params) {
    }
}
