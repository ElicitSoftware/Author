# Use Case: Restrict Surveys to Granted Authors

## Overview

**Use Case ID:** UC-053  
**Use Case Name:** Restrict Surveys to Granted Authors  
**Primary Actor:** Survey Author  
**Secondary Actors:** Author Administrator  
**Goal:** Work only on the surveys one has been granted, so that another author's survey cannot be seen, changed, exported or deleted by someone it was not given to.  
**Trigger:** A survey author opens the Surveys list or any page or action of a survey.  
**Status:** Draft  
**Requirements:** [FR-080, FR-033, NFR-027, C-029, C-030](../requirements.md)

## Preconditions

- The author is signed in with the `elicit_author` role (UC-001, UC-002).

## Main Success Scenario

1. The author opens the Surveys list.
2. The system displays the surveys the author is granted on (UC-054) and no others.
3. The author opens one of them, or follows a link to one of its pages.
4. The system confirms that the author is granted on that survey and displays the page.
5. The author reads, changes, validates, exports or deletes the survey according to the other use cases.
6. The system confirms the grant again for each of those actions before carrying it out.

## Alternative Flows

### A1: The author is not granted on the survey

**Trigger:** The author follows an address of a survey they are not granted on (step 3)  
**Flow:**

1. The system answers as it does for a survey that does not exist: the survey is reported as not found, and nothing about it is shown.
2. Use case continues at step 1.

### A2: The grant is removed while the author is working

**Trigger:** An author administrator removes the author's grant, or deactivates the author, while a page of the survey is open (step 6)  
**Flow:**

1. The system refuses the next action, says the survey no longer exists, and changes nothing.
2. Use case continues at step 1.

### A3: The author imports a survey that exists but is hidden from them

**Trigger:** The author imports a definition whose survey key belongs to a survey they are not granted on (step 5)  
**Flow:**

1. The system rejects the import, says that a survey with that key is already in Author, names nothing about it, and directs the author to an author administrator (UC-005 A2).
2. Use case continues at step 1.

### A4: The author redefines a reporting tag another survey uses

**Trigger:** The author changes a tag that is assigned in a survey they are not granted on (step 5)  
**Flow:**

1. The system refuses the change and says how many surveys the author cannot open use the tag, without naming them (UC-023 BR-005).
2. Use case continues at step 5.

### A5: The user is inactive

**Trigger:** The author's user is inactive (step 2)  
**Flow:**

1. The system displays no surveys, and treats every survey as in A1.
2. Use case ends.

## Postconditions

### Success Postconditions

- The author has seen and altered only surveys they are granted on.

### Failure Postconditions

- Nothing of a survey the author is not granted on was displayed, changed, exported or deleted.

## Business Rules

### BR-001: A grant and the authoring role are both required

A survey is open to a person who holds `elicit_author` and is an active user with a grant on it (UC-054). Neither is enough alone: `elicit_author_admin` opens no survey, and an author administrator who also authors gives themselves a grant first (UC-054 BR-003).

### BR-002: A survey that is not granted is hidden, not locked

There is no read-only access. A survey the author is not granted on is absent from the list and answers as a survey that does not exist, so its name, its existence at that address and its content are not disclosed.

### BR-003: The check is made where the survey's data is reached

Every operation that reads or changes a survey's data confirms the grant itself, whatever page or dialog asked for it (NFR-027). A page does not decide access and cannot bypass it.

### BR-004: An operation that names no survey is refused

An operation on survey data must say which survey it concerns, or be one of the few declared to concern none (listing one's surveys, creating or importing one, the shared vocabulary). One that does neither is refused, so an operation added without the check fails instead of exposing a survey.

### BR-005: An inactive user's grants count for nothing

Deactivating a user (UC-055 A4) closes every survey to them at once and keeps their grants, which count again when the user is made active.

### BR-006: Access changes take effect on the next action

A grant given or removed applies to the author's next action; no sign-out is needed.

### BR-007: What stays shared

Survey names are unique in Author, so creating or renaming a survey to a hidden survey's name reports that the name is in use. Reporting tags and dimensions are one vocabulary across surveys. These are the limits of this control (C-030). The preview Survey is inside it: it opens only for an access code Author issued for a granted survey (UC-028).

---

## Reference

Traces to FR-080 and NFR-027. Implemented by the `@SurveyGuarded` interceptor binding on the
service beans of `author/survey` and `author/definition`, `SurveyGuardInterceptor`, and
`SurveyAccess`, which reads `author.user_surveys`; `SurveyService.list`, `find` and `findByKey`
filter instead of refusing (BR-002). Verified by `SurveyAccessTest`, and by the two gate tests of
NFR-027: `SurveyGuardCoverageTest` (every bean guarded or on the exception list, every method
naming a survey or opted out, a call from inside a bean still checked) and
`ViewsUseServicesTest` (no view reads survey entities itself).
