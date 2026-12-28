/*
 * The videos of docs/videos/tutorial_scripts.md, one function each: what the pointer and the keys
 * do while each line of the narration is spoken. A video's number is its section in that file.
 */
import path from 'node:path';

export const BASE = process.env.AUTHOR_URL || 'http://localhost:8084';
/** The definition video 15 imports and video 16 deletes: a sample of the umbrella's. */
export const IMPORTED = process.env.VIDEO_IMPORT
  || path.resolve(import.meta.dirname, '../../../../samples/census-household-survey.template.elicit');
export const IMPORTED_NAME = process.env.VIDEO_IMPORT_NAME || 'Census Household Survey';
export const SURVEY = 'FamilyHistory';
export const TITLE = 'Family Health History';

// ---- Finding things on Author's screens ---------------------------------------------------------------

const FIELDS = ['vaadin-text-field', 'vaadin-text-area', 'vaadin-integer-field', 'vaadin-number-field',
  'vaadin-combo-box', 'vaadin-select', 'vaadin-multi-select-combo-box'];

export function ui(t) {
  const page = () => t.page;
  const body = () => page().locator('body');
  const u = {
    dialog: (title) => page().locator(`vaadin-dialog[opened][aria-label^="${title}"]`).last(),
    host: (label, scope = body()) =>
      scope.locator(FIELDS.map((tag) => `${tag}:has(> label:text-is("${label}"))`).join(',')).first(),
    field: (label, scope = body()) => u.host(label, scope).locator('input, textarea').first(),
    button: (text, scope = body()) => scope.locator('vaadin-button:visible').filter({ hasText: text }).first(),
    checkbox: (label, scope = body()) => scope.locator(`vaadin-checkbox:has(label:text-is("${label}"))`).first(),
    nav: (text) => page().locator(`vaadin-side-nav-item:visible:text-is("${text}")`).first(),
    /** An entry of the navigation that holds others, such as Access. */
    group: (text) => page().locator('vaadin-side-nav-item:visible')
      .filter({ hasText: new RegExp(`^\\s*${text}`) }).first(),
    cell: (text) => page().locator('vaadin-grid-cell-content:visible').filter({ hasText: text }).first(),
    note: (text) => page().locator('vaadin-notification-card').filter({ hasText: text }).first(),
    lane: (step) => page().locator(`[data-node-id^="step-"]:has(h3.designer-lane-name:text-is("${step}"))`).first(),
    card: (section) =>
      page().locator(`[data-node-id^="ss-"]:has(span.designer-card-name:text-is("${section}"))`).first(),
    row: (question) =>
      page().locator(`[data-node-id^="sq-"]:has(span.designer-row-label:text-is("${question}"))`).first(),
    dots: (node) => node.locator('vaadin-menu-bar.designer-node-menu vaadin-menu-bar-button').first(),
    item: (text) => page().locator('vaadin-menu-bar-item, vaadin-context-menu-item')
      .filter({ hasText: text }).first(),
    option: (text) => page().locator('vaadin-combo-box-item:visible, vaadin-multi-select-combo-box-item:visible, vaadin-select-item:visible')
      .filter({ hasText: text }).first(),

    /** Opens a board element's menu and chooses an item of it. */
    async menu(node, text, ms = 700) {
      await t.clickOn(u.dots(node), ms);
      await t.clickOn(u.item(text), 500);
    },
    /** Opens a chooser and picks one of its values. */
    async pick(label, text, scope = body(), ms = 600) {
      await t.clickOn(u.field(label, scope), ms);
      if (!(await u.option(text).count())) {
        const offered = await page().locator('vaadin-combo-box-item:visible, vaadin-select-item:visible').allInnerTexts();
        throw new Error(`${label} does not offer ${text}, only: ${offered.join(' / ')}`);
      }
      await t.clickOn(u.option(text), 500);
    },
    /** Clicks a field and types into it. */
    async write(label, text, scope = body(), ms = 600) {
      await t.clickOn(u.field(label, scope), ms);
      await page().keyboard.press('ControlOrMeta+a');
      await t.type(text);
    },
    async gone(locator) {
      await locator.waitFor({ state: 'detached', timeout: 15000 }).catch(() => {});
    },
    /** Notifications stand over the page for a few seconds; a take that follows waits them out. */
    async quiet() {
      await page().locator('vaadin-notification-card').first().waitFor({ state: 'detached', timeout: 12000 }).catch(() => {});
    },
  };
  return u;
}

/** Signs in at the identity provider, off camera. */
export async function signIn(t, user = 'author', password = 'author') {
  await t.page.goto(BASE, { waitUntil: 'networkidle' });
  if (t.page.url().includes('/protocol/openid-connect/')) {
    await t.page.fill('#username', user);
    await t.page.fill('#password', password);
    await t.page.click('#kc-login');
    await t.page.waitForLoadState('networkidle');
  }
  await t.idle();
  await t.page.waitForTimeout(1200);
}

/** Opens the series' survey from the Surveys list, off camera, and returns its address. */
export async function openSurvey(t) {
  const u = ui(t);
  await t.goto(BASE);
  const open = t.page.locator('vaadin-grid-cell-content:visible vaadin-button').filter({ hasText: 'Open' }).first();
  for (let tries = 0; ; tries++) {
    await open.click();
    // A click that lands while the grid is still being filled is lost.
    if (await t.page.waitForURL(/\/survey\/\d+$/, { timeout: 6000 }).then(() => true, () => false)) break;
    if (tries > 3) throw new Error('the survey did not open from the Surveys list');
  }
  await t.idle();
  await t.page.waitForTimeout(800);
  return t.page.url();
}

