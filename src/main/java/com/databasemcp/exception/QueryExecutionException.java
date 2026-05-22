package com.databasemcp.exception;

public class QueryExecutionException extends AppException {

    public QueryExecutionException(String message) {
        super(message, "QUERY_EXECUTION_ERROR");
    }

    public QueryExecutionException(String message, Throwable cause) {
        super(message, "QUERY_EXECUTION_ERROR", cause);
    }
}
