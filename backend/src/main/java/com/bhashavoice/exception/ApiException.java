package com.bhashavoice.exception;

import org.springframework.http.HttpStatus;

/** A user-safe error: status + stable code + friendly message. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final ErrorCode code;

    public ApiException(HttpStatus status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() { return status; }
    public ErrorCode code() { return code; }
}
