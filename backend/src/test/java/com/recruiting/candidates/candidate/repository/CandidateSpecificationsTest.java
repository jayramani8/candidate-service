package com.recruiting.candidates.candidate.repository;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateSpecificationsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "java         | %java%",
            "JaVa         | %java%",
            "100%         | %100\\%%",
            "a_b          | %a\\_b%",
            "back\\slash  | %back\\\\slash%"
    })
    void containsPatternLowerCasesAndEscapesLikeWildcards(String input, String expected) {
        assertThat(CandidateSpecifications.containsPattern(input)).isEqualTo(expected);
    }
}
