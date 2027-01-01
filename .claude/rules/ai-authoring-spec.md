---
paths:
  - "docs/ai/**"
  - "src/main/java/**/AiDraftView.java"
  - "src/test/java/**/AuthoringFromAiDocTest.java"
  - "pom.xml"
---

# The AI authoring spec (`docs/ai/AUTHORING_FROM_AI.md`)

The survey model and the `.esurvey` record format written for an AI agent, so an author can get a
draft definition out of an AI session without Author running (UC-042, FR-048). Drafts carry
`ELICIT_SURVEY_DRAFT_V1`, which only Author reads; `AuthoringFromAiDocTest` gates the document
against the code (NFR-017), so change the document whenever the format, the lookup ids or
validation change. The same file is packaged onto the classpath at `ai/` by a `<resource>` block in
`pom.xml` and served role-gated at `/api/authoring-spec`, so `AiDraftView` (route `ai-draft`,
FR-063) can hand it to an author who has no checkout — the third way to start a survey, beside the
blank form and importing a definition. Edit the document under `docs/ai/`, never a copy.
