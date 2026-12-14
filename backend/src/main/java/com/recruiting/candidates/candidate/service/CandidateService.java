package com.recruiting.candidates.candidate.service;

import com.recruiting.candidates.candidate.domain.Candidate;
import com.recruiting.candidates.candidate.dto.CandidateResponse;
import com.recruiting.candidates.candidate.dto.CreateCandidateRequest;
import com.recruiting.candidates.candidate.dto.PageResponse;
import com.recruiting.candidates.candidate.dto.UpdateCandidateRequest;
import com.recruiting.candidates.candidate.repository.CandidateRepository;
import com.recruiting.candidates.candidate.repository.CandidateSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

/**
 * Use cases for candidates. Every method runs in a transaction and returns DTOs, so no lazily-loaded
 * entity state leaks to the web layer (open-in-view is disabled).
 */
@Service
@Transactional(readOnly = true)
public class CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateService.class);

    /** Name of the unique constraint on email in the V1 migration. */
    private static final String EMAIL_UNIQUE_CONSTRAINT = "uk_candidates_email";

    private final CandidateRepository repository;

    public CandidateService(CandidateRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public CandidateResponse create(CreateCandidateRequest request) {
        String email = CandidateMapper.normalizeEmail(request.email());
        if (repository.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }
        Candidate candidate = new Candidate();
        CandidateMapper.apply(request, candidate);
        Candidate saved = saveAndFlush(candidate, email);
        log.info("Created candidate id={}", saved.getId());
        return CandidateMapper.toResponse(saved);
    }

    public CandidateResponse get(UUID id) {
        return CandidateMapper.toResponse(findOrThrow(id));
    }

    public PageResponse<CandidateResponse> search(CandidateSearchCriteria criteria, Pageable pageable) {
        return PageResponse.of(
                repository.findAll(CandidateSpecifications.from(criteria), pageable),
                CandidateMapper::toResponse);
    }

    @Transactional
    public CandidateResponse update(UUID id, UpdateCandidateRequest request) {
        Candidate candidate = findOrThrow(id);
        if (!candidate.getVersion().equals(request.version())) {
            throw new VersionConflictException(id, request.version(), candidate.getVersion());
        }
        String email = CandidateMapper.normalizeEmail(request.email());
        if (!email.equals(candidate.getEmail()) && repository.existsByEmailAndIdNot(email, id)) {
            throw new DuplicateEmailException(email);
        }
        CandidateMapper.apply(request, candidate);
        // Flush now so a concurrent modification or duplicate email surfaces here, and the
        // returned version/updatedAt reflect what was actually written.
        Candidate saved = saveAndFlush(candidate, email);
        log.info("Updated candidate id={} version={}", saved.getId(), saved.getVersion());
        return CandidateMapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        if (repository.deleteCandidateById(id) == 0) {
            throw new CandidateNotFoundException(id);
        }
        log.info("Deleted candidate id={}", id);
    }

    private Candidate findOrThrow(UUID id) {
        return repository.findById(id).orElseThrow(() -> new CandidateNotFoundException(id));
    }

    /**
     * The {@code existsByEmail} check gives a friendly error in the common case; the database constraint
     * is the real guarantee when two requests race to use the same email.
     */
    private Candidate saveAndFlush(Candidate candidate, String email) {
        try {
            return repository.saveAndFlush(candidate);
        } catch (DataIntegrityViolationException ex) {
            if (isEmailConstraintViolation(ex)) {
                throw new DuplicateEmailException(email);
            }
            throw ex;
        }
    }

    private static boolean isEmailConstraintViolation(DataIntegrityViolationException ex) {
        String message = ex.getMostSpecificCause().getMessage();
        return message != null && message.toLowerCase(Locale.ROOT).contains(EMAIL_UNIQUE_CONSTRAINT);
    }
}
