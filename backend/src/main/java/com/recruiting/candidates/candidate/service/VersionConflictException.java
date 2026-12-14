package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.common.error.ApiException;
import com.recruiting.candidates.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

import java.util.UUID;

/** The client tried to update a candidate based on a version that is no longer current. */
public class VersionConflictException extends ApiException {

    public VersionConflictException(UUID id, long expected, long actual) {
        super(HttpStatus.CONFLICT, ErrorCode.VERSION_CONFLICT,
                "Candidate '" + id + "' was modified by someone else (you sent version " + expected
                        + ", current version is " + actual + "). Reload it and apply your changes again");
    }

    public VersionConflictException(UUID id) {
        super(HttpStatus.CONFLICT, ErrorCode.VERSION_CONFLICT,
                "Candidate '" + id + "' was modified concurrently. Reload it and apply your changes again");
    }
}
