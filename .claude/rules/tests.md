---
paths:
  - "src/test/**"
---

# Tests

- Every test is traceable to a use case: reference the `UC-XXX` ID (and the `BR-XXX` ID where one
  applies) in the test name or a comment.
- Run tests through the Quarkus Dev MCP tools (`devui-testing_runTests`, `devui-testing_runTest`),
  not `mvn test`; see `quarkus.md`.
- Use `@QuarkusTest` for integration tests; Dev Services starts the backing services.
- A test that calls a `@SurveyGuarded` service signs in (`@TestSecurity` with `survey_author`);
  `FixtureGrantCallback` grants it the surveys already in the test database.
- Tests replay a verbatim mirror of Survey's migrations (`src/test/resources/db/schema-mirror`,
  refreshed by `scripts/sync-survey-schema.sh`) into a Testcontainers Postgres.
