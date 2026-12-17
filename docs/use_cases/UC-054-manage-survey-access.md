# Use Case: Manage Survey Access

## Overview

**Use Case ID:** UC-054  
**Use Case Name:** Manage Survey Access  
**Primary Actor:** Author Administrator  
**Secondary Actors:** Survey Author  
**Goal:** Put on record which authors are granted which surveys, and change it, so that every survey has known authors and a survey can be handed to another person.  
**Trigger:** The author administrator wants to see or change who is granted a survey, or an author creates or imports one.  
**Status:** Draft  
**Requirements:** [FR-081, C-029](../requirements.md)

## Preconditions

- The author administrator is authenticated and holds the `elicit_author_admin` role (UC-001).

## Main Success Scenario

1. The author administrator opens Survey access from the Access section of the navigation.
2. The system displays every survey in the authoring database with its name, its title and the usernames of the authors granted on it; a survey nobody is granted on says so.
3. The author administrator opens a survey and chooses, among the users Author knows (UC-055), the ones who are to be its authors.
4. The system stores the choice: a chosen user who had no grant on the survey gets one, recorded with the author administrator's username and the time; a user no longer chosen loses theirs; a grant that stays is left as it was given.
5. The system displays the list again with the survey's authors as they are now.

## Alternative Flows

### A1: Only surveys with no authors

**Trigger:** The author administrator asks for the surveys nobody is granted on (step 2)  
**Flow:**

1. The system displays only the surveys with no author.
2. Use case continues at step 3.

### A2: An author creates a survey

**Trigger:** A survey author creates a survey (UC-003), so the grant is not one the author administrator gives (step 3)  
**Flow:**

1. The system grants the author on the new survey in the step that stores it, recorded with the author's own username (BR-002).
2. Use case ends.

### A3: An author imports a survey

**Trigger:** A survey author imports a definition, a draft or a backup (UC-005), so the grant is not one the author administrator gives (step 3)  
**Flow:**

1. The system grants the author on the imported survey in the transaction that creates it, recorded with the author's own username (BR-002).
2. Use case ends.

### A4: The author administrator changes one user's surveys

**Trigger:** The author administrator opens a user from Users in the Access section (UC-055) instead of Survey access (step 1)  
**Flow:**

1. The system displays, with the user, the surveys the user is granted on, chosen among every survey in the authoring database.
2. The author administrator changes the choice and saves the user.
3. The system stores the choice as in step 4, for that user.
4. Use case ends.

### A5: The survey or a user is gone

**Trigger:** The survey was deleted, or a chosen user no longer exists, when the choice is stored (step 4)  
**Flow:**

1. The system stores nothing, says which of the two is gone, and displays the list as it is now.
2. Use case continues at step 2.

### A6: The author administrator cancels

**Trigger:** The author administrator closes the survey's authors without saving (step 3)  
**Flow:**

1. The system changes nothing.
2. Use case continues at step 2.

## Postconditions

### Success Postconditions

- Each survey's grants are the users the author administrator last chose, together with whoever created or imported it.
- Every grant names who gave it and when.

### Failure Postconditions

- No grant is added or removed.

## Business Rules

### BR-001: A grant joins one user and one survey

A user is granted on a survey once or not at all. The grant names the survey by its survey key, the survey's permanent identity (UC-003 BR-001), so it follows the survey through a change of name.

### BR-002: Whoever creates or imports a survey is granted on it

The grant is made in the same transaction as the survey, so a survey never begins with nobody granted on it, and a creation or import that fails leaves no grant. A person Author does not know yet as a user is added first (UC-055).

### BR-003: Only an author administrator gives and removes grants

An author who is granted on a survey cannot pass it on. An author administrator may give a survey to themselves.

### BR-004: A grant is not a role

A grant gives no role and needs none: it can be given to any user Author knows, one who is inactive or has not signed in yet included. Authoring still requires `elicit_author` (UC-002).

### BR-005: The page leads into no survey

Access > Survey access shows a survey's name, title and authors and nothing of its content, and offers no way to open, export or delete it. `elicit_author_admin` remains a role that manages and does not author (UC-002 BR-001).

### BR-006: Every survey is listed

The list is every survey in the authoring database, whoever is granted on it, so a survey with no authors can always be found and given to someone.

### BR-007: A grant records who gave it and when

The username of whoever gave the grant and the time are stored with it and are not changed when the survey's authors are saved again.

### BR-008: Grants are local

Grants are never written to a `.elicit` file and never reach a site (C-029).

---

## Reference

Traces to FR-081. The list and the survey's authors (steps 1 to 5, A1, A5, A6) are implemented by
`AccessSurveysView` over `AccessAdminService`, which reads `survey.surveys` and
`author.user_surveys` itself and never goes through `SurveyService`; a user's surveys (A4) by
`AccessUserView`. The creator's and the importer's grant (A2, A3) are made by `SurveyGrants`,
called from `SurveyService.create` and `SurveyDefinitionImporter.importFile`. Verified by
`AccessAdminServiceGrantsTest`, `SurveyGrantsTest`, `AccessSurveysViewTest` and
`AccessUsersViewTest`.

Grants are recorded and managed here and restrict nothing yet: every holder of `elicit_author`
still sees and alters every survey until grants are enforced (#96, sub-issue 3), which is also
when deleting a survey removes its grants. Until then a grant on a deleted survey stays behind
and is not shown.
