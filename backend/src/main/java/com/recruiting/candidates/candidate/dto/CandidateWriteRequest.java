package com.recruiting.candidates.candidate.dto;

import com.recruiting.candidates.candidate.domain.CandidateStatus;

import java.util.List;

/** Fields shared by create and update requests, so both are applied to the entity by the same code. */
public sealed interface CandidateWriteRequest permits CreateCandidateRequest, UpdateCandidateRequest {

    String firstName();

    String lastName();

    String email();

    String phone();

    String currentTitle();

    String currentCompany();

    String location();

    Integer yearsOfExperience();

    CandidateStatus status();

    List<String> skills();
}
