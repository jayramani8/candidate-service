package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.candidate.domain.Candidate;
import com.recruiting.candidates.candidate.domain.CandidateStatus;
import com.recruiting.candidates.candidate.dto.CreateCandidateRequest;
import com.recruiting.candidates.candidate.dto.UpdateCandidateRequest;
import com.recruiting.candidates.candidate.repository.CandidateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Business rules of the service in isolation; persistence behaviour is covered by the integration tests. */
@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    private static final UUID ID = UUID.randomUUID();

    @Mock
    private CandidateRepository repository;

    @InjectMocks
    private CandidateService service;

    @Test
    void createRejectsEmailThatAlreadyExistsIgnoringCase() {
        when(repository.existsByEmail("priya@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(createRequest("Priya@Example.com")))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("priya@example.com");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createTranslatesUniqueConstraintRaceIntoDuplicateEmail() {
        when(repository.existsByEmail("priya@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("insert failed",
                new SQLException("Unique index or primary key violation: \"PUBLIC.UK_CANDIDATES_EMAIL\"")));

        assertThatThrownBy(() -> service.create(createRequest("priya@example.com")))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void createRethrowsOtherIntegrityViolations() {
        when(repository.existsByEmail("priya@example.com")).thenReturn(false);
        DataIntegrityViolationException other =
                new DataIntegrityViolationException("x", new SQLException("ck_candidates_experience"));
        when(repository.saveAndFlush(any())).thenThrow(other);

        assertThatThrownBy(() -> service.create(createRequest("priya@example.com"))).isSameAs(other);
    }

    @Test
    void getThrowsNotFoundForUnknownId() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(ID))
                .isInstanceOf(CandidateNotFoundException.class)
                .hasMessageContaining(ID.toString());
    }

    @Test
    void updateRejectsStaleVersionWithoutWriting() {
        when(repository.findById(ID)).thenReturn(Optional.of(existing("old@example.com", 3L)));

        assertThatThrownBy(() -> service.update(ID, updateRequest("old@example.com", 2L)))
                .isInstanceOf(VersionConflictException.class)
                .hasMessageContaining("version 2")
                .hasMessageContaining("current version is 3");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateRejectsEmailUsedByAnotherCandidate() {
        when(repository.findById(ID)).thenReturn(Optional.of(existing("old@example.com", 0L)));
        when(repository.existsByEmailAndIdNot("taken@example.com", ID)).thenReturn(true);

        assertThatThrownBy(() -> service.update(ID, updateRequest("TAKEN@example.com", 0L)))
                .isInstanceOf(DuplicateEmailException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateKeepingOwnEmailSkipsDuplicateCheck() {
        Candidate candidate = existing("old@example.com", 0L);
        when(repository.findById(ID)).thenReturn(Optional.of(candidate));
        when(repository.saveAndFlush(candidate)).thenReturn(candidate);

        var response = service.update(ID, updateRequest("OLD@example.com", 0L));

        assertThat(response.status()).isEqualTo(CandidateStatus.INTERVIEWING);
        verify(repository, never()).existsByEmailAndIdNot(any(), any());
    }

    @Test
    void deleteThrowsNotFoundWhenNothingWasDeleted() {
        when(repository.deleteCandidateById(ID)).thenReturn(0);

        assertThatThrownBy(() -> service.delete(ID)).isInstanceOf(CandidateNotFoundException.class);
    }

    @Test
    void deleteSucceedsWhenRowWasDeleted() {
        when(repository.deleteCandidateById(ID)).thenReturn(1);

        service.delete(ID);

        verify(repository).deleteCandidateById(ID);
    }

    private static CreateCandidateRequest createRequest(String email) {
        return new CreateCandidateRequest("Priya", "Sharma", email, null, null, null, null, 3, null, List.of("java"));
    }

    private static UpdateCandidateRequest updateRequest(String email, long version) {
        return new UpdateCandidateRequest("Priya", "Sharma", email, null, null, null, null, 4,
                CandidateStatus.INTERVIEWING, List.of("java"), version);
    }

    /** A candidate as it would come back from the database (id and version are set by JPA). */
    private static Candidate existing(String email, long version) {
        Candidate candidate = new Candidate();
        CandidateMapper.apply(createRequest(email), candidate);
        ReflectionTestUtils.setField(candidate, "id", ID);
        ReflectionTestUtils.setField(candidate, "version", version);
        return candidate;
    }
}
