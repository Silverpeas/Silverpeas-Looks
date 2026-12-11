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
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

test('standard picker adds eligible users in order and lets the editor remove them', async () => {
  class Element {
    constructor() { this.children = []; this.handlers = {}; this.dataset = {}; }
    append(...items) { this.children.push(...items); }
    replaceChildren() { this.children = []; }
    addEventListener(type, callback) { this.handlers[type] = callback; }
    setAttribute() {}
    querySelector() { return null; }
  }
  const elements = {};
  for (const id of ['selected-users-picker', 'selected-users-list', 'news-user-ids', 'selected-users-status']) {
    elements[id] = new Element();
    elements[id].id = id;
  }
  const document = {getElementById: id => elements[id], createElement: () => new Element()};
  let options;
  const window = {
    UserGroupSelect: function(configuration) { options = configuration; },
    auroraHomepageMessage: key => key
  };
  vm.runInNewContext(fs.readFileSync(path.resolve(__dirname,
    '../../main/webapp/look/jsp/js/homepage-selected-users.js'), 'utf8'), {window, document});
  const waitForSelection = window.AuroraSelectedUsers.load([{id: '1', label: 'Alice'}],
    async (action, body, token, parameters) => {
      assert.equal(action, 'selectableUsers');
      assert.equal(parameters.ids, '2 3');
      return {users: [{id: '2', label: '<Bob>'}]};
    });
  assert.equal(options.rootContainerId, 'selected-users-picker');
  assert.equal(options.selectionType, 'USER');
  assert.equal(options.multiple, true);
  let cleared = false;
  options.onChange({
    getSelectedUserIds: () => ['1', '2', '2', '3'],
    removeAll: () => { cleared = true; }
  });
  await waitForSelection();
  assert.equal(cleared, true);
  assert.equal(elements['news-user-ids'].value, '1 2');
  assert.equal(elements['selected-users-status'].textContent, 'selected-users.selection-ineligible');
  const [alice, bob] = elements['selected-users-list'].children;
  assert.equal(bob.children[0].textContent, '<Bob>');
  alice.children[1].handlers.click();
  assert.equal(elements['news-user-ids'].value, '2');
});

test('the group picker restores the group and submits only the active source', () => {
  const elements = Object.fromEntries([
    'selected-users-source', 'news-group', 'selected-users-group', 'selected-users-manual',
    'news-size', 'selected-users-group-picker'
  ].map(id => [id, {id, value: '', dataset: {}, addEventListener(type, handler) {
    this[type] = handler;
  }}]));
  elements['news-group'].value = '42';
  let picker;
  const window = {UserGroupSelect: function(options) { picker = options; }};
  const document = {getElementById: id => elements[id]};
  vm.runInNewContext(fs.readFileSync(path.resolve(__dirname,
    '../../main/webapp/look/jsp/js/homepage-selected-users.js'), 'utf8'), {window, document});

  window.AuroraSelectedUsers.configureSource();
  const source = elements['selected-users-source'];
  assert.equal(source.value, 'group');
  assert.equal(picker.selectionType, 'GROUP');
  assert.equal(picker.multiple, false);
  assert.equal(picker.initialGroupIds.join(), '42');
  assert.equal(elements['selected-users-manual'].hidden, true);

  picker.onChange({getSelectedGroupIds: () => ['43']});
  const body = new URLSearchParams({group: elements['news-group'].value, userIds: '1 2', size: '20'});
  assert.equal(window.AuroraSelectedUsers.serializeSource(body), true);
  assert.equal(body.get('group'), '43');
  assert.equal(body.get('userIds'), '');

  source.value = 'manual';
  source.change();
  assert.equal(elements['selected-users-group'].hidden, true);
  assert.equal(elements['news-size'].disabled, true);
  body.set('userIds', '1 2');
  assert.equal(window.AuroraSelectedUsers.serializeSource(body), true);
  assert.equal(body.get('group'), '');
  assert.equal(body.get('userIds'), '1 2');
});
