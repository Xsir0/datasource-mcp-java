package com.databasemcp.exception;

public class BadRequestException extends AppException {

    public BadRequestException(String message) {
        super(message, "BAD_REQUEST");
    }
}
