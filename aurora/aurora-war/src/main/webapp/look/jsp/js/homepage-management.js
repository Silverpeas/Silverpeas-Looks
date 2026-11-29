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
whenSilverpeasReady(function() {
  const management = document.querySelector('.homepage-content-management');
  if (!management) { return; }
  const audiencePanel = management.querySelector('.homepage-audience-panel');
  if (audiencePanel) {
    const {endpoint, kind, baseOwner} = management.dataset;
    const key = `aurora:homepage-audience:${endpoint}:${kind}:${baseOwner}`;
    try {
      audiencePanel.open = window.sessionStorage.getItem(key) === 'open';
    } catch {
      // The panel still works when the browser blocks storage.
    }
    audiencePanel.addEventListener('toggle', () => {
      try {
        window.sessionStorage.setItem(key, audiencePanel.open ? 'open' : 'closed');
      } catch {
        // Keep the panel usable without saving its state.
      }
    });
  }

  const contentWidth = management.querySelector('#homepage-content-width');
  const maxWidthField = management.querySelector('#homepage-content-max-width-field');
  const maxWidthInput = management.querySelector('#homepage-content-max-width');
  contentWidth?.addEventListener('change', () => {
    const centered = contentWidth.value === 'centered';
    maxWidthField.hidden = !centered;
    maxWidthInput.disabled = !centered;
  });

  const filters = management.querySelectorAll('[data-catalog-filter]');
  const tiles = management.querySelectorAll('[data-category]');
  const search = management.querySelector('[data-catalog-search]');
  const catalogMessage = management.querySelector('[data-catalog-message]');
  const normalize = value => value.toLocaleLowerCase('fr').normalize('NFD').replace(/\p{Mark}/gu, '');
  let category = 'all';
  let saving = false;
  let dirty = false;

  function filterCatalog() {
    const query = normalize(search?.value?.trim() || '');
    tiles.forEach(function(tile) {
      tile.hidden = (category !== 'all' && tile.dataset.category !== category)
          || (query !== '' && !normalize(tile.querySelector('.homepage-catalog-name').textContent).includes(query));
    });
    if (catalogMessage) {
      catalogMessage.textContent = dirty || saving
          ? 'Enregistrez ou annulez vos modifications avant d’ajouter un widget.'
          : Array.from(tiles).every(tile => tile.hidden) ? 'Aucun widget trouvé.' : '';
    }
  }

  filters.forEach(function(filter) {
    filter.addEventListener('click', function() {
      category = filter.dataset.catalogFilter;
      filters.forEach(item => item.setAttribute('aria-pressed', String(item === filter)));
      filterCatalog();
    });
  });
  search?.addEventListener('input', filterCatalog);
  const dialog = management.querySelector('.homepage-delete-dialog');
  const status = management.querySelector('.homepage-delete-status');
  let pendingButton;

  function post(parameters) {
    // Silverpeas adds its session security token to XMLHttpRequest.send.
    return new Promise(function(resolve, reject) {
      const xhr = new XMLHttpRequest();
      xhr.open('POST', management.dataset.endpoint);
      xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
      xhr.setRequestHeader('X-Aurora-CSRF', management.dataset.csrf);
      xhr.onload = () => resolve(xhr.status);
      xhr.onerror = () => reject(new Error('Network error'));
      xhr.ontimeout = () => reject(new Error('Request timeout'));
      xhr.timeout = 60000;
      xhr.send(parameters.toString());
    });
  }

  async function removeWidget(button) {
    saving = true;
    button.disabled = true;
    status.textContent = '';
    const parameters = new URLSearchParams({action: 'deleteWidget'});
    ['widget', 'revision', 'kind', 'owner', 'language'].forEach(function(name) {
      parameters.set(name, button.dataset[name]);
    });
    try {
      const responseStatus = await post(parameters);
      if (responseStatus !== 200) {
        status.textContent = responseStatus === 409
            ? 'Ce widget a été modifié. Rechargez la page avant de réessayer.'
            : 'La suppression a échoué. Rechargez la page avant de réessayer.';
        return;
      }
      window.location.reload();
    } catch (error) {
      status.textContent = 'La suppression a échoué. Vérifiez votre connexion.';
    } finally {
      saving = false;
      button.disabled = false;
    }
  }

  const layoutForm = management.querySelector('form[data-active-preset]');
  const source = management.querySelector('.homepage-widget-source');
  if (layoutForm && source && management.dataset.layoutRevision) {
    const preset = layoutForm.querySelector('select');
    const save = layoutForm.querySelector('button[type="submit"]');
    const reset = layoutForm.querySelector('[data-layout-reset]');
    const preview = management.querySelector('.homepage-layout-preview');
    const templates = Array.from(management.querySelectorAll('template[data-layout-preset]'));
    const icons = new Map(Array.from(tiles, tile => [tile.dataset.widgetType, tile]));
    const activePreset = layoutForm.dataset.activePreset;
    const cards = () => Array.from(preview.querySelectorAll('.homepage-widget-card'));
    const zones = () => Array.from(preview.querySelectorAll('[data-preview-zone]'));
    const catalog = management.querySelector('#homepage-widget-catalog');
    if (catalog?.showModal) {
      const destinations = new Map(Array.from(tiles, tile => [tile, tile.href]));
      const title = catalog.querySelector('#homepage-catalog-title');
      management.querySelector('[data-open-catalog]').addEventListener('click', () => openCatalog());
      preview.addEventListener('click', event => {
        const add = event.target.closest('[data-add-to-zone]');
        if (add) { openCatalog(add.closest('[data-preview-zone]').dataset.previewZone, add.dataset.addToZone); }
      });
      function openCatalog(zoneId, zoneLabel) {
        title.textContent = zoneLabel ? 'Ajouter un widget à la ' + zoneLabel : 'Catalogue de widgets';
        for (const [tile, destination] of destinations) {
          if (dirty || saving) {
            tile.removeAttribute('href');
            tile.setAttribute('aria-disabled', 'true');
          } else {
            const url = new URL(destination);
            if (zoneId) { url.searchParams.set('targetZone', zoneId); }
            tile.href = url.href;
            tile.removeAttribute('aria-disabled');
          }
        }
        filterCatalog();
        catalog.showModal();
      }
    }

    let dragged;
    let dropZone;

    function setDirty(value) {
      dirty = value;
      save.disabled = saving || !dirty || !preset.value;
      reset.disabled = saving || !dirty;
    }

    function updateCard(card) {
      card.querySelector('[data-widget-visibility]').textContent =
          card.dataset.enabled === 'true' ? 'Masquer' : 'Afficher';
      const control = card.querySelector('[data-widget-zone]');
      control.replaceChildren();
      for (const zone of zones()) {
        const option = document.createElement('option');
        option.value = zone.dataset.previewZone;
        option.textContent = zone.querySelector('strong').textContent;
        control.append(option);
      }
      control.value = card.dataset.zone;
    }

    function render(items, initial) {
      const template = templates.find(item => item.dataset.layoutPreset === preset.value);
      if (!template) { return; }
      preview.dataset.rowGap = template.dataset.rowGap || 'DEFAULT';
      preview.dataset.columnGap = template.dataset.columnGap || 'DEFAULT';
      preview.replaceChildren(template.content.cloneNode(true));
      const available = zones();
      available.forEach(function(zone, index) {
        const label = document.createElement('strong');
        label.textContent = 'Zone ' + (index + 1);
        const empty = document.createElement('span');
        empty.className = 'homepage-layout-zone-empty';
        empty.textContent = 'Aucun widget';
        const heading = document.createElement('div');
        heading.className = 'homepage-layout-zone-heading';
        const add = document.createElement('button');
        add.type = 'button';
        add.className = 'homepage-catalog-icon';
        add.dataset.addToZone = label.textContent.toLowerCase();
        add.textContent = '+';
        add.title = 'Ajouter un widget à la ' + add.dataset.addToZone;
        add.setAttribute('aria-label', add.title);
        add.setAttribute('aria-haspopup', 'dialog');
        add.setAttribute('aria-controls', 'homepage-widget-catalog');
        heading.append(label, add);
        zone.append(heading, document.createElement('ul'), empty);
      });
      const zoneById = new Map(available.map(zone => [zone.dataset.previewZone, zone]));
      // Keep existing occupants ahead of widgets arriving from removed zones.
      for (const displaced of [false, true]) {
        for (const card of items) {
          const previous = zoneById.get(card.dataset.zone);
          if (displaced === Boolean(previous)) { continue; }
          const zone = previous || available[initial ? 0 : available.length - 1];
          if (displaced && !initial) { card.dataset.relocated = 'true'; }
          card.dataset.zone = zone.dataset.previewZone;
          zone.querySelector('ul').append(card);
          updateCard(card);
        }
      }
    }

    function resetLayout() {
      preset.value = activePreset;
      const items = Array.from(source.content.cloneNode(true).querySelectorAll('.homepage-widget-card'));
      for (const card of items) {
        const tile = icons.get(card.dataset.type) || icons.get('html');
        if (tile) {
          const icon = card.querySelector('.homepage-widget-icon');
          icon.append(tile.querySelector('svg').cloneNode(true));
          icon.title = tile.querySelector('.homepage-catalog-name').textContent;
          icon.setAttribute('role', 'img');
          icon.setAttribute('aria-label', icon.title);
        }
      }
      render(items, true);
      setDirty(false);
      status.textContent = '';
    }

    function move(card, zone, before) {
      zone.querySelector('ul').insertBefore(card, before);
      card.dataset.zone = zone.dataset.previewZone;
      delete card.dataset.relocated;
      updateCard(card);
      setDirty(true);
    }

    resetLayout();
    reset.addEventListener('click', resetLayout);
    preset.addEventListener('change', function() {
      if (!preset.value || saving) { return; }
      render(cards(), false);
      setDirty(true);
      status.textContent = cards().some(card => card.dataset.relocated)
          ? 'Les widgets des zones retirées ont été placés à la fin de la dernière zone.' : '';
    });
    layoutForm.addEventListener('submit', async function(event) {
      event.preventDefault();
      if (save.disabled) { return; }
      saving = true;
      setDirty(true);
      preset.disabled = true;
      status.textContent = 'Enregistrement…';
      const parameters = new URLSearchParams({action: 'updateLayouts', preset: preset.value,
        kind: management.dataset.kind, owner: management.dataset.owner,
        language: management.dataset.language, layoutRevision: management.dataset.layoutRevision});
      const definition = templates.find(item => item.dataset.layoutPreset === preset.value)
          ?.dataset.layoutDefinition;
      if (definition) { parameters.set('layoutDefinition', definition); }
      for (const card of cards()) {
        parameters.append('widgets', card.dataset.widget);
        parameters.append('revisions', card.dataset.revision);
        parameters.append('enabled', card.dataset.enabled);
        parameters.append('zones', card.dataset.zone);
      }
      try {
        const result = await post(parameters);
        if (result === 200) {
          dirty = false;
          window.location.reload();
          return;
        }
        status.textContent = result === 409
            ? 'La page a été modifiée. Rechargez-la avant de réessayer.'
            : 'Enregistrement impossible.';
      } catch (error) {
        status.textContent = 'Enregistrement impossible. Vérifiez votre connexion.';
      }
      saving = false;
      preset.disabled = false;
      setDirty(true);
    });
    preview.addEventListener('dragstart', function(event) {
      const handle = event.target.closest('.homepage-widget-handle');
      if (!handle || saving) { event.preventDefault(); return; }
      dragged = handle.closest('.homepage-widget-card');
      event.dataTransfer.effectAllowed = 'move';
      event.dataTransfer.setData('text/plain', dragged.dataset.widget);
      dragged.classList.add('homepage-dragging');
    });
    function markDropZone(zone) {
      if (dropZone === zone) { return; }
      if (dropZone) { delete dropZone.dataset.dropTarget; }
      dropZone = zone;
      if (dropZone) { dropZone.dataset.dropTarget = ''; }
    }

    preview.addEventListener('dragover', function(event) {
      const zone = event.target.closest('[data-preview-zone]');
      if (!dragged || !zone) { return; }
      markDropZone(zone);
      event.preventDefault();
      event.dataTransfer.dropEffect = 'move';
    });
    preview.addEventListener('drop', function(event) {
      const zone = event.target.closest('[data-preview-zone]');
      if (!dragged || !zone || saving) { return; }
      event.preventDefault();
      const target = event.target.closest('.homepage-widget-card');
      if (target === dragged) { return; }
      let before = null;
      if (target) {
        const bounds = target.getBoundingClientRect();
        before = event.clientY < bounds.top + bounds.height / 2 ? target : target.nextElementSibling;
      }
      move(dragged, zone, before);
      dragged.classList.remove('homepage-dragging');
      markDropZone(null);
      dragged = undefined;
    });
    preview.addEventListener('dragend', function() {
      markDropZone(null);
      if (dragged) { dragged.classList.remove('homepage-dragging'); }
      dragged = undefined;
    });
    preview.addEventListener('change', function(event) {
      const control = event.target.closest('[data-widget-zone]');
      if (!control || saving) { return; }
      const card = control.closest('.homepage-widget-card');
      const zone = zones().find(item => item.dataset.previewZone === control.value);
      if (zone && card.dataset.zone !== control.value) {
        move(card, zone, null);
        card.querySelector('summary').focus();
      }
    });
    preview.addEventListener('click', function(event) {
      const control = event.target.closest('[data-widget-visibility], [data-widget-step]');
      if (!control || saving) { return; }
      const card = control.closest('.homepage-widget-card');
      if (control.matches('[data-widget-visibility]')) {
        card.dataset.enabled = String(card.dataset.enabled !== 'true');
        updateCard(card);
        setDirty(true);
        return;
      }
      const up = control.dataset.widgetStep === '-1';
      const neighbor = up ? card.previousElementSibling : card.nextElementSibling;
      if (neighbor) {
        move(card, card.closest('[data-preview-zone]'), up ? neighbor : neighbor.nextElementSibling);
        control.focus();
      }
    });
    management.addEventListener('pointerdown', function(event) {
      for (const menu of preview.querySelectorAll('.homepage-widget-menu[open]')) {
        if (!menu.contains(event.target)) { menu.open = false; }
      }
    });
    preview.addEventListener('keydown', function(event) {
      const menu = event.target.closest('.homepage-widget-menu[open]');
      if (event.key === 'Escape' && menu) {
        menu.open = false;
        menu.querySelector('summary').focus();
      }
    });
    window.addEventListener('beforeunload', function(event) {
      if (dirty) {
        event.preventDefault();
        event.returnValue = '';
      }
    });
  }

  management.addEventListener('click', async function(event) {
    const button = event.target.closest('button');
    if (!button || !management.contains(button) || button.disabled) { return; }
    if (button.matches('.homepage-delete-widget') && !saving) {
      event.preventDefault();
      if (dirty) {
        status.textContent = 'Enregistrez ou annulez vos modifications avant de supprimer un widget.';
        return;
      }
      pendingButton = button;
      dialog.showModal();
    } else if (button.matches('[data-delete-cancel]')) {
      pendingButton = undefined;
      dialog.close();
    } else if (button.matches('[data-delete-confirm]') && pendingButton && !saving) {
      const selected = pendingButton;
      pendingButton = undefined;
      dialog.close();
      await removeWidget(selected);
    }
  });
  dialog.addEventListener('cancel', function() {
    pendingButton = undefined;
  });
});
