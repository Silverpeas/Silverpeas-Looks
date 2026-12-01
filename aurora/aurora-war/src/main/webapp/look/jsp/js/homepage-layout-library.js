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

function initializeHomepageLayoutLibrary() {
  const form = document.querySelector('.layout-library form');
  const rowsContainer = form.querySelector('[data-rows]');
  const status = form.querySelector('[role="status"]');
  const save = form.querySelector('[data-save]');
  const copy = form.querySelector('[data-copy]');
  const remove = form.querySelector('[data-delete]');
  const addButtons = Array.from(form.querySelectorAll('[data-add]'));
  const entries = Array.from(document.querySelectorAll('.layout-library-entry'));
  const name = form.elements.namedItem('name');
  const description = form.elements.namedItem('description');
  const rowGap = form.elements.namedItem('rowGap');
  const columnGap = form.elements.namedItem('columnGap');
  const propagate = form.elements.namedItem('propagateLayout');
  const propagateField = form.querySelector('[data-propagate-layout]');
  let entry;
  let rows;
  let activeRow = 0;
  let dirty = false;
  let pending = false;

  function element(tag, text) {
    const node = document.createElement(tag);
    if (text) { node.textContent = text; }
    return node;
  }

  function action(label, handler, disabled) {
    const button = element('button', label);
    button.type = 'button';
    button.disabled = Boolean(disabled);
    button.addEventListener('click', handler);
    return button;
  }

  function editable() {
    return !entry || entry.dataset.custom === 'true';
  }

  function parseDefinition(definition) {
    return definition.split('|')[0].split(';').map(row => row.split(',').map(zone => {
      const [id, width] = zone.split(':');
      return {id, width: Number(width)};
    }));
  }

  function drawRow(row, firstZone) {
    const diagram = element('span');
    diagram.className = 'layout-library-diagram';
    diagram.setAttribute('aria-hidden', 'true');
    updateDiagram(diagram, row);
    row.forEach((column, index) => {
      const zone = element('span');
      if (firstZone !== undefined) {
        zone.textContent = window.auroraHomepageMessage("layout-library.zone-0-1", firstZone + index, column.width);
      }
      diagram.append(zone);
    });
    return diagram;
  }

  function updateDiagram(diagram, row) {
    diagram.style.gridTemplateColumns = row.map(column =>
      'minmax(0,' + (column.width || 1) + 'fr)').join(' ');
  }

  function equalize(row) {
    const width = Math.floor(100 / row.length);
    row.forEach((column, index) => {
      column.width = width + Number(index < 100 % row.length);
    });
  }

  function newZone() {
    const ids = new Set(rows.flat().map(column => column.id));
    if (!ids.has('main')) { return {id: 'main', width: 100}; }
    let index = 2;
    while (ids.has('zone-' + index)) { index++; }
    return {id: 'zone-' + index, width: 100};
  }

  function updateSpacing() {
    rowsContainer.dataset.rowGap = rowGap.value;
    rowsContainer.dataset.columnGap = columnGap.value;
  }

  function render() {
    const canEdit = editable();
    name.readOnly = description.readOnly = !canEdit;
    rowGap.disabled = columnGap.disabled = !canEdit;
    updateSpacing();
    save.hidden = !canEdit;
    copy.hidden = !entry;
    remove.hidden = !entry || !canEdit;
    propagateField.hidden = propagate.disabled = !entry || !canEdit;
    addButtons.forEach(button => {
      button.hidden = !canEdit;
      button.disabled = rows.length >= 12;
    });
    let firstZone = 1;
    rowsContainer.replaceChildren(...rows.map((row, index) => {
      const card = element('div');
      card.className = 'layout-library-row';
      const diagram = drawRow(row, firstZone);
      const zoneOffset = firstZone;
      firstZone += row.length;
      const heading = element('span', window.auroraHomepageMessage("layout-library.ligne") + (index + 1));
      heading.className = 'layout-library-row-title';
      if (!canEdit) {
        card.append(heading, diagram);
        return card;
      }
      const selected = index === activeRow;
      card.classList.toggle('is-selected', selected);
      const selectRow = action('', () => {
        activeRow = index;
        render();
        focusRow(index);
      });
      selectRow.className = 'layout-library-row-select';
      selectRow.setAttribute('aria-expanded', String(selected));
      selectRow.append(heading, diagram);
      selectRow.setAttribute('aria-label', window.auroraHomepageMessage("layout-library.0-1-colonne-s", heading.textContent, row.length));
      card.append(selectRow);
      if (!selected) { return card; }

      const controls = element('div');
      controls.className = 'layout-library-controls layout-library-row-settings';
      const countLabel = element('label', window.auroraHomepageMessage("layout-library.colonnes"));
      const count = element('select');
      [1, 2, 3, 4].forEach(size => count.add(new Option(size, size, false, size === row.length)));
      count.addEventListener('change', () => {
        const size = Number(count.value);
        row.splice(size);
        while (row.length < size) { row.push(newZone()); }
        equalize(row);
        dirty = true;
        render();
        rowsContainer.children[index].querySelector('select').focus();
      });
      countLabel.append(count);
      controls.append(countLabel);
      const ratios = [];
      let slider;
      function updateWidths() {
        dirty = true;
        updateDiagram(diagram, row);
        row.forEach((column, columnIndex) => {
          diagram.children[columnIndex].textContent =
            window.auroraHomepageMessage("layout-library.zone") + (zoneOffset + columnIndex) + ' · ' + column.width + ' %';
        });
        ratios.forEach(button => button.setAttribute('aria-pressed',
          String(Number(button.dataset.ratio) === row[0].width)));
        if (slider) {
          slider.value = row[0].width;
          slider.setAttribute('aria-valuetext', row[0].width + ' %');
        }
      }
      function setRatio(width) {
        row[0].width = width;
        row[1].width = 100 - width;
        updateWidths();
      }
      if (row.length === 2) {
        [30, 50, 70, 80].forEach(width => {
          const button = action(width + '/' + (100 - width), () => setRatio(width));
          button.dataset.ratio = width;
          button.setAttribute('aria-pressed', String(row[0].width === width));
          ratios.push(button);
        });
        const label = element('label', window.auroraHomepageMessage("layout-library.largeur-de-gauche"));
        slider = element('input');
        slider.type = 'range';
        slider.min = 1;
        slider.max = 99;
        slider.value = row[0].width;
        slider.setAttribute('aria-valuetext', row[0].width + ' %');
        slider.addEventListener('input', () => setRatio(Number(slider.value)));
        label.append(slider);
        controls.append(...ratios, label);
      } else if (row.length > 2) {
        row.forEach((column, columnIndex) => {
          const label = element('label', window.auroraHomepageMessage("layout-library.largeur") + (columnIndex + 1) + ' (%)');
          const input = element('input');
          input.type = 'number';
          input.min = 1;
          input.max = 100;
          input.required = true;
          input.value = column.width;
          input.addEventListener('input', () => {
            column.width = Number(input.value);
            updateWidths();
          });
          label.append(input);
          controls.append(label);
        });
      }
      const rowActions = element('div');
      rowActions.className = 'layout-library-controls layout-library-row-actions';
      function move(target) {
        rows.splice(index, 1);
        rows.splice(target, 0, row);
        activeRow = target;
        dirty = true;
        render();
        focusRow(target);
      }
      rowActions.append(action(window.auroraHomepageMessage("layout-library.monter"), () => move(index - 1), index === 0),
        action(window.auroraHomepageMessage("layout-library.descendre"), () => move(index + 1), index === rows.length - 1),
        action(window.auroraHomepageMessage("layout-library.retirer-la-ligne"), () => {
          rows.splice(index, 1);
          activeRow = Math.min(index, rows.length - 1);
          dirty = true;
          render();
          focusRow(activeRow);
        }, rows.length === 1));
      card.append(controls, rowActions);
      return card;
    }));
  }

  function focusRow(index) {
    rowsContainer.children[index].querySelector('.layout-library-row-select').focus();
  }

  function select(button, duplicate = false) {
    if (pending || (dirty && !window.confirm(window.auroraHomepageMessage("layout-library.abandonner-les-modifications-en-cours")))) {
      return;
    }
    entry = duplicate ? undefined : button;
    const definition = button?.dataset.definition || 'main:100';
    rows = parseDefinition(definition);
    const [, savedRowGap = 'DEFAULT', savedColumnGap = 'DEFAULT'] = definition.split('|');
    rowGap.value = savedRowGap;
    columnGap.value = savedColumnGap;
    activeRow = 0;
    name.value = button ? button.querySelector('[data-entry-name]').textContent.trim() +
      (duplicate ? window.auroraHomepageMessage("layout-library.copie") : '') : '';
    if (duplicate) { name.value = name.value.slice(0, 120); }
    description.value = button?.dataset.description || '';
    propagate.checked = false;
    entries.forEach(item => item.setAttribute('aria-pressed', String(item === entry)));
    status.textContent = '';
    dirty = duplicate;
    render();
    if (!entry) { name.focus(); }
  }

  async function submit(operation) {
    if (pending || !editable()) { return; }
    if (operation === 'save') {
      if (!name.value.trim()) {
        status.textContent = window.auroraHomepageMessage("layout-library.saisissez-un-nom-pour-la-disposition");
        name.focus();
        return;
      }
      const invalid = rows.findIndex(row => row.some(column => !Number.isInteger(column.width) || column.width < 1) ||
        row.reduce((sum, column) => sum + column.width, 0) !== 100);
      if (invalid >= 0) {
        status.textContent = window.auroraHomepageMessage("layout-library.les-largeurs-de-la-ligne-0-doivent", invalid + 1);
        activeRow = invalid;
        render();
        rowsContainer.children[invalid].querySelector('input').focus();
        return;
      }
    }
    pending = true;
    save.disabled = remove.disabled = true;
    status.textContent = window.auroraHomepageMessage("layout-library.enregistrement");
    const tracks = rows.map(row => row.map(column => column.id + ':' + column.width).join(',')).join(';');
    const definition = [tracks, rowGap.value, columnGap.value].join('|');
    const body = new URLSearchParams({operation, definition, name: name.value,
      description: description.value, id: entry?.dataset.id || '', revision: entry?.dataset.revision || ''});
    if (operation === 'save' && !propagate.disabled && propagate.checked) {
      body.set('propagateLayout', 'true');
    }
    try {
      // Silverpeas adds its session token to XMLHttpRequest.send.
      const responseStatus = await new Promise((resolve, reject) => {
        const xhr = new XMLHttpRequest();
        xhr.open('POST', form.getAttribute('action'));
        xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
        xhr.setRequestHeader('X-Aurora-CSRF', form.dataset.csrf);
        xhr.onload = () => resolve(xhr.status);
        xhr.onerror = () => reject(new Error('Network error'));
        xhr.ontimeout = () => reject(new Error('Request timeout'));
        xhr.timeout = 60000;
        xhr.send(body.toString());
      });
      if (responseStatus === 204) {
        dirty = false;
        window.location.reload();
        return;
      }
      status.textContent = [404, 409].includes(responseStatus)
        ? window.auroraHomepageMessage("layout-library.cette-disposition-a-change-rechargez-la-bibliotheque")
        : window.auroraHomepageMessage("layout-library.impossible-denregistrer-la-modification");
    } catch (error) {
      status.textContent = window.auroraHomepageMessage("layout-library.impossible-de-joindre-le-serveur");
    }
    pending = false;
    save.disabled = remove.disabled = false;
  }

  entries.forEach(button => {
    const thumbnail = element('span');
    thumbnail.className = 'layout-library-thumbnail';
    parseDefinition(button.dataset.definition).forEach(row => thumbnail.append(drawRow(row)));
    button.prepend(thumbnail);
    button.addEventListener('click', () => select(button));
  });
  document.querySelector('[data-new]').addEventListener('click', () => select());
  [name, description].forEach(input => input.addEventListener('input', () => { dirty = true; }));
  [rowGap, columnGap].forEach(select => select.addEventListener('change', () => {
    dirty = true;
    updateSpacing();
  }));
  addButtons.forEach(button => button.addEventListener('click', () => {
    const row = [];
    rows.push(row);
    while (row.length < Number(button.dataset.add)) { row.push(newZone()); }
    equalize(row);
    activeRow = rows.length - 1;
    dirty = true;
    render();
    focusRow(activeRow);
  }));
  copy.addEventListener('click', () => select(entry, true));
  remove.addEventListener('click', () => {
    if (window.confirm(window.auroraHomepageMessage("layout-library.supprimer-cette-disposition-de-la-bibliotheque"))) { submit('delete'); }
  });
  form.addEventListener('submit', event => {
    event.preventDefault();
    submit('save');
  });
  window.addEventListener('beforeunload', event => {
    if (dirty) { event.preventDefault(); event.returnValue = ''; }
  });
  select(entries[0]);
}

if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', initializeHomepageLayoutLibrary, {once: true});
} else {
  initializeHomepageLayoutLibrary();
}
