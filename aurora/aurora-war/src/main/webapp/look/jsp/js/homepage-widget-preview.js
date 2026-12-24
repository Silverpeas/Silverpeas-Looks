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

(() => {
  const channelMatch = /^#aurora-layout-preview=([a-f0-9-]{36})$/.exec(window.location.hash);
  if (channelMatch && window.BroadcastChannel && window.crypto?.randomUUID) {
    const draft = new URLSearchParams(window.location.search).has('auroraWidgetPreview');
    const reloaded = window.performance.getEntriesByType('navigation')[0]?.type === 'reload';
    const channel = new BroadcastChannel('aurora-layout-preview:' + channelMatch[1]);
    let requestId;
    function requestPreview() {
      requestId = window.crypto.randomUUID();
      channel.postMessage({type: 'refresh', requestId});
    }

    channel.addEventListener('message', ({data}) => {
      if (data?.type === 'layout-changed') {
        requestPreview();
        return;
      }
      if (!requestId || data?.type !== 'preview' || data.requestId !== requestId) { return; }
      const url = new URL(data.url);
      if (url.origin !== window.location.origin || url.pathname !== window.location.pathname
          || url.hash !== window.location.hash) { return; }
      requestId = undefined;
      if (url.href !== window.location.href) { window.location.replace(url.href); }
    });
    if (!draft || reloaded) { requestPreview(); }
  }

  const buttonSelector = '[data-aurora-widget-preview-button]';
  const tab = 'auroraWidgetPreview-' + Date.now() + '-' + Math.random().toString(36).slice(2);

  window.AuroraWidgetPreview = {
    submit(event, url, fields, csrf) {
      if (!event.submitter?.matches(buttonSelector)) { return false; }
      event.preventDefault();
      const form = document.createElement('form');
      form.action = url;
      form.method = 'post';
      form.target = tab;
      form.hidden = true;
      const data = new URLSearchParams(fields);
      data.set('previewWidget', 'true');
      data.set('csrf', csrf);
      for (const [name, value] of data) {
        const input = document.createElement('input');
        input.type = 'hidden';
        input.name = name;
        input.value = value;
        form.append(input);
      }
      document.body.append(form);
      form.submit();
      form.remove();
      return true;
    }
  };

  document.addEventListener('DOMContentLoaded', () => {
    const button = document.querySelector(buttonSelector);
    if (button) {
      const save = button.previousElementSibling;
      const update = () => { button.disabled = save.disabled; };
      new MutationObserver(update).observe(save, {attributes: true, attributeFilter: ['disabled']});
      update();
    }
    const extension = document.getElementById('homepage-extension-form');
    if (extension) {
      extension.addEventListener('submit', event => {
        if (!event.submitter?.matches(buttonSelector)) { return; }
        const data = new FormData(extension);
        window.AuroraWidgetPreview.submit(event, extension.action, data, data.get('csrf'));
      });
    }
  });

  window.addEventListener('load', () => {
    const banner = document.querySelector('[data-aurora-preview-widget]');
    if (!banner) { return; }
    const id = banner.dataset.auroraPreviewWidget;
    const widget = document.getElementById('homepage-widget-' + id)
        || document.getElementById('homepage-content-' + id);
    if (widget) {
      widget.classList.add('aurora-widget-preview-highlight');
      widget.scrollIntoView({block: 'center'});
    }
  });
})();
