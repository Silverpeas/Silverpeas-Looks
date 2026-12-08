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
const path = require('node:path');
const vm = require('node:vm');
const source = fs.readFileSync(path.resolve(__dirname, '../../main/webapp/look/jsp/js/homepage-image.js'), 'utf8');
const markup = fs.readFileSync(path.resolve(__dirname, '../../main/webapp/WEB-INF/homepage/imageEditor.jsp'), 'utf8');
const name = '12345678-1234-1234-1234-123456789abc.png';

async function editor({image = '', loadStatus = 200, uploadStatus = 200, saveStatus = 200, kind = 'spaces'} = {}) {
  const controls = {};
  for (const [, id] of markup.matchAll(/id="([^"]+)"/g)) {
    controls[id] = {value: '', checked: false, disabled: ['news-save', 'image-file'].includes(id), files: [], handlers: {}, style: new Map(),
      type: id === 'news-enabled' ? 'checkbox' : 'text',
      addEventListener(event, callback) { this.handlers[event] = callback; }};
  }
  for (const control of Object.values(controls)) {
    control.style.setProperty = control.style.set.bind(control.style);
  }
  const calls = [];
  const location = {href: `http://localhost/silverpeas/AuroraHomepageContent?action=imageEditor&kind=${kind}&owner=WA1&widget=image-one&language=fr`};
  class FormData {
    constructor() { this.entries = {}; }
    append(key, value) { this.entries[key] = value; }
  }
  class XHR {
    constructor() { this.headers = {}; }
    open(method, url) { this.method = method; this.url = url; }
    setRequestHeader(key, value) { this.headers[key] = value; }
    send(body) {
      this.body = body;
      calls.push(this);
      const action = new URL(this.url, location.href).searchParams.get('action');
      this.status = action === 'loadImage' ? loadStatus : action === 'upload' ? uploadStatus : saveStatus;
      this.responseText = JSON.stringify(action === 'upload'
        ? {url: `/silverpeas/AuroraHomepageContent?action=asset&name=${name}`}
        : {image, alt: 'Un paysage', url: '/docs', target: '_blank', title: 'Illustration',
          zone: 'right', order: 4, enabled: true, revision: 'r1', csrf: 'token'});
      this.onload();
    }
  }
  let start;
  vm.runInNewContext(source, {URL, URLSearchParams, FormData, XMLHttpRequest: XHR,
    document: {getElementById: id => controls[id]},
    window: {auroraHomepageMessage: (key, status) => status ? key + ":" + status : key,
      AuroraWidgetPreview: {submit: () => false}, location, addEventListener(event, callback) { start = callback; }}});
  await start();
  return {controls, calls, location, upload: async (size = 200) => {
    controls['image-file'].files = [{size, type: 'image/png'}];
    await controls['image-file'].handlers.change();
  }, submit: () => controls['news-form'].handlers.submit({preventDefault() {}})};
}

test('new image requires upload then saves scoped filename, layout, link, CSRF and revision and closes editor', async () => {
  const e = await editor();
  assert.equal(e.controls['news-save'].disabled, true);
  await e.submit();
  assert.equal(e.calls.length, 1);
  await e.upload();
  assert.equal(e.controls['image-name'].value, name);
  assert.equal(e.controls['news-save'].disabled, false);
  assert.match(e.controls['image-preview'].src, /kind=spaces&owner=WA1&widget=image-one/);
  assert.match(e.controls['image-preview'].src, /action=asset/);
  assert.equal(e.calls[1].headers['X-Aurora-CSRF'], 'token');
  assert.equal(e.calls[1].body.entries.image.size, 200);
  e.controls['news-enabled'].checked = false;
  await e.submit();
  const saved = e.calls.at(-1);
  const body = new URLSearchParams(saved.body);
  assert.match(saved.url, /action=saveImage/);
  assert.equal(saved.headers['X-Aurora-CSRF'], 'token');
  assert.equal(body.get('image'), name);
  assert.equal(body.get('alt'), 'Un paysage');
  assert.equal(body.get('target'), '_blank');
  assert.equal(body.get('zone'), 'right');
  assert.equal(body.get('enabled'), 'false');
  assert.equal(body.get('revision'), 'r1');
  assert.match(e.location.href, /action=manage/);
  assert.match(e.location.href, /kind=spaces/);
});

