package com.recruiting.candidates.candidate.dto;

import com.recruiting.candidates.candidate.domain.CandidateStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

import static com.recruiting.candidates.candidate.dto.CandidateConstraints.*;

@Schema(description = "Data for a new candidate")
public record CreateCandidateRequest(
        @Schema(example = "Priya")
        @NotBlank @Size(max = NAME_MAX)
        String firstName,

        @Schema(example = "Sharma")
        @NotBlank @Size(max = NAME_MAX)
        String lastName,

        @Schema(example = "priya.sharma@example.com", description = "Unique, compared case-insensitively")
        @NotBlank @Size(max = EMAIL_MAX) @Email(regexp = EMAIL_PATTERN)
        String email,

        @Schema(example = "+91 98765 43210")
        @Size(max = PHONE_MAX) @Pattern(regexp = PHONE_PATTERN, message = PHONE_MESSAGE)
        String phone,

        @Schema(example = "Backend Engineer")
        @Size(max = TITLE_MAX)
        String currentTitle,

        @Schema(example = "Acme Corp")
        @Size(max = COMPANY_MAX)
        String currentCompany,

        @Schema(example = "Pune")
        @Size(max = LOCATION_MAX)
        String location,

        @Schema(example = "5")
        @NotNull @Min(0) @Max(EXPERIENCE_MAX)
        Integer yearsOfExperience,

        @Schema(description = "Defaults to NEW when omitted")
        CandidateStatus status,

        @Schema(example = "[\"Java\", \"Spring Boot\", \"PostgreSQL\"]",
                description = "Stored lower-cased; duplicates are removed")
        @Size(max = SKILLS_PER_CANDIDATE_MAX)
        List<@NotBlank @Size(max = SKILL_MAX) String> skills
) implements CandidateWriteRequest {
}
