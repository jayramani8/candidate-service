package com.recruiting.candidates.candidate.repository;

import com.recruiting.candidates.candidate.domain.Candidate;
import com.recruiting.candidates.candidate.domain.Candidate_;
import com.recruiting.candidates.candidate.service.CandidateSearchCriteria;
import com.recruiting.candidates.candidate.service.SkillMatch;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Translates {@link CandidateSearchCriteria} into a JPA {@link Specification}.
 * <p>
 * Design notes:
 * <ul>
 *   <li>Skill filters use {@code EXISTS} sub-queries instead of joins, so a candidate with several matching
 *       skills is never returned twice and no {@code DISTINCT} is needed (which would also slow the count query).</li>
 *   <li>User text is escaped before being placed in a {@code LIKE} pattern, so {@code %} and {@code _}
 *       are searched for literally instead of acting as wildcards.</li>
 *   <li>Every text comparison is {@code lower(column) LIKE lower-cased pattern}; on PostgreSQL these exact
 *       expressions are covered by trigram indexes (see migration V2).</li>
 * </ul>
 */
public final class CandidateSpecifications {

    private static final char LIKE_ESCAPE = '\\';

    private CandidateSpecifications() {
    }

    public static Specification<Candidate> from(CandidateSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.text() != null) {
                String pattern = containsPattern(criteria.text());
                Expression<String> fullName =
                        cb.concat(cb.concat(root.get(Candidate_.firstName), " "), root.get(Candidate_.lastName));
                predicates.add(cb.or(
                        likeIgnoreCase(cb, fullName, pattern),
                        likeIgnoreCase(cb, root.get(Candidate_.email), pattern),
                        likeIgnoreCase(cb, root.get(Candidate_.currentTitle), pattern),
                        likeIgnoreCase(cb, root.get(Candidate_.currentCompany), pattern)));
            }
            if (!criteria.statuses().isEmpty()) {
                predicates.add(root.get(Candidate_.status).in(criteria.statuses()));
            }
            if (!criteria.skills().isEmpty()) {
                predicates.add(skillPredicate(root, query, cb, criteria.skills(), criteria.skillMatch()));
            }
            if (criteria.location() != null) {
                predicates.add(likeIgnoreCase(cb, root.get(Candidate_.location), containsPattern(criteria.location())));
            }
            if (criteria.company() != null) {
                predicates.add(likeIgnoreCase(cb, root.get(Candidate_.currentCompany), containsPattern(criteria.company())));
            }
            if (criteria.minExperience() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get(Candidate_.yearsOfExperience), criteria.minExperience()));
            }
            if (criteria.maxExperience() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get(Candidate_.yearsOfExperience), criteria.maxExperience()));
            }
            if (criteria.createdFrom() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get(Candidate_.createdAt), criteria.createdFrom()));
            }
            if (criteria.createdBefore() != null) {
                predicates.add(cb.lessThan(root.get(Candidate_.createdAt), criteria.createdBefore()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate skillPredicate(Root<Candidate> root,
                                            CriteriaQuery<?> query,
                                            CriteriaBuilder cb,
                                            Collection<String> skills,
                                            SkillMatch match) {
        if (match == SkillMatch.ANY) {
            return hasAnySkill(root, query, cb, skills);
        }
        // ALL: one EXISTS per skill; each is an index lookup on (skill, candidate_id).
        return cb.and(skills.stream()
                .map(skill -> hasAnySkill(root, query, cb, List.of(skill)))
                .toArray(Predicate[]::new));
    }

    private static Predicate hasAnySkill(Root<Candidate> root,
                                         CriteriaQuery<?> query,
                                         CriteriaBuilder cb,
                                         Collection<String> skills) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<Candidate> candidate = subquery.correlate(root);
        Join<Candidate, String> skill = candidate.join(Candidate_.skills);
        subquery.select(cb.literal(1)).where(skill.in(skills));
        return cb.exists(subquery);
    }

    private static Predicate likeIgnoreCase(CriteriaBuilder cb, Expression<String> column, String pattern) {
        return cb.like(cb.lower(column), pattern, LIKE_ESCAPE);
    }

    /** Builds a lower-cased {@code %text%} pattern with LIKE wildcards in the user's text escaped. */
    static String containsPattern(String text) {
        String escaped = text.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
