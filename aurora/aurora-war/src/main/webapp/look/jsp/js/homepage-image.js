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
window.addEventListener('DOMContentLoaded', async () => {
  const form = document.getElementById('news-form');
  const save = document.getElementById('news-save');
  const status = document.getElementById('news-status');
  const file = document.getElementById('image-file');
  const preview = document.getElementById('image-preview');
  const frame = document.getElementById('image-preview-frame');
  const cropTools = document.getElementById('image-crop-tools');
  const cropControls = document.getElementById('image-crop-controls');
  const cropRequirements = document.getElementById('image-crop-requirements');
  const cropDefaults = {cropX: '50', cropY: '50', cropZoom: '100'};
  const pixelDefaults = {pixelWidth: '', pixelHeight: ''};
  const displayDefaults = {width: 'original', alignment: 'left', ratio: 'original', fit: 'contain'};
  const fields = {title: 'news-title', zone: 'news-zone', order: 'news-order',
    showTitle: 'news-show-title', enabled: 'news-enabled', image: 'image-name', alt: 'image-alt', url: 'image-url', target: 'image-target',
    width: 'image-width', alignment: 'image-alignment', ratio: 'image-ratio', fit: 'image-fit',
    cropX: 'image-crop-x', cropY: 'image-crop-y', cropZoom: 'image-crop-zoom',
    pixelWidth: 'image-pixel-width', pixelHeight: 'image-pixel-height'};
  const control = key => document.getElementById(fields[key]);
  const endpoint = action => {
    const url = new URL(window.location.href);
    url.searchParams.set('action', action);
    return url;
  };
  const request = (action, body, csrf) => new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    const url = endpoint(action);
    xhr.open(body ? 'POST' : 'GET', url.pathname + url.search);
    if (body) {
      if (!(body instanceof FormData)) {
        xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
      }
      xhr.setRequestHeader('X-Aurora-CSRF', csrf);
    }
    xhr.onload = () => {
      if (xhr.status !== 200) {
        reject(new Error(xhr.status === 409 ? window.auroraHomepageMessage("image.ce-bloc-a-ete-modifie-ailleurs-rechargez")
          : window.auroraHomepageMessage("image.operation-impossible-0", xhr.status)));
        return;
      }
      try { resolve(JSON.parse(xhr.responseText)); }
      catch (error) { reject(new Error(window.auroraHomepageMessage("image.reponse-invalide-verifiez-votre-session"))); }
    };
    xhr.onerror = () => reject(new Error(window.auroraHomepageMessage("image.impossible-de-joindre-le-serveur")));
    xhr.ontimeout = () => reject(new Error(window.auroraHomepageMessage("image.le-serveur-ne-repond-pas")));
    xhr.timeout = 60000;
    xhr.send(body instanceof URLSearchParams ? body.toString() : body || null);
  });
  const refreshDisplay = () => {
    const width = control('width').value;
    const alignment = control('alignment').value;
    const ratio = control('ratio').value;
    const fit = control('fit').value;
    const pixelWidth = control('pixelWidth').value;
    const pixelHeight = control('pixelHeight').value;
    const hasPixelFrame = pixelWidth && pixelHeight;
    document.getElementById('image-alignment-field').hidden = width === 'full' && !pixelWidth;
    document.getElementById('image-ratio-field').hidden = Boolean(hasPixelFrame);
    const hasFrame = ratio !== 'original' || hasPixelFrame;
    document.getElementById('image-fit-field').hidden = !hasFrame;
    const canCrop = Boolean(control('image').value) && Boolean(hasFrame) && fit === 'cover';
    cropControls.disabled = !canCrop;
    cropControls.hidden = !canCrop;
    cropRequirements.hidden = canCrop;
    Object.keys(cropDefaults).forEach(key => {
      const cssName = '--image-crop-' + key.slice(4).toLowerCase();
      frame.style.setProperty(cssName, control(key).value + '%');
    });
    frame.className = `homepage-image-frame image-width-${width} image-align-${alignment} image-ratio-${ratio} image-fit-${fit}`;
    frame.style.setProperty('--image-pixel-width', pixelWidth);
    frame.style.setProperty('--image-pixel-height', pixelHeight);
    if (pixelWidth) { frame.className += ' image-pixel-width'; }
    if (pixelHeight) { frame.className += ' image-pixel-height'; }
  };
  Object.keys(displayDefaults).forEach(key => control(key).addEventListener('change', refreshDisplay));
  Object.keys({...cropDefaults, ...pixelDefaults}).forEach(key =>
    control(key).addEventListener('input', refreshDisplay));
  const resetCrop = () => {
    Object.entries(cropDefaults).forEach(([key, value]) => { control(key).value = value; });
    refreshDisplay();
  };
  document.getElementById('image-crop-reset').addEventListener('click', resetCrop);
  preview.addEventListener('dragstart', event => event.preventDefault());
  let drag;
  frame.addEventListener('pointerdown', event => {
    if (cropControls.disabled || !cropTools.open || event.button !== 0 || !preview.naturalWidth || drag) {
      return;
    }
    const width = preview.offsetWidth;
    const height = preview.offsetHeight;
    const zoom = Number(control('cropZoom').value) / 100;
    const scale = zoom * Math.max(width / preview.naturalWidth, height / preview.naturalHeight);
    drag = {
      id: event.pointerId, x: event.clientX, y: event.clientY,
      cropX: Number(control('cropX').value), cropY: Number(control('cropY').value),
      overflowX: preview.naturalWidth * scale - width,
      overflowY: preview.naturalHeight * scale - height
    };
    frame.setPointerCapture(event.pointerId);
  });
  frame.addEventListener('pointermove', event => {
    if (drag?.id !== event.pointerId) { return; }
    const move = (key, delta, overflow) => {
      if (overflow > 0) {
        control(key).value = Math.max(0, Math.min(100, Math.round(drag[key] - delta / overflow * 100)));
      }
    };
    move('cropX', event.clientX - drag.x, drag.overflowX);
    move('cropY', event.clientY - drag.y, drag.overflowY);
    refreshDisplay();
  });
  frame.addEventListener('lostpointercapture', event => {
    if (drag?.id === event.pointerId) { drag = undefined; }
  });
  const refreshPreview = () => {
    frame.hidden = !control('image').value;
    refreshDisplay();
    if (!frame.hidden) {
      const url = endpoint('asset');
      url.searchParams.set('name', control('image').value);
      preview.src = url.toString();
    }
  };
  let revision;
  let csrf;
  let ready = false;
  let busy = false;
  document.getElementById('news-context').textContent = window.auroraHomepageMessage("image.choisissez-une-image-et-son-emplacement");
  try {
    const data = await request('loadImage');
    Object.keys(fields).forEach(key => {
      const input = control(key);
      if (input.type === 'checkbox') { input.checked = data[key]; }
      else if (key !== 'zone' || data.revision || !input.selectedOptions[0]?.defaultSelected) { input.value = data[key] ?? displayDefaults[key] ?? cropDefaults[key] ?? pixelDefaults[key]; }
    });
    revision = data.revision;
    csrf = data.csrf;
    ready = true;
    file.disabled = false;
    refreshPreview();
    save.disabled = !control('image').value;
  } catch (error) { status.textContent = error.message; }
  file.addEventListener('change', async () => {
    if (!ready || busy || !file.files.length) { return; }
    busy = true;
    save.disabled = true;
    file.disabled = true;
    try {
      const image = file.files[0];
      if (image.size > 5242880) { throw new Error(window.auroraHomepageMessage("image.uploadTooLarge")); }
      const body = new FormData();
      body.append('image', image);
      status.textContent = window.auroraHomepageMessage("image.import-de-limage");
      const data = await request('upload', body, csrf);
      const uploaded = new URL(data.url, window.location.href);
      const name = uploaded.searchParams.get('name');
      if (!/^[a-f0-9-]{36}\.png$/.test(name || '')) { throw new Error(window.auroraHomepageMessage("image.invalidResponse")); }
      control('image').value = name;
      resetCrop();
      refreshPreview();
      status.textContent = window.auroraHomepageMessage("image.image-importee-enregistrez-pour-lafficher-sur-la");
    } catch (error) { status.textContent = error.message; }
    finally {
      busy = false;
      file.disabled = false;
      file.value = '';
      save.disabled = !control('image').value;
    }
  });
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (!ready || busy || save.disabled) { return; }
    const body = new URLSearchParams({revision});
    Object.keys(fields).forEach(key => body.set(key,
      control(key).type === 'checkbox' ? control(key).checked : control(key).value));
    if (window.AuroraWidgetPreview.submit(event, endpoint('saveImage'), body, csrf)) { return; }
    busy = true;
    save.disabled = true;
    file.disabled = true;
    try {
      await request('saveImage', body, csrf);
      window.location.href = endpoint('manage').toString();
    } catch (error) {
      status.textContent = error.message;
      busy = false;
      save.disabled = false;
      file.disabled = false;
    }
  });
});
