package com.databasemcp.web;

import com.databasemcp.exception.AppException;
import com.databasemcp.exception.ForbiddenSqlException;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class, ConstraintViolationException.class})
    public ResponseEntity<Map<String, Object>> handleValidation(Exception exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("error", "Request validation failed");
        body.put("error_code", "VALIDATION_ERROR");
        body.put("details", exception.getMessage());
        return ResponseEntity.unprocessableEntity().body(body);
    }

    @ExceptionHandler(ForbiddenSqlException.class)
    public ResponseEntity<Map<String, Object>> handleForbiddenSql(ForbiddenSqlException exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("error", exception.getMessage());
        body.put("error_code", exception.getErrorCode());
        body.put("sanitized_sql", exception.getSanitizedSql());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(AppException.class)
    public ResponseEntity<Map<String, Object>> handleAppException(AppException exception) {
        HttpStatus status = "DATASOURCE_NOT_FOUND".equals(exception.getErrorCode())
                || "BAD_REQUEST".equals(exception.getErrorCode())
                ? HttpStatus.BAD_REQUEST : HttpStatus.INTERNAL_SERVER_ERROR;

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("error", exception.getMessage());
        body.put("error_code", exception.getErrorCode());
        return ResponseEntity.status(status).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnknown(Exception exception) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("error", "Internal server error: " + exception.getMessage());
        body.put("error_code", "INTERNAL_ERROR");
        body.put("error_type", exception.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
