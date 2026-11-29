/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync(
    'aurora/aurora-war/src/main/webapp/look/jsp/js/homepage-management.js', 'utf8');

function setup(responseStatus = 200) {
  let click;
  let escape;
  const state = {calls: 0, reloads: 0};
  const status = {textContent: ''};
  const dialog = {
    open: false, showModal() { this.open = true; }, close() { this.open = false; },
    addEventListener: (name, callback) => { escape = callback; }
  };
  const filters = ['all', 'content', 'community', 'services'].map(category => ({
    dataset: {catalogFilter: category},
    setAttribute(name, value) { this[name] = value; },
    addEventListener(name, callback) { this.click = callback; }
  }));
  const tiles = ['content', 'community', 'services'].map(category => ({
    dataset: {category}, hidden: false
  }));
  const management = {
    dataset: {endpoint: '/sp/AuroraHomepageContent', csrf: 'token', kind: 'skins', owner: 'waves', language: 'fr'},
    contains: () => true,
    querySelectorAll: selector => selector === '[data-catalog-filter]' ? filters : tiles,
    addEventListener: (name, callback) => { click = callback; },
    querySelector: selector => ({'.homepage-delete-dialog': dialog, '.homepage-delete-status': status})[selector] || null
  };
  vm.runInNewContext(source, {
    whenSilverpeasReady: callback => callback(),
    document: {querySelector: () => management}, URLSearchParams,
    window: {location: {reload: () => { state.reloads++; }}},
    XMLHttpRequest: class {
      constructor() { this.headers = {}; }
      open(method, url) {
        assert.equal(method, 'POST');
        assert.equal(url, management.dataset.endpoint);
      }
      setRequestHeader(name, value) { this.headers[name] = value; }
      send(body) {
        // Silverpeas enriches XMLHttpRequest.send to supply its session token.
        this.setRequestHeader('X-Silverpeas-Session', 'platform-token');
        state.calls++;
        assert.equal(this.headers['X-Silverpeas-Session'], 'platform-token');
        assert.equal(this.headers['X-Aurora-CSRF'], 'token');
        assert.equal(this.headers['Content-Type'], 'application/x-www-form-urlencoded;charset=UTF-8');
        const parameters = new URLSearchParams(body);
        for (const [name, value] of Object.entries({action: 'deleteWidget', widget: 'weather-legacy',
          revision: 'abc', kind: 'skins', owner: 'waves', language: 'fr'})) {
          assert.equal(parameters.get(name), value);
        }
        if (responseStatus === 'network') { this.onerror(); }
        else if (responseStatus === 'timeout') { this.ontimeout(); }
        else { this.status = responseStatus; this.onload(); }
      }
    }
  });
  // The widget card is rendered after initialization.
  const button = {
    dataset: {widget: 'weather-legacy', revision: 'abc', kind: 'skins', owner: 'waves', language: 'fr'},
    matches: selector => selector === '.homepage-delete-widget'
  };
  const event = target => ({target: {closest: () => target}, preventDefault() {}});
  return {
    state, status, dialog, button, filters, tiles,
    open: () => click(event(button)),
    action: selector => click(event({matches: other => other === selector})),
    escape: () => { escape(); dialog.close(); }
  };
}

test('Click on a widget menu action opens confirmation before sending the request', async () => {
  const ui = setup();
  await ui.open();
  assert.equal(ui.dialog.open, true);
  assert.equal(ui.state.calls, 0);
  await ui.action('[data-delete-confirm]');
  assert.equal(ui.dialog.open, false);
  assert.equal(ui.state.calls, 1);
  assert.equal(ui.state.reloads, 1);
});

for (const action of ['cancel', 'escape']) {
  test(action + ' does not delete the widget', async () => {
    const ui = setup();
    await ui.open();
    if (action === 'cancel') { await ui.action('[data-delete-cancel]'); }
    else { ui.escape(); }
    await ui.action('[data-delete-confirm]');
    assert.equal(ui.state.calls, 0);
    assert.equal(ui.dialog.open, false);
  });
}

