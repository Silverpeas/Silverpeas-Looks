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
 * FLOSS exception. You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
whenSilverpeasReady(function() {
  const dialog = document.querySelector('.homepage-widget-edit-dialog');
  if (!dialog) { return; }
  const frame = dialog.querySelector('iframe');
  const popup = jQuery(dialog);
  let editorUrl;
  let submitButton;
  const editorResizeObserver = new ResizeObserver(entries => {
    const editorContent = entries[0].target;
    const bottom = editorContent.getBoundingClientRect().bottom +
        editorContent.ownerDocument.defaultView.scrollY;
    // The iframe's CSS height still caps long editors and allows them to scroll.
    const previousHeight = frame.offsetHeight;
    frame.style.maxHeight = Math.ceil(bottom) + 'px';
    if (frame.offsetHeight !== previousHeight) {
      popup.dialog('option', 'position', popup.dialog('option', 'position'));
    }
  });

  function isManagementLink(href) {
    if (!editorUrl || !href) { return false; }
    const url = new URL(href);
    return url.origin === editorUrl.origin && url.pathname === editorUrl.pathname &&
        url.searchParams.get('action') === 'manage' &&
        url.searchParams.get('kind') === editorUrl.searchParams.get('kind') &&
        url.searchParams.get('owner') === editorUrl.searchParams.get('owner');
  }

  frame.addEventListener('load', function() {
    editorResizeObserver.disconnect();
    frame.style.maxHeight = '';
    if (!editorUrl || !frame.contentDocument) { return; }
    const editor = frame.contentDocument;
    if (isManagementLink(editor.URL)) {
      popup.dialog('close');
      window.location.reload();
      return;
    }
    submitButton = editor.querySelector('.homepage-actions [type="submit"]');
    if (submitButton) {
      submitButton.closest('.homepage-actions').style.display = 'none';
    }
    const editorContent = editor.querySelector('.homepage-widget-editor-page .homepage-content-editor');
    if (editorContent) {
      editorResizeObserver.observe(editorContent, {box: 'border-box'});
    }
    editor.addEventListener('click', function(event) {
      if (isManagementLink(event.target.closest('a[href]')?.href)) {
        event.preventDefault();
        popup.dialog('close');
      }
    });
  });


  const reordering = initHomepageWidgetReordering();
  document.querySelectorAll('.homepage-layout-zone > .homepage-widget-edit-action').forEach(template => {
    const widget = template.previousElementSibling;
    if (!widget) { return; }
    const button = template.content.querySelector('.homepage-widget-edit-button').cloneNode(true);
    const handle = template.content.querySelector('.homepage-widget-move-handle').cloneNode(true);
    reordering.register(widget, template, handle);
    button.addEventListener('click', function() {
      if (reordering.isSaving()) { return; }
      editorUrl = new URL(button.dataset.editorUrl, window.location.href);
      frame.title = button.getAttribute('aria-label');
      popup.popup('validation', {
        title: jQuery('<span>').text(frame.title).html(),
        width: Math.min(1200, window.innerWidth),
        callback: () => {
          if (submitButton && !submitButton.disabled) {
            submitButton.form.requestSubmit(submitButton);
          }
          return false;
        },
        callbackOnClose: () => {
          editorUrl = undefined;
          submitButton = undefined;
          editorResizeObserver.disconnect();
          frame.style.maxHeight = '';
          frame.removeAttribute('src');
          button.focus();
        }
      });
      frame.src = editorUrl.href;
    });

    function attachButton() {
      const surface = widget.matches('[data-feed-url]') ? widget.firstElementChild : widget;
      if (surface && button.parentElement !== surface) {
        surface.classList.add('homepage-widget-editable');
        surface.append(handle, button);
      }
    }

    attachButton();
    if (widget.matches('[data-feed-url]')) {
      new MutationObserver(attachButton).observe(widget, {childList: true});
    }
  });
});

