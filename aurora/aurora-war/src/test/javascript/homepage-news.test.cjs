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
const source = fs.readFileSync(path.resolve(__dirname,
  '../../main/webapp/look/jsp/js/homepage-news.js'), 'utf8');
const jsp = fs.readFileSync(path.resolve(__dirname,
  '../../main/webapp/WEB-INF/homepage/newsEditor.jsp'), 'utf8');

async function editor(status = 200, configured = false, publications = false, ephemeris = false, feedType = '', kind = 'skins') {
  const controls = {};
  const markup = feedType ? fs.readFileSync(path.resolve(__dirname,
    '../../main/webapp/WEB-INF/homepage/' + feedType + 'Editor.jsp'), 'utf8') : ephemeris ? fs.readFileSync(path.resolve(__dirname,
    '../../main/webapp/WEB-INF/homepage/ephemerisEditor.jsp'), 'utf8') : publications ? fs.readFileSync(path.resolve(__dirname,
    '../../main/webapp/WEB-INF/homepage/publicationsEditor.jsp'), 'utf8') : jsp;
  const renderedMarkup = kind === 'spaces' ? markup : markup.replace('id="news-include-subspaces"', '');
  for (const match of renderedMarkup.matchAll(/id="([^"]+)"/g)) {
    controls[match[1]] = {value: '', checked: false, disabled: false, handlers: {},
      dataset: {widgetType: feedType || (ephemeris ? 'ephemeris' : '')},
      type: ['news-apps', 'news-subspaces', 'news-include-subspaces', 'news-important', 'news-enabled', 'news-show-title', 'news-show-more', 'news-show-all', 'news-personal', 'news-include-today', 'news-avatar', 'news-labels-inside', 'news-period', 'news-show-when-empty'].includes(match[1]) || (feedType === 'search' && match[1] === 'news-space') ? 'checkbox' : 'text',
      addEventListener(event, callback) { this.handlers[event] = callback; }};
  }
  const location = {href: 'http://localhost/silverpeas/AuroraHomepageContent?action=newsEditor&kind=' + kind + '&owner=waves&widget=news-fourth&language=fr'};
  const calls = [];
  let start;
  const data = {visibilityGroups: "12,34", apps: true, subspaces: false, cities: "2988507|Paris", showWhenEmpty: true, emptyFragment: '/silverpeas/empty.html', mode: 'taxonomy', template: '', labelsInside: true, period: false, space: true, entries: [{label: 'Docs', url: '/docs', iconUrl: '', target: 'bottomFrame'}], userIds: '2 1', selectedUsers: [{id: '2', label: 'Alice'}, {id: '1', label: 'Bob'}], group: '12', fields: 'phone title', avatar: true, selection: 'random', maxDays: 4, personal: true, includeToday: false, title: 'Infos', zone: 'right', order: 7, source: 'quickinfo12', size: 5, importantOnly: true,
    includeSubspaces: true, showMoreNews: true, showAllNews: false, spaceId: 'WA12', showMore: true, showTitle: true, enabled: true, rendering: 'LIST', revision: 'first', csrf: 'token', configured};
  class XHR {
    constructor() { this.headers = {}; }
    open(method, url) { this.method = method; this.url = url; }
    setRequestHeader(key, value) { this.headers[key] = value; }
    send(body) {
      this.body = body;
      calls.push(this);
      this.status = this.method === 'POST' ? status : 200;
      this.responseText = JSON.stringify({...data, revision: this.method === 'POST' ? 'second' : 'first'});
      this.onload();
    }
  }
  class Multipart {
    constructor() { this.files = []; }
    append(name, file) { this.files.push({name, file}); }
  }
  vm.runInNewContext(source, {URL, URLSearchParams, FormData: Multipart, XMLHttpRequest: XHR,
    document: {getElementById(id) { return controls[id] || null; }},
    window: {auroraHomepageMessage: key => key, AuroraWidgetPreview: {submit: () => false}, AuroraSelectedUsers: {load(users) { controls.selectedUsers = users; }, configureSource() {}, serializeSource() { return true; }}, AuroraHomeShortcuts: {
      initializeVisibility(groups) { controls.visibilityGroups = groups; },
      load(entries, upload) { controls.entries = entries; controls.upload = upload; },
      serialize(body) { body.set('count', controls.entries.length); controls.entries.forEach((entry, index) => Object.keys(entry).forEach(key => body.set('entry.' + index + '.' + key, entry[key]))); }
    }, location,
      addEventListener(event, callback) { start = callback; }}});
  await start();
  return {controls, calls, location, submit: () => controls['news-form'].handlers.submit({preventDefault() {}})};
}

