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
  const tabList = management.querySelector('[data-management-tabs]');
  if (tabList) {
    const tabs = Array.from(tabList.querySelectorAll('.tabbedPane > div > a'));
    const panels = tabs.map(tab => document.getElementById(tab.getAttribute('href').slice(1)));
    const activate = index => {
      tabs.forEach((tab, position) => {
        const selected = position === index;
        tab.setAttribute('aria-selected', String(selected));
        tab.parentElement.classList.toggle('sp_tabOn', selected);
        tab.parentElement.classList.toggle('sp_tabOff', !selected);
        tab.tabIndex = selected ? 0 : -1;
        panels[position].hidden = !selected;
      });
    };
    const tabBar = tabList.querySelector('.tabbedPane');
    tabBar.setAttribute('role', 'tablist');
    tabBar.setAttribute('aria-labelledby', 'homepage-management-title');
    tabs.forEach((tab, index) => {
      tab.id = tab.parentElement.id + '-link';
      tab.parentElement.setAttribute('role', 'presentation');
      tab.setAttribute('role', 'tab');
      tab.setAttribute('aria-controls', panels[index].id);
      panels[index].setAttribute('role', 'tabpanel');
      panels[index].setAttribute('aria-labelledby', tab.id);
      panels[index].tabIndex = 0;
      tab.addEventListener('click', event => {
        event.preventDefault();
        activate(index);
      });
      tab.addEventListener('keydown', event => {
        const destinations = {
          ArrowLeft: (index + tabs.length - 1) % tabs.length,
          ArrowRight: (index + 1) % tabs.length,
          Home: 0,
          End: tabs.length - 1
        };
        if (!Object.hasOwn(destinations, event.key)) { return; }
        event.preventDefault();
        const destination = destinations[event.key];
        activate(destination);
        tabs[destination].focus();
      });
    });
    activate(Math.max(0, tabs.findIndex(tab =>
      tab.parentElement.id === 'tab_homepage-' + tabList.dataset.defaultTab + '-tab')));
    tabList.hidden = false;
  }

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

  const groupForm = management.querySelector('.homepage-audience-form');
  if (groupForm) {
    const priorities = groupForm.querySelector('.homepage-audience-priorities');
    const groupSearch = groupForm.querySelector('#homepage-group-search');
    const suggestions = groupForm.querySelector('#homepage-group-suggestions');
    const options = Array.from(suggestions.children);
    const groupStatus = groupForm.querySelector('[data-group-status]');
    const submission = groupForm.elements.groups;
    const save = groupForm.querySelector('[type="submit"]');
    const getOrder = () => Array.from(priorities.children, row => row.dataset.groupId).filter(Boolean).join(',');
    const initialOrder = getOrder();
    let matches = [];
    let activeOption;
    let dragged;

    function refreshGroups(message = '') {
      submission.value = getOrder();
      save.disabled = submission.value === initialOrder;
      groupStatus.textContent = message;
    }

    function selectSuggestion(option) {
      activeOption?.setAttribute('aria-selected', 'false');
      activeOption = option;
      if (option) {
        option.setAttribute('aria-selected', 'true');
        groupSearch.setAttribute('aria-activedescendant', option.id);
        option.scrollIntoView({block: 'nearest'});
      } else {
        groupSearch.removeAttribute('aria-activedescendant');
      }
    }

    function showSuggestions(open) {
      suggestions.hidden = !open;
      groupSearch.setAttribute('aria-expanded', String(open));
      if (!open) { selectSuggestion(); }
    }

    function filterGroups() {
      const query = normalize(groupSearch.value.trim());
      const selected = new Set(submission.value.split(','));
      selectSuggestion();
      matches = options.filter(option => {
        option.hidden = selected.has(option.dataset.groupId)
            || !normalize(option.dataset.name).includes(query);
        return !option.hidden;
      });
      showSuggestions(matches.length > 0);
      groupStatus.textContent = matches.length === 0 ? window.auroraHomepageMessage("management.aucun-groupe-disponible") : '';
    }

    function addGroup(option) {
      const {groupId, name} = option.dataset;
      const nextLength = submission.value.length + (submission.value ? 1 : 0) + groupId.length;
      if (nextLength > 4096) {
        showSuggestions(false);
        groupStatus.textContent = window.auroraHomepageMessage("management.le-nombre-maximal-de-groupes-a-ete");
        return;
      }
      const row = groupForm.querySelector('[data-group-row]').content.firstElementChild.cloneNode(true);
      row.dataset.groupId = groupId;
      row.querySelector('[data-group-name]').textContent = name;
      priorities.append(row);
      groupSearch.value = '';
      showSuggestions(false);
      refreshGroups(window.auroraHomepageMessage("management.groupe-ajoute-0", name));
    }

    groupSearch.addEventListener('focus', filterGroups);
    groupSearch.addEventListener('click', () => { if (suggestions.hidden) { filterGroups(); } });
    groupSearch.addEventListener('input', filterGroups);
    groupSearch.addEventListener('blur', () => showSuggestions(false));
    groupSearch.addEventListener('keydown', event => {
      if (event.isComposing) { return; }
      if (event.key === 'Escape' && !suggestions.hidden) {
        event.preventDefault();
        showSuggestions(false);
      } else if (event.key === 'Enter') {
        event.preventDefault();
        if (activeOption) { addGroup(activeOption); }
      } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        event.preventDefault();
        if (suggestions.hidden) { filterGroups(); }
        const direction = event.key === 'ArrowDown' ? 1 : -1;
        const index = activeOption ? matches.indexOf(activeOption) + direction
            : direction === 1 ? 0 : matches.length - 1;
        selectSuggestion(matches[Math.max(0, Math.min(index, matches.length - 1))]);
      }
    });
    suggestions.addEventListener('mousedown', event => event.preventDefault());
    suggestions.addEventListener('click', event => {
      const option = event.target.closest('[role="option"]');
      if (option && !option.hidden) {
        groupSearch.focus();
        addGroup(option);
      }
    });

    function moveGroup(row, target, after) {
      const previousOrder = getOrder();
      if (after) {
        target.after(row);
      } else {
        target.before(row);
      }
      row.querySelector('[data-group-action="move"]').focus();
      if (getOrder() !== previousOrder) {
        const position = getOrder().split(',').indexOf(row.dataset.groupId) + 1;
        refreshGroups(window.auroraHomepageMessage("management.0-priorite-1", row.querySelector('[data-group-name]').textContent, position));
      }
    }

    priorities.addEventListener('keydown', event => {
      const handle = event.target.closest('[data-group-action="move"]');
      if (!handle || !['ArrowUp', 'ArrowDown'].includes(event.key)) { return; }
      event.preventDefault();
      const row = handle.closest('li');
      const down = event.key === 'ArrowDown';
      const target = down ? row.nextElementSibling : row.previousElementSibling;
      if (target?.dataset.groupId) { moveGroup(row, target, down); }
    });
    priorities.addEventListener('pointerdown', event => {
      const handle = event.target.closest('[data-group-action="move"]');
      if (!handle || !event.isPrimary || event.button !== 0) { return; }
      handle.focus();
      priorities.setPointerCapture(event.pointerId);
      dragged = {row: handle.closest('li'), pointerId: event.pointerId, target: null};
    });

    function clearDropTarget() {
      dragged?.target?.removeAttribute('data-group-drop');
    }

    priorities.addEventListener('pointermove', event => {
      if (dragged?.pointerId !== event.pointerId) { return; }
      clearDropTarget();
      const target = document.elementFromPoint(event.clientX, event.clientY)?.closest('li');
      dragged.target = target?.dataset.groupId && target.parentElement === priorities && target !== dragged.row ? target : null;
      if (dragged.target) {
        const bounds = target.getBoundingClientRect();
        dragged.after = event.clientY >= bounds.top + bounds.height / 2;
        target.setAttribute('data-group-drop', dragged.after ? 'after' : 'before');
      }
    });
    priorities.addEventListener('pointerup', event => {
      if (dragged?.pointerId !== event.pointerId || !dragged.target) { return; }
      moveGroup(dragged.row, dragged.target, dragged.after);
    });
    priorities.addEventListener('lostpointercapture', event => {
      if (dragged?.pointerId !== event.pointerId) { return; }
      clearDropTarget();
      dragged = null;
    });
    priorities.addEventListener('click', event => {
      const button = event.target.closest('[data-group-action="remove"]');
      if (!button) { return; }
      const row = button.closest('li');
      const name = row.querySelector('[data-group-name]').textContent;
      const neighbor = row.nextElementSibling || row.previousElementSibling;
      row.remove();
      refreshGroups();
      (neighbor?.querySelector('[data-group-action="remove"]') || groupSearch).focus();
      groupStatus.textContent = window.auroraHomepageMessage("management.groupe-retire-0", name);
    });
    refreshGroups();
  }
  let category = 'all';
  let catalogZone;
  let saving = false;
  let dirty = false;

  function filterCatalog() {
    const query = normalize(search?.value?.trim() || '');
    tiles.forEach(function(tile) {
      const compatibleZones = tile.dataset.widgetZones;
      tile.hidden = Boolean(catalogZone && compatibleZones &&
          !compatibleZones.split(' ').includes(catalogZone))
          || (category !== 'all' && tile.dataset.category !== category)
          || (query !== '' && !normalize(tile.querySelector('.homepage-catalog-name').textContent).includes(query));
    });
    if (catalogMessage) {
      catalogMessage.textContent = dirty || saving
          ? window.auroraHomepageMessage("management.enregistrez-ou-annulez-vos-modifications-avant-dajouter")
          : Array.from(tiles).every(tile => tile.hidden) ? window.auroraHomepageMessage("management.aucun-widget-trouve") : '';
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

  function post(parameters, response = xhr => xhr.status) {
    // Silverpeas adds its session security token to XMLHttpRequest.send.
    return new Promise(function(resolve, reject) {
      const xhr = new XMLHttpRequest();
      xhr.open('POST', management.dataset.endpoint);
      xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
      xhr.setRequestHeader('X-Aurora-CSRF', management.dataset.csrf);
      xhr.onload = () => resolve(response(xhr));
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
            ? window.auroraHomepageMessage("management.ce-widget-a-ete-modifie-rechargez-la")
            : window.auroraHomepageMessage("management.la-suppression-a-echoue-rechargez-la-page");
        return;
      }
      window.location.reload();
    } catch (error) {
      status.textContent = window.auroraHomepageMessage("management.la-suppression-a-echoue-verifiez-votre-connexion");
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
        catalogZone = zoneId;
        title.textContent = zoneLabel ? window.auroraHomepageMessage("management.ajouter-un-widget-a-la-0", zoneLabel) : window.auroraHomepageMessage("management.catalogue-de-widgets");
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
    let dropPosition;
    let previewChannel;
    let previewTimer;

    function notifyPreview() {
      if (!previewChannel) { return; }
      window.clearTimeout(previewTimer);
      previewTimer = window.setTimeout(
          () => previewChannel.postMessage({type: 'layout-changed'}), 350);
    }

    function setDirty(value) {
      dirty = value;
      save.disabled = saving || !dirty || !preset.value;
      reset.disabled = saving || !dirty;
      if (!saving) { notifyPreview(); }
    }

    function updateCard(card) {
      card.querySelector('[data-widget-visibility]').textContent =
          card.dataset.enabled === 'true' ? window.auroraHomepageMessage("management.masquer") : window.auroraHomepageMessage("management.afficher");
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
        label.textContent = window.auroraHomepageMessage("management.zone-0", index + 1);
        const empty = document.createElement('span');
        empty.className = 'homepage-layout-zone-empty';
        empty.textContent = window.auroraHomepageMessage("management.aucun-widget");
        const heading = document.createElement('div');
        heading.className = 'homepage-layout-zone-heading';
        const add = document.createElement('button');
        add.type = 'button';
        add.className = 'homepage-catalog-icon';
        add.dataset.addToZone = label.textContent.toLowerCase();
        add.textContent = '+';
        add.title = window.auroraHomepageMessage("management.ajouter-un-widget-a-la-0", add.dataset.addToZone);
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
          ? window.auroraHomepageMessage("management.les-widgets-des-zones-retirees-ont-ete") : '';
    });
    function layoutParameters() {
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
      return parameters;
    }

    const previewLink = management.querySelector('[data-preview-homepage]');
    const previewChannelId = window.history?.state?.auroraLayoutPreview
        || window.crypto?.randomUUID?.();
    if (previewLink && previewChannelId && window.BroadcastChannel) {
      window.history.replaceState({...window.history.state, auroraLayoutPreview: previewChannelId}, '');
      const savedPreview = new URL(previewLink.href);
      savedPreview.hash = 'aurora-layout-preview=' + previewChannelId;
      previewLink.href = savedPreview.href;
      previewChannel = new BroadcastChannel('aurora-layout-preview:' + previewChannelId);
      notifyPreview();
      previewChannel.addEventListener('message', async ({data}) => {
        if (data?.type !== 'refresh' || saving) { return; }
        let url = savedPreview;
        if (dirty && preset.value) {
          const parameters = layoutParameters();
          parameters.set('previewLayout', 'true');
          parameters.set('csrf', management.dataset.csrf);
          try {
            const responseUrl = await post(parameters, xhr => xhr.status === 200 && xhr.responseURL);
            if (!responseUrl) { return; }
            url = new URL(responseUrl);
            if (url.origin !== savedPreview.origin || url.pathname !== savedPreview.pathname
                || !url.searchParams.has('auroraWidgetPreview')) { return; }
            url.hash = savedPreview.hash;
          } catch {
            return;
          }
        }
        previewChannel.postMessage({type: 'preview', requestId: data.requestId, url: url.href});
      });
    } else {
      previewLink?.addEventListener('click', openDraftPreview);
    }

    function openDraftPreview(event) {
      if (!dirty) { return; }
      event.preventDefault();
      if (saving || !preset.value) { return; }

      const parameters = layoutParameters();
      parameters.set('previewLayout', 'true');
      parameters.set('csrf', management.dataset.csrf);
      const form = document.createElement('form');
      form.method = 'post';
      form.action = management.dataset.endpoint;
      form.target = '_blank';
      form.rel = 'noopener';
      for (const [name, value] of parameters) {
        const input = document.createElement('input');
        input.type = 'hidden';
        input.name = name;
        input.value = value;
        form.append(input);
      }
      const container = document.createElement('div');
      container.hidden = true;
      container.append(form);
      document.body.append(container);
      try {
        // This form is created after Silverpeas initializes the page.
        window.applyTokenSecurity?.(container);
        form.submit();
      } finally {
        container.remove();
      }
    }

    layoutForm.addEventListener('submit', async function(event) {
      event.preventDefault();
      if (save.disabled) { return; }
      saving = true;
      setDirty(true);
      preset.disabled = true;
      status.textContent = window.auroraHomepageMessage("management.enregistrement");
      const parameters = layoutParameters();
      try {
        const result = await post(parameters);
        if (result === 200) {
          dirty = false;
          window.location.reload();
          return;
        }
        status.textContent = result === 409
            ? window.auroraHomepageMessage("management.la-page-a-ete-modifiee-rechargez-la")
            : window.auroraHomepageMessage("management.enregistrement-impossible");
      } catch (error) {
        status.textContent = window.auroraHomepageMessage("management.enregistrement-impossible-verifiez-votre-connexion");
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
    function findDropPosition(event) {
      const zone = event.target.closest('[data-preview-zone]');
      if (!dragged || !zone || saving) { return; }
      const items = Array.from(zone.querySelector('ul').children).filter(card => card !== dragged);
      const before = items.find(card => {
        const bounds = card.getBoundingClientRect();
        return event.clientY < bounds.top + bounds.height / 2;
      });
      const marker = before || items[items.length - 1];
      return {zone, before: before || null, marker};
    }

    function markDropPosition(position) {
      if (dropPosition?.zone === position?.zone && dropPosition?.before === position?.before
          && dropPosition?.marker === position?.marker) { return; }
      if (dropPosition) {
        delete dropPosition.zone.dataset.dropTarget;
        if (dropPosition.marker) { delete dropPosition.marker.dataset.dropPosition; }
      }
      dropPosition = position;
      if (position) {
        position.zone.dataset.dropTarget = position.marker ? 'widgets' : 'empty';
        if (position.marker) {
          position.marker.dataset.dropPosition = position.before ? 'before' : 'after';
        }
      }
    }

    function finishDrag() {
      markDropPosition();
      if (dragged) { dragged.classList.remove('homepage-dragging'); }
      dragged = undefined;
    }

    preview.addEventListener('dragover', function(event) {
      const position = findDropPosition(event);
      markDropPosition(position);
      if (!position) { return; }
      event.preventDefault();
      event.dataTransfer.dropEffect = 'move';
    });
    preview.addEventListener('dragleave', function(event) {
      if (!event.relatedTarget || !preview.contains(event.relatedTarget)) { markDropPosition(); }
    });
    preview.addEventListener('drop', function(event) {
      const position = findDropPosition(event);
      if (position) {
        event.preventDefault();
        if (dragged.parentElement !== position.zone.querySelector('ul')
            || dragged.nextElementSibling !== position.before) {
          move(dragged, position.zone, position.before);
        }
      }
      finishDrag();
    });
    preview.addEventListener('dragend', finishDrag);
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
        status.textContent = window.auroraHomepageMessage("management.enregistrez-ou-annulez-vos-modifications-avant-de");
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
