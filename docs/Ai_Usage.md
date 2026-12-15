# AI-Assisted Development

> **Author's note:** sections marked ✍️ describe *my own* judgement calls. They must be written in my own words
> before submission, because the interview will ask about them.

## Tools used

* **Claude Code** (Anthropic, agentic coding assistant in the terminal / desktop app) – requirement analysis,
  design proposal, code generation, test generation, running the build and tests, documentation drafts.

## Where and how AI was used

| Phase | How AI was used | How the output was validated |
|---|---|---|
| Understanding the assignment | Summarised the PDF into concrete requirements and evaluation criteria. | Re-read the PDF and compared each requirement with the summary. |
| Technology choice | Proposed Java 21 + Spring Boot, PostgreSQL with H2 fallback, REST + OpenAPI. Checked Maven Central for current versions (Spring Boot 4.0.x, springdoc 3.0.x) instead of relying on memory. | Confirmed the artifacts exist and are compatible (springdoc 3.0.x is built against Boot 4.0). |
| Data model & API design | Proposed the schema (UUID ids, separate skills table, optimistic-lock `version`) and endpoint design. | Reviewed against the requirements; every decision is justified in `DESIGN.md`. |
| Implementation | Generated the entity, migrations, repository/specifications, service, controller, error handling, security, logging. | Compiled; ran all tests; ran the search tests against both H2 and a real PostgreSQL; exercised every endpoint manually with `curl` (see below). |
| Tests | Generated unit, repository and end-to-end tests, including negative cases. | Checked each test asserts behaviour (not just "no exception"); made sure failures are possible by reviewing assertions. |
| Documentation | Drafted README, DESIGN and this document. | Edited for accuracy against the final code; commands in the README were executed. |

## Issues found in AI-generated output and corrected

These were caught by reviewing the code, compiling, or running the tests:

1. **Unsafe `Set.copyOf` on query parameters** – a request such as `?status=` can bind a `null` element, and
   `Set.copyOf` throws `NullPointerException` (→ 500). Changed to filter out nulls.
2. **Unit test on an unsaved entity** – a generated mapper test converted a never-persisted entity to a response;
   `version` is `null` before the first save, so the test would have failed with an unboxing NPE. The test was
   removed and that behaviour is covered by the end-to-end test instead.
3. **Wrong import for `@ParameterObject`** – generated from the Swagger package; the correct annotation is
   springdoc's `org.springdoc.core.annotations.ParameterObject`.
4. **Unbounded echo of user input in error messages** – invalid values are now truncated to 60 characters so a
   huge or hostile value cannot bloat the response.
5. **Invalid Java in a test** – a generated test used `"x".repeat(65)` inside an annotation; annotation values
   must be compile-time constants. Caught by the compiler and replaced by a literal.
6. **Test setup assumed a transaction** – the repository tests ran a native `UPDATE` in `@BeforeEach` assuming
   the test-managed transaction was active; it was not, so all 12 tests failed. Fixed by seeding inside an
   explicit `TransactionTemplate`, which does not depend on test-framework behaviour.
7. **Spring's built-in errors lacked our fields** – 404 (unknown path), 405 and 415 responses had no `code`,
   `timestamp` or `requestId`, because Spring passes a `null` body for its own exceptions and the enrichment
   code only handled non-null bodies. Found by the end-to-end tests; fixed by building the body first.
8. **Unhelpful message for invalid list filters** – `?status=UNKNOWN` said "Expected type: array" instead of
   listing allowed statuses, because the hint used the parameter type (`List`) instead of its element type.
   Fixed by reading the element type from the conversion error.
9. **Performance claim checked, and corrected** – the first draft of the design document said the trigram indexes
   avoid full scans. Running `EXPLAIN ANALYZE` on 200k rows showed the indexes *are* usable (17 ms) but the
   planner does not always choose them (116 ms). The document now states the measured behaviour.

10. **Stale data after an edit conflict (UI)** – while testing the React UI in a browser, a concurrent change was
    made through the API while the edit form was open. Saving correctly showed the conflict, but after
    "Cancel" the list still held the old `version`, so reopening the form would hit the same conflict forever.
    Fixed by refreshing the list whenever the form closes.

## How the output was verified

* `./mvnw verify` (in `backend/`) – all unit, repository and end-to-end tests pass (H2).
* The 12 repository search tests were also run against a real **PostgreSQL 18** database (`TEST_POSTGRES_URL`).
* The packaged jar was started with the default (H2) profile and with the `postgres` profile and exercised with
  `curl`: create, duplicate email, validation, read, update, stale-version update, search, bad filters,
  bad sort, role checks, delete, delete-again and malformed id.
* `EXPLAIN ANALYZE` on 200,000 generated rows to check index usage.
* The React UI was type-checked in strict mode, built for production, and exercised in a browser: login with
  both roles, skill filter, add with a duplicate email (inline error), successful add, edit, edit conflict,
  delete, and read-only view for the viewer role.

## Things the AI suggested that were *not* used ✍️

*Write in your own words, for example:*

* *Lombok / MapStruct* – not used; records already remove boilerplate and explicit mapping is easier to debug
  and explain.
* *Soft delete* – not used; hard delete is simpler and matches "right to be forgotten"; an audit table would be
  the better answer if history were needed.
* *Testcontainers* – not used because Docker was not available on the development machine; replaced by an
  opt-in PostgreSQL test class driven by `TEST_POSTGRES_URL`.
* *(Add your own decisions here.)*

## How I made sure I understand the code ✍️

*Describe how you reviewed it: e.g. walked through each layer, traced a request from controller to SQL with
`spring.jpa.show-sql`, changed a rule and watched the tests fail, etc.*
