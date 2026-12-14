package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.common.error.ApiException;
import com.recruiting.candidates.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

import java.util.UUID;

public class CandidateNotFoundException extends ApiException {

    public CandidateNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, ErrorCode.CANDIDATE_NOT_FOUND, "Candidate with id '" + id + "' was not found");
    }
}
