---
-- ***LICENSE_START***
-- Elicit Author
-- %%
-- Copyright (C) 2025 - 2026 Elicit Software LLC
-- %%
-- PolyForm Noncommercial License 1.0.0
-- <https://polyformproject.org/licenses/noncommercial/1.0.0>
-- ***LICENSE_END***
---

-- Runs once, right after the Testcontainers Postgres reports healthy and before Flyway
-- connects. The mirrored Survey migrations GRANT on individual tables to these roles and
-- create tables in these schemas, but create neither the roles nor the schemas.
CREATE ROLE survey_db_user LOGIN PASSWORD 'SURVEYPW';
CREATE ROLE survey_db_admin LOGIN PASSWORD 'SURVEYPW';
CREATE ROLE survey_db_report LOGIN PASSWORD 'SURVEYPW';
CREATE ROLE survey_db_owner LOGIN PASSWORD 'SURVEYPW' CREATEROLE CREATEDB;

ALTER DATABASE survey OWNER TO survey_db_owner;

CREATE SCHEMA IF NOT EXISTS survey AUTHORIZATION survey_db_owner;
CREATE SCHEMA IF NOT EXISTS surveyreport AUTHORIZATION survey_db_owner;

GRANT USAGE ON SCHEMA survey, surveyreport TO survey_db_user, survey_db_admin, survey_db_report, survey_db_owner;
