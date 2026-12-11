// Run with Node.js, Playwright and Chromium against a deployed Aurora test instance.
// SILVERPEAS_URL is the application root (including its context path).
// SILVERPEAS_STORAGE_STATE is a Playwright storageState file for a signed-in test user.
// node --test src/test/browser/profile-start-page.test.cjs
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

test('the profile form saves and reloads both Aurora start pages', async () => {
  const { SILVERPEAS_URL, SILVERPEAS_STORAGE_STATE } = process.env;
  assert.ok(SILVERPEAS_URL && SILVERPEAS_STORAGE_STATE,
    'Set SILVERPEAS_URL and SILVERPEAS_STORAGE_STATE for the Aurora test account');
  const settings = SILVERPEAS_URL.replace(/\/$/, '') + '/RMyProfil/jsp/MySettings';
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH });
  try {
    const context = await browser.newContext({ storageState: SILVERPEAS_STORAGE_STATE });
    const page = await context.newPage();
    const form = page.locator('form[action$="UpdateMySettings"]');
    const field = form.getByRole('combobox').and(page.locator('[name="auroraStartPage"]'));
    async function readPreference() {
      const response = await page.goto(settings);
      assert.ok(response.ok(), 'The profile preferences must load successfully');
      await field.waitFor({ state: 'visible' });
      assert.ok((await field.evaluate(el => el.labels[0]?.textContent.trim())),
        'The preference must have a visible label');
      return field.inputValue();
    }
    async function savePreference(value) {
      await field.selectOption(value);
      const [response] = await Promise.all([
        page.waitForResponse(r => r.request().method() === 'POST' &&
          new URL(r.url()).pathname === new URL('UpdateMySettings', settings).pathname),
        form.locator('.my-profile-settings-save').click()
      ]);
      assert.ok(response.status() < 400, 'The standard save action must succeed');
    }
    const original = await readPreference();
    assert.ok(['general', 'personal'].includes(original));
    try {
      const other = original === 'general' ? 'personal' : 'general';
      await savePreference(other);
      assert.equal(await readPreference(), other);
    } finally {
      // Restore the test account even if checking the first update failed.
      await readPreference();
      await savePreference(original);
      assert.equal(await readPreference(), original);
    }
  } finally {
    await browser.close();
  }
});
