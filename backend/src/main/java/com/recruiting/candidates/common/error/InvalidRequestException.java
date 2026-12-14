package com.recruiting.candidates.common.error;

import org.springframework.http.HttpStatus;

/** A request that is well-formed but asks for something the API does not support (e.g. an unknown sort field). */
public class InvalidRequestException extends ApiException {

    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_PARAMETER, message);
    }
}
