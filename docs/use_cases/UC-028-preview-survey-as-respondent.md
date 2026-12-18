# Use Case: Preview Survey as Respondent

## Overview

**Use Case ID:** UC-028  
**Use Case Name:** Preview Survey as Respondent  
**Primary Actor:** Survey Author  
**Secondary Actors:** Preview Survey (the Survey application running on Author's database)  
**Goal:** Walk through a survey as a respondent would, as it stands in Author now, so that flow, rules, content and the respondent report can be checked before the survey is exported, without the preview opening the survey to anyone the author did not hand it to.  
**Trigger:** The author chooses Preview in Survey on any page that works on the survey (BR-006).  
**Status:** Implemented  
**Requirements:** [FR-030, FR-080, C-030](../requirements.md)

## Preconditions

- The author is signed in with the `elicit_author` role and is granted on the survey (UC-053).
- The survey exists in Author and has an address path (UC-004).
- The preview Survey runs on Author's database with auto-registration off (BR-003), and Author is configured with its address (BR-004).

## Main Success Scenario

1. The author chooses Preview in Survey on a page of the survey: its overview, Design, Analysis, Reports, Post-survey actions or Translations (BR-006).
2. The system registers a preview respondent for the survey with a new access code (BR-001, BR-002).
3. The system opens the preview Survey in a new tab at the survey's address path followed by the access code (BR-004).
4. The preview Survey shows the survey's login with the access code filled in and removes the code from the address (Survey UC-001 A6, BR-021).
5. The author chooses Login, answers the survey as a respondent and, on finishing, reads the respondent report with its marks as they stand (UC-048 A5, Survey UC-014).

## Alternative Flows

### A1: The author is not granted on the survey

**Trigger:** The request names a survey the author is not granted on, or one that does not exist (step 2)  
**Flow:**

1. The system answers "not found", the same for both (UC-053 BR-002). No respondent is registered.
2. Use case ends.

### A2: No preview address is configured

**Trigger:** Neither `author.preview.survey.public-url` nor `author.preview.survey.url` is set (step 1)  
**Flow:**

1. No page of the survey shows Preview in Survey.
2. Use case ends.

### A3: The author previews again

**Trigger:** The author chooses Preview in Survey a second time, on the same page or another (step 1)  
**Flow:**

1. The system registers another respondent with another access code (BR-002).
2. When the browser is still signed in to an earlier preview of the same survey, the preview Survey continues that one instead of showing the login (Survey UC-001 A5); the author chooses Logout there and previews again to start from the first page.
3. Use case continues at step 3.

### A4: An access code is typed at the preview Survey

**Trigger:** Someone opens the preview Survey directly and types an access code Author did not issue, instead of arriving by an issued link (step 4)  
**Flow:**

1. The preview Survey refuses the code as a failed attempt (Survey UC-001 A1, BR-020). Its login page is the same at every address, so nothing shows which surveys Author holds (Survey UC-001 BR-024).
2. Use case ends.

### A5: The preview Survey is not running

**Trigger:** The preview Survey does not answer at its address (step 3)  
**Flow:**

1. The respondent is registered and the new tab shows the browser's own error.
2. The author starts the preview Survey and chooses Preview in Survey again.
3. Use case ends.

## Postconditions

### Success Postconditions

- Author's database holds one more respondent for the survey, with the answers the author gave. They are counted in the delete confirmation and are deleted with the survey (UC-047 A4, BR-004).
- Nothing about the preview is part of an exported definition file (UC-008).

### Failure Postconditions

- No respondent is registered and no tab is opened on the preview Survey.

## Business Rules

### BR-001: Author issues the access code

The only way into the preview is an access code Author issued. Author registers the respondent itself, in the `survey.respondents` table of its own database, for the one survey the request names, and only for an author granted on that survey (UC-053 BR-003). The code is 12 characters, the longest the Survey login accepts, drawn at random from letters and digits that are not mistaken for one another; a code the survey already has is not issued again.

### BR-002: Every preview is a new respondent

Each request registers a new respondent, so a preview starts from an unanswered survey. The exception is a browser that is still signed in to an earlier preview of the same survey: Survey continues a session it already has for the survey an address names, whatever code the address carries (Survey UC-001 A5), so the earlier preview is shown until the author logs out of it or its session ends, and the newly registered respondent stays unused.

### BR-003: The preview Survey registers nobody itself

The preview Survey runs with `accessCode.autoRegister=false`, Survey's default. A code that matches no respondent is refused, and without auto-registration a survey's login page does not differ from the page at an address that names no survey. A preview Survey left with auto-registration on opens every survey whose path is known or guessed to anyone who reaches it; the installation manual says so.

### BR-004: The link is the browser's address, the survey's path and the code

The address is the preview Survey's browser-facing address (`author.preview.survey.public-url`, falling back to `author.preview.survey.url`, UC-048 BR-007), then the survey's address path, then the access code. It is built when the author asks, sent as a redirect that is not cached, and never shown on a page or stored. The service token is never part of it (NFR-025).

### BR-005: An issued link is the author's to give

Whoever holds an issued link can walk through that one preview. An author who sends it to a colleague has shown them the survey; the link opens no other survey and no page of Author.

### BR-006: Every page of a survey offers the preview, in the same place

Each page that works on one survey (the overview, Design, Analysis, Reports, Post-survey actions and Translations) shows Preview in Survey at the end of its toolbar, drawn as a button with an icon that says it opens elsewhere, the same on every page. It is a plain link to Author's own `/api/preview/<survey id>` that opens in a new tab with `rel="noopener"`, so the author's place in Author is kept and a pop-up blocker does not stop it, as it would a tab opened from a server round trip. Its tooltip says that it opens the preview with a new preview respondent's access code and that answers there stay in Author. A page whose survey cannot be shown carries none.

## Notes / Known Gaps

- A report from one of the survey's custom report services does not render in the preview: such a service reads a site's database, which has no preview respondents.
- Respondents a preview Survey registered while it ran with auto-registration on keep their access codes and still sign in. Deleting the survey removes them (UC-047 BR-004).
- Starting over in a browser that already holds a preview session takes a Logout in the preview first (BR-002, A3). Showing the login whenever a link carries a code other than the signed-in respondent's would be a change to Survey.
