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

document.addEventListener('DOMContentLoaded', function() {
  function applyTracks(preview) {
    preview.querySelectorAll('[data-tracks]').forEach(row => {
      row.style.gridTemplateColumns = row.dataset.tracks;
    });
  }

  const preview = document.querySelector('[data-template-preview]');
  if (!preview) {
    return;
  }
  applyTracks(preview);

  const library = document.querySelector('[data-template-library]');
  if (!library) {
    return;
  }
  const drawer = library.querySelector('#template-preview-drawer');
  const workspace = library.querySelector('.template-library-workspace');
  const status = drawer.querySelector('[data-preview-status]');
  const full = drawer.querySelector('[data-preview-full]');
  const close = drawer.querySelector('[data-preview-close]');
  let activeLink;
  let pending;

  async function open(link) {
    pending?.abort();
    const request = new AbortController();
    pending = request;
    activeLink?.removeAttribute('aria-current');
    activeLink = link;
    link.setAttribute('aria-current', 'true');
    drawer.hidden = false;
    workspace.classList.add('has-preview');
    preview.replaceChildren();
    status.textContent = 'Chargement de l’aperçu…';
    full.href = link.href;
    full.hidden = false;
    close.focus();
    const url = new URL(link.href);
    url.searchParams.set('view', 'fragment');
    try {
      const response = await fetch(url, {signal: request.signal});
      if (!response.ok) {
        throw new Error('Template preview unavailable');
      }
      const html = await response.text();
      if (request.signal.aborted) {
        return;
      }
      preview.innerHTML = html;
      applyTracks(preview);
      status.textContent = '';
    } catch (error) {
      if (!request.signal.aborted) {
        status.textContent = 'Impossible de charger l’aperçu.';
      }
    }
  }

  library.querySelectorAll('a[aria-controls="template-preview-drawer"]').forEach(link => {
    link.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) {
        return;
      }
      event.preventDefault();
      open(link);
    });
  });

  function closePreview() {
    pending?.abort();
    drawer.hidden = true;
    workspace.classList.remove('has-preview');
    activeLink.removeAttribute('aria-current');
    activeLink.focus();
  }

  close.addEventListener('click', closePreview);
  drawer.addEventListener('keydown', event => {
    if (event.key === 'Escape') {
      closePreview();
    }
  });
});
