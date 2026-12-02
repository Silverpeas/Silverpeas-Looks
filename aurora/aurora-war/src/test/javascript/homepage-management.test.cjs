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
const auroraHomepageMessage = key => key;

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
    window: {auroraHomepageMessage, location: {reload: () => { state.reloads++; }}},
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

test('initializes zoning and marks the exact widget insertion point', () => {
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
  let zones = [];
  const previewClicks = [];
  const preview = {
    dataset: {},
    replaceChildren(value) { this.layout = value; },
    querySelectorAll: selector => selector === '[data-preview-zone]' ? zones : [],
    addEventListener(name, callback) {
      if (name === 'click') { previewClicks.push(callback); }
      else { this[name] = callback; }
    }
  };
  const template = {
    dataset: {layoutPreset: 'two-columns', rowGap: 'WIDE', columnGap: 'TIGHT'},
    content: {cloneNode: () => layout}
  };
  const catalogButton = {addEventListener(name, callback) { this[name] = callback; }};
  const catalog = {showModal() {}, querySelector: () => ({})};
  const tile = zones => ({
    dataset: {widgetZones: zones},
    href: 'http://localhost/AuroraHomepageContent?action=extensionEditor',
    removeAttribute() {}
  });
  const unrestricted = tile('');
  const extension = tile('main banner');
  const management = {
    dataset: {layoutRevision: 'revision'},
    addEventListener() {},
    querySelectorAll: selector => ({
      'template[data-layout-preset]': [template],
      '[data-category]': [unrestricted, extension]
    })[selector] || [],
    querySelector: selector => ({
      'form.homepage-layout-form': {dataset: {}, querySelector: () => appearance},
      'form[data-active-preset]': layoutForm,
      '.homepage-widget-source': {content: {cloneNode: () => ({querySelectorAll: () => []})}},
      '.homepage-layout-preview': preview,
      '#homepage-widget-catalog': catalog,
      '[data-open-catalog]': catalogButton,
      '.homepage-delete-dialog': {addEventListener() {}},
      '.homepage-delete-status': {}
    })[selector]
  };

  vm.runInNewContext(source, {
    whenSilverpeasReady: callback => callback(),
    document: {querySelector: () => management, createElement: () => ({})},
    URL,
    window: {auroraHomepageMessage, addEventListener() {}}
  });

  assert.equal(preview.layout, layout);
  assert.deepEqual(preview.dataset, {rowGap: 'WIDE', columnGap: 'TIGHT'});
  assert.equal(preset.value, 'two-columns');
  assert.equal(appearance.value, 'aurora-dark');
  assert.equal(save.disabled, true);

  function openZone(zone) {
    const button = {
      dataset: {addToZone: zone},
      closest: () => ({dataset: {previewZone: zone}})
    };
    const event = {target: {closest: selector => selector === '[data-add-to-zone]' ? button : null}};
    previewClicks.forEach(click => click(event));
  }
  openZone('right');
  assert.equal(unrestricted.hidden, false);
  assert.equal(extension.hidden, true);
  openZone('banner');
  assert.equal(extension.hidden, false);
  assert.equal(new URL(extension.href).searchParams.get('targetZone'), 'banner');
  catalogButton.click();
  assert.equal(new URL(extension.href).searchParams.has('targetZone'), false);

  function zone(id) {
    const list = {
      children: [],
      insertBefore(card, before) {
        const oldList = card.parentElement;
        oldList.children.splice(oldList.children.indexOf(card), 1);
        this.children.splice(before ? this.children.indexOf(before) : this.children.length, 0, card);
        card.parentElement = this;
      }
    };
    return {list, dataset: {previewZone: id}, querySelector: selector =>
      selector === 'ul' ? list : {textContent: id}};
  }
  function card(zone, top) {
    const widget = {
      dataset: {widget: String(top)},
      classList: new Set(),
      parentElement: zone.list,
      getBoundingClientRect: () => ({top, height: 30}),
      querySelector: () => ({replaceChildren() {}, append() {}})
    };
    widget.classList.remove = name => widget.classList.delete(name);
    zone.list.children.push(widget);
    return widget;
  }
  const origin = zone('origin');
  const destination = zone('destination');
  const empty = zone('empty');
  const dragged = card(origin, 10);
  const first = card(destination, 20);
  const second = card(destination, 60);
  zones = [origin, destination, empty];

  const start = () => preview.dragstart({
    target: {closest: () => ({closest: () => dragged})},
    dataTransfer: {setData() {}}
  });
  const point = (zone, clientY) => ({
    target: {closest: () => zone}, clientY, dataTransfer: {}, preventDefault() {}
  });
  start();
  preview.dragover(point(destination, 10));
  assert.equal(first.dataset.dropPosition, 'before');
  preview.dragover(point(destination, 55));
  assert.equal(first.dataset.dropPosition, undefined);
  assert.equal(second.dataset.dropPosition, 'before');
  preview.dragover(point(destination, 90));
  assert.equal(second.dataset.dropPosition, 'after');
  preview.dragover(point(empty, 20));
  assert.equal(second.dataset.dropPosition, undefined);
  assert.equal(destination.dataset.dropTarget, undefined);
  assert.equal(empty.dataset.dropTarget, 'empty');
  preview.dragleave({relatedTarget: null});
  assert.equal(empty.dataset.dropTarget, undefined);
  preview.dragover(point(destination, 55));
  preview.drop(point(destination, 55));
  assert.deepEqual(destination.list.children, [first, dragged, second]);
  assert.equal(second.dataset.dropPosition, undefined);
  assert.equal(dragged.classList.has('homepage-dragging'), false);
  start();
  preview.dragover(point(empty, 20));
  preview.dragend();
  assert.equal(empty.dataset.dropTarget, undefined);
  assert.equal(dragged.classList.has('homepage-dragging'), false);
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

test('suggests available groups and saves the order set by keyboard or pointer', () => {
  function control() {
    return {
      addEventListener(name, callback) { this[name] = callback; },
      setAttribute(name, value) { this[name] = value; },
      removeAttribute(name) { delete this[name]; },
      focus() {}
    };
  }
  const option = (id, name) => ({
    ...control(), id: `option-${id}`, dataset: {groupId: id, name}, scrollIntoView() {}
  });
  const agents = option('1', 'Agents');
  const schools = option('2', 'Écoles');
  const humanResources = option('3', 'RH');
  const suggestions = {...control(), hidden: true, children: [agents, schools, humanResources]};
  const search = {...control(), value: ''};
  const status = {};
  const save = {};
  const input = {};
  const list = {
    ...control(), children: [], append(row) { this.children.push(row); }, setPointerCapture() {}
  };
  function row(id, textContent) {
    const name = {textContent};
    const item = {
      ...control(), dataset: {groupId: id}, parentElement: list,
      get previousElementSibling() { return list.children[list.children.indexOf(this) - 1]; },
      get nextElementSibling() { return list.children[list.children.indexOf(this) + 1]; },
      before(other) { other.remove(); list.children.splice(list.children.indexOf(this), 0, other); },
      after(other) { other.remove(); list.children.splice(list.children.indexOf(this) + 1, 0, other); },
      remove() { list.children.splice(list.children.indexOf(this), 1); },
      getBoundingClientRect: () => ({top: 0, height: 40}),
      closest: () => item
    };
    const buttons = Object.fromEntries(['move', 'remove'].map(action =>
      [action, {...control(), closest: () => item}]));
    item.querySelector = selector => selector === '[data-group-name]' ? name
        : buttons[selector.split('"')[1]];
    return item;
  }

  const defaultPage = row(undefined, 'Accueil par défaut');
  const first = row('1', 'Agents');
  list.append(defaultPage);
  list.append(first);
  const form = {
    elements: {groups: input},
    querySelector: selector => ({
      '.homepage-audience-priorities': list, '#homepage-group-suggestions': suggestions,
      '#homepage-group-search': search,
      '[data-group-status]': status, '[type="submit"]': save,
      '[data-group-row]': {content: {firstElementChild: {cloneNode: () => row('', '')}}}
    })[selector]
  };
  const management = {
    querySelector: selector => ({
      '.homepage-audience-form': form, '.homepage-delete-dialog': control()
    })[selector],
    querySelectorAll: () => [],
    addEventListener() {}
  };
  vm.runInNewContext(source, {
    whenSilverpeasReady: callback => callback(),
    document: {querySelector: () => management, elementFromPoint: () => first},
    window: {auroraHomepageMessage}
  });

  const key = (key, target) => ({key, target, preventDefault() {}});
  const visible = () => suggestions.children.filter(item => !item.hidden);
  assert.equal(input.value, '1');
  assert.equal(save.disabled, true);
  search.value = 'ecol';
  search.input();
  assert.equal(suggestions.hidden, false);
  assert.deepEqual(visible(), [schools]);
  search.keydown(key('ArrowDown'));
  assert.equal(search['aria-activedescendant'], schools.id);
  search.keydown(key('Escape'));
  assert.equal(suggestions.hidden, true);
  assert.equal(search['aria-activedescendant'], undefined);
  search.keydown(key('ArrowDown'));
  search.keydown(key('Enter'));
  assert.equal(input.value, '1,2');
  assert.equal(save.disabled, false);
  search.value = 'ecol';
  search.input();
  assert.equal(suggestions.hidden, true);
  assert.equal(status.textContent, "management.aucun-groupe-disponible");

  const added = list.children[2];
  const handle = {closest: selector => added.querySelector(selector)};
  const pointer = {target: handle, pointerId: 1, button: 0, isPrimary: true, clientY: 5};
  list.pointerdown(pointer);
  list.pointermove(pointer);
  assert.equal(first['data-group-drop'], 'before');
  list.pointerup(pointer);
  list.lostpointercapture(pointer);
  assert.equal(first['data-group-drop'], undefined);
  assert.equal(input.value, '2,1');
  list.keydown(key('ArrowUp', handle));
  assert.equal(list.children[0], defaultPage);
  assert.equal(status.textContent, "management.0-priorite-1");
  list.keydown(key('ArrowDown', handle));
  assert.equal(input.value, '1,2');
  list.click({target: handle});
  assert.equal(input.value, '1');
  assert.equal(save.disabled, true);
  search.input();
  assert.deepEqual(visible(), [schools]);
  suggestions.click({target: {closest: () => schools}});
  assert.equal(input.value, '1,2');
});


const previewSource = fs.readFileSync(
    'aurora/aurora-war/src/main/webapp/look/jsp/js/homepage-widget-preview.js', 'utf8');

function previewTab(query, navigationType) {
  const channelId = 'c0dd59d9-d851-4885-a682-5cb781b03c32';
  const base = 'http://localhost/silverpeas/look/jsp/Main.jsp';
  const hash = '#aurora-layout-preview=' + channelId;
  const location = new URL(base + query + hash);
  const state = {};
  let requests = 0;
  location.replace = url => { state.redirect = url; };
  vm.runInNewContext(previewSource, {
    URL, URLSearchParams,
    document: {addEventListener() {}},
    window: {
      location, BroadcastChannel: true, addEventListener() {},
      crypto: {randomUUID: () => 'request-' + ++requests},
      performance: {getEntriesByType: () => [{type: navigationType}]}
    },
    BroadcastChannel: class {
      constructor(name) { assert.equal(name, 'aurora-layout-preview:' + channelId); }
      addEventListener(type, receive) { state.receive = data => receive({data}); }
      postMessage(data) { state.sent = data; }
    }
  });
  return {state, draftUrl: base + '?auroraWidgetPreview=fresh' + hash};
}

test('opening a global preview or reloading a draft requests the current editor state', () => {
  for (const [query, navigation] of [
    ['?auroraHomepagePreview=waves', 'navigate'],
    ['?auroraWidgetPreview=old', 'reload']
  ]) {
    const {state, draftUrl} = previewTab(query, navigation);
    assert.equal(state.sent.type, 'refresh');
    state.receive({type: 'preview', requestId: 'other', url: draftUrl});
    assert.equal(state.redirect, undefined);
    state.receive({type: 'preview', requestId: state.sent.requestId, url: draftUrl});
    assert.equal(state.redirect, draftUrl);
  }
});

test('loading a newly generated draft does not restart the refresh', () => {
  const {state} = previewTab('?auroraWidgetPreview=fresh', 'navigate');
  assert.equal(state.sent, undefined);
});


test('an open draft requests a refresh when the editor changes the layout', () => {
  const {state, draftUrl} = previewTab('?auroraWidgetPreview=old', 'navigate');
  state.receive({type: 'layout-changed'});
  const oldRequest = state.sent.requestId;
  state.receive({type: 'layout-changed'});
  assert.equal(state.sent.type, 'refresh');
  assert.notEqual(state.sent.requestId, oldRequest);
  state.receive({type: 'preview', requestId: oldRequest, url: draftUrl});
  assert.equal(state.redirect, undefined);
  state.receive({type: 'preview', requestId: state.sent.requestId, url: draftUrl});
  assert.equal(state.redirect, draftUrl);
});
