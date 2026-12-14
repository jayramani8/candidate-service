package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.candidate.domain.Candidate;
import com.recruiting.candidates.candidate.domain.CandidateStatus;
import com.recruiting.candidates.candidate.dto.CreateCandidateRequest;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateMapperTest {

    @Test
    void applyTrimsValuesLowerCasesEmailAndStoresBlankOptionalFieldsAsNull() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "  Priya ", " Sharma  ", "  Priya.Sharma@Example.COM ", "   ", "", " Acme ", null,
                4, null, List.of("Java"));
        Candidate candidate = new Candidate();

        CandidateMapper.apply(request, candidate);

        assertThat(candidate.getFirstName()).isEqualTo("Priya");
        assertThat(candidate.getLastName()).isEqualTo("Sharma");
        assertThat(candidate.getEmail()).isEqualTo("priya.sharma@example.com");
        assertThat(candidate.getPhone()).isNull();
        assertThat(candidate.getCurrentTitle()).isNull();
        assertThat(candidate.getCurrentCompany()).isEqualTo("Acme");
        assertThat(candidate.getLocation()).isNull();
        assertThat(candidate.getYearsOfExperience()).isEqualTo(4);
    }

    @Test
    void applyDefaultsStatusToNewWhenOmitted() {
        Candidate candidate = new Candidate();

        CandidateMapper.apply(new CreateCandidateRequest("A", "B", "a@b.co", null, null, null, null, 0, null, null),
                candidate);

        assertThat(candidate.getStatus()).isEqualTo(CandidateStatus.NEW);
        assertThat(candidate.getSkills()).isEmpty();
    }

    @Test
    void normalizeSkillsLowerCasesCollapsesWhitespaceDropsBlanksAndDeduplicates() {
        assertThat(CandidateMapper.normalizeSkills(Arrays.asList(" Spring   Boot ", "JAVA", "java", "  ", null)))
                .containsExactly("spring boot", "java");
    }

    @Test
    void normalizeSkillsOfNullIsEmpty() {
        assertThat(CandidateMapper.normalizeSkills(null)).isEmpty();
    }

    @Test
    void replacingSkillsKeepsUnchangedOnesAndRemovesMissingOnes() {
        Candidate candidate = new Candidate();
        candidate.replaceSkills(List.of("java", "sql"));

        candidate.replaceSkills(List.of("java", "kafka"));

        assertThat(candidate.getSkills()).containsExactlyInAnyOrder("java", "kafka");
    }
}
