package com.recruiting.candidates.common.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    @ParameterizedTest
    @ValueSource(strings = {"abc-123", "gateway.req_42", "A1"})
    void keepsSafeIncomingIds(String id) {
        assertThat(RequestIdFilter.resolveRequestId(id)).isEqualTo(id);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"has space", "line\nbreak", "<script>", "this-id-is-far-too-long-to-be-accepted-because-it-exceeds-64-chars"})
    void generatesNewIdForMissingOrUnsafeValues(String id) {
        assertThat(RequestIdFilter.resolveRequestId(id)).matches("[0-9a-f-]{36}");
    }
}
