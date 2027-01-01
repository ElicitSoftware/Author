# ElicitSurvey Author video tutorials: narration scripts

Seventeen screencasts with voice-over, one playlist, from signing in to an exported survey.
Draft of 2026-12-26, written from the author's manual (`docs/manual/elicit-author-manual.tex`).

## How to use these scripts

- **Left column: what the screen does. Right column: what is said.** A line is spoken while
  its action happens, or just after.
- **Lengths** are targets: every video is under five minutes and most are under two. The
  narration runs at 90 to 110 words a minute, slow enough to leave room for the clicks; each
  script gives its word count.
- **The voice** is `female-nova`: Kokoro's `af_nova` at 0.95 of its own pace
  (`tools/narrate.py`). The right column is the text it speaks, so write there what should be
  heard and nothing else.
- **The pictures are recorded from a running Author**, not drawn: `tools/videos.mjs` holds each
  video's pointer moves, clicks and keys, line by line, and waits for the voice. Change a row
  here and change its step there. See `README.md` for how a video is made.
- **One survey runs through the series**: Family Health History, the survey the manual's
  figures walk. Videos 2 to 8 build it on camera, so **each video starts where the one before
  it ended**; the others start from the finished survey.
- **Words to keep** (the manual's): say "export", never "publish". The credential a respondent
  types is the "access code"; a "token" is only the placeholder in a question's text. Say
  "step", "section", "question", "rule", "list of options", "analysis tag", "report mark".
- **Said aloud:** `tools/narrate.py` respells what is written for the eye (`RESPELL`: ".esurvey"
  is said "dot e survey") and corrects what the voice misreads (`SAID`). Add a word there when the
  voice gets one wrong.

## The survey, when a video starts "built"

| Step | Section | Question | Type | Text |
|---|---|---|---|---|
| About you | You | First name | text | What is your first name? |
| | | Has children | radio, list Yes / No | Do you have any children? |
| | | Child count | integer, 0 to 20 | How many children do you have? |
| | | Sex at birth | radio, list Sex at birth | What was {<NAME>'s\|your} sex at birth? |
| Each child | Child | Child name | text | What is this child's first name? |
| | | Sex at birth | the same question, a second time | |

Sex at birth is one question in two sections. Rules: Has children EQUAL Yes shows Child count;
Child count GREATER THAN 0 repeats the section Child; Child name FIELD_EXIST writes the token
NAME into Sex at birth where it stands in Child, so the section You reads "your" and Child
reads the child's name.

---

## 1. What a survey is made of

**Length:** 0:49. **Start:** signed in, the page How surveys work.

| On screen | Narration |
|---|---|
| The page How surveys work. Pointer on its title. | A survey in ElicitSurvey is a path a respondent walks. What they answer decides what they see next. The page How surveys work shows the pieces. |
| Scroll to Containers nest. Pointer on Step, Section, Question. | Everything sits inside something else. A survey holds steps: the pages in the respondent's progress bar. A step holds sections. And a section holds questions. |
| Scroll to Rules are the arrows. Pointer on the rule sentence. | Rules connect them. A rule reads the answer to one question, compares it with a value, and acts on something later in the survey. |
| Pointer on Show, Repeat, Text. | There are three actions. Show makes its target appear. Repeat asks it again, once for each child, say. Text writes an answer into later wording. |
| Scroll to Identity and exporting. | When the survey is ready, you export it as a file, and a site installs that file. |
| Scroll back to the top. | In this series we build a small family health survey, from the first click to the export. Let's start. |

---

## 2. Create a survey

**Length:** 1:01. **Start:** a new Author with no survey, the browser
at Author's address and not signed in.

| On screen | Narration |
|---|---|
| The identity provider's sign-in page. Type `author` and the password. Click Sign In. | Author signs you in through the same identity provider as the rest of ElicitSurvey. Author itself never asks for a password. |
| The Surveys list, empty. Pointer on the grid, then on New survey. Click it. | You land on the Surveys list. It holds the surveys you are an author of. Ours is empty, so choose New survey. |
| Type `FamilyHistory` in Name. | A survey needs two things. A name: the machine name, with no spaces. |
| Type `Family Health History` in Title. | And a title, which is what a respondent sees. |
| Type `A short family health history questionnaire.` in Description. | The description is a note for your colleagues. Respondents never see it. |
| Pointer on Address path. | The address path is the last part of the survey's web address. Leave it empty, and it's made from the name. |
| Click Save. The survey is in the list. Click Open on its row. | Save, and the survey is in the list. Open it. |
| Pointer along the buttons, from Design… to Export…. | This is the survey's overview. Along the top are its pages: design, analysis, reports, post-survey actions, translations, and export. |
| Pointer on the Validation panel: "This survey has no steps yet." | And below, the validation panel. It tells you what still stands between you and an export. Right now: the survey has no steps. That's next. |

---

## 3. Steps and sections

**Length:** 1:01. **Start:** the state at the end of video 2, the
survey's overview.

| On screen | Narration |
|---|---|
| Click Design…. The designer opens. | A survey is built on the designer board. Choose Design. |
| Pointer on the drawer, then the board, then the preview panel. | On the left is your toolbox. In the middle, the board: that's the survey. On the right, a preview of what the respondent will see. |
| Click Add step. Type `About you` in Name. | Work from the top down. A step is a page in the respondent's progress bar. Choose Add step, and name it. |
| Pointer on Dimension name. Click Save. The step is a lane on the board. | The dimension name is what the analysis data calls this step. Leave it empty and it takes the name. Save. |
| Click the step's ⋮ menu. Click Add section. Type `You`. Click Save. | A step with no sections shows the respondent nothing. Open the step's menu, choose Add section, and give it a name. The name is the heading the respondent reads. |
| Add step `Each child`. From its menu, add section `Child`. | A second step, Each child, with a section called Child. |
| Click the arrow of the lane About you: it closes. Click it again: it opens. | The arrow beside a step closes it, and opens it again. |
| Click the ⋮ menu of the section You. Hold. Press Escape. | Every element carries this menu, with everything a drag can do. Next: we'll examine questions. |

---

## 4. Add questions

**Length:** 1:17. **Start:** the state at the end of video 3, the
designer board.

| On screen | Narration |
|---|---|
| Click the ⋮ menu of the section You. Click Add question. | A question is one input the respondent answers. Open a section's menu and choose Add question. |
| The New question editor. Pointer on Type, which reads TEXT. | The editor opens on a text question. The type decides what kind of field the respondent gets. |
| Type `First name` in Short text. | Short text is the label on the board. Keep it short. |
| Type `What is your first name?` in Question text. | Question text is what the respondent reads. |
| Pointer on Tooltip. | Tooltip is a short hint shown with the question, for when the wording needs a word of help. |
| Pointer on Required, then on Validation message. Click Save. | Tick Required if an answer is compulsory. Validation message is what the respondent is told when it's missing. This one isn't required. Save. |
| Pointer on the new row, then on the preview panel. | The question is a row in its section. And the preview shows the page as the respondent will see it. |
| Add question to You. Choose INTEGER under Type. Type `Child count` and `How many children do you have?`. | A second question, this time a number. Choose the type integer, then the short text and the question. |
| Type `0` in Minimum and `20` in Maximum. Click Save. | An integer can have a minimum and a maximum. Zero to twenty will do. |
| Add question to the section Child: `Child name`, `What is this child's first name?`. Click Save. | And one question in the Child section: this child's first name. |
| Pointer on the rows. | Three questions in two sections. Next: how to add questions with choices. |

---

## 5. Lists and choice questions

**Length:** 1:23. **Start:** the state at the end of video 4, the
designer board.

| On screen | Narration |
|---|---|
| Click Lists in the drawer. The panel opens, empty. | Radio buttons, a combo box, checkboxes: a choice question needs a list of options. Lists live in the drawer, under Lists. |
| Click New list…. Type `Yes / No` in Name. | Choose New list, and name it. A list belongs to the survey, not to one question, so several questions can share it. |
| Click Add option, type `Yes`. Click Add option, type `No`. Click Save. | Add the options in the order respondents see them. Yes, and No. Save. |
| Add question to You. Choose RADIO under Type. Type `Has children` and `Do you have any children?`. | Now the question. Add one to the section You, choose the type radio, and type its texts. |
| Choose Yes / No under List of options. The editor's preview shows the two buttons. Click Save. | A choice type asks for its list of options. Choose Yes No, and the preview shows the buttons. Save. |
| Pointer on the row Has children, last in its section. Drag it by its icon to the bar above Child count. Drop it. | New questions go to the end of their section, but this one belongs before the count. Drag it by its icon. The bars show where it can go. Drop it above the count. |
| Add question to You. Choose RADIO. Type `Sex at birth` and `What was your sex at birth?`. | One more, in the same section: sex at birth. |
| Click New list… beside List of options. Type `Sex at birth`, add `Female` and `Male`, click Save. Click Save in the editor. | You can make the list without leaving the editor. New list, a name, the options, Save. The question takes the new list by itself. |
| Pointer on the row Sex at birth, then on the preview panel. | Five questions, and the preview shows each page taking shape. Next: we will apply rules. |

---

## 6. Show a question only when it applies

**Length:** 0:48. **Start:** the state at the end of video 5, the
designer board.

| On screen | Narration |
|---|---|
| Pointer on the row Child count. | The count of children only makes sense for someone who has children. Anything conditional is a rule. |
| Click the ⋮ menu of Has children. Click Add rule…. | A rule starts from the question whose answer is read. Open the menu of Has children and choose Add rule. |
| The New rule editor. Pointer on the sentence at its top, then on Operator. | The editor is one sentence: a question, an operator, a value, then an action and a target. The line at the top writes it out as you go. |
| Choose EQUAL under Operator. Type `Yes` in Value. | The operator is Equal, and the value is Yes. |
| Choose SHOW under Action. Click Question under Target. Choose Child count under Target element. | The action is Show, and the target is the question Child count. |
| Click Save. An arrow joins the two rows. Pointer on Child count. | Save. The rule is drawn on the board as an arrow, from the question that's read to the question it shows. |
| Pointer on Has children. | Child count now stays hidden until the answer is Yes. There's no Hide rule: hiding is simply not showing. Next: repeating a section. |

---

## 7. Repeat a section

**Length:** 0:55. **Start:** the state at the end of video 6, the
designer board.

| On screen | Narration |
|---|---|
| Pointer on the row Child count, then on the section Child. | Each child should get a section of their own. One section, asked as many times as the count says: that's a Repeat rule. |
| Click the ⋮ menu of Child count. Click Add rule…. | Start from the count question, and choose Add rule. |
| Choose GREATER THAN under Operator. Type `0` in Value. | The operator is Greater than, and the value is zero. |
| Choose REPEAT under Action. Click Section under Target. Choose Each child › Child. | The action is Repeat. The target is a section this time: Child. |
| Click Save. A green arrow runs from Child count to the section Child. | Save. A green arrow runs from the count to the section it repeats. |
| Pointer on the Rules boxes: Show, Repeat, Replace. Untick Show, then tick it again. | Each kind of rule has its own color. Show is black, Repeat is green, Replace is blue. Untick a kind to hide its arrows, and tick it to bring them back. |
| Pointer on the step Each child. | This rule does a second job. Only the first step is built when a respondent signs in. Everything in a later step needs a Show or Repeat rule that builds it, and now this step has one. |
| Click Overview. Pointer on Validation: "Ready to export. No problems found." | Back on the overview, the validation panel agrees: ready to export. Next: using an answer in later text. |

---

## 8. Reuse a question, with an answer in its text

**Length:** 1:34. **Start:** the state at the end of video 7, the
designer board.

| On screen | Narration |
|---|---|
| Pointer on the row Sex at birth in the section You, then on the section Child. | We ask sex at birth in the You section. Each child needs the same question. Don't write it twice: add the one you have. |
| Click Questions in the drawer. Pointer on the row Sex at birth, then on its badge: in 1 section. | The Questions panel lists every question once, and says how many sections it's in. |
| Drag the icon of that row onto the board, to the bar at the end of the section Child. Drop it. Pointer on its new row Sex at birth in the section Child, then on the badge, in 2 sections. | Drag it by its icon onto the board, and drop it in the Child section. It's the same question in a second place, so a change to it reaches both. |
| Click the ⋮ menu of Child name. Click Add rule…. Choose FIELD_EXIST under Operator. | For a child, the question should say the child's name. Add a rule on Child name. The operator is field exist: it holds as soon as the question has been presented. |
| Choose TEXT under Action. Type `NAME` in Token and press Enter. | The action is Text. A Text rule needs a token: a short word in capitals. I'll call it name. |
| Click Question under Target. Choose Each child › Child › Sex at birth. Click Save. A blue arrow labeled Replace. | The target is Sex at birth where it stands in the Child section. A rule aims at one place, not at the question everywhere. Save. On the board, a Text rule is a blue arrow labeled Replace. |
| Click the ⋮ menu of Sex at birth in the section You. Click Edit…. Replace the Question text with `What was {<NAME>'s\|your} sex at birth?`. | Now the question's text, written once. Put the token in braces and angle brackets. After the bar comes the default, for wherever no rule fills the token. |
| Click Save. | Save the question. |
| Click the row Sex at birth in the section You. Pointer on the preview, headed You: "What was your sex at birth?" | In the You section no rule fills the token, so the preview shows the default: your. |
| Click the ⋮ menu of Child name. Click Edit…. Type `Ana` in Sample answer. Click Save. | To see the Child section with a name, give the question the rule reads a sample answer. Edit Child name, and under Sample answer, type Ana. Save. |
| Click the row Sex at birth in the section Child. Pointer on the preview, headed Child: "What was Ana's sex at birth?" | Now the Child section reads: What was Ana's sex at birth? One question, two places, two wordings. A sample answer is for previews only: respondents never see it. Next, we check that as a respondent. |

---

## 9. Preview as a respondent

**Length:** 0:58. **Start:** the survey built, its overview.

| On screen | Narration |
|---|---|
| Pointer on Preview in Survey. | Author runs a Survey of its own, the preview Survey. It shows the survey as it stands now, before any export. |
| Click Preview in Survey. A new tab: the login, the access code filled in. Click Login. | Preview in Survey opens a new tab at the survey's login, with the access code of a new preview respondent filled in. Choose Login. |
| The first page. Type `Maria` under What is your first name?. | Here's the first page, as a respondent sees it. |
| Pointer on Yes. Click it. How many children do you have? appears. | There's no question about a count yet. Answer Yes, and the Show rule brings it in. |
| Type `2`. Pointer on "What was your sex at birth?". Click Female. Click Next. | Two children. Here the question about sex at birth says: your. Answer it, and choose Next. |
| The page of the first child. Type `Ana`. The next question reads "What was Ana's sex at birth?". | The second step: the Child section. Type a name, and the Text rule writes it into the same question, asked again. |
| Click Female. Click Next. The same section, empty, for the second child. | Answer, choose Next, and the Repeat rule asks the same section again, for the second child. |
| Pointer on Logout. | Answers given here stay in Author's database and never reach a site. Choose Logout to start over. Next: we will tag for analysis. |

---

## 10. Tag for analysis

**Length:** 1:06. **Start:** the survey built, its overview.

| On screen | Narration |
|---|---|
| Click Analysis…. | An analysis tag names a column in the data a site collects for analysis. Tag a question, and its answers fill that column. Choose Analysis. |
| Pointer on Tags, Assignments, Dimensional impact. | The page lists the tags, where they are assigned, and at the foot, the tables and columns they will produce. There are none yet. |
| Click New tag…. Type `children` in Tag. | Choose New tag. The tag's name becomes the column: children. |
| Type `family` in Dimension and press Enter. Click Save. | Tags that share a dimension share one table of values. Type a new name to create a dimension: family. Save. |
| Click Assign tag…. Choose Has children under Element and children under Tag. | Now attach it. Choose Assign tag, pick the question Has children, and the tag. |
| Click Use the respondent's answer. Pointer on Fixed value. Click Save. | A question records the respondent's answer. A section can instead classify everyone who reaches it, by a fixed value. Save. |
| Pointer on Dimensional impact: dim_family and its column. | Dimensional impact now shows the table and the column the site will build, so you see a change's effect before you export it. |
| Pointer on the assignment. | One caution. Changing or removing an assigned tag relabels answers that sites have already recorded. Treat it as a decision about past data. Next: reports. |

---

## 11. Reports and report marks

**Length:** 1:02. **Start:** the state at the end of video 10, the survey's overview.

| On screen | Narration |
|---|---|
| Click Reports…. | When they finish, respondents can be shown reports. Choose Reports. |
| Pointer on the row Summary of your answers, then on Add report service…. | Every new survey starts with the built-in respondent report, which echoes back the answers you choose. A report service that a site runs for this survey is added here, with a name and an address. |
| Click Mark element…. Choose First name under Element. | What a report shows is decided by report marks. Choose Mark element, and pick the question First name. |
| Pointer on Respondent report. | The report is the respondent report. |
| Type `Your name` in Label. Click Save. | The label is optional. It replaces the question's own text on the report. Save. |
| Mark element…, Child count, Save. | And a second mark: the count of children. |
| Pointer on the marks. Click the Administrator tab, then Respondent. | The Respondent tab lists the marks in order. Drag a row to reorder it, or unmark it. The Administrator tab does the same for the report an administrator monitors. |
| Pointer on a mark. | Remember that a respondent reaches the report again with their access code. A marked answer is exactly as private as that code. Next: review post-survey actions. |

---

## 12. Post-survey actions

**Length:** 0:53. **Start:** the state at the end of video 11, the survey's overview.

| On screen | Narration |
|---|---|
| Click Post-survey actions…. | A post-survey action is something the site does at the moment a respondent finishes: filing results in a records system, or telling a coordinator. Choose Post-survey actions. |
| Click Add action…. | A new survey has none. Choose Add action. |
| Type `File in records` in Name and `Files the family history in the records system.` in Description. | Give it a name and a description. These are notes for authors and for whoever runs the site. |
| Pointer on Method, which reads POST. | The method is post, unless the service you call expects another. |
| Type `{service:records}/history/file` in Address. | The address is what the site's Survey calls, with the respondent's id. Prefer a site service: a name in braces, which each site maps to wherever it runs that service. |
| Pointer on Send the subject's External ID. | If the other system knows people by an External ID, such as a record number, tick this box and the site sends that too. |
| Click Save. Pointer on the new row. | Save. Survey calls the actions in the order listed, and tries a failed one again later. Respondents never see them. Next: setting up translations. |

---

## 13. Translate a survey

**Length:** 0:55. **Start:** the state at the end of video 12, the survey's overview.

| On screen | Narration |
|---|---|
| Click Translations…. | A survey is written in one language, its content language. It can be published in others. Choose Translations. |
| Choose es-419, Spanish (Latin America), under Language. | Choose a language. Choosing one the survey doesn't publish yet adds it, and says how many texts are left to translate. |
| Pointer on Where, Original, Translation, Status. | The grid lists every text a respondent reads: where it is, the original, the translation, and its status. Every row is missing. |
| Click the first Translation cell. Type `Historial de salud familiar`. Press Tab. The row reads Translated. | Type a translation in place. It's saved with the wording it was translated from. |
| Tick Only what needs work. | Tick Only what needs work, to see what is left. |
| Pointer on Request translation, then on Import a returned file. | For a whole survey, choose Request translation. It writes a file with every text and its context, for a translator or an AI agent. Import a returned file reads it back, and checks every item. |
| Pointer on Status. | If you edit an original later, its translation is marked out of date, and respondents see the original until it's translated again. Next: how to export a Survey. |

---

## 14. Check and export

**Length:** 0:47. **Start:** the state at the end of video 13, the survey's overview.

| On screen | Narration |
|---|---|
| Pointer on Validation: one warning, the Spanish texts not translated yet. | When the survey is ready, go back to the overview and read the validation panel. Errors must be fixed before an export. Warnings may stay. |
| Click Export…. | Ours is ready. Choose Export. |
| Type `First release.` in Release note. | The release note is required. It's recorded on the survey and inside the file, and it's what a colleague sees in the Surveys list. |
| Click Export. The dialog names the revision and offers the file. Click the Download link. | Export. Author writes a dot e survey file and records the revision. Download it. |
| Hold on the dialog. Click Close. | Hand that file to the Admin app, under Apply Survey Definition. The first time, it installs the survey at a site. Every time after, it updates the survey in place, matching each element by its key. |
| Click Surveys. Pointer on the release note in the list. | That's a survey, from the first click to the file. The last videos cover importing, deleting, and access. |

---

## 15. Import a definition, and draft with AI

**Length:** 0:56. **Start:** the state at the end of video 14, the Surveys list. **Before
recording:** the umbrella's `samples/census-household-survey.template.esurvey` on disk.

| On screen | Narration |
|---|---|
| Click Import definition. | Import definition reads a dot e survey file into Author. That's how you pick up a survey a colleague exported. |
| Click Upload File… and pick the census sample. The page reports what it imported. | Choose Upload File, and pick the file. Here it's the census household sample that comes with ElicitSurvey. Author reports what it read. |
| Click Open in editor. Pointer on Validation. | Open in editor, and it's an ordinary working copy, with its own validation panel. |
| Click Surveys. Click Draft with AI. | There's a third way to start a survey: Draft with AI, on the Surveys list. |
| Pointer down the four steps. | Author does none of the drafting, and sends nothing anywhere. It gives you the specification: one document that teaches an AI agent the survey model and the file format. |
| Click Copy prompt to clipboard. Pointer on Download the specification. | Copy the prompt, or download the specification. Describe the survey you want, save the file the agent writes, and import it. |
| Pointer on What comes back. | A draft is not a finished survey. Expect to correct things: read the validation panel, fix what it reports, and export it yourself. Next: deleting a survey. |

---

## 16. Delete a survey

**Length:** 0:46. **Start:** the state at the end of video 15, the Surveys list with the
imported Census Household Survey.

| On screen | Narration |
|---|---|
| Pointer on Census Household Survey. Click Delete on its row. | A survey you no longer need is deleted from the Surveys list. Choose Delete on its row. |
| Pointer on the first paragraph of the confirmation. | This is not like removing a question, which only retires it. Deleting removes the survey and everything in it, and nothing in Author can bring it back. |
| Click Download backup. | So first, take the backup. Download backup saves the whole survey exactly as it stands. |
| Pointer on "This survey has never been exported". | Second, read what it says about sites. This survey was never exported, so no site has it. A site that applied an export keeps its own copy, and a delete doesn't touch it. |
| Type `Census Household Survey` in the confirmation field. Delete survey is enabled. | Third, type the survey's name. Delete survey stays disabled until it matches exactly. |
| Click Delete survey. The list holds one survey again. | Delete. The only way back is to import the backup, which restores every key. Next: who can open a survey. |

---

## 17. Manage access

**Length:** 0:57. **Start:** the state at the end of video 16, signed in as `admin`, an
author administrator, on the Surveys list.

| On screen | Narration |
|---|---|
| The Surveys list, empty. Click Access in the navigation, then Users. | This video is for an author administrator. That role opens no survey: this list is empty. What it opens is Access, with two pages: Users and Survey access. |
| The Users page. Pointer on the row author. | Users lists everyone Author knows. Nobody has to be added by hand: a person who signs in with an Author role is added the first time. |
| Click the row author. The Edit user page. | Choose a user to open their page: their name and email, whether they are active, and the surveys they are an author of. |
| Pointer on "Roles are assigned in the identity provider". | Here, roles come from the identity provider, so the page offers none to choose. A site can keep them in Author instead. |
| Click Survey access. | Survey access lists every survey, whoever its authors are. |
| Click the row FamilyHistory. The dialog Authors of FamilyHistory. Click Cancel. | Choose a survey to change its authors. Pick among the users Author knows. |
| Hold on Survey access. | To someone who is not one of its authors, a survey doesn't exist. And being an author gives no role: the person still needs the author role to open it. That's the series. All of these topics are covered in greater detail in the manual. Thanks for watching. |
