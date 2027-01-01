---
paths:
  - "src/main/resources/db/migration/**"
  - "src/test/resources/db/schema-mirror/**"
  - "scripts/sync-survey-schema.sh"
  - "src/main/java/**/entity/**"
---

# Schemas: what Author migrates and what it only maps

- Author owns **no Flyway migrations of the `survey` schema**; it maps entities onto the schema
  that Survey's `db/migration` creates.
- Its own migrations (`src/main/resources/db/migration`, run at start as `survey_db_owner`) create
  only the `author` schema: users, locally assigned roles and survey grants (C-005, C-029).
- Tests replay a verbatim mirror of Survey's scripts (`src/test/resources/db/schema-mirror`). Never
  edit the mirror by hand; refresh it with `scripts/sync-survey-schema.sh`.
- The database is Author's **own** (`author` in the umbrella's `docker-compose.yml`), never a
  deployed site's database. Author connects as `survey_db_user`.
