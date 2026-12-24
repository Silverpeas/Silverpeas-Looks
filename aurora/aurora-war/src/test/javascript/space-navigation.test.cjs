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
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname,
  '../../main/webapp/look/jsp/js/space-navigation.js'), 'utf8');

function start(enabled, personalMenuOpen = false) {
  const handlers = new Map();
  const requests = [];
  let visible;
  let loaded;
  let toggleVisible;
  let reduced;
  const toggles = {
    getContainer: () => container,
    showNavigationToggle: () => { toggleVisible = true; },
    navigationToggle: {
      reduce: () => { reduced = true; },
      enlarge: () => { reduced = false; }
    }
  };
  const container = {
    dataset: {
      navigationEnabled: String(enabled),
      navigationParameters: '{"privateDomain":"WA1"}',
      navigationSettingsUrl: '/silverpeas/AuroraHomepageContent'
    },
    isConnected: true,
    querySelector: selector => personalMenuOpen && selector === '#spacePerso.spaceLevelPersoOn' ? {} : null,
    addEventListener: (name, handler) => handlers.set(name, handler)
  };
  const navigation = {
    getContainer: () => container,
    addEventListener: (name, handler) => handlers.set(name, handler),
    load: params => { loaded = params.privateDomain; },
    isShown: () => visible,
    show() {
      visible = true;
      handlers.get('show')();
      if (visible) toggleVisible = true;
    },
    hide(withToggle) {
      if (withToggle) toggleVisible = false;
      visible = false;
    }
  };
  const body = {
    getNavigation: () => navigation,
    getToggles: () => toggles,
    getContent: () => container,
    ready: callback => callback()
  };
  vm.runInNewContext(source, {
    spLayout: {getBody: () => body},
    document: {baseURI: 'http://localhost/silverpeas/Main'},
    URL,
    URLSearchParams,
    fetch: url => new Promise(resolve => {
      requests.push({space: url.searchParams.get('owner'), resolve});
    })
  });
  assert.equal(loaded, 'WA1');
  return {
    requests,
    visible: () => visible,
    toggleVisible: () => toggleVisible,
    reduced: () => reduced,
    contentLoaded() {
      toggleVisible = visible;
      handlers.get('load')();
    },
    toggle() {
      handlers.get('click')({target: {closest: selector => selector === '#navigation-toggle'}});
      if (visible) navigation.hide(false);
      else navigation.show();
    },
    forceShow: () => navigation.show(),
    enter: data => handlers.get('start-load')({detail: {data}}),
    saved: (owner, visibility) => handlers.get('aurora-navigation-setting-saved')({
      detail: {owner, visibility}
    })
  };
}

async function respond(request, value) {
  request.resolve({ok: true, text: async () => value});
  await new Promise(resolve => setImmediate(resolve));
}

test('space settings override either global value and apply to the selected application', async () => {
  const disabled = start(false);
  disabled.enter({currentSpaceId: 'WA1', currentComponentId: 'kmelia2'});
  assert.equal(disabled.requests[0].space, 'WA1');
  await respond(disabled.requests[0], 'show');
  assert.equal(disabled.visible(), true);

  const enabled = start(true);
  enabled.enter({currentSpaceId: 'WA1'});
  await respond(enabled.requests[0], 'hide');
  enabled.forceShow();
  assert.equal(enabled.visible(), false);
  enabled.saved('1', 'inherit');
  assert.equal(enabled.visible(), true);
});

test('a late response cannot overwrite a newer space or the personal space', async () => {
  const layout = start(false);
  layout.enter({currentSpaceId: 'WA1'});
  layout.enter({currentSpaceId: 'WA2'});
  await respond(layout.requests[1], 'inherit');
  await respond(layout.requests[0], 'show');
  assert.equal(layout.visible(), false);

  layout.enter({currentSpaceId: 'WA2'});
  layout.enter({currentSpaceId: '-10', isPersonalSpace: true});
  await respond(layout.requests[2], 'hide');
  assert.equal(layout.visible(), true);

  layout.enter({contentNotRelatedToSpaceOrPersonalSpace: true});
  assert.equal(layout.visible(), false);
});

test('empty tree initialization preserves the open personal menu until navigation away', () => {
  const init = {src: {Init: '1'}, currentSpaceId: '', currentComponentId: ''};
  for (const open of [true, false]) {
    const layout = start(true, open);
    layout.enter({currentSpaceId: '-10', isPersonalSpace: true});
    layout.enter(init);
    assert.equal(layout.visible(), open);
    layout.enter({contentNotRelatedToSpaceOrPersonalSpace: true});
    assert.equal(layout.visible(), false);
  }
});

test('collapsed keeps the toggle and respects manual changes until leaving the space', async () => {
  const layout = start(false);
  layout.enter({currentSpaceId: 'WA1'});
  await respond(layout.requests[0], 'collapsed');
  layout.forceShow();
  layout.contentLoaded();
  assert.equal(layout.visible(), false);
  assert.equal(layout.toggleVisible(), true);
  assert.equal(layout.reduced(), true);
  layout.toggle();
  assert.equal(layout.visible(), true);
  layout.enter({currentSpaceId: '1', currentComponentId: 'kmelia2'});
  await respond(layout.requests[1], 'collapsed');
  assert.equal(layout.visible(), true);
  layout.toggle();
  layout.contentLoaded();
  assert.equal(layout.visible(), false);
  assert.equal(layout.toggleVisible(), true);
  layout.toggle();
  layout.enter({currentSpaceId: 'WA2'});
  await respond(layout.requests[2], 'show');
  assert.equal(layout.reduced(), false);
  layout.enter({currentSpaceId: 'WA1'});
  await respond(layout.requests[3], 'collapsed');
  assert.equal(layout.visible(), false);
  layout.saved('1', 'hide');
  assert.equal(layout.toggleVisible(), false);
});

test('saving overrides a pending read and ignores changes in another space', async () => {
  const layout = start(true);
  layout.enter({currentSpaceId: 1});
  layout.saved('WA1', 'collapsed');
  assert.equal(layout.visible(), false);
  assert.equal(layout.toggleVisible(), true);
  assert.equal(layout.requests.length, 1);
  await respond(layout.requests[0], 'show');
  layout.saved('WA2', 'show');
  assert.equal(layout.visible(), false);
  layout.toggle();
  assert.equal(layout.visible(), true);
  layout.saved('WA1', 'collapsed');
  assert.equal(layout.visible(), false);
});
