package com.recruiting.candidates.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base class for expected business errors. Each carries the HTTP status and a stable, machine-readable
 * error code so clients can react without parsing the human-readable message.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode code;

    protected ApiException(HttpStatus status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public ErrorCode getCode() {
        return code;
    }
}