test('existing image can be edited on general homepage without uploading again', async () => {
  const e = await editor({image: name, kind: 'skins'});
  assert.equal(e.controls['image-preview-frame'].hidden, false);
  assert.equal(e.controls['news-save'].disabled, false);
  await e.submit();
  assert.equal(e.calls.length, 2);
  assert.match(e.location.href, /kind=skins/);
});

test('display options update the preview and are saved with the image', async () => {
  const e = await editor({image: name});
  const select = (id, value) => {
    const input = e.controls['image-' + id];
    input.value = value;
    input.handlers.change();
  };
  assert.equal(e.controls['image-crop-controls'].disabled, true);
  assert.equal(e.controls['image-crop-requirements'].hidden, false);
  select('width', 'full');
  assert.equal(e.controls['image-alignment-field'].hidden, true);
  select('width', 'half');
  select('alignment', 'center');
  select('ratio', 'landscape');
  select('fit', 'cover');
  assert.equal(e.controls['image-alignment-field'].hidden, false);
  assert.equal(e.controls['image-fit-field'].hidden, false);
  assert.match(e.controls['image-preview-frame'].className,
    /image-width-half image-align-center image-ratio-landscape image-fit-cover/);
  assert.equal(e.controls['image-crop-controls'].disabled, false);
  assert.equal(e.controls['image-crop-requirements'].hidden, true);
  const zoom = e.controls['image-crop-zoom'];
  zoom.value = '150';
  zoom.handlers.input();
  assert.equal(e.controls['image-preview-frame'].style.get('--image-crop-zoom'), '150%');
  e.controls['image-crop-reset'].handlers.click();
  assert.equal(zoom.value, '100');
  zoom.value = '160';
  e.controls['image-pixel-width'].value = '640';
  e.controls['image-pixel-height'].value = '360';
  e.controls['image-pixel-height'].handlers.input();
  assert.equal(e.controls['image-ratio-field'].hidden, true);
  assert.match(e.controls['image-preview-frame'].className, /image-pixel-width image-pixel-height/);
  await e.submit();
  const body = new URLSearchParams(e.calls.at(-1).body);
  assert.equal(body.get('cropZoom'), '160');
  assert.equal(body.get('pixelWidth'), '640');
  assert.equal(body.get('pixelHeight'), '360');
  assert.equal(body.get('width'), 'half');
  assert.equal(body.get('alignment'), 'center');
  assert.equal(body.get('ratio'), 'landscape');
  assert.equal(body.get('fit'), 'cover');
  assert.equal(body.get('cropX'), '50');
});

test('oversize image is rejected locally and failed replacement keeps previous image', async () => {
  const e = await editor({image: name, uploadStatus: 413});
  await e.upload(5242881);
  assert.equal(e.calls.length, 1);
  assert.equal(e.controls['news-status'].textContent, 'image.uploadTooLarge');
  await e.upload();
  assert.equal(e.controls['image-name'].value, name);
  assert.equal(e.controls['news-save'].disabled, false);
  assert.equal(e.controls['news-status'].textContent, 'image.operation-impossible-0:413');
});

test('stale revision leaves form open and load failure prevents writes', async () => {
  const stale = await editor({image: name, saveStatus: 409});
  await stale.submit();
  assert.equal(stale.controls['news-status'].textContent, 'image.ce-bloc-a-ete-modifie-ailleurs-rechargez');
  assert.match(stale.location.href, /action=imageEditor/);
  const failed = await editor({loadStatus: 403});
  await failed.upload();
  await failed.submit();
  assert.equal(failed.calls.length, 1);
  assert.equal(failed.controls['news-save'].disabled, true);
  assert.equal(failed.controls['image-file'].disabled, true);
});