test('loads shared widget settings and saves application choices through session XHR with CSRF and revision', async () => {
  const {controls, calls, submit} = await editor();
  assert.equal(controls['news-source'].value, 'applications');
  assert.equal(controls['news-applications'].value, 'quickinfo12');
  assert.equal(controls['news-important'].checked, true);
  assert.equal(controls['news-applications-field'].hidden, false);
  assert.equal(controls['news-status'].textContent, 'news.les-modifications-seront-appliquees-apres-enregistrement');
  controls['news-applications'].value = 'quickinfo12  quickinfo34';
  await submit();
  const saved = calls.at(-1);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  assert.ok(saved.url.startsWith('/silverpeas/'));
  assert.match(saved.url, /widget=news-fourth/);
  const body = new URLSearchParams(saved.body);
  assert.equal(body.get('source'), 'quickinfo12 quickinfo34');
  assert.equal(body.get('revision'), 'first');
  assert.equal(body.get('rendering'), 'LIST');
  assert.equal(body.get('title'), 'Infos');
  assert.equal(body.get('zone'), 'right');
  assert.equal(body.get('order'), '7');
  await submit();
  assert.equal(new URLSearchParams(calls.at(-1).body).get('revision'), 'second');
});

test('loads and saves subspace news only for space homepages', async () => {
  const {controls, calls, submit} = await editor(200, true, false, false, '', 'spaces');
  assert.equal(controls['news-include-subspaces'].checked, true);
  controls['news-include-subspaces'].checked = false;
  await submit();
  assert.equal(new URLSearchParams(calls.at(-1).body).get('includeSubspaces'), 'false');

  const general = await editor();
  await general.submit();
  assert.equal(new URLSearchParams(general.calls.at(-1).body).has('includeSubspaces'), false);
});

test('hides application input when selecting all sources', async () => {
  const {controls, calls, submit} = await editor(200, true);
  controls['news-source'].value = '*';
  controls['news-source'].handlers.change();
  assert.equal(controls['news-applications-field'].hidden, true);
  assert.equal(controls['news-applications'].required, false);
  assert.equal(controls['news-show-title'].checked, true);
  controls['news-show-title'].checked = false;
  controls['news-enabled'].checked = false;
  await submit();
  const body = new URLSearchParams(calls.at(-1).body);
  assert.equal(body.get('source'), '*');
  assert.equal(body.get('enabled'), 'false');
  assert.equal(body.get('showTitle'), 'false');
});

test('reports conflict and keeps original revision', async () => {
  const {controls, calls, submit} = await editor(409);
  await submit();
  assert.equal(controls['news-status'].textContent, 'news.ce-bloc-a-ete-modifie-ailleurs-rechargez');
  assert.equal(controls['news-save'].disabled, false);
  await submit();
  assert.equal(new URLSearchParams(calls.at(-1).body).get('revision'), 'first');
});


test('multiple carousels initialize once each after DOM readiness', () => {
  const source = fs.readFileSync(path.resolve(__dirname,
    '../../main/webapp/look/jsp/js/homepage-news-display.js'), 'utf8');
  const position = {};
  const controls = {hidden: true, querySelector: () => position};
  const sliders = [false, true].map(manual => ({values: {}, calls: 0, children: [{}, {}],
    dataset: {manual: String(manual)},
    parentElement: {querySelector: () => controls},
    data(key, value) { if (value !== undefined) this.values[key] = value; return this.values[key]; },
    responsiveSlides(options) {
      assert.equal(options.pager, !manual);
      assert.equal(options.auto, !manual);
      assert.equal(options.navContainer, manual && controls);
      this.changeSlide = options.before;
      this.calls++;
    }}));
  const pending = [];
  const jquery = target => {
    if (typeof target === 'function') { pending.push(target); return; }
    if (typeof target !== 'string') return target;
    assert.equal(target, '.homepage-news-carousel .rslides');
    return {each(callback) { sliders.forEach(slider => callback.call(slider)); }};
  };
  const context = {whenSilverpeasReady: callback => callback(), $: jquery};
  vm.runInNewContext(source, context);
  vm.runInNewContext(source, context);
  assert.equal(sliders[0].calls, 0);
  pending.forEach(callback => callback());
  assert.deepEqual(sliders.map(slider => slider.calls), [1, 1]);
  assert.deepEqual(sliders[0].children.map(slide => slide.inert), [false, true]);
  sliders[0].changeSlide(1);
  assert.deepEqual(sliders[0].children.map(slide => slide.inert), [true, false]);
  assert.deepEqual(sliders[1].children.map(slide => slide.inert), [false, true]);
  assert.equal(controls.hidden, false);
  assert.equal(position.textContent, '1 / 2');
  sliders[1].changeSlide(1);
  assert.equal(position.textContent, '2 / 2');
});

