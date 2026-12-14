package com.recruiting.candidates.candidate.api;

import com.recruiting.candidates.candidate.domain.CandidateStatus;
import com.recruiting.candidates.candidate.service.CandidateMapper;
import com.recruiting.candidates.candidate.service.CandidateSearchCriteria;
import com.recruiting.candidates.candidate.service.SkillMatch;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.recruiting.candidates.candidate.dto.CandidateConstraints.EXPERIENCE_MAX;
import static com.recruiting.candidates.candidate.dto.CandidateConstraints.LOCATION_MAX;
import static com.recruiting.candidates.candidate.dto.CandidateConstraints.SKILL_MAX;

/**
 * Query parameters of {@code GET /api/v1/candidates}. All are optional and combined with AND.
 * List parameters accept repeated values ({@code status=NEW&status=SCREENING}) or a comma-separated list.
 */
public record CandidateSearchParams(
        @Parameter(description = "Free text matched against full name, email, title and company (contains, case-insensitive)")
        @Size(max = 100)
        String q,

        @Parameter(description = "One or more statuses; matches any of them")
        @Size(max = 10)
        List<CandidateStatus> status,

        @Parameter(description = "One or more skills (case-insensitive exact match)")
        @Size(max = 20)
        List<@Size(max = SKILL_MAX) String> skills,

        @Parameter(description = "ALL (default): candidate has every skill. ANY: candidate has at least one")
        SkillMatch skillMatch,

        @Parameter(description = "Contains, case-insensitive")
        @Size(max = LOCATION_MAX)
        String location,

        @Parameter(description = "Current company; contains, case-insensitive")
        @Size(max = 150)
        String company,

        @Parameter(description = "Minimum years of experience (inclusive)")
        @Min(0) @Max(EXPERIENCE_MAX)
        Integer minExperience,

        @Parameter(description = "Maximum years of experience (inclusive)")
        @Min(0) @Max(EXPERIENCE_MAX)
        Integer maxExperience,

        @Parameter(description = "Created on or after this date (UTC), e.g. 2026-01-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdFrom,

        @Parameter(description = "Created on or before this date (UTC), e.g. 2026-12-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate createdTo
) {

    @Schema(hidden = true)
    @AssertTrue(message = "minExperience must not be greater than maxExperience")
    public boolean isExperienceRangeValid() {
        return minExperience == null || maxExperience == null || minExperience <= maxExperience;
    }

    @Schema(hidden = true)
    @AssertTrue(message = "createdFrom must not be after createdTo")
    public boolean isCreatedRangeValid() {
        return createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo);
    }

    /** Normalises the raw parameters with the same rules used when data is stored. */
    CandidateSearchCriteria toCriteria() {
        return new CandidateSearchCriteria(
                CandidateMapper.normalizeText(q),
                status == null ? Set.of() : status.stream().filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet()),
                CandidateMapper.normalizeSkills(skills),
                skillMatch,
                CandidateMapper.normalizeText(location),
                CandidateMapper.normalizeText(company),
                minExperience,
                maxExperience,
                createdFrom == null ? null : createdFrom.atStartOfDay(ZoneOffset.UTC).toInstant(),
                // createdTo is inclusive for the caller, so the query uses "< start of the next day".
                createdTo == null ? null : createdTo.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
    }
}