for (const failure of [409, 403, 'network', 'timeout']) {
  test('failure ' + failure + ' displays an error and enables retry', async () => {
    const ui = setup(failure);
    await ui.open();
    await ui.action('[data-delete-confirm]');
    assert.equal(ui.state.calls, 1);
    assert.equal(ui.state.reloads, 0);
    assert.ok(ui.status.textContent);
    assert.equal(ui.button.disabled, false);
  });
}


test('category filters hide unrelated tiles and Tous restores the catalogue', () => {
  const ui = setup();
  for (const filter of ui.filters) {
    filter.click();
    for (const tile of ui.tiles) {
      assert.equal(tile.hidden, filter.dataset.catalogFilter !== 'all'
          && tile.dataset.category !== filter.dataset.catalogFilter);
    }
    assert.equal(ui.filters.filter(item => item['aria-pressed'] === 'true').length, 1);
    assert.equal(filter['aria-pressed'], 'true');
  }
  ui.filters[0].click();
  assert.ok(ui.tiles.every(tile => !tile.hidden));
});

test('initializes the zoning without changing the appearance selection', () => {
  const preset = {value: '', addEventListener() {}};
  const appearance = {value: 'aurora-dark'};
  const save = {addEventListener() {}};
  const reset = {addEventListener() {}};
  const layoutForm = {
    dataset: {activePreset: 'two-columns'},
    querySelector: selector => ({
      select: preset, 'button[type="submit"]': save, '[data-layout-reset]': reset
    })[selector],
    addEventListener() {}
  };
  const layout = {};
  const preview = {
    dataset: {},
    replaceChildren(value) { this.layout = value; },
    querySelectorAll: () => [],
    addEventListener() {}
  };
  const template = {
    dataset: {layoutPreset: 'two-columns', rowGap: 'WIDE', columnGap: 'TIGHT'},
    content: {cloneNode: () => layout}
  };
  const management = {
    dataset: {layoutRevision: 'revision'},
    addEventListener() {},
    querySelectorAll: selector => selector === 'template[data-layout-preset]' ? [template] : [],
    querySelector: selector => ({
      'form.homepage-layout-form': {dataset: {}, querySelector: () => appearance},
      'form[data-active-preset]': layoutForm,
      '.homepage-widget-source': {content: {cloneNode: () => ({querySelectorAll: () => []})}},
      '.homepage-layout-preview': preview,
      '.homepage-delete-dialog': {addEventListener() {}},
      '.homepage-delete-status': {}
    })[selector]
  };

  vm.runInNewContext(source, {
    whenSilverpeasReady: callback => callback(),
    document: {querySelector: () => management},
    window: {addEventListener() {}}
  });

  assert.equal(preview.layout, layout);
  assert.deepEqual(preview.dataset, {rowGap: 'WIDE', columnGap: 'TIGHT'});
  assert.equal(preset.value, 'two-columns');
  assert.equal(appearance.value, 'aurora-dark');
  assert.equal(save.disabled, true);
});

test('restores the audience panel state across variants independently for each space', () => {
  const values = new Map();
  const sessionStorage = {
    getItem: key => values.get(key),
    setItem: (key, value) => values.set(key, value)
  };

  function load(baseOwner, owner) {
    const panel = {
      open: false,
      addEventListener(name, callback) { this[name] = callback; }
    };
    const management = {
      dataset: {endpoint: '/sp/AuroraHomepageContent', kind: 'spaces', baseOwner, owner},
      querySelector: selector => ({
        '.homepage-audience-panel': panel,
        '.homepage-delete-dialog': {addEventListener() {}}
      })[selector],
      querySelectorAll: () => [],
      addEventListener() {}
    };
    vm.runInNewContext(source, {
      whenSilverpeasReady: callback => callback(),
      document: {querySelector: () => management},
      window: {sessionStorage}
    });
    return panel;
  }

  const panel = load('WA1', 'WA1');
  assert.equal(panel.open, false);
  panel.open = true;
  panel.toggle();
  const variant = load('WA1', 'WA1~3');
  assert.equal(variant.open, true);
  assert.equal(load('WA2', 'WA2').open, false);
  variant.open = false;
  variant.toggle();
  assert.equal(load('WA1', 'WA1').open, false);
});