test('news buttons are independent and persist explicit hidden values', async () => {
  const {controls, calls, submit} = await editor();
  assert.equal(controls['news-show-more'].checked, true);
  assert.equal(controls['news-show-all'].checked, false);
  controls['news-show-more'].checked = false;
  controls['news-show-all'].checked = true;
  await submit();
  const body = new URLSearchParams(calls.at(-1).body);
  assert.equal(body.get('showMoreNews'), 'false');
  assert.equal(body.get('showAllNews'), 'true');
});

test('publications use the shared editor transport and placement with their own settings', async () => {
  const {controls, calls, submit} = await editor(200, true, true);
  assert.match(calls[0].url, /action=loadPublications/);
  assert.equal(controls['news-space'].value, 'WA12');
  assert.equal(controls['news-zone'].value, 'right');
  controls['news-space'].value = '';
  controls['news-size'].value = 8;
  controls['news-show-more'].checked = false;
  await submit();
  assert.match(calls.at(-1).url, /action=savePublications/);
  const body = new URLSearchParams(calls.at(-1).body);
  assert.equal(body.get('spaceId'), '');
  assert.equal(body.get('size'), '8');
  assert.equal(body.get('showMore'), 'false');
  assert.equal(body.get('zone'), 'right');
  assert.equal(body.get('revision'), 'first');
});

test('ephemeris editor saves common placement and visibility through protected transport', async () => {
  const {controls, calls, submit} = await editor(200, false, false, true);
  assert.match(calls[0].url, /action=loadEphemeris/);
  controls['news-title'].value = 'Aujourd’hui';
  controls['news-zone'].value = 'main';
  controls['news-order'].value = 18;
  controls['news-enabled'].checked = false;
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /action=saveEphemeris/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  const body = new URLSearchParams(saved.body);
  assert.equal(body.get('title'), 'Aujourd’hui');
  assert.equal(body.get('zone'), 'main');
  assert.equal(body.get('order'), '18');
  assert.equal(body.get('enabled'), 'false');
  assert.equal(body.get('revision'), 'first');
  assert.equal(body.has('source'), false);
});

for (const type of ['events', 'rss']) {
  test(type + ' editor saves source, placement and specific settings with CSRF and revision', async () => {
    const {controls, calls, submit} = await editor(200, true, false, false, type);
    assert.equal(controls['news-save'].disabled, false);
    controls['news-source'].value = type === 'events' ? ' almanach12   almanach34 ' : ' rssAgregator12 ';
    controls['news-zone'].value = 'main';
    controls['news-enabled'].checked = false;
    if (type === 'events') {
      assert.equal(controls['news-personal'].checked, true);
      assert.equal(controls['news-include-today'].checked, false);
      controls['news-max-days'].value = 5;
    } else { controls['news-rendering'].value = 'tabs'; }
    await submit();
    const saved = calls.at(-1);
    assert.match(saved.url, new RegExp('action=save' + (type === 'events' ? 'Events' : 'Rss')));
    assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
    const body = new URLSearchParams(saved.body);
    assert.equal(body.get('revision'), 'first');
    assert.equal(body.get('zone'), 'main');
    assert.equal(body.get('enabled'), 'false');
    assert.equal(body.get('source'), type === 'events' ? 'almanach12 almanach34' : 'rssAgregator12');
    if (type === 'events') {
      assert.equal(body.get('maxDays'), '5');
      assert.equal(body.get('personal'), 'true');
      assert.equal(body.get('includeToday'), 'false');
    } else { assert.equal(body.get('rendering'), 'tabs'); }
  });
}

