# Use Case: Sign In Through a Trusted Proxy

## Overview

**Use Case ID:** UC-058  
**Use Case Name:** Sign In Through a Trusted Proxy  
**Primary Actor:** Survey Author  
**Secondary Actors:** System Administrator, Trusted Proxy  
**Goal:** Reach Author through the gatekeeper a site already puts in front of its applications — an identity-aware proxy, an htaccess or LDAP check, an OIDC proxy — which signs the person in and passes on who they are, so that Author needs no identity provider of its own.  
**Trigger:** A person opens Author at the address the proxy serves.  
**Status:** Draft  
**Requirements:** [FR-084, FR-083, C-008](../requirements.md)

## Preconditions

- The system administrator has started Author with `ELICIT_AUTH_HEADER` naming the header the proxy sets, `X-Forwarded-User` for example, and with the proxy's address among the trusted proxies (`ELICIT_TRUSTED_PROXIES`).
- The proxy signs people in and sets that header to the signed-in username on every request it forwards, replacing any value the browser sent.

## Main Success Scenario

1. The person opens Author at the proxy's address.
2. The proxy signs the person in by its own means and forwards the request with the username in the header.
3. The system confirms the request came from a trusted proxy and signs the person in under the username in the header, with no role.
4. The system takes the person's roles from Author's own assignments (UC-056) and records the person as a user (UC-055).
5. The person works with the pages those roles open; System > Authorization shows that the person signed in through the proxy header and that the roles came from the database.

## Alternative Flows

### A1: The request did not come from a trusted proxy

**Trigger:** The header arrives on a request from an address that is not a trusted proxy (step 3)  
**Flow:**

1. The system ignores the header and treats the request as not signed in.
2. The system answers that sign-in is required.
3. Use case ends.

### A2: The header is missing or empty

**Trigger:** A request from the proxy carries no username in the header (step 3)  
**Flow:**

1. The system treats the request as not signed in and answers that sign-in is required.
2. Use case ends.

### A3: The authorization mode is OIDC

**Trigger:** `ELICIT_AUTH_HEADER` is set but the authorization mode is `OIDC` (step 4)  
**Flow:**

1. The system signs the person in under the username but grants no role, because the header carries none.
2. The person sees the access-restricted page on any authoring page (UC-002 A1).
3. Use case ends.

### A4: The person signs out

**Trigger:** The person chooses Sign out (step 5)  
**Flow:**

1. The system ends the Author session and returns to the start page.
2. The proxy still signs the person in on the next request, as it does for every application behind it; signing out of the proxy is the proxy's own business.
3. Use case ends.

## Postconditions

### Success Postconditions

- The person has a session under the username the proxy passed on, holding exactly the roles assigned to that user in Author.

### Failure Postconditions

- No request is signed in on a header that did not come from a trusted proxy.
- No role is ever taken from the header.

## Business Rules

### BR-001: The header names the person, never a role

The proxy decides who may reach Author; Author decides what they may do. Roles come from Author's own assignments in the `DATABASE` mode (UC-056).

### BR-002: Only a trusted proxy is believed

The header counts only on a connection from an address in `quarkus.http.proxy.trusted-proxies` (`ELICIT_TRUSTED_PROXIES`), the same list Author trusts the forwarding headers from (NFR-029). A site narrows that list to its proxy, so that nothing else on its network can name a user.

### BR-003: The identity provider is not used while the header is named

With `ELICIT_AUTH_HEADER` set, nobody is sent to the identity provider.

### BR-004: Off unless the header is named

Without `ELICIT_AUTH_HEADER` the header is ignored, whatever a request carries.

### BR-005: A broad trust list is reported

While the header is named and the trusted proxies are still the shipped default (loopback and every private range), Author writes a warning at start and the System overview shows it, because any machine in those ranges could name a user.

---

## Reference

Traces to FR-084. Implemented by `ProxyHeaderAuthentication`, `ProxyHeaderIdentityProvider`,
`TrustedProxies` and `ProxyHeaderConfigSourceFactory` (under `com.elicitsoftware.author.security`).
The umbrella's `docker-compose.yml` carries an nginx test proxy behind the `header-auth` profile
that replicates such a gatekeeper with basic authentication. Verified by `ProxyHeaderSignInTest`,
`ProxyHeaderOffTest` and `TrustedProxiesTest`.
