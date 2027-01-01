# ElicitSurvey Author — Claude / AIUP Context

This project follows the **AI Unified Process (AIUP)**
([unifiedprocess.ai](https://unifiedprocess.ai/)). Treat the artifacts under
`docs/` as the source of truth for *what* this system is supposed to do; the
code under `src/` is the implementation that AIUP regenerates and refactors
around them.

## How Author fits the platform (read this first)

Author's "publish" is **exporting a `.esurvey` file** (`ELICIT_SURVEY_EXPORT_V1`,
defined by Admin's `SurveyDefinitionExportService`). Admin's *Apply Survey
Definition* installs it at a site or updates in place, matched by the UUID
element keys (`survey_key`, `question_key`, …) and versioned Kimball Type 2
style **at the site**. Author edits **plain working copies** in its own local
database (one row per element, `version 0`), never writes drafts or versions,
and expresses removals as retirements (`effective_to` closed). See
`docs/vision.md` and `docs/scd-contract.md`.

## Stack

- Java 25, Quarkus 3.40.2.1 LTS, Maven build
- Vaadin 25.4.0 (Flow, server-side UI)
- Hibernate ORM with Panache (JPA) — **not jOOQ**. Author migrates only its own `author` schema;
  the `survey` schema beside it is Survey's, mapped and never migrated here.
- PostgreSQL — Author's **own** database (`author` in the umbrella's `docker-compose.yml`), never
  a deployed site's database.
- OIDC / Keycloak authorization (matches Admin's setup); client `elicit-author`, role
  `survey_author` (not implied by `survey_author_admin` or Admin's `survey_admin`). With
  `survey.authorization.mode=DATABASE` an identity the provider gave no Author role takes its
  roles from `author.user_roles` (UC-056), as in Admin. Dev port **8084**.
- Everything shared with the platform (the stack, the realm, the `author` database script, the
  brand, the translations, the e2e suites) lives in the umbrella repository (`..`), once. A change
  to any of it is made there, on a branch with the same name as the one here.

## Tools

Use the configured MCP servers and their skills instead of raw Maven, web search, or recalled API
knowledge. This is an **existing project**: start with `quarkus_update` and `quarkus_skills`, run
tests through the Dev MCP tools, and never `mvn clean` while dev mode is running. Dev mode is the
`.run/Author.run.xml` run configuration (`execute_run_configuration` on the `idea` MCP server); when
the project is open in the IDE, prefer its symbol, inspection, refactoring and database tools
over grep-and-edit.

## Terminology

- **Access code** = the respondent credential (Admin issues it). **Token** =
  only a question-text placeholder (`{<KEY>|default}`, `relationships.token`).
- Versioning vocabulary: durable key, element key, version, current, retired,
  revision. Never `is_current`, `active`, or `is_draft`; never "publish" for a
  database state — the verb is **export**.

## Git

- `main` changes only through a pull request whose CI check passed. Branch from `main` as
  `<type>/<issue>-<slug>`; never set the hook's `SURVEY_ALLOW_PROTECTED` override yourself.
- Never append a `Co-Authored-By: Claude` (or similar AI co-author) trailer to
  commit messages.

## Working Agreements

- **AIUP first, for every change.** Before writing or changing code, update the
  artifacts it implements: the FR row in `docs/requirements.md`, the use case in
  `docs/use_cases.puml`, and its spec under `docs/use_cases/` (`/use-case-spec`,
  validated with the skill's `validate_use_case.py --strict`). Code and tests
  then cite the spec's `UC-XXX` and `BR-XXX` IDs. A bug fix that changes no
  specified behavior is the only exception; a fix that does gets its spec
  corrected first.
- Re-run upstream skills when requirements change so downstream artifacts
  (entity model, use-case specs) stay consistent.
- Tests must be traceable to a use case — reference the `UC-XXX` ID in test
  names or comments.
- Data access is Hibernate/Panache; do not mix in jOOQ-specific patterns.
- **Survey data is reached through guarded services** (UC-053, NFR-027): beans in `author/survey`
  and `author/definition` carry `@SurveyGuarded`, and views never read survey entities themselves.
- Do not regenerate code that bypasses Vaadin component APIs (accessibility).
- **Every copyright header names Elicit Software LLC** (CONTRIBUTING.md, License). A new file gets
  the header the build generates; never copy a neighbor's.

## Where the Rest Lives

- Vision: `docs/vision.md`; the versioning contract: `docs/scd-contract.md`. The planning docs in
  the repo root are input for *what* authors need; `docs/` is authoritative for *how* Author works.
- `.claude/rules/` (loaded when matching files are touched): `quarkus.md`, `vaadin.md`,
  `tests.md`, `survey-guard.md` (the guarded services and the views), `schema.md` (migrations and
  the schema mirror), `ai-authoring-spec.md` (`docs/ai/AUTHORING_FROM_AI.md` and what gates it).
- Skills: `aiup-workflow` (the order of the AIUP skills), `author-dev-stack` (what Author uses
  from the umbrella and how to start it for dev mode).
- `AGENTS.md`: the Quarkus agent instructions in full.
