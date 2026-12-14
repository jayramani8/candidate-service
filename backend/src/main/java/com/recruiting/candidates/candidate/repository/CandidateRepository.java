package com.recruiting.candidates.candidate.repository;

import com.recruiting.candidates.candidate.domain.Candidate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface CandidateRepository extends JpaRepository<Candidate, UUID>, JpaSpecificationExecutor<Candidate> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    /**
     * Deletes in a single statement and reports whether a row existed.
     * Skills are removed by the {@code ON DELETE CASCADE} foreign key.
     *
     * @return number of candidates deleted (0 or 1)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Candidate c where c.id = :id")
    int deleteCandidateById(@Param("id") UUID id);
}
