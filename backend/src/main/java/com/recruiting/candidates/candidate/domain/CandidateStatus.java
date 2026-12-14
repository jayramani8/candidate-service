package com.recruiting.candidates.candidate.domain;

/**
 * Where a candidate currently is in the hiring pipeline.
 * Stored by name, so constants may be added but must never be renamed without a data migration.
 */
public enum CandidateStatus {
    NEW,
    SCREENING,
    INTERVIEWING,
    OFFERED,
    HIRED,
    REJECTED,
    WITHDRAWN
}
