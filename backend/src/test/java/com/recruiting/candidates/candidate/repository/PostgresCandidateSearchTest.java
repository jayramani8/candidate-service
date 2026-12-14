package com.recruiting.candidates.candidate.repository;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * The same search scenarios against a real PostgreSQL database, including the PostgreSQL-only migration
 * (trigram indexes). Runs only when {@code TEST_POSTGRES_URL} is set, e.g.:
 * <pre>
 * TEST_POSTGRES_URL=jdbc:postgresql://localhost:5432/candidates_test \
 * TEST_POSTGRES_USER=postgres TEST_POSTGRES_PASSWORD=secret ./mvnw test
 * </pre>
 * The database must be empty or dedicated to tests: Flyway migrates it and the tests delete its rows.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_URL", matches = "jdbc:postgresql:.+")
class PostgresCandidateSearchTest extends CandidateSearchTestBase {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_URL"));
        registry.add("spring.datasource.username", () -> envOrDefault("TEST_POSTGRES_USER", "postgres"));
        registry.add("spring.datasource.password", () -> envOrDefault("TEST_POSTGRES_PASSWORD", ""));
    }

    private static String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return value == null ? fallback : value;
    }
}
