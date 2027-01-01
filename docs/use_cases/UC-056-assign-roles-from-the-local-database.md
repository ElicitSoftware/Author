# Use Case: Assign Roles from the Local Database

## Overview

**Use Case ID:** UC-056  
**Use Case Name:** Assign Roles from the Local Database  
**Primary Actor:** Author Administrator  
**Secondary Actors:** System Administrator, Survey Author, Identity Provider (OIDC)  
**Goal:** Give a person their Author roles in Author itself, so that a site whose identity provider does not send ElicitSurvey's roles can still grant authoring access.  
**Trigger:** A person who needs an Author role signs in through a provider that supplies none.  
**Status:** Draft  
**Requirements:** [FR-083, C-008, C-029](../requirements.md)

## Preconditions

- The system administrator has started Author in the `DATABASE` authorization mode.
- The person is a user Author knows (UC-055).

## Main Success Scenario

1. The author administrator opens the user from the list of users (UC-055) and chooses which of the two Author roles, `elicit_author` and `elicit_author_admin`, the user holds: one, both or neither.
2. The system stores the assignment with the user, replacing what was assigned before.
3. The user signs in through the identity provider (UC-001), which supplies no Author role.
4. The system finds the active user whose username is the name the provider signed the person in with, and grants the session exactly the roles assigned to that user.
5. The system records that the session's roles came from the local database.
6. The user works with the pages those roles open (UC-002).

## Alternative Flows

### A1: The identity provider supplies an Author role

**Trigger:** The identity carries `elicit_author` or `elicit_author_admin` from the provider (step 3)  
**Flow:**

1. The system grants exactly the roles the provider supplied and does not read the local assignments.
2. The system records that the session's roles came from the identity provider.
3. Use case continues at step 6.

### A2: The authorization mode is OIDC

**Trigger:** Author runs in the default `OIDC` authorization mode (step 4)  
**Flow:**

1. The system does not read the local assignments and grants no Author role. In this mode the user's page offers no roles to choose, and says that roles are assigned in the identity provider.
2. The user sees the access-restricted page on any authoring page (UC-002 A1).
3. Use case ends.

### A3: No active user matches

**Trigger:** No user has that username, the user is inactive, or the user has no role assigned (step 4)  
**Flow:**

1. The system grants no Author role.
2. The user sees the access-restricted page on any authoring page (UC-002 A1).
3. Use case ends.

### A4: No author administrator exists yet

**Trigger:** No active user holds `elicit_author_admin` when Author starts, so nobody can perform step 1 (step 1)  
**Flow:**

1. The system administrator names the first author administrator in Author's configuration and starts Author.
2. The system adds a user with that username when none exists, makes the user active, and assigns `elicit_author_admin` to it.
3. Use case continues at step 3 for that user.

### A5: No author administrator exists and none is named

**Trigger:** No active user holds `elicit_author_admin` when Author starts and the configuration names no first administrator (step 1)  
**Flow:**

1. The system starts and writes a warning that nobody can administer Author until a first administrator is named.
2. Use case ends.

### A6: The last author administrator would lose the role

**Trigger:** The change would leave no active user holding `elicit_author_admin` in Author (step 1)  
**Flow:**

1. The system refuses the change and says that another user must be made an author administrator first.
2. Use case continues at step 1.

## Postconditions

### Success Postconditions

- The session holds exactly the roles assigned to the user, and its role source reads as the local database.
- The assignment is stored and applies to the user's later sign-ins.

### Failure Postconditions

- A session whose user is unknown, inactive or without assignments holds no Author role.
- No role assignment is changed by a sign-in.

## Business Rules

### BR-001: A role from the identity provider takes precedence

The local assignments are read only for an identity that carries neither `elicit_author` nor `elicit_author_admin` from the provider. Any other role the provider sends, for another application or of the provider's own, does not count as an Author role.

### BR-002: The fallback is opt-in

The local assignments are read only when `elicit.authorization.mode` is `DATABASE`. In the default `OIDC` mode they are never read, whatever they hold.

### BR-003: The username is the provider's principal name, matched exactly

A user is matched by comparing the username with the name the provider signed the person in with, character for character, as the Admin console does.

### BR-004: Only an active user receives roles

An inactive user's assignments are kept but grant nothing.

### BR-005: Nothing is implied

A session receives exactly the roles assigned. `elicit_author_admin` does not include `elicit_author` (UC-002 BR-001).

### BR-006: Only Author's two roles can be assigned

An assignment names `elicit_author` or `elicit_author_admin`; no other value can be stored.

### BR-007: The first administrator is named only when there is none

The configured first administrator (`elicit.author.bootstrap-admin`) is applied at start in `DATABASE` mode, and only while no active user holds `elicit_author_admin`. Once one does, the setting changes nothing; in `OIDC` mode it is ignored.

### BR-008: Roles are fixed at sign-in

A change to a user's assignments takes effect at that user's next sign-in (UC-002 A2).

### BR-009: One author administrator always remains

In the `DATABASE` mode the only active user who holds `elicit_author_admin` in Author can neither lose that role nor be deactivated. An administrator whose role comes from the identity provider is not counted, because Author cannot know of one who is not signed in.

---

## Reference

Traces to FR-083; mirrors the Admin console's database role fallback (Admin UC-001 A3, UC-016).
The sign-in half (steps 3 to 5, A1 to A5) is implemented by `RoleSecurityIdentityAugmentor`,
`UserRoleDatabaseLookup`, `AuthorizationModeConfig` and `BootstrapAdmin` over `author.users` and
`author.user_roles`, and verified by `RoleSecurityIdentityAugmentorDatabaseModeTest`,
`RoleSecurityIdentityAugmentorOidcModeTest` and `BootstrapAdminTest`. Steps 1 and 2 and A6 are
implemented by `AccessUserView` and `AccessAdminService`, the counterpart of the Admin console's
Edit User role section (Admin UC-016), and verified by `AccessAdminServiceDatabaseModeTest` and
`AccessUserViewDatabaseModeTest`. Admin assigns one role because its roles are cumulative;
Author's two are independent, so a user may hold both.
