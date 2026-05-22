package com.databasemcp.exception;

public class ForbiddenSqlException extends AppException {

    private final String sanitizedSql;

    public ForbiddenSqlException(String message, String errorCode, String sanitizedSql) {
        super(message, errorCode);
        this.sanitizedSql = sanitizedSql;
    }

    public String getSanitizedSql() {
        return sanitizedSql;
    }
}
