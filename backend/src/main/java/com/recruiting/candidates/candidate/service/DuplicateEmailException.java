package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.common.error.ApiException;
import com.recruiting.candidates.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

public class DuplicateEmailException extends ApiException {

    public DuplicateEmailException(String email) {
        super(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_EMAIL, "A candidate with email '" + email + "' already exists");
    }
}
