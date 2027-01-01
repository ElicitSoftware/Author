# Use Case: Manage Author Users

## Overview

**Use Case ID:** UC-055  
**Use Case Name:** Manage Author Users  
**Primary Actor:** Author Administrator  
**Secondary Actors:** Survey Author, Identity Provider (OIDC)  
**Goal:** Know who uses Author and decide who is active, so that access can be given to a known person and taken away without changing the identity provider.  
**Trigger:** The author administrator wants to see, add, name or deactivate a user.  
**Status:** Draft  
**Requirements:** [FR-082, C-029](../requirements.md)

## Preconditions

- The author administrator is authenticated and holds the `survey_author_admin` role (UC-001).

## Main Success Scenario

1. The author administrator opens Users from the Access section of the navigation.
2. The system displays every user Author knows: username, name, email address, whether the user is active, when the user was last seen, how many surveys the user is granted on (UC-054) and, in the `DATABASE` authorization mode, the roles assigned to the user in Author (UC-056).
3. The author administrator adds a user by the username the identity provider will sign that person in with and, optionally, gives a first name, a last name and an email address.
4. The system stores the user as active, with the name and email address given, if any, and no last-seen time yet.
5. The person signs in for the first time (UC-001).
6. The system fills in whichever of the user's first name, last name and email address is still empty from what the provider sent, and records the time the user was seen.

## Alternative Flows

### A1: A person holding an Author role signs in before being added

**Trigger:** A person who holds an Author role signs in and no user has their username (step 5)  
**Flow:**

1. The system adds the user as active, with the name and email address the provider sent, and records the time the user was seen.
2. Use case ends.

### A2: A known user signs in again

**Trigger:** The person already has a user and starts a new session (step 5)  
**Flow:**

1. The system records the time the user was seen and fills in whichever of the first name, last name and email address is empty from what the provider sent; what is stored is kept (BR-004).
2. Use case ends.

### A3: The username is already taken

**Trigger:** A user with that username exists (step 3)  
**Flow:**

1. The system refuses the addition and names the existing user.
2. Use case continues at step 2.

### A4: The author administrator deactivates a user

**Trigger:** The author administrator marks a user inactive (step 2)  
**Flow:**

1. The system stores the user as inactive and keeps everything else about the user.
2. The user receives no locally assigned role from then on (UC-056 BR-004).
3. Use case continues at step 2.

### A5: A person without an Author role signs in

**Trigger:** The session holds neither `survey_author` nor `survey_author_admin` (step 5)  
**Flow:**

1. The system adds no user and changes none.
2. Use case ends.

### A6: The username is missing or too long

**Trigger:** The author administrator gives no username, or one longer than 255 characters (step 3)  
**Flow:**

1. The system refuses the addition and says what a username must be.
2. Use case continues at step 3.

### A7: The user is the only author administrator

**Trigger:** In the `DATABASE` authorization mode, the user being deactivated is the only active user who holds `survey_author_admin` in Author (step 2)  
**Flow:**

1. The system refuses the change and says that another user must be made an author administrator first (UC-056 BR-009).
2. Use case continues at step 2.

### A8: The author administrator changes a user's name or email address

**Trigger:** The author administrator changes or clears a user's first name, last name or email address (step 2)  
**Flow:**

1. The system stores the three as given, in either authorization mode, and keeps everything else about the user.
2. A value that was cleared is filled again from the provider at the user's next sign-in (BR-007).
3. Use case continues at step 2.

### A9: A name or email address is not acceptable

**Trigger:** A first name, last name or email address is longer than 255 characters, or the email address is not an email address (step 3, A8)  
**Flow:**

1. The system refuses the addition or the change, marks the field and stores nothing.
2. Use case continues at step 2.

## Postconditions

### Success Postconditions

- Every person who has signed in holding an Author role, and every person an author administrator added, is a user Author knows.
- A user's last-seen time is that of their latest session.

### Failure Postconditions

- No user is added twice: one username names one user.
- A sign-in is never refused because the user could not be recorded.

## Business Rules

### BR-001: The username is the provider's principal name

A user is identified by the name the identity provider signs the person in with, the same name recorded on exports (UC-001 BR-003), and it is unique.

### BR-002: Only holders of an Author role are recorded at sign-in

A person who signs in with neither `survey_author` nor `survey_author_admin` is not added, so the list holds Author's users and not everyone the provider knows.

### BR-003: A user is recorded once per session

The last-seen time and the name and email address are refreshed when a session opens its first page, not on every request.

### BR-004: What is stored is kept

A sign-in never replaces a first name, last name or email address that is stored, whoever stored it. A value the provider does not send changes nothing; some providers send none, and a gatekeeper that passes only a username (UC-058) never does.

### BR-005: Signing in never reactivates a user

An inactive user who signs in stays inactive; only an author administrator, or the first-administrator setting (UC-056 BR-007), makes a user active.

### BR-006: Recording a user never blocks the sign-in

When the user cannot be recorded, the system writes a warning and the session continues with the roles it has.

### BR-007: The author administrator's name and email address win

The author administrator may set a user's first name, last name and email address when adding the user and at any time afterwards; all three are optional. The identity provider supplies each only where none is stored, so a value the administrator entered is not replaced at sign-in. Clearing a value hands it back to the provider.

### BR-008: The username does not change

Once a user is added the username is fixed, because roles and grants hang on it. A person whose name changes at the provider is a new user.

### BR-009: Users are local

Users are never written to a `.esurvey` file and never reach a site (C-029).

---

## Reference

Traces to FR-082. Recording at sign-in (steps 5 and 6, A1, A2, A5) is implemented by
`UserRegistrar` and `UserRegistrationInitializer` over `author.users`, and verified by
`UserRegistrarTest`. The list and the add, name and deactivate actions (steps 1 to 4, A3, A4, A6 to A9)
are implemented by `AccessUsersView`, `AccessUserView` and `AccessAdminService`, and verified by
`AccessAdminServiceTest`, `AccessAdminServiceDatabaseModeTest` and `AccessUsersViewTest`. A
user's survey grants are shown and changed on the same page and belong to UC-054 (A4).
