package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.candidate.domain.CandidateStatus;

import java.time.Instant;
import java.util.Set;

/**
 * Normalised, already-validated search input. Every field is optional; {@code null} or empty means
 * "do not filter on this", and all present filters are combined with AND.
 *
 * @param text          free text matched (contains, case-insensitive) against name, email, title and company
 * @param statuses      candidate must be in one of these statuses
 * @param skills        lower-cased skill names
 * @param skillMatch    whether the candidate needs ALL or ANY of {@code skills}
 * @param location      contains, case-insensitive
 * @param company       contains, case-insensitive
 * @param minExperience inclusive lower bound in years
 * @param maxExperience inclusive upper bound in years
 * @param createdFrom   inclusive lower bound on creation time
 * @param createdBefore exclusive upper bound on creation time
 */
public record CandidateSearchCriteria(
        String text,
        Set<CandidateStatus> statuses,
        Set<String> skills,
        SkillMatch skillMatch,
        String location,
        String company,
        Integer minExperience,
        Integer maxExperience,
        Instant createdFrom,
        Instant createdBefore
) {
    public CandidateSearchCriteria {
        statuses = statuses == null ? Set.of() : Set.copyOf(statuses);
        skills = skills == null ? Set.of() : Set.copyOf(skills);
        skillMatch = skillMatch == null ? SkillMatch.ALL : skillMatch;
    }
}