function initHomepageWidgetReordering() {
  const bar = document.querySelector('.homepage-widget-move-bar');
  const layout = document.querySelector('.homepage-layout');
  const zones = Array.from(layout.querySelectorAll('[data-homepage-zone]'));
  const status = bar.querySelector('[data-widget-move-status]');
  const items = new Map();
  let dragged;
  let destination;
  let saving = false;

  function occupants(zone) {
    return Array.from(zone.children).map(child => items.get(child)).filter(Boolean);
  }

  function canMove(item, zone) {
    return zone === item.widget.parentElement || item.zones.length === 0 ||
        item.zones.includes(zone.dataset.homepageZone);
  }

  function insert(item, zone, before) {
    const place = zone.moveBefore ?? zone.insertBefore;
    place.call(zone, item.widget, before);
    place.call(zone, item.template, before);
  }

  function postMove(body) {
    // Silverpeas adds its session security token to XMLHttpRequest.send.
    return new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      xhr.open('POST', bar.dataset.endpoint);
      xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
      xhr.setRequestHeader('X-Aurora-CSRF', bar.dataset.csrf);
      xhr.onload = () => resolve(xhr);
      xhr.onerror = xhr.ontimeout = () => reject(new Error('Widget move request failed'));
      xhr.timeout = 60000;
      xhr.send(body.toString());
    });
  }

  async function move(item, zone, before) {
    const previousZone = item.widget.parentElement;
    const siblings = occupants(previousZone);
    if (saving || !canMove(item, zone) || before === item ||
        (zone === previousZone && siblings[siblings.indexOf(item) + 1] === before)) {
      return;
    }
    const previousNext = item.template.nextElementSibling;
    const {kind, owner, revision, saveError, conflictError} = bar.dataset;
    const body = new URLSearchParams({
      action: 'reorderWidgets', kind, owner, layoutRevision: revision,
      widgets: item.template.dataset.widgetId, zones: zone.dataset.homepageZone,
      before: before?.template.dataset.widgetId ?? ''
    });
    saving = true;
    bar.hidden = true;
    status.textContent = '';
    layout.classList.add('homepage-widget-moves-pending');
    insert(item, zone, before?.widget ?? null);

    let error = saveError;
    try {
      const response = await postMove(body);
      const nextRevision = response.getResponseHeader('X-Aurora-Layout-Revision');
      if (response.status === 204 && nextRevision) {
        bar.dataset.revision = nextRevision;
        return;
      }
      if (response.status === 409) {
        error = conflictError;
      }
    } catch {
      // Restore the displayed position when the request fails.
    } finally {
      saving = false;
      layout.classList.remove('homepage-widget-moves-pending');
    }
    const handleFocused = item.handle === document.activeElement;
    insert(item, previousZone, previousNext);
    if (handleFocused) {
      item.handle.focus();
    }
    bar.hidden = false;
    status.textContent = error;
  }

  function clearDestination() {
    destination?.zone.classList.remove('homepage-widget-drop-target');
    destination?.before?.widget.classList.remove('homepage-widget-insert-before');
    destination = undefined;
  }

  function finishDrag() {
    clearDestination();
    dragged?.widget.classList.remove('homepage-widget-dragged');
    dragged = undefined;
    layout.classList.remove('homepage-widget-dragging');
    zones.forEach(zone => zone.classList.remove('homepage-widget-drop-zone'));
  }

  for (const zone of zones) {
    zone.addEventListener('dragover', event => {
      if (!dragged || !canMove(dragged, zone)) { return; }
      event.preventDefault();
      event.dataTransfer.dropEffect = 'move';
      const before = occupants(zone).find(item => {
        if (item === dragged) { return false; }
        const rect = item.widget.getBoundingClientRect();
        return event.clientY < rect.top + rect.height / 2;
      });
      if (destination?.zone === zone && destination.before === before) { return; }
      clearDestination();
      destination = {zone, before};
      zone.classList.add('homepage-widget-drop-target');
      before?.widget.classList.add('homepage-widget-insert-before');
    });
    zone.addEventListener('dragleave', event => {
      if (destination?.zone === zone && !zone.contains(event.relatedTarget)) {
        clearDestination();
      }
    });
    zone.addEventListener('drop', event => {
      if (!dragged || destination?.zone !== zone) { return; }
      event.preventDefault();
      move(dragged, zone, destination.before);
      finishDrag();
    });
  }

  window.addEventListener('beforeunload', event => {
    if (saving) {
      event.preventDefault();
      event.returnValue = '';
    }
  });

  return {
    isSaving: () => saving,
    register(widget, template, handle) {
      const item = {widget, template, handle,
        zones: template.dataset.moveZones.trim().split(/\s+/).filter(Boolean)};
      items.set(widget, item);
      handle.addEventListener('dragstart', event => {
        if (saving) {
          event.preventDefault();
          return;
        }
        dragged = item;
        event.dataTransfer.effectAllowed = 'move';
        event.dataTransfer.setData('text/plain', template.dataset.widgetId);
        event.dataTransfer.setDragImage(widget, 24, 24);
        widget.classList.add('homepage-widget-dragged');
        layout.classList.add('homepage-widget-dragging');
        zones.filter(zone => canMove(item, zone))
            .forEach(zone => zone.classList.add('homepage-widget-drop-zone'));
      });
      handle.addEventListener('dragend', finishDrag);
      handle.addEventListener('keydown', event => {
        if (!event.key.startsWith('Arrow')) { return; }
        event.preventDefault();
        const zone = widget.parentElement;
        const siblings = occupants(zone);
        const index = siblings.indexOf(item);
        if (event.key === 'ArrowUp' && index > 0) {
          move(item, zone, siblings[index - 1]);
        } else if (event.key === 'ArrowDown' && index < siblings.length - 1) {
          move(item, zone, siblings[index + 2]);
        } else if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
          const direction = event.key === 'ArrowLeft' ? -1 : 1;
          const destination = zones[zones.indexOf(zone) + direction];
          if (destination) {
            move(item, destination);
          }
        }
        handle.focus();
      });
    }
  };
}