for (const type of ['faq', 'users']) {
  test(type + ' editor saves normalized settings with placement, CSRF and revision', async () => {
    const {controls, calls, submit} = await editor(200, true, false, false, type);
    assert.equal(controls['news-save'].disabled, false);
    assert.match(calls[0].url, new RegExp('action=load' + (type === 'faq' ? 'Faq' : 'Users')));
    controls['news-size'].value = '3';
    controls['news-zone'].value = 'right';
    controls['news-enabled'].checked = false;
    if (type === 'faq') {
      controls['news-source'].value = ' questionReply12 ';
      controls['news-selection'].value = 'first';
    } else {
      assert.equal(controls['news-avatar'].checked, true);
      controls['news-group'].value = ' 34 ';
      controls['news-fields'].value = ' phone   title ';
      controls['news-avatar'].checked = false;
    }
    await submit();
    const saved = calls.at(-1);
    assert.match(saved.url, new RegExp('action=save' + (type === 'faq' ? 'Faq' : 'Users')));
    assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
    const body = new URLSearchParams(saved.body);
    assert.equal(body.get('revision'), 'first');
    assert.equal(body.get('size'), '3');
    assert.equal(body.get('zone'), 'right');
    assert.equal(body.get('enabled'), 'false');
    if (type === 'faq') {
      assert.equal(body.get('source'), 'questionReply12');
      assert.equal(body.get('selection'), 'first');
    } else {
      assert.equal(body.get('group'), '34');
      assert.equal(body.get('fields'), 'phone title');
      assert.equal(body.get('avatar'), 'false');
    }
  });
}

test('subscriptions editor saves the limit and more link without an administrator-defined source', async () => {
  const {controls, calls, submit} = await editor(200, true, false, false, 'subscriptions');
  assert.equal(controls['news-save'].disabled, false);
  assert.match(calls[0].url, /action=loadSubscriptions/);
  controls['news-size'].value = '8';
  controls['news-zone'].value = 'right';
  controls['news-show-more'].checked = false;
  controls['news-enabled'].checked = true;
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /action=saveSubscriptions/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  const body = new URLSearchParams(saved.body);
  assert.equal(body.get('size'), '8');
  assert.equal(body.get('showMore'), 'false');
  assert.equal(body.get('zone'), 'right');
  assert.equal(body.get('revision'), 'first');
  assert.equal(body.has('source'), false);
});

test('home shortcuts editor loads ordered entries and sends them with protected common placement', async () => {
  const {controls, calls, submit} = await editor(200, true, false, false, 'shortcuts');
  assert.equal(controls['news-save'].disabled, false);
  assert.match(calls[0].url, /action=loadShortcuts/);
  assert.equal(controls.visibilityGroups, '12,34');
  assert.equal(controls.entries[0].target, 'bottomFrame');
  controls.entries[0].label = 'Autres documents';
  controls['news-zone'].value = 'right';
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /action=saveShortcuts/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  const body = new URLSearchParams(saved.body);
  assert.equal(body.get('count'), '1');
  assert.equal(body.get('entry.0.label'), 'Autres documents');
  assert.equal(body.get('entry.0.target'), 'bottomFrame');
  assert.equal(body.get('zone'), 'right');
  assert.equal(body.get('revision'), 'first');
  assert.equal(body.has('source'), false);
});


test('one search editor switches modes and saves all options with CSRF and revision', async () => {
  const {controls, calls, submit} = await editor(200, true, false, false, 'search');
  assert.match(calls[0].url, /action=loadSearch/);
  assert.equal(controls['search-advanced-settings'].hidden, true);
  controls['news-mode'].value = 'advanced';
  controls['news-mode'].handlers.change();
  assert.equal(controls['news-template'].required, true);
  assert.equal(controls['search-taxonomy-settings'].hidden, true);
  controls['news-template'].value = ' documents.xml ';
  controls['news-period'].checked = true;
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /action=saveSearch/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  const body = new URLSearchParams(saved.body);
  assert.equal(body.get('mode'), 'advanced');
  assert.equal(body.get('template'), 'documents.xml');
  assert.equal(body.get('period'), 'true');
  assert.equal(body.get('labelsInside'), 'true');
  assert.equal(body.get('revision'), 'first');
});

