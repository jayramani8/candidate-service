package com.recruiting.candidates.candidate.api;

import com.recruiting.candidates.candidate.domain.Candidate_;
import com.recruiting.candidates.common.error.InvalidRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Restricts sorting to known, indexed-or-cheap fields and makes the order deterministic.
 * <p>
 * Without a whitelist, {@code sort=anything} would either fail deep inside JPA (500) or allow sorting on
 * columns that were never meant to be exposed. Appending {@code id} as a final tiebreaker guarantees
 * stable pagination when many rows share the same sort value.
 */
final class SortPolicy {

    static final Set<String> SORTABLE_FIELDS = Set.of(
            Candidate_.CREATED_AT,
            Candidate_.UPDATED_AT,
            Candidate_.FIRST_NAME,
            Candidate_.LAST_NAME,
            Candidate_.EMAIL,
            Candidate_.YEARS_OF_EXPERIENCE,
            Candidate_.STATUS);

    private SortPolicy() {
    }

    static Pageable apply(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidRequestException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed fields: " + SORTABLE_FIELDS.stream().sorted().toList());
            }
        }
        Sort sort = pageable.getSort().and(Sort.by(Sort.Direction.ASC, Candidate_.ID));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
