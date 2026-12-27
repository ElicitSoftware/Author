---
paths:
  - "src/main/java/**/author/survey/**"
  - "src/main/java/**/author/definition/**"
  - "src/main/java/**/author/flow/**"
  - "src/test/java/**/SurveyGuardCoverageTest.java"
  - "src/test/java/**/ViewsUseServicesTest.java"
---

# Survey data is reached through guarded services (UC-053, NFR-027)

A bean in `author/survey` or `author/definition` carries `@SurveyGuarded`; each of its non-private
methods names its survey (`@SurveyId int surveyId`, or a `Survey` or element parameter) or
says it concerns none (`@NotSurveyBound("reason")`), and a method that does neither is
refused at run time. Views never read survey entities themselves. `SurveyGuardCoverageTest`
and `ViewsUseServicesTest` fail the build otherwise. A test that calls these services signs
in (`@TestSecurity` with `elicit_author`); `FixtureGrantCallback` grants it the surveys
already in the test database.
