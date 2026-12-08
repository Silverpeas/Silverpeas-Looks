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
document.addEventListener('click', event => {
  const link = event.target.closest('.homepage-medias-list a[data-viewer-src]');
  if (!link || !link.dataset.viewerSrc || event.defaultPrevented || event.button !== 0 ||
      event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) {
    return;
  }

  const widget = link.closest('.homepage-medias');
  const dialog = widget.querySelector('.homepage-media-viewer');
  if (typeof dialog?.showModal !== 'function' || dialog.open) {
    return;
  }

  const entries = Array.from(widget.querySelectorAll('.homepage-medias-list a[data-viewer-src]'))
      .filter(entry => entry.dataset.viewerSrc);
  const title = dialog.querySelector('[data-viewer-title]');
  const content = dialog.querySelector('[data-viewer-content]');
  const error = dialog.querySelector('[data-viewer-error]');
  const gallery = dialog.querySelector('[data-viewer-gallery]');
  const position = dialog.querySelector('[data-viewer-position]');
  const steps = dialog.querySelectorAll('[data-viewer-step]');
  let index = entries.indexOf(link);

  let pendingMedia;
  let currentMedia;
  let outgoingMedia;
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

  function renderMedia(direction = 0) {
    if (pendingMedia?.tagName === 'VIDEO') {
      pendingMedia.removeAttribute('src');
      pendingMedia.load();
    }
    const entry = entries[index];
    const name = entry.querySelector('.homepage-medias-caption').textContent.trim() ||
        widget.querySelector('h4').textContent.trim();
    const video = entry.dataset.viewerType === 'video';
    const media = document.createElement(video ? 'video' : 'img');
    pendingMedia = media;
    if (video) {
      media.controls = true;
      media.preload = 'metadata';
      media.poster = entry.querySelector('img').src;
      media.setAttribute('aria-label', name);
    } else {
      media.alt = name;
    }

    function showMedia(failed) {
      if (pendingMedia !== media) {
        return;
      }
      pendingMedia = undefined;
      outgoingMedia?.remove();
      const previous = currentMedia;
      currentMedia = failed ? undefined : media;
      title.textContent = name;
      gallery.href = entry.href;
      position.textContent = entries.length > 1 ? (entries.indexOf(entry) + 1) + ' / ' + entries.length : '';
      error.hidden = !failed;
      if (previous?.tagName === 'VIDEO') {
        previous.pause();
      }
      if (failed || !previous || !direction || reducedMotion.matches) {
        content.replaceChildren(...(failed ? [] : [media]));
        return;
      }

      outgoingMedia = previous;
      previous.inert = true;
      previous.setAttribute('aria-hidden', 'true');
      content.append(media);
      const timing = {duration: 220, easing: 'ease-out'};
      previous.animate([{opacity: 1}, {opacity: 0, transform: 'translateX(' + (-12 * direction) + 'px)'}],
          timing).onfinish = () => previous.remove();
      media.animate([{opacity: 0, transform: 'translateX(' + (12 * direction) + 'px)'}, {opacity: 1}], timing);
    }

    media.addEventListener(video ? 'loadedmetadata' : 'load', () => showMedia(false), {once: true});
    media.addEventListener('error', () => {
      if (currentMedia === media) {
        media.remove();
        currentMedia = undefined;
        error.hidden = false;
      } else {
        showMedia(true);
      }
    });
    if (!currentMedia && !direction) {
      title.textContent = name;
      gallery.href = entry.href;
      position.textContent = entries.length > 1 ? (index + 1) + ' / ' + entries.length : '';
      error.hidden = true;
    }
    media.src = entry.dataset.viewerSrc;
  }

  function step(direction) {
    index = (index + direction + entries.length) % entries.length;
    renderMedia(direction);
  }

  const panel = dialog.querySelector('.homepage-media-viewer-panel');
  const fullscreen = dialog.querySelector('[data-viewer-fullscreen]');
  const listeners = new AbortController();
  const options = {signal: listeners.signal};
  fullscreen.hidden = !document.fullscreenEnabled || typeof panel.requestFullscreen !== 'function';
  fullscreen.setAttribute('aria-pressed', 'false');
  if (!fullscreen.hidden) {
    document.addEventListener('fullscreenchange', () => {
      fullscreen.setAttribute('aria-pressed', String(document.fullscreenElement === panel));
    }, options);
    fullscreen.addEventListener('click', async () => {
      try {
        if (document.fullscreenElement === panel) {
          await document.exitFullscreen();
        } else {
          await panel.requestFullscreen();
          if (!dialog.open && document.fullscreenElement === panel) {
            await document.exitFullscreen();
          }
        }
      } catch {
        // The browser can deny fullscreen. Keep the viewer open in its current mode.
      }
    }, options);
  }
  for (const button of steps) {
    button.hidden = entries.length < 2;
    button.addEventListener('click', () => step(Number(button.dataset.viewerStep)), options);
  }
  dialog.querySelector('[data-viewer-close]').addEventListener('click', () => dialog.close(), options);
  dialog.addEventListener('keydown', key => {
    if (entries.length > 1 && key.target.tagName !== 'VIDEO' &&
        (key.key === 'ArrowLeft' || key.key === 'ArrowRight')) {
      key.preventDefault();
      step(key.key === 'ArrowLeft' ? -1 : 1);
    }
  }, options);
  dialog.addEventListener('close', () => {
    listeners.abort();
    if (document.fullscreenElement === panel) {
      document.exitFullscreen().catch(() => {});
    }
    const loading = pendingMedia;
    pendingMedia = undefined;
    if (loading?.tagName === 'VIDEO') {
      loading.removeAttribute('src');
      loading.load();
    }
    for (const video of content.querySelectorAll('video')) {
      video.pause();
    }
    content.replaceChildren();
    link.focus({preventScroll: true});
  }, {once: true});

  event.preventDefault();
  renderMedia();
  dialog.showModal();
});
