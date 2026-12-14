package com.recruiting.candidates.common.error;

/** Stable error identifiers returned in the {@code code} field of every error response. */
public enum ErrorCode {
    VALIDATION_FAILED,
    MALFORMED_REQUEST,
    INVALID_PARAMETER,
    CANDIDATE_NOT_FOUND,
    RESOURCE_NOT_FOUND,
    DUPLICATE_EMAIL,
    VERSION_CONFLICT,
    DATA_CONFLICT,
    METHOD_NOT_ALLOWED,
    UNSUPPORTED_MEDIA_TYPE,
    NOT_ACCEPTABLE,
    UNAUTHORIZED,
    FORBIDDEN,
    BAD_REQUEST,
    INTERNAL_ERROR
}
