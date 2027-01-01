---
-- ***LICENSE_START***
-- Elicit Author
-- %%
-- Copyright (C) 2025 - 2027 Elicit Software LLC
-- %%
-- PolyForm Noncommercial License 1.0.0
-- <https://polyformproject.org/licenses/noncommercial/1.0.0>
-- ***LICENSE_END***
---

-- ElicitSurvey#298 (3.0.0-rc.6): the Author roles are survey_author and survey_author_admin, no
-- longer elicit_author and elicit_author_admin. A role assigned locally (UC-056) is renamed in
-- place; the check constraint is dropped first and then accepts only the new names.
ALTER TABLE author.user_roles DROP CONSTRAINT user_roles_role_name_ck;

UPDATE author.user_roles SET role_name = 'survey_author' WHERE role_name = 'elicit_author';
UPDATE author.user_roles SET role_name = 'survey_author_admin' WHERE role_name = 'elicit_author_admin';

ALTER TABLE author.user_roles
    ADD CONSTRAINT user_roles_role_name_ck
        CHECK (role_name IN ('survey_author', 'survey_author_admin'));