test('personal bookmarks load and save empty-state options with CSRF and fresh revision', async () => {
  const {controls, calls, submit} = await editor(200, false, false, false, 'bookmarks');
  assert.match(calls[0].url, /action=loadBookmarks/);
  assert.equal(controls['news-show-when-empty'].checked, true);
  controls['news-show-when-empty'].checked = false;
  controls['news-empty-fragment'].value = '  /silverpeas/empty.html  ';
  await submit();
  assert.match(calls.at(-1).url, /action=saveBookmarks/);
  assert.equal(calls.at(-1).headers['X-Aurora-CSRF'], 'token');
  const body = new URLSearchParams(calls.at(-1).body);
  assert.equal(body.get('showWhenEmpty'), 'false');
  assert.equal(body.get('emptyFragment'), '/silverpeas/empty.html');
  assert.equal(body.get('revision'), 'first');
});

test('weather editor saves placement only and leaves cities in server properties', async () => {
  const {controls, calls, submit} = await editor(200, true, false, false, 'weather');
  assert.match(calls[0].url, /action=loadWeather/);
  assert.equal(controls['news-cities'], undefined);
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /action=saveWeather/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  assert.equal(new URLSearchParams(saved.body).has('cities'), false);
});


for (const status of [200, 400, 409, 403]) {
  test('save status ' + status + ' returns to management only on success', async () => {
    const ui = await editor(status, true, false, true);
    await ui.submit();
    const target = new URL(ui.location.href);
    assert.equal(target.searchParams.get('action'), status === 200 ? 'manage' : 'newsEditor');
    assert.equal(target.searchParams.get('kind'), 'skins');
    assert.equal(target.searchParams.get('owner'), 'waves');
    assert.equal(target.searchParams.get('language'), 'fr');
    if (status !== 200) {
      assert.ok(ui.controls['news-status'].textContent);
      assert.equal(ui.controls['news-save'].disabled, false);
    }
  });
}

test('shortcut upload sends multipart with CSRF and preserves context without saving configuration', async () => {
  const {controls, calls, location} = await editor(200, true, false, false, 'shortcuts');
  await controls.upload({name: 'icon.png', size: 1024});
  const uploaded = calls.at(-1);
  assert.match(uploaded.url, /action=upload/);
  assert.match(uploaded.url, /owner=waves/);
  assert.equal(uploaded.headers['X-Aurora-CSRF'], 'token');
  assert.equal(uploaded.headers['Content-Type'], undefined);
  assert.equal(uploaded.body.files[0].name, 'image');
  assert.equal(controls['news-save'].disabled, false);
  assert.match(location.href, /action=newsEditor/);
  const count = calls.length;
  await assert.rejects(controls.upload({size: 5242881}), {message: "news.uploadTooLarge"});
  assert.equal(calls.length, count);
});

test('navigation editor saves independent application and subspace options', async () => {
  const {controls, calls, submit} = await editor(200, true, false, false, 'navigation');
  assert.match(calls[0].url, /action=loadNavigation/);
  assert.equal(controls['news-apps'].checked, true);
  assert.equal(controls['news-subspaces'].checked, false);
  controls['news-apps'].checked = false;
  controls['news-subspaces'].checked = true;
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /action=saveNavigation/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  assert.equal(new URLSearchParams(saved.body).get('apps'), 'false');
  assert.equal(new URLSearchParams(saved.body).get('subspaces'), 'true');
});


test('selected users editor loads choices and saves ids with revision and CSRF', async () => {
  const {controls, calls, submit, location} = await editor(200, true, false, false, 'selectedUsers');
  assert.equal(controls.selectedUsers.length, 2);
  assert.equal(controls['news-user-ids'].value, '2 1');
  controls['news-user-ids'].value = '2';
  controls['news-presentation'].value = 'tiles';
  await submit();
  const saved = calls.at(-1);
  assert.match(saved.url, /saveSelectedUsers/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  assert.equal(new URLSearchParams(saved.body).get('userIds'), '2');
  assert.equal(new URLSearchParams(saved.body).get('presentation'), 'tiles');
  assert.equal(new URLSearchParams(saved.body).get('revision'), 'first');
  assert.match(location.href, /action=manage/);
});
