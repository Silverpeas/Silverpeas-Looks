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
  let editorUrl;

  function isManagementLink(href) {
    if (!editorUrl || !href) { return false; }
    const url = new URL(href);
    return url.origin === editorUrl.origin && url.pathname === editorUrl.pathname &&
        url.searchParams.get('action') === 'manage' &&
        url.searchParams.get('kind') === editorUrl.searchParams.get('kind') &&
        url.searchParams.get('owner') === editorUrl.searchParams.get('owner');
  }

  frame.addEventListener('load', function() {
    if (!dialog.open || !frame.contentDocument) { return; }
    const editor = frame.contentDocument;
    if (isManagementLink(editor.URL)) {
      dialog.close();
      window.location.reload();
      return;
    }
    editor.addEventListener('click', function(event) {
      if (isManagementLink(event.target.closest('a[href]')?.href)) {
        event.preventDefault();
        dialog.close();
      }
    });
  });
  dialog.addEventListener('close', function() {
    editorUrl = undefined;
    frame.removeAttribute('src');
  });

  document.querySelectorAll('.homepage-layout-zone > .homepage-widget-edit-action').forEach(template => {
    const widget = template.previousElementSibling;
    if (!widget) { return; }
    const button = template.content.firstElementChild.cloneNode(true);
    button.addEventListener('click', function() {
      editorUrl = new URL(button.dataset.editorUrl, window.location.href);
      frame.title = button.getAttribute('aria-label');
      frame.src = editorUrl.href;
      dialog.showModal();
    });

    function attachButton() {
      const surface = widget.matches('[data-feed-url]') ? widget.firstElementChild : widget;
      if (surface && button.parentElement !== surface) {
        surface.classList.add('homepage-widget-editable');
        surface.append(button);
      }
    }

    attachButton();
    if (widget.matches('[data-feed-url]')) {
      new MutationObserver(attachButton).observe(widget, {childList: true});
    }
  });
});
