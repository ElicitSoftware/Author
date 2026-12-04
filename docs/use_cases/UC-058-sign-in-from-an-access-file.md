# Use Case: Sign In from an Access File

## Overview

**Use Case ID:** UC-058  
**Use Case Name:** Sign In from an Access File  
**Primary Actor:** System Administrator  
**Secondary Actors:** Survey Author, Author Administrator  
**Goal:** Sign people in to Author from a plain file of usernames and passwords instead of the identity provider, so that the roles assigned in Author itself can be tested.  
**Trigger:** The system administrator wants to test the database role fallback without an identity provider that sends no roles.  
**Status:** Draft  
**Requirements:** [FR-084, C-008](../requirements.md)

## Preconditions

- The system administrator can configure and restart Author.

## Main Success Scenario

1. The system administrator writes an access file, `users.properties`, with one line per person: a username, an equals sign and a password.
2. The system administrator names the file in `ELICIT_ACCESS_FILE`, sets the `DATABASE` authorization mode and starts Author.
3. The system turns the identity provider off, writes a warning that sign-in comes from the access file and is meant for testing, and shows the same warning on the System overview.
4. A person opens Author.
5. The system shows its own sign-in form instead of sending the person to the identity provider.
6. The person enters a username and password from the file.
7. The system checks them against the file as it reads now, signs the person in with that username and no role, and takes the person's roles from Author's own assignments (UC-056).
8. The person works with the pages those roles open; System > Authorization shows that the person signed in from the access file and that the roles came from the database.

## Alternative Flows

### A1: Wrong username or password

**Trigger:** The username is not in the file, or the password does not match (step 7)  
**Flow:**

1. The system shows the sign-in form again with a message that the username or password is wrong, without saying which.
2. Use case continues at step 6.

### A2: The authorization mode is OIDC

**Trigger:** `ELICIT_ACCESS_FILE` is set but the authorization mode is `OIDC` (step 2)  
**Flow:**

1. The system starts, signs people in from the file, and writes a warning that nobody signed in this way receives a role.
2. A person who signs in sees the access-restricted page (UC-002 A1).
3. Use case ends.

### A3: The access file cannot be read

**Trigger:** The named file does not exist or cannot be read (step 7)  
**Flow:**

1. The system writes a warning naming the file and refuses the sign-in as in A1.
2. Use case continues at step 6.

### A4: The person signs out

**Trigger:** The person chooses Sign out (step 8)  
**Flow:**

1. The system ends the session and shows the sign-in form.
2. Use case ends.

## Postconditions

### Success Postconditions

- The person has a session under the username in the file, holding exactly the roles assigned to that user in Author.

### Failure Postconditions

- No session is opened for a username and password the file does not hold.
- No role is ever taken from the access file.

## Business Rules

### BR-001: The file holds no roles

The access file names people and their passwords only. Roles come from Author's own assignments in the `DATABASE` mode (UC-056), so the file exercises exactly the path a provider that sends no roles would.

### BR-002: Off unless the file is named

Without `ELICIT_ACCESS_FILE` Author signs people in through the identity provider as before, and the sign-in form refuses every attempt.

### BR-003: The identity provider is not used while the file is named

With `ELICIT_ACCESS_FILE` set, nobody is sent to the identity provider; the two ways of signing in are never offered side by side.

### BR-004: The file is read at every sign-in

A change to the file takes effect with no restart: a changed password at the next sign-in, and a user removed from the file is signed out at their next request.

### BR-005: For testing only

Passwords in the file are plain text. Author writes a warning at every start while the file is named and the System overview shows it; the installation manual says not to use it at a real site.

### BR-006: A wrong sign-in names nothing

A refused sign-in does not say whether the username or the password was wrong, and the password is never written to a log.

---

## Reference

Traces to FR-084. Implemented by `AccessFile`, `AccessFileIdentityProvider` and
`AccessFileSessionIdentityProvider` and `AccessFileConfigSourceFactory` (under `com.elicitsoftware.author.security`) on Quarkus's form
authentication, with `LoginView` and `LogoutView`; verified by `AccessFileSignInTest`,
`AccessFileOffTest` and `AccessFileViewsTest`.
