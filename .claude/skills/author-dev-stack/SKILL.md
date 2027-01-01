---
name: author-dev-stack
description: What Author needs from the ElicitSurvey umbrella repository (the parent directory) and how to start it for dev mode - the compose services Author calls, the Keycloak realm and test user, the author database script, the brand and translations mount, the e2e suites and platform scripts. Use when starting Author locally, when a sign-in, preview or database connection fails in dev mode, or when a change belongs in the umbrella rather than here.
---

# Author and the umbrella

Author is the fifth module of the open-source ElicitSurvey platform, cloned by the umbrella's
`cloneAllProjects.sh` into the umbrella checkout as `Author/`. Everything it shares with the
platform lives in the umbrella, once, and nothing of it is duplicated here:

| In the umbrella (`..`) | What Author uses it for |
| --- | --- |
| `docker-compose.yml` | The stack: `author` (8084), `author-survey` (the preview Survey on the `author` database, 8085), `db`, `keycloak` and the site applications |
| `keycloak/esurvey-realm.json` | The `elicit-author` client, its roles (`survey_author`, `survey_author_admin`) and the `author` / `author` test user |
| `db-init/V0.0.4__CREATE_AUTHOR_DATABASE.sql` | The `author` database, created when the cluster is first initialized |
| `elicit-brand/`, `elicit-i18n/author/` | The brand and the curated translations, mounted and read by the tests (`../elicit-i18n`) |
| `samples/`, `../FHHS/family-history-survey.esurvey` | Definitions the tests import |
| `e2e-tests/`, `e2e_multisite/`, `e2e_multisite_multilingual/` | The platform's Playwright suites, which drive Author with Admin and Survey (see the umbrella's `CLAUDE.md`) |
| `buildDockerImages.sh`, `checkLanguages.sh`, `resetDatabase.sh`, `status.sh` | Building, checking and resetting the whole platform |

## Dev mode

Start what Author calls from the umbrella — `docker compose up -d db keycloak author-survey` in
`..` — and run Author on **8084** (`.run/Author.run.xml`). The preview Survey is on 8085. Authoring
needs none of the site applications.

A change to the stack, the realm, the database script or a suite is made in the umbrella, on a
branch with the same name as the one here (Author's CI clones the umbrella's same-named branch,
else `main`).
