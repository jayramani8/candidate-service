package com.recruiting.candidates.candidate.api;

import com.jayway.jsonpath.JsonPath;
import com.recruiting.candidates.candidate.repository.CandidateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests through the full stack: HTTP security, JSON binding, validation, service, JPA, Flyway schema
 * and the H2 database. Each test starts from an empty table.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateApiIntegrationTest {

    private static final String BASE = "/api/v1/candidates";
    private static final RequestPostProcessor RECRUITER = httpBasic("admin", "admin123");
    private static final RequestPostProcessor VIEWER = httpBasic("viewer", "viewer-pass");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAllInBatch();
    }

    @Nested
    class Create {

        @Test
        void returns201WithLocationAndNormalisedData() throws Exception {
            mvc.perform(json(post(BASE), """
                            {"firstName":" Priya ","lastName":"Sharma","email":"Priya.Sharma@Example.com",
                             "phone":"+91 98765 43210","currentTitle":"Backend Engineer","currentCompany":"Acme",
                             "location":"Pune","yearsOfExperience":5,
                             "skills":["Java"," Spring   Boot ","java"]}""").with(RECRUITER))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", matchesPattern(".*/api/v1/candidates/[0-9a-f-]{36}")))
                    .andExpect(jsonPath("$.firstName").value("Priya"))
                    .andExpect(jsonPath("$.email").value("priya.sharma@example.com"))
                    .andExpect(jsonPath("$.status").value("NEW"))
                    .andExpect(jsonPath("$.version").value(0))
                    .andExpect(jsonPath("$.skills", hasSize(2)))
                    .andExpect(jsonPath("$.skills[0]").value("java"))
                    .andExpect(jsonPath("$.skills[1]").value("spring boot"))
                    .andExpect(jsonPath("$.createdAt").exists());
        }

        @Test
        void reportsEveryInvalidFieldAtOnce() throws Exception {
            mvc.perform(json(post(BASE), """
                            {"firstName":"","lastName":"%s","email":"not-an-email","phone":"12",
                             "yearsOfExperience":61,"skills":["java",""]}""".formatted("x".repeat(101)))
                            .with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(header().string("Content-Type", "application/problem+json"))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.requestId").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='firstName')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='lastName')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='email')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='phone')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='yearsOfExperience')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='skills[1]')]").exists());
        }

        @Test
        void requiresMandatoryFields() throws Exception {
            mvc.perform(json(post(BASE), "{}").with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors", hasSize(4)));
        }

        @Test
        void rejectsDuplicateEmailIgnoringCase() throws Exception {
            createCandidate("priya@example.com");

            mvc.perform(json(post(BASE), candidateJson("PRIYA@example.com")).with(RECRUITER))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
        }

        @Test
        void rejectsUnknownJsonField() throws Exception {
            mvc.perform(json(post(BASE), """
                            {"firstName":"A","lastName":"B","email":"a@b.co","yearsOfExperience":1,"salary":10}""")
                            .with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                    .andExpect(jsonPath("$.detail").value("Unknown field 'salary'"));
        }

        @Test
        void rejectsUnknownStatusAndListsAllowedValues() throws Exception {
            mvc.perform(json(post(BASE), """
                            {"firstName":"A","lastName":"B","email":"a@b.co","yearsOfExperience":1,"status":"PROMOTED"}""")
                            .with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail", containsString("Field 'status' has an invalid value 'PROMOTED'")))
                    .andExpect(jsonPath("$.detail", containsString("INTERVIEWING")));
        }

        @Test
        void rejectsWrongJsonType() throws Exception {
            mvc.perform(json(post(BASE), """
                            {"firstName":"A","lastName":"B","email":"a@b.co","yearsOfExperience":"five"}""")
                            .with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail", containsString("yearsOfExperience")));
        }

        @Test
        void rejectsMalformedJson() throws Exception {
            mvc.perform(json(post(BASE), "{\"firstName\": ").with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                    .andExpect(jsonPath("$.detail").value("Request body is not valid JSON"));
        }

        @Test
        void rejectsMissingBody() throws Exception {
            mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        }

        @Test
        void rejectsNonJsonContentType() throws Exception {
            mvc.perform(post(BASE).contentType(MediaType.TEXT_PLAIN).content("hello").with(RECRUITER))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        }
    }

    @Nested
    class Read {

        @Test
        void returnsCandidateById() throws Exception {
            String id = createCandidate("priya@example.com");

            mvc.perform(get(BASE + "/" + id).with(VIEWER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id))
                    .andExpect(jsonPath("$.email").value("priya@example.com"));
        }

        @Test
        void returns404ForUnknownId() throws Exception {
            mvc.perform(get(BASE + "/" + UUID.randomUUID()).with(VIEWER))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_FOUND"));
        }

        @Test
        void returns400ForMalformedId() throws Exception {
            mvc.perform(get(BASE + "/not-a-uuid").with(VIEWER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                    .andExpect(jsonPath("$.detail").value("'id' has an invalid value 'not-a-uuid'. Expected type: UUID"));
        }
    }

    @Nested
    class Update {

        @Test
        void replacesCandidateAndIncrementsVersion() throws Exception {
            String id = createCandidate("priya@example.com");

            mvc.perform(json(put(BASE + "/" + id), updateJson("priya.new@example.com", 0)).with(RECRUITER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("priya.new@example.com"))
                    .andExpect(jsonPath("$.status").value("INTERVIEWING"))
                    .andExpect(jsonPath("$.currentCompany").doesNotExist())
                    .andExpect(jsonPath("$.skills[0]").value("kafka"))
                    .andExpect(jsonPath("$.version").value(1));
        }

        @Test
        void rejectsStaleVersionSoConcurrentEditsAreNotLost() throws Exception {
            String id = createCandidate("priya@example.com");
            mvc.perform(json(put(BASE + "/" + id), updateJson("priya@example.com", 0)).with(RECRUITER))
                    .andExpect(status().isOk());

            // A second client still holding version 0 must not overwrite the first client's change.
            mvc.perform(json(put(BASE + "/" + id), updateJson("priya@example.com", 0)).with(RECRUITER))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        }

        @Test
        void rejectsEmailOfAnotherCandidate() throws Exception {
            createCandidate("taken@example.com");
            String id = createCandidate("priya@example.com");

            mvc.perform(json(put(BASE + "/" + id), updateJson("Taken@Example.com", 0)).with(RECRUITER))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
        }

        @Test
        void requiresVersionAndStatus() throws Exception {
            String id = createCandidate("priya@example.com");

            mvc.perform(json(put(BASE + "/" + id), candidateJson("priya@example.com")).with(RECRUITER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[?(@.field=='version')]").exists())
                    .andExpect(jsonPath("$.errors[?(@.field=='status')]").exists());
        }

        @Test
        void returns404ForUnknownId() throws Exception {
            mvc.perform(json(put(BASE + "/" + UUID.randomUUID()), updateJson("a@b.co", 0)).with(RECRUITER))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class Delete {

        @Test
        void deletesCandidateAndItsSkills() throws Exception {
            String id = createCandidate("priya@example.com");

            mvc.perform(delete(BASE + "/" + id).with(RECRUITER)).andExpect(status().isNoContent());
            mvc.perform(get(BASE + "/" + id).with(RECRUITER)).andExpect(status().isNotFound());
        }

        @Test
        void returns404WhenCandidateDoesNotExist() throws Exception {
            mvc.perform(delete(BASE + "/" + UUID.randomUUID()).with(RECRUITER))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_FOUND"));
        }

        @Test
        void emailCanBeReusedAfterDelete() throws Exception {
            String id = createCandidate("priya@example.com");
            mvc.perform(delete(BASE + "/" + id).with(RECRUITER)).andExpect(status().isNoContent());

            mvc.perform(json(post(BASE), candidateJson("priya@example.com")).with(RECRUITER))
                    .andExpect(status().isCreated());
        }
    }

    @Nested
    class Search {

        @BeforeEach
        void seed() throws Exception {
            create("Priya", "Sharma", "priya@example.com", "Pune", 5, "INTERVIEWING", "\"java\",\"spring\"");
            create("Rahul", "Verma", "rahul@example.com", "Bengaluru", 2, "NEW", "\"react\"");
            create("Anita", "Desai", "anita@example.com", "Pune", 8, "HIRED", "\"java\",\"kafka\"");
        }

        @Test
        void combinesFiltersFromQueryParameters() throws Exception {
            mvc.perform(get(BASE)
                            .queryParam("skills", "Java")
                            .queryParam("location", "pune")
                            .queryParam("status", "HIRED,INTERVIEWING")
                            .queryParam("minExperience", "6")
                            .with(VIEWER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].email").value("anita@example.com"));
        }

        @Test
        void freeTextSearchAndRepeatedListParameters() throws Exception {
            mvc.perform(get(BASE).queryParam("q", "  PRIYA   sharma ").with(VIEWER))
                    .andExpect(jsonPath("$.content", hasSize(1)));
            mvc.perform(get(BASE).queryParam("skills", "react", "kafka").queryParam("skillMatch", "ANY").with(VIEWER))
                    .andExpect(jsonPath("$.totalElements").value(2));
        }

        @Test
        void defaultsToNewestFirstAndSupportsPagingAndSorting() throws Exception {
            mvc.perform(get(BASE).with(VIEWER))
                    .andExpect(jsonPath("$.content[0].email").value("anita@example.com"))
                    .andExpect(jsonPath("$.size").value(20));

            mvc.perform(get(BASE).queryParam("sort", "yearsOfExperience,asc").queryParam("size", "2").with(VIEWER))
                    .andExpect(jsonPath("$.content[0].email").value("rahul@example.com"))
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.hasNext").value(true));
        }

        @Test
        void capsPageSize() throws Exception {
            mvc.perform(get(BASE).queryParam("size", "5000").with(VIEWER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(100));
        }

        @Test
        void rejectsUnknownSortField() throws Exception {
            mvc.perform(get(BASE).queryParam("sort", "password").with(VIEWER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                    .andExpect(jsonPath("$.detail", containsString("Cannot sort by 'password'")));
        }

        @Test
        void rejectsInvalidFilterValues() throws Exception {
            mvc.perform(get(BASE)
                            .queryParam("minExperience", "abc")
                            .queryParam("status", "UNKNOWN")
                            .queryParam("createdFrom", "31-12-2026")
                            .with(VIEWER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors", hasSize(3)))
                    .andExpect(jsonPath("$.errors[?(@.field=='status')].message",
                            hasItem(containsString("Allowed values"))));
        }

        @Test
        void rejectsInvertedRanges() throws Exception {
            mvc.perform(get(BASE)
                            .queryParam("minExperience", "9")
                            .queryParam("maxExperience", "1")
                            .queryParam("createdFrom", "2026-12-31")
                            .queryParam("createdTo", "2026-01-01")
                            .with(VIEWER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors", hasSize(2)));
        }

        @Test
        void createdDateRangeIncludesToday() throws Exception {
            String today = LocalDate.now(ZoneOffset.UTC).toString();

            mvc.perform(get(BASE).queryParam("createdFrom", today).queryParam("createdTo", today).with(VIEWER))
                    .andExpect(jsonPath("$.totalElements").value(3));
        }

        private void create(String first, String last, String email, String location, int years, String status,
                            String skills) throws Exception {
            mvc.perform(json(post(BASE), """
                            {"firstName":"%s","lastName":"%s","email":"%s","location":"%s",
                             "yearsOfExperience":%d,"status":"%s","skills":[%s]}"""
                            .formatted(first, last, email, location, years, status, skills)).with(RECRUITER))
                    .andExpect(status().isCreated());
        }
    }

    @Nested
    class SecurityAndProtocol {

        @Test
        void requiresAuthentication() throws Exception {
            mvc.perform(get(BASE))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("Content-Type", "application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }

        @Test
        void rejectsWrongPassword() throws Exception {
            mvc.perform(get(BASE).with(httpBasic("recruiter", "wrong")))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void viewerCanReadButNotWrite() throws Exception {
            mvc.perform(get(BASE).with(VIEWER)).andExpect(status().isOk());
            mvc.perform(json(post(BASE), candidateJson("a@b.co")).with(VIEWER))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            mvc.perform(delete(BASE + "/" + UUID.randomUUID()).with(VIEWER))
                    .andExpect(status().isForbidden());
        }

        @Test
        void currentUserEndpointReportsRoles() throws Exception {
            mvc.perform(get("/api/v1/me").with(VIEWER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("viewer"))
                    .andExpect(jsonPath("$.roles[0]").value("VIEWER"));
            mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
        }

        @Test
        void healthAndApiDocsArePublic() throws Exception {
            mvc.perform(get("/actuator/health")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        }

        @Test
        void unsupportedMethodReturns405() throws Exception {
            mvc.perform(json(put(BASE), "{}").with(RECRUITER))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        }

        @Test
        void unknownPathReturns404() throws Exception {
            mvc.perform(get("/api/v1/unknown").with(RECRUITER))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        void echoesSafeRequestIdAndReplacesUnsafeOne() throws Exception {
            mvc.perform(get(BASE).header("X-Request-Id", "abc-123").with(VIEWER))
                    .andExpect(header().string("X-Request-Id", "abc-123"));
            mvc.perform(get(BASE).header("X-Request-Id", "bad\nid").with(VIEWER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                    .andExpect(header().string("X-Request-Id", matchesPattern("[0-9a-f-]{36}")));
        }

        @Test
        void firewallRejectionIsBadRequestProblem() throws Exception {
            // Rejected by the security firewall before any controller runs.
            mvc.perform(get(BASE + ";jsessionid=x").with(VIEWER))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }
    }

    private String createCandidate(String email) throws Exception {
        ResultActions result = mvc.perform(json(post(BASE), candidateJson(email)).with(RECRUITER))
                .andExpect(status().isCreated());
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String candidateJson(String email) {
        return """
                {"firstName":"Priya","lastName":"Sharma","email":"%s","currentCompany":"Acme",
                 "yearsOfExperience":5,"skills":["java"]}""".formatted(email);
    }

    private static String updateJson(String email, long version) {
        return """
                {"firstName":"Priya","lastName":"Sharma","email":"%s","yearsOfExperience":6,
                 "status":"INTERVIEWING","skills":["kafka"],"version":%d}""".formatted(email, version);
    }
}