export const VIDEOS = {};

// ---- 2. Create a survey -------------------------------------------------------------------------------

VIDEOS[2] = async (t) => {
  const u = ui(t);
  await t.page.goto(BASE, { waitUntil: 'networkidle' });
  await t.begin(2);
  await t.hold(0.6);
  await t.say(1);
  await t.clickOn(t.page.locator('#username'), 800);
  await t.type('author');
  await t.clickOn(t.page.locator('#password'), 500);
  await t.type('author');
  await t.rest(0.2);
  await t.clickOn(t.page.locator('#kc-login'), 600);
  await t.page.waitForURL(`${BASE}/**`);
  await t.settle(0.8);

  await t.say(2);
  await t.glide(u.cell('Name'), 900);
  await t.until(3.5);
  await t.glide(u.button('New survey'), 900);
  await t.rest(0.3);
  await t.click();

  const dialog = u.dialog('New survey');
  await t.say(3);
  await u.write('Name', SURVEY, dialog);
  await t.rest(0.3);

  await t.say(4);
  await u.write('Title', TITLE, dialog);
  await t.rest(0.3);

  await t.say(5);
  await u.write('Description', 'A short family health history questionnaire.', dialog);
  await t.rest(0.3);

  await t.say(6);
  await t.glide(u.field('Address path', dialog), 800);
  await t.rest(0.3);

  await t.say(7);
  await t.clickOn(u.button('Save', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.6);
  await t.until(2.6);
  await t.clickOn(u.button('Open'), 900);
  await t.page.waitForURL(/\/survey\/\d+$/);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(8);
  await t.glide(u.button('Edit details'), 900);
  await t.glide(u.button('Export'), 2400);
  await t.rest(0.3);

  await t.say(9);
  await t.glide(t.page.locator('h3:has-text("Validation")'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 3. Steps and sections ----------------------------------------------------------------------------

VIDEOS[3] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(3);
  await t.hold(0.5);
  await t.say(1);
  await t.until(1.2);
  await t.clickOn(u.button('Design'), 900);
  await t.page.waitForURL(/\/design/);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(2);
  await t.look('designer');
  await t.glide({ x: 120, y: 300 }, 900);
  await t.until(2.8);
  await t.glide({ x: 700, y: 400 }, 900);
  await t.rest(0.3);

  await t.say(3);
  await t.until(2.5);
  await t.clickOn(u.button('Add step'), 800);
  let dialog = u.dialog('New step');
  await u.write('Name', 'About you', dialog);
  await t.rest(0.3);

  await t.say(4);
  await t.glide(u.field('Dimension name', dialog), 800);
  await t.look('step');
  await t.rest(0.2);
  await t.clickOn(u.button('Save', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(5);
  await t.clickOn(u.dots(u.lane('About you')), 900);
  await t.look('stepmenu');
  await t.until(3.4);
  await t.clickOn(u.item('Add section'), 600);
  dialog = u.dialog('New section');
  await u.write('Name', 'You', dialog);
  await t.look('section');
  await t.rest(0.2);
  await t.clickOn(u.button('Save', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(6);
  await t.clickOn(u.button('Add step'), 800);
  dialog = u.dialog('New step');
  await u.write('Name', 'Each child', dialog);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.4);
  await u.menu(u.lane('Each child'), 'Add section');
  dialog = u.dialog('New section');
  await u.write('Name', 'Child', dialog);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);
  await t.rest(0.3);
  await t.look('two');

  await t.say(7);
  const toggle = u.lane('About you').locator('.designer-lane-header .designer-card-toggle').first();
  await t.clickOn(toggle, 900);
  await t.until(2.4);
  await t.clickOn(toggle, 300);
  await t.page.locator('[data-node-id^="step-"].open:has(h3.designer-lane-name:text-is("About you"))').waitFor({ timeout: 8000 });
  await t.rest(0.3);

  await t.say(8);
  await t.clickOn(u.dots(u.card('You')), 800);
  await t.look('cardmenu');
  await t.rest(0.5);
  await t.press('Escape');
  await t.end();
};

/** Opens the series' survey on the designer board, off camera. */
export async function openBoard(t) {
  const address = await openSurvey(t);
  await t.goto(`${address}/design`);
  await t.page.locator('[data-node-id^="step-"]').first().waitFor();
  // The board remembers what was closed; every take starts with all of it open.
  for (const kind of ['step-', 'ss-']) {
    for (let i = 0; i < 12; i++) {
      const closed = t.page.locator(`[data-node-id^="${kind}"]:not(.open):not(.retired)`).first();
      if (!(await closed.count())) break;
      await closed.locator('.designer-card-toggle').first().click();
      await t.idle();
      await t.page.waitForTimeout(500);
    }
  }
  await t.page.waitForTimeout(800);
}

// ---- 4. Add questions ---------------------------------------------------------------------------------

VIDEOS[4] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openBoard(t);
  await t.begin(4);
  await t.hold(0.5);
  await t.say(1);
  await t.until(2.0);
  await u.menu(u.card('You'), 'Add question');
  let dialog = u.dialog('New question');
  await t.rest(0.3);

  await t.say(2);
  await t.look('editor');
  await t.glide(u.host('Type', dialog), 800);
  await t.rest(0.3);

  await t.say(3);
  await u.write('Short text', 'First name', dialog);
  await t.rest(0.3);

  await t.say(4);
  await u.write('Question text', 'What is your first name?', dialog);
  await t.rest(0.3);

  await t.say(5);
  await t.look('filled');
  await t.glide(u.host('Tooltip', dialog), 800);
  await t.rest(0.3);

  await t.say(6);
  await t.glide(u.checkbox('Required', dialog), 800);
  await t.until(2.6);
  await t.glide(u.host('Validation message', dialog), 800);
  await t.until(8.2);
  await t.clickOn(u.button('Save', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(7);
  await t.glide(u.row('First name'), 800);
  await t.look('row');
  await t.until(3.0);
  await t.glide({ x: 1200, y: 330 }, 900);
  await t.rest(0.3);

  await t.say(8);
  await u.menu(u.card('You'), 'Add question');
  dialog = u.dialog('New question');
  await u.pick('Type', 'INTEGER', dialog);
  await t.look('integer');
  await u.write('Short text', 'Child count', dialog);
  await u.write('Question text', 'How many children do you have?', dialog);
  await t.rest(0.2);

  await t.say(9);
  await u.write('Minimum', '0', dialog);
  await u.write('Maximum', '20', dialog);
  await t.look('minmax');
  await t.rest(0.2);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(10);
  await u.menu(u.card('Child'), 'Add question');
  dialog = u.dialog('New question');
  await u.write('Short text', 'Child name', dialog);
  await u.write('Question text', "What is this child's first name?", dialog);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);
  await t.rest(0.3);

  await t.say(11);
  await t.look('three');
  await t.glide(u.row('Child count'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 5. Lists and choice questions --------------------------------------------------------------------

/** Adds the options of a list, in the list's dialog. */
async function options(t, u, dialog, texts) {
  for (const [i, text] of texts.entries()) {
    await t.clickOn(u.button('Add option', dialog), 600);
    await t.clickOn(dialog.locator('.designer-option-row').nth(i).locator('vaadin-text-field input').first(), 500);
    await t.type(text);
  }
}

VIDEOS[5] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openBoard(t);
  await t.begin(5);
  await t.hold(0.5);
  await t.say(1);
  await t.until(3.5);
  await t.clickOn(t.page.locator('vaadin-details.designer-toolbox-panel').filter({ hasText: 'Lists' })
    .locator('vaadin-details-summary').first(), 900);
  await t.look('lists');
  await t.rest(0.3);

  await t.say(2);
  await t.clickOn(u.button('New list'), 700);
  let list = u.dialog('New list of options');
  await u.write('Name', 'Yes / No', list);
  await t.rest(0.3);

  await t.say(3);
  await options(t, u, list, ['Yes', 'No']);
  await t.look('list');
  await t.rest(0.3);
  await t.clickOn(u.button('Save', list), 700);
  await u.gone(list);
  await t.settle(0.5);

  await t.say(4);
  await u.menu(u.card('You'), 'Add question');
  let dialog = u.dialog('New question');
  await u.pick('Type', 'RADIO', dialog);
  await u.write('Short text', 'Has children', dialog);
  await u.write('Question text', 'Do you have any children?', dialog);
  await t.rest(0.3);

  await t.say(5);
  await t.look('radio');
  await u.pick('List of options', 'Yes / No', dialog);
  await t.look('picked');
  await t.rest(0.3);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(6);
  await t.glide(u.row('Has children'), 800);
  await t.until(3.2);
  // The bar above a row is the insertion zone that stands before it in the card.
  await t.drag(u.row('Has children').locator('.elicit-glyph').first(),
    u.row('Child count').locator('xpath=preceding-sibling::*[contains(@class,"designer-drop-zone")][1]'),
    { held: () => t.look('dragging') });
  await t.settle(0.6);
  await t.look('moved');
  await t.rest(0.4);

  await t.say(7);
  await u.menu(u.card('You'), 'Add question');
  dialog = u.dialog('New question');
  await u.pick('Type', 'RADIO', dialog);
  await u.write('Short text', 'Sex at birth', dialog);
  await u.write('Question text', 'What was your sex at birth?', dialog);
  await t.rest(0.2);

  await t.say(8);
  await t.clickOn(u.button('New list', dialog), 700);
  list = u.dialog('New list of options');
  await u.write('Name', 'Sex at birth', list);
  await options(t, u, list, ['Female', 'Male']);
  await t.clickOn(u.button('Save', list), 700);
  await u.gone(list);
  await t.settle(0.8);
  await t.look('inline');
  await t.rest(0.3);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(9);
  await t.glide(u.row('Sex at birth'), 800);
  await t.until(2.5);
  await t.glide({ x: 1200, y: 330 }, 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 6. Show a question only when it applies ----------------------------------------------------------

/** Chooses the kind of target in the rule editor. */
const targetKind = (dialog, kind) =>
  dialog.locator('vaadin-radio-group:has(label:text-is("Target")) vaadin-radio-button').filter({ hasText: kind }).first();

VIDEOS[6] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openBoard(t);
  await t.begin(6);
  await t.hold(0.5);
  await t.say(1);
  await t.glide(u.row('Child count'), 900);
  await t.rest(0.3);

  await t.say(2);
  await t.clickOn(u.dots(u.row('Has children')), 900);
  await t.look('menu');
  await t.until(3.0);
  await t.clickOn(u.item('Add rule'), 600);
  const dialog = u.dialog('New rule');
  await t.rest(0.3);

  await t.say(3);
  await t.look('rule');
  await t.glide(u.host('Operator', dialog), 900);
  await t.rest(0.3);

  await t.say(4);
  await u.pick('Operator', 'Equal', dialog);
  await u.write('Value', 'Yes', dialog);
  await t.look('value');
  await t.rest(0.3);

  await t.say(5);
  await u.pick('Action', 'Show', dialog);
  await t.clickOn(targetKind(dialog, 'Question'), 600);
  await u.pick('Target element', 'Child count', dialog);
  await t.look('target');
  await t.rest(0.3);

  await t.say(6);
  await t.clickOn(u.button('Save', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.8);
  await t.look('arrow');
  await t.glide(u.row('Child count'), 900);
  await t.rest(0.4);

  await t.say(7);
  await t.glide(u.row('Has children'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 7. Repeat a section ------------------------------------------------------------------------------

/** One of the board's rule checkboxes: Show, Repeat or Replace. */
const ruleBox = (t, kind) => t.page.locator('vaadin-checkbox').filter({ hasText: new RegExp(`^\\s*${kind}\\s*$`) }).first();

VIDEOS[7] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openBoard(t);
  await t.begin(7);
  await t.hold(0.5);
  await t.say(1);
  await t.glide(u.row('Child count'), 900);
  await t.until(3.0);
  await t.glide(u.card('Child').locator('.designer-card-header'), 1000);
  await t.rest(0.3);

  await t.say(2);
  await u.menu(u.row('Child count'), 'Add rule');
  const dialog = u.dialog('New rule');
  await t.rest(0.3);

  await t.say(3);
  await u.pick('Operator', 'GREATER', dialog);
  await u.write('Value', '0', dialog);
  await t.rest(0.3);

  await t.say(4);
  await u.pick('Action', 'REPEAT', dialog);
  await t.clickOn(targetKind(dialog, 'Section'), 600);
  await u.pick('Target element', 'Child', dialog);
  await t.look('rule');
  await t.rest(0.3);

  await t.say(5);
  await t.clickOn(u.button('Save', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.8);
  await t.look('arrow');
  await t.glide(u.card('Child').locator('.designer-card-header'), 900);
  await t.rest(0.4);

  await t.say(6);
  await t.glide(ruleBox(t, 'Show'), 900);
  await t.until(4.2);
  await t.click();
  await t.look('hidden');
  await t.hold(1.2);
  await t.click();
  await t.rest(0.4);

  await t.say(7);
  await t.glide(u.lane('Each child').locator('.designer-lane-header'), 1000);
  await t.rest(0.4);

  await t.say(8);
  await t.clickOn(u.button('Overview'), 900);
  await t.page.waitForURL(/\/survey\/\d+$/);
  await t.settle(0.8);
  await t.glide(t.page.locator('h3:has-text("Validation")'), 800);
  await t.rest(0.8);
  await t.end();
};

// ---- 8. Reuse a question, with an answer in its text -------------------------------------------------

/** A panel of the drawer, by its name: Lists, Sections or Questions. */
const drawerPanel = (t, name) => t.page.locator('vaadin-details.designer-toolbox-panel')
  .filter({ has: t.page.locator('vaadin-details-summary', { hasText: name }) }).first();
/** The row of one question in the Questions panel. */
const bankRow = (t, question) => drawerPanel(t, 'Questions')
  .locator(`.designer-panel-row:has(span.designer-panel-label:text-is("${question}"))`).first();
/** A question's row on the board, in one section. */
const rowIn = (u, section, question) =>
  u.card(section).locator(`[data-node-id^="sq-"]:has(span.designer-row-label:text-is("${question}"))`).first();
/** The heading of the respondent preview: the section it shows. */
const previewTitle = (t, section) => t.page.locator(`.designer-preview .designer-preview-title:text-is("${section}")`).first();
/** A text of the respondent preview. */
const previewed = (t, text) => t.page.locator('.designer-preview').getByText(text).first();

VIDEOS[8] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openBoard(t);
  await t.begin(8);
  await t.hold(0.5);
  await t.say(1);
  await t.glide(u.row('Sex at birth'), 900);
  await t.until(3.2);
  await t.glide(u.card('Child').locator('.designer-card-header'), 900);
  // The section Child comes up the page now, so nothing scrolls under the drag of line 3.
  await t.scrollTo(u.card('Child'), 420);
  await t.rest(0.3);

  await t.say(2);
  await t.clickOn(drawerPanel(t, 'Questions').locator('vaadin-details-summary').first(), 900);
  await t.settle(0.5);
  const bank = bankRow(t, 'Sex at birth');
  await bank.scrollIntoViewIfNeeded();
  await t.glide(bank.locator('.designer-panel-label'), 800);
  await t.until(3.0);
  await t.glide(bank.locator('.designer-badge'), 600);
  await t.look('bank');
  await t.rest(0.3);

  await t.say(3);
  await t.drag(bank.locator('.elicit-glyph').first(),
    u.card('Child').locator('.designer-drop-zone-question').last(),
    { ms: 1600, held: () => t.look('dragging') });
  await t.settle(0.8);
  // The board turns to the question's first place, in You: back to the section it was dropped in.
  await t.scrollTo(u.card('Child'), 420);
  await t.glide(rowIn(u, 'Child', 'Sex at birth').locator('.designer-row-label'), 700);
  await t.look('dropped');
  await t.until(6.5);
  await t.glide(bank.locator('.designer-badge'), 800);
  await t.look('twice');
  await t.rest(0.3);
  await u.quiet();

  await t.say(4);
  await t.until(2.6);
  await u.menu(u.row('Child name'), 'Add rule');
  let dialog = u.dialog('New rule');
  await u.pick('Operator', 'FIELD', dialog);
  await t.rest(0.3);

  await t.say(5);
  await u.pick('Action', 'TEXT', dialog);
  await t.clickOn(u.field('Token', dialog), 600);
  await t.type('CHILD');
  await t.press('Enter');
  await t.look('token');
  await t.rest(0.3);

  await t.say(6);
  await t.clickOn(targetKind(dialog, 'Question'), 600);
  await u.pick('Target element', 'Child › Sex at birth', dialog);
  await t.look('rule');
  await t.until(7.0);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.8);
  await t.look('arrow');
  await t.rest(0.3);

  await t.say(7);
  // Edited where it stands in You, so the preview beside the board shows that section next.
  await u.menu(rowIn(u, 'You', 'Sex at birth'), 'Edit');
  dialog = u.dialog('Edit question');
  await t.clickOn(u.field('Question text', dialog), 700);
  await t.page.keyboard.press('ControlOrMeta+a');
  await t.type('What was {<CHILD>\'s|your} sex at birth?');
  await t.look('text');
  await t.rest(0.3);

  await t.say(8);
  await t.glide(u.button('Save', dialog), 900);
  await t.rest(0.2);
  await t.click();
  await u.gone(dialog);
  await t.settle(0.8);

  await t.say(9);
  // The preview shows the section of what is selected on the board.
  await t.clickOn(rowIn(u, 'You', 'Sex at birth').locator('.designer-row-label'), 900);
  await previewTitle(t, 'You').waitFor({ timeout: 8000 });
  await t.settle(0.5);
  await t.look('board');
  await t.glide(previewed(t, 'What was your sex at birth?'), 900, [0.6, 0.7]);
  await t.rest(0.3);

  await t.say(10);
  await u.menu(u.row('Child name'), 'Edit');
  dialog = u.dialog('Edit question');
  await u.field('Sample answer', dialog).scrollIntoViewIfNeeded();
  await t.settle(0.4);
  await t.until(5.5);
  await u.write('Sample answer', 'Ana', dialog);
  await t.look('sample');
  await t.rest(0.2);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.8);

  await t.say(11);
  await t.clickOn(rowIn(u, 'Child', 'Sex at birth').locator('.designer-row-label'), 900);
  await previewTitle(t, 'Child').waitFor({ timeout: 8000 });
  await t.settle(0.5);
  await t.look('ana');
  await t.glide(previewed(t, "What was Ana's sex at birth?"), 900, [0.6, 0.7]);
  await t.rest(0.8);
  await t.end();
};

// ---- 9. Preview as a respondent -----------------------------------------------------------------------

VIDEOS[9] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(9);
  await t.hold(0.5);
  await t.say(1);
  await t.glide(t.page.locator('a[href*="api/preview/"]'), 1000);
  await t.rest(0.3);

  await t.say(2);
  const [tab] = await Promise.all([t.context.waitForEvent('page'), t.click()]);
  await t.show(tab);
  await t.settle(0.8);
  await t.look('login');
  await t.until(5.5);
  await t.clickOn(u.button('Login'), 900);
  await t.settle(1.0);
  await t.rest(0.3);

  const dump = (name) => t.look(name);
  const answer = (label) => t.page.locator(`vaadin-text-field:has(label:text-is("${label}")), vaadin-integer-field:has(label:text-is("${label}"))`).locator('input');
  const choice = (text, nth = 0) => t.page.locator('vaadin-radio-button').filter({ hasText: new RegExp(`^\\s*${text}\\s*$`) }).nth(nth);

  await t.say(3);
  await dump('first');
  await t.clickOn(answer('What is your first name?'), 800);
  await t.type('Maria');
  await t.rest(0.3);

  await t.say(4);
  await t.glide(choice('Yes'), 800);
  await t.until(3.0);
  await t.click();
  await t.settle(0.6);
  await dump('yes');
  await t.rest(0.3);

  await t.say(5);
  await t.clickOn(answer('How many children do you have?'), 700);
  await t.type('2');
  // The count is sent when the field is left; only then is there a second step to go to.
  const next = t.page.locator('#section-next-button');
  for (let i = 0; i < 4 && !(await next.innerText()).includes('Next'); i++) {
    await t.press('Tab');
    await t.page.waitForTimeout(700);
  }
  await dump('two');
  await t.glide(t.page.getByText('What was your sex at birth?').first(), 800, [0.5, 0.5]);
  await t.until(4.6);
  await t.clickOn(choice('Female'), 700);
  await t.settle(0.4);
  await dump('your');
  await t.until(6.4);
  await t.clickOn(next, 800);
  await answer("What is this child's first name?").first().waitFor({ timeout: 15000 });
  await t.settle(1.0);
  await dump('second');
  await t.rest(0.3);

  await t.say(6);
  await t.clickOn(answer("What is this child's first name?"), 800);
  await t.type('Ana');
  await t.press('Tab');
  await dump('ana');
  await t.rest(0.4);

  await t.say(7);
  await t.clickOn(choice('Female'), 700);
  // The answer has to reach Survey before Next is chosen, or Next stays on this page.
  await t.settle(0.8);
  await t.until(2.0);
  await t.clickOn(next, 800);
  await t.page.waitForFunction(() => {
    const field = document.querySelector('vaadin-text-field');
    return field && !field.value;
  }, null, { timeout: 15000 });
  await t.settle(0.8);
  await dump('next');
  await t.rest(0.4);

  await t.say(8);
  await t.glide(t.page.locator('vaadin-side-nav-item').filter({ hasText: 'Logout' }), 1200);
  await t.rest(0.3);
  await t.end();
};

// ---- 10. Tag for analysis -----------------------------------------------------------------------------

const heading = (t, text) => t.page.locator(`h2:has-text("${text}"), h3:has-text("${text}")`).first();

VIDEOS[10] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(10);
  await t.hold(0.5);
  await t.say(1);
  await t.until(6.0);
  await t.clickOn(u.button('Analysis'), 900);
  await t.page.waitForURL(/\/analysis/);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(2);
  await t.glide(heading(t, 'Tags'), 800);
  await t.until(2.2);
  await t.glide(heading(t, 'Assignments'), 800);
  await t.until(4.0);
  await t.glide(heading(t, 'Dimensional impact'), 800);
  await t.rest(0.3);

  await t.say(3);
  await t.clickOn(u.button('New tag'), 800);
  let dialog = u.dialog('New analysis tag');
  await u.write('Tag', 'children', dialog);
  await t.rest(0.3);

  await t.say(4);
  await t.clickOn(u.field('Dimension', dialog), 700);
  await t.type('family');
  await t.press('Enter');
  await t.look('tag');
  await t.rest(0.3);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(5);
  await t.clickOn(u.button('Assign tag'), 800);
  dialog = u.dialog('Assign analysis tag');
  await u.pick('Element', 'Has children', dialog);
  await u.pick('Tag', 'children', dialog);
  await t.look('assign');
  await t.rest(0.3);

  await t.say(6);
  const answer = dialog.locator('vaadin-radio-button').filter({ hasText: "Use the respondent's answer" }).first();
  await t.clickOn(answer, 800);
  await t.until(3.0);
  await t.glide(dialog.locator('vaadin-radio-button').filter({ hasText: 'Fixed value' }).first(), 600);
  await t.rest(0.2);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.6);

  await t.say(7);
  await t.look('assigned');
  await t.glide(heading(t, 'Dimensional impact'), 900, [0.5, 2.6]);
  await t.rest(0.4);

  await t.say(8);
  await t.glide(heading(t, 'Assignments'), 900, [0.5, 2.6]);
  await t.rest(0.8);
  await t.end();
};

// ---- 11. Reports and report marks ---------------------------------------------------------------------

VIDEOS[11] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(11);
  await t.hold(0.5);
  await t.say(1);
  await t.until(2.4);
  await t.clickOn(u.button('Reports'), 900);
  await t.page.waitForURL(/\/reports/);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(2);
  await t.glide(u.cell('Summary of your answers'), 900);
  await t.until(6.0);
  await t.glide(u.button('Add report service'), 900);
  await t.rest(0.3);

  const mark = async (element, label) => {
    await t.clickOn(u.button('Mark element'), 800);
    const dialog = u.dialog('Mark for a report');
    await u.pick('Element', element, dialog);
    return dialog;
  };

  await t.say(3);
  let dialog = await mark('First name');
  await t.rest(0.3);

  await t.say(4);
  await t.glide(dialog.locator('vaadin-radio-button').filter({ hasText: 'Respondent report' }).first(), 700);
  await t.rest(0.3);

  await t.say(5);
  await u.write('Label', 'Your name', dialog);
  await t.look('mark');
  await t.rest(0.3);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);

  await t.say(6);
  dialog = await mark('Child count');
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.5);
  await t.rest(0.3);

  await t.say(7);
  await t.look('marks');
  const tab = (name) => t.page.locator('vaadin-tab').filter({ hasText: name }).first();
  await t.glide(u.cell('Your name'), 900);
  await t.until(4.5);
  await t.clickOn(tab('Administrator'), 800);
  await t.rest(0.2);
  await t.clickOn(tab('Respondent'), 600);

  await t.say(8);
  await t.glide(u.cell('Your name'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 12. Post-survey actions --------------------------------------------------------------------------

VIDEOS[12] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(12);
  await t.hold(0.5);
  await t.say(1);
  await t.until(7.0);
  await t.clickOn(u.button('Post-survey actions'), 900);
  await t.page.waitForURL(/\/actions/);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(2);
  await t.until(1.5);
  await t.clickOn(u.button('Add action'), 800);
  const dialog = u.dialog('Add post-survey action');
  await t.rest(0.3);

  await t.say(3);
  await u.write('Name', 'File in records', dialog);
  await u.write('Description', 'Files the family history in the records system.', dialog);
  await t.rest(0.3);

  await t.say(4);
  await t.glide(u.host('Method', dialog), 800);
  await t.rest(0.3);

  await t.say(5);
  await u.write('Address', '{service:records}/history/file', dialog);
  await t.look('action');
  await t.rest(0.3);

  await t.say(6);
  await t.glide(u.checkbox("Send the subject's External ID", dialog), 900);
  await t.rest(0.3);

  await t.say(7);
  await t.clickOn(u.button('Save', dialog), 700);
  await u.gone(dialog);
  await t.settle(0.6);
  await t.look('saved');
  await t.glide(u.cell('File in records'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 13. Translate a survey ---------------------------------------------------------------------------

VIDEOS[13] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(13);
  await t.hold(0.5);
  await t.say(1);
  await t.until(5.0);
  await t.clickOn(u.button('Translations'), 900);
  await t.page.waitForURL(/\/translations/);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(2);
  await u.pick('Language', 'Spanish');
  await t.settle(0.8);
  await t.look('language');
  await t.rest(0.3);

  await t.say(3);
  for (const column of ['Where', 'Original', 'Translation', 'Status']) {
    await t.glide(u.cell(column), 700);
    await t.hold(0.5);
  }
  await t.rest(0.3);

  await t.say(4);
  const areas = t.page.locator('vaadin-grid-cell-content:visible textarea');
  await t.clickOn(areas.nth(0), 800);
  await t.type('Historial de salud familiar');
  await t.press('Tab');
  await t.look('typed');
  await t.rest(0.3);

  await t.say(5);
  await t.clickOn(u.checkbox('Only what needs work'), 900);
  await t.look('needs');
  await t.rest(0.3);

  await t.say(6);
  await t.look('buttons');
  await t.glide(u.button('Request translation'), 900);
  await t.until(8.0);
  await t.glide(t.page.locator('vaadin-upload').first(), 900);
  await t.rest(0.3);

  await t.say(7);
  await t.glide(u.cell('Status'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 14. Check and export -----------------------------------------------------------------------------

VIDEOS[14] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await openSurvey(t);
  await t.begin(14);
  await t.hold(0.5);
  await t.say(1);
  await t.glide(t.page.locator('h3:has-text("Validation")'), 900, [0.5, 2.4]);
  await t.rest(0.3);

  await t.say(2);
  await t.until(1.2);
  await t.clickOn(u.button('Export'), 800);
  const dialog = u.dialog('Export');
  await t.rest(0.3);

  await t.say(3);
  await u.write('Release note', 'First release.', dialog);
  await t.rest(0.3);

  await t.say(4);
  await t.clickOn(u.button('Export', dialog), 800);
  const link = dialog.locator('a[download]').first();
  await link.waitFor({ timeout: 20000 });
  await t.settle(0.6);
  await t.look('exported');
  await t.until(3.0);
  await t.glide(link, 800);
  await Promise.all([t.page.waitForEvent('download').then((d) => d.cancel()).catch(() => {}), t.click()]);
  await t.rest(0.3);

  await t.say(5);
  await t.rest(0.2);
  await t.clickOn(u.button('Close', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.4);

  await t.say(6);
  await t.clickOn(u.nav('Surveys'), 900);
  await t.settle(0.8);
  await t.look('list');
  await t.glide(u.cell('First release.'), 900);
  await t.rest(0.8);
  await t.end();
};

// ---- 15. Import a definition, and draft with AI -------------------------------------------------------

VIDEOS[15] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await t.begin(15);
  await t.hold(0.5);
  await t.say(1);
  await t.until(3.0);
  await t.clickOn(u.nav('Import definition'), 900);
  await t.settle(0.6);
  await t.rest(0.3);

  await t.say(2);
  await t.glide(t.page.locator('vaadin-upload vaadin-button').first(), 900);
  await t.hold(0.2);
  const [chooser] = await Promise.all([t.page.waitForEvent('filechooser'), t.click()]);
  await chooser.setFiles(IMPORTED);
  await u.button('Open in editor').waitFor({ timeout: 120000 });
  await t.settle(0.8);
  await t.look('imported');
  await t.rest(0.3);

  await t.say(3);
  await t.clickOn(u.button('Open in editor'), 900);
  await t.page.waitForURL(/\/survey\/\d+$/);
  await t.settle(0.8);
  await t.look('opened');
  await t.glide(t.page.locator('h3:has-text("Validation")'), 900, [0.5, 2.4]);
  await t.rest(0.3);

  await t.say(4);
  await t.clickOn(u.nav('Surveys'), 900);
  await t.settle(0.6);
  await t.clickOn(u.button('Draft with AI'), 900);
  await t.settle(0.6);
  await t.rest(0.3);

  await t.say(5);
  await t.look('draft');
  await t.glide(t.page.locator('ol li').first(), 900);
  await t.until(5.0);
  await t.glide(t.page.locator('ol li').nth(3), 1200);
  await t.rest(0.3);

  await t.say(6);
  await t.clickOn(u.button('Copy prompt to clipboard'), 900);
  await t.look('copied');
  await t.until(3.0);
  await t.glide(t.page.locator('a').filter({ hasText: 'Download the specification' }).first(), 800);
  await t.rest(0.3);

  await t.say(7);
  await t.glide(t.page.locator('h3:has-text("What comes back"), h2:has-text("What comes back")').first(), 900, [0.5, 2.6]);
  await t.rest(0.8);
  await t.end();
};

// ---- 16. Delete a survey ------------------------------------------------------------------------------

/** A button in the row of the Surveys grid whose name cell reads `name`. */
async function rowButton(t, name, label) {
  const slot = await t.page.evaluate(([text, caption]) => {
    const cell = [...document.querySelectorAll('vaadin-grid-cell-content')].find((c) => c.textContent.trim() === text);
    if (!cell) return null;
    const grid = document.querySelector('vaadin-grid');
    const row = grid.shadowRoot.querySelector(`slot[name="${cell.getAttribute('slot')}"]`).closest('tr');
    for (const each of [...row.querySelectorAll('slot')].map((sl) => sl.getAttribute('name'))) {
      const content = document.querySelector(`vaadin-grid-cell-content[slot="${each}"]`);
      if ([...content.querySelectorAll('vaadin-button')].some((b) => b.textContent.trim() === caption)) return each;
    }
    return null;
  }, [name, label]);
  if (!slot) throw new Error(`no ${label} in the row of ${name}`);
  return t.page.locator(`vaadin-grid-cell-content[slot="${slot}"] vaadin-button`).filter({ hasText: label }).first();
}

VIDEOS[16] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await t.begin(16);
  await t.hold(0.5);
  await t.say(1);
  await t.glide(u.cell(IMPORTED_NAME), 900);
  await t.until(3.2);
  await t.clickOn(await rowButton(t, IMPORTED_NAME, 'Delete'), 900);
  const dialog = t.page.locator('vaadin-dialog[opened]').last();
  await t.rest(0.3);

  await t.say(2);
  await t.look('dialog');
  await t.glide(dialog.getByText('permanently deletes').first(), 900);
  await t.rest(0.3);

  await t.say(3);
  await t.glide(dialog.locator('vaadin-button, a').filter({ hasText: 'Download backup' }).first(), 900);
  await t.until(2.5);
  await Promise.all([t.page.waitForEvent('download', { timeout: 8000 }).then((d) => d.cancel()).catch(() => {}), t.click()]);
  await t.rest(0.3);

  await t.say(4);
  await t.glide(dialog.getByText('never been exported').first(), 900);
  await t.rest(0.3);

  await t.say(5);
  await t.clickOn(dialog.locator('vaadin-text-field input').first(), 800);
  await t.type(IMPORTED_NAME);
  await t.look('typed');
  await t.rest(0.3);

  await t.say(6);
  await t.clickOn(u.button('Delete survey', dialog), 800);
  await u.gone(dialog);
  await t.settle(0.8);
  await t.look('deleted');
  await t.rest(0.8);
  await t.end();
};

// ---- 17. Manage access --------------------------------------------------------------------------------

VIDEOS[17] = async (t) => {
  const u = ui(t);
  await signIn(t, process.env.AUTHOR_ADMIN_USER || 'admin', process.env.AUTHOR_ADMIN_PASSWORD || 'admin');
  await t.begin(17);
  await t.hold(0.5);
  await t.say(1);
  await t.look('start');
  await t.until(3.0);
  await t.clickOn(u.group('Access'), 900, [0.25, 0.5]);
  await t.until(6.0);
  await t.clickOn(u.nav('Users'), 700);
  await t.settle(0.8);
  await t.rest(0.3);

  await t.say(2);
  await t.look('users');
  await t.glide(u.cell('author'), 900);
  await t.rest(0.3);

  await t.say(3);
  await t.click();
  await t.page.waitForURL(/\/access\/user\/\d+/);
  await t.settle(0.8);
  await t.look('user');
  await t.rest(0.3);

  await t.say(4);
  await t.glide(t.page.getByText('Roles are assigned in the identity provider').first(), 900, [0.2, 0.5]);
  await t.rest(0.3);

  await t.say(5);
  await t.clickOn(u.nav('Survey access'), 900);
  await t.settle(0.8);
  await t.look('surveys');
  await t.rest(0.3);

  await t.say(6);
  await t.clickOn(u.cell(SURVEY), 900);
  const dialog = t.page.locator('vaadin-dialog[opened]').last();
  await dialog.waitFor({ state: 'attached' });
  await t.settle(0.6);
  await t.look('authors');
  await t.rest(0.3);
  await t.clickOn(u.button('Cancel', dialog), 800);
  await u.gone(dialog);

  await t.say(7);
  await t.rest(1.0);
  await t.end();
};

// ---- 1. What a survey is made of ----------------------------------------------------------------------

VIDEOS[1] = async (t) => {
  const u = ui(t);
  await signIn(t);
  await t.goto(`${BASE}/guide`);
  await t.begin(1);
  await t.hold(0.5);
  await t.say(1);
  const title = (text) => t.page.locator('h3').filter({ hasText: text }).first();
  const bullet = (text) => t.page.locator('li').filter({ hasText: new RegExp(`^\\s*\\S*\\s*${text} —`) }).first();
  await t.glide(t.page.locator('h2').filter({ hasText: 'How a survey is put together' }).first(), 900, [0.3, 0.5]);
  await t.rest(0.3);

  await t.say(2);
  await t.scrollTo(title('Containers nest'));
  await t.look('containers');
  await t.glide(bullet('Step'), 800, [0.02, 0.5]);
  await t.until(5.5);
  await t.glide(bullet('Section'), 700, [0.02, 0.5]);
  await t.until(7.5);
  await t.glide(bullet('Question'), 700, [0.02, 0.5]);
  await t.rest(0.3);

  await t.say(3);
  await t.scrollTo(title('Rules are the arrows'));
  await t.look('rules');
  await t.glide(title('Rules are the arrows'), 800, [0.5, 3.4]);
  await t.rest(0.3);

  await t.say(4);
  await t.glide(bullet('Show'), 800, [0.02, 0.5]);
  await t.until(3.2);
  await t.glide(bullet('Repeat'), 700, [0.02, 0.5]);
  await t.until(6.5);
  await t.glide(bullet('Text'), 700, [0.02, 0.5]);
  await t.rest(0.3);

  await t.say(5);
  await t.scrollTo(title('Identity and exporting'));
  await t.look('export');
  await t.glide(title('Identity and exporting'), 800, [0.5, 2.6]);
  await t.rest(0.3);

  await t.say(6);
  await t.scrollTo(t.page.locator('h2').filter({ hasText: 'How a survey is put together' }).first(), 110, 1400);
  await t.rest(0.8);
  await t.end();
};
