package com.recruiting.candidates.candidate.repository;

import com.recruiting.candidates.candidate.domain.Candidate;
import com.recruiting.candidates.candidate.domain.CandidateStatus;
import com.recruiting.candidates.candidate.dto.CreateCandidateRequest;
import com.recruiting.candidates.candidate.service.CandidateMapper;
import com.recruiting.candidates.candidate.service.CandidateSearchCriteria;
import com.recruiting.candidates.candidate.service.SkillMatch;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs every search/filter scenario against a real database through the real query code.
 * Subclasses choose the database (H2 always; PostgreSQL when available), proving the queries are portable.
 */
abstract class CandidateSearchTestBase {

    @Autowired
    private CandidateRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void seed() {
        // Seed in an explicit, committed transaction so every test sees the same data regardless of how the
        // test framework manages transactions.
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            repository.deleteAllInBatch();
            save("Priya", "Sharma", "priya@example.com", "Backend Engineer", "Acme", "Pune", 5,
                    CandidateStatus.INTERVIEWING, List.of("java", "spring boot", "postgresql"), "2026-01-10T10:00:00Z");
            save("Rahul", "Verma", "rahul@example.com", "Frontend Developer", "Globex", "Bengaluru", 2,
                    CandidateStatus.NEW, List.of("react", "typescript"), "2026-02-15T10:00:00Z");
            save("Anita", "Desai", "anita@example.com", "Data Engineer", "100% Remote_Co", "Pune", 8,
                    CandidateStatus.HIRED, List.of("java", "kafka", "python"), "2026-03-20T10:00:00Z");
            save("John", "Smith", "john.smith@example.com", "QA Engineer", "Initech", "Mumbai", 0,
                    CandidateStatus.REJECTED, List.of(), "2026-03-31T23:59:59Z");
        });
        entityManager.clear();
    }

    @Test
    void noFiltersReturnsEveryone() {
        assertThat(search(new Criteria())).hasSize(4);
    }

    @Test
    void textMatchesFullNameAcrossFirstAndLastName() {
        assertThat(emails(new Criteria().text("priya sharma"))).containsExactly("priya@example.com");
        assertThat(emails(new Criteria().text("a sha"))).containsExactly("priya@example.com");
    }

    @Test
    void textMatchesEmailTitleAndCompanyIgnoringCase() {
        assertThat(emails(new Criteria().text("john.smith@"))).containsExactly("john.smith@example.com");
        assertThat(emails(new Criteria().text("frontend"))).containsExactly("rahul@example.com");
        assertThat(emails(new Criteria().text("initech"))).containsExactly("john.smith@example.com");
    }

    @Test
    void textTreatsLikeWildcardsLiterally() {
        // Without escaping, "%" and "_" would match every row.
        assertThat(emails(new Criteria().text("%"))).containsExactly("anita@example.com");
        assertThat(emails(new Criteria().text("_co"))).containsExactly("anita@example.com");
    }

    @Test
    void statusFilterMatchesAnyOfTheGivenStatuses() {
        assertThat(emails(new Criteria().statuses(CandidateStatus.NEW, CandidateStatus.HIRED)))
                .containsExactlyInAnyOrder("rahul@example.com", "anita@example.com");
    }

    @Test
    void skillsAllRequiresEverySkill() {
        assertThat(emails(new Criteria().skills(SkillMatch.ALL, "java", "kafka"))).containsExactly("anita@example.com");
        assertThat(emails(new Criteria().skills(SkillMatch.ALL, "java", "react"))).isEmpty();
    }

    @Test
    void skillsAnyRequiresAtLeastOneSkillAndNeverDuplicatesRows() {
        Page<Candidate> page = search(new Criteria().skills(SkillMatch.ANY, "java", "kafka", "python", "react"));

        assertThat(page.getContent()).extracting(Candidate::getEmail)
                .containsExactlyInAnyOrder("priya@example.com", "anita@example.com", "rahul@example.com");
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    void experienceRangeIsInclusive() {
        assertThat(emails(new Criteria().experience(2, 5)))
                .containsExactlyInAnyOrder("priya@example.com", "rahul@example.com");
        assertThat(emails(new Criteria().experience(0, 0))).containsExactly("john.smith@example.com");
    }

    @Test
    void locationAndCompanyAreContainsIgnoringCase() {
        assertThat(emails(new Criteria().location("pun")))
                .containsExactlyInAnyOrder("priya@example.com", "anita@example.com");
        assertThat(emails(new Criteria().company("GLOB"))).containsExactly("rahul@example.com");
    }

    @Test
    void createdRangeIncludesStartAndExcludesEnd() {
        Criteria march = new Criteria().created("2026-03-01T00:00:00Z", "2026-04-01T00:00:00Z");

        assertThat(emails(march)).containsExactlyInAnyOrder("anita@example.com", "john.smith@example.com");
    }

    @Test
    void filtersAreCombinedWithAnd() {
        Criteria criteria = new Criteria()
                .location("pune")
                .skills(SkillMatch.ALL, "java")
                .experience(6, null)
                .statuses(CandidateStatus.HIRED, CandidateStatus.INTERVIEWING);

        assertThat(emails(criteria)).containsExactly("anita@example.com");
    }

    @Test
    void pagingReportsTotalsAcrossPages() {
        Page<Candidate> first = repository.findAll(CandidateSpecifications.from(new Criteria().build()),
                PageRequest.of(0, 3, Sort.by("yearsOfExperience").descending()));

        assertThat(first.getContent()).extracting(Candidate::getEmail)
                .containsExactly("anita@example.com", "priya@example.com", "rahul@example.com");
        assertThat(first.getTotalElements()).isEqualTo(4);
        assertThat(first.getTotalPages()).isEqualTo(2);
    }

    private void save(String first, String last, String email, String title, String company, String location,
                      int years, CandidateStatus status, List<String> skills, String createdAt) {
        Candidate candidate = new Candidate();
        CandidateMapper.apply(new CreateCandidateRequest(first, last, email, null, title, company, location, years,
                status, skills), candidate);
        Candidate saved = repository.saveAndFlush(candidate);
        // created_at is normally set automatically; pin it so date filters can be tested deterministically.
        entityManager.createNativeQuery("update candidates set created_at = :createdAt where id = :id")
                .setParameter("createdAt", Instant.parse(createdAt))
                .setParameter("id", saved.getId())
                .executeUpdate();
    }

    private Page<Candidate> search(Criteria criteria) {
        return repository.findAll(CandidateSpecifications.from(criteria.build()), PageRequest.of(0, 50));
    }

    private List<String> emails(Criteria criteria) {
        return search(criteria).getContent().stream().map(Candidate::getEmail).toList();
    }

    /** Small fluent helper so each test only states the filters it cares about. */
    private static final class Criteria {
        private String text;
        private Set<CandidateStatus> statuses = Set.of();
        private Set<String> skills = Set.of();
        private SkillMatch skillMatch;
        private String location;
        private String company;
        private Integer minExperience;
        private Integer maxExperience;
        private Instant createdFrom;
        private Instant createdBefore;

        Criteria text(String value) {
            text = CandidateMapper.normalizeText(value);
            return this;
        }

        Criteria statuses(CandidateStatus... values) {
            statuses = Set.of(values);
            return this;
        }

        Criteria skills(SkillMatch match, String... values) {
            skillMatch = match;
            skills = CandidateMapper.normalizeSkills(List.of(values));
            return this;
        }

        Criteria location(String value) {
            location = CandidateMapper.normalizeText(value);
            return this;
        }

        Criteria company(String value) {
            company = CandidateMapper.normalizeText(value);
            return this;
        }

        Criteria experience(Integer min, Integer max) {
            minExperience = min;
            maxExperience = max;
            return this;
        }

        Criteria created(String from, String before) {
            createdFrom = Instant.parse(from);
            createdBefore = Instant.parse(before);
            return this;
        }

        CandidateSearchCriteria build() {
            return new CandidateSearchCriteria(text, statuses, skills, skillMatch, location, company,
                    minExperience, maxExperience, createdFrom, createdBefore);
        }
    }
}
