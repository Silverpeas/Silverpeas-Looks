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
  const preview = form.querySelector('[data-preview]');
  const mobile = form.querySelector('[data-mobile]');
  const status = form.querySelector('[role="status"]');
  const save = form.querySelector('[data-save]');
  const copy = form.querySelector('[data-copy]');
  const remove = form.querySelector('[data-delete]');
  const add = form.querySelector('[data-add]');
  const entries = Array.from(document.querySelectorAll('.layout-library-entry'));
  const name = form.elements.namedItem('name');
  const description = form.elements.namedItem('description');
  let entry;
  let rows;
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

  function renderPreview() {
    let zone = 0;
    const display = rows.map(row => {
      const line = element('div');
      line.className = 'layout-library-preview-row';
      line.style.gridTemplateColumns = row.map(column =>
        'minmax(0,' + (column.width || 1) + 'fr)').join(' ');
      row.forEach(() => line.append(element('span', 'Zone ' + (++zone))));
      return line;
    });
    preview.replaceChildren(...display);
    preview.classList.toggle('is-mobile', mobile.checked);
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

  function render() {
    const canEdit = editable();
    name.readOnly = description.readOnly = !canEdit;
    save.hidden = !canEdit;
    copy.hidden = !entry;
    remove.hidden = !entry || !canEdit;
    add.hidden = !canEdit;
    add.disabled = rows.length >= 12;
    rowsContainer.replaceChildren(...rows.map((row, index) => {
      const fieldset = element('fieldset');
      fieldset.append(element('legend', 'Ligne ' + (index + 1)));
      const columns = element('div');
      columns.className = 'layout-library-controls';
      const countLabel = element('label', 'Colonnes ');
      const count = element('select');
      [1, 2, 3, 4].forEach(size => count.add(new Option(size, size, false, size === row.length)));
      count.disabled = !canEdit;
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
      columns.append(countLabel);
      row.forEach((column, columnIndex) => {
        const label = element('label', 'Largeur ' + (columnIndex + 1) + ' (%) ');
        const input = element('input');
        input.type = 'number';
        input.min = 1;
        input.max = 100;
        input.required = true;
        input.readOnly = !canEdit;
        input.value = column.width;
        input.addEventListener('input', () => {
          column.width = Number(input.value);
          dirty = true;
          renderPreview();
        });
        label.append(input);
        columns.append(label);
      });
      fieldset.append(columns);
      if (canEdit) {
        const controls = element('div');
        controls.className = 'layout-library-controls';
        function move(target, buttonIndex) {
          rows.splice(index, 1);
          rows.splice(target, 0, row);
          dirty = true;
          render();
          const buttons = rowsContainer.children[target].querySelectorAll('button');
          (buttons[buttonIndex].disabled ? buttons[1 - buttonIndex] : buttons[buttonIndex]).focus();
        }
        controls.append(action('Monter', () => move(index - 1, 0), index === 0),
          action('Descendre', () => move(index + 1, 1), index === rows.length - 1),
          action('Retirer la ligne', () => {
            rows.splice(index, 1);
            dirty = true;
            render();
            rowsContainer.children[Math.min(index, rows.length - 1)].querySelector('select').focus();
          }, rows.length === 1));
        fieldset.append(controls);
      }
      return fieldset;
    }));
    renderPreview();
  }

  function select(button, duplicate = false) {
    if (pending || (dirty && !window.confirm('Abandonner les modifications en cours ?'))) {
      return;
    }
    entry = duplicate ? undefined : button;
    const definition = button?.dataset.definition || 'main:100';
    rows = definition.split(';').map(row => row.split(',').map(zone => {
      const [id, width] = zone.split(':');
      return {id, width: Number(width)};
    }));
    name.value = button ? button.textContent.trim() + (duplicate ? ' (copie)' : '') : '';
    if (duplicate) { name.value = name.value.slice(0, 120); }
    description.value = button?.dataset.description || '';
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
        status.textContent = 'Saisissez un nom pour la disposition.';
        name.focus();
        return;
      }
      const invalid = rows.findIndex(row => row.reduce((sum, column) => sum + column.width, 0) !== 100);
      if (invalid >= 0) {
        status.textContent = 'Les largeurs de la ligne ' + (invalid + 1) + ' doivent totaliser 100 %.';
        rowsContainer.children[invalid].querySelector('input').focus();
        return;
      }
    }
    pending = true;
    save.disabled = remove.disabled = true;
    status.textContent = 'Enregistrement…';
    const definition = rows.map(row => row.map(column => column.id + ':' + column.width).join(',')).join(';');
    const body = new URLSearchParams({operation, definition, name: name.value,
      description: description.value, id: entry?.dataset.id || '', revision: entry?.dataset.revision || ''});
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
        ? 'Cette disposition a changé. Rechargez la bibliothèque avant de réessayer.'
        : 'Impossible d’enregistrer la modification.';
    } catch (error) {
      status.textContent = 'Impossible de joindre le serveur.';
    }
    pending = false;
    save.disabled = remove.disabled = false;
  }

  entries.forEach(button => button.addEventListener('click', () => select(button)));
  document.querySelector('[data-new]').addEventListener('click', () => select());
  mobile.addEventListener('change', renderPreview);
  [name, description].forEach(input => input.addEventListener('input', () => { dirty = true; }));
  add.addEventListener('click', () => {
    rows.push([newZone()]);
    dirty = true;
    render();
    rowsContainer.lastElementChild.querySelector('select').focus();
  });
  copy.addEventListener('click', () => select(entry, true));
  remove.addEventListener('click', () => {
    if (window.confirm('Supprimer cette disposition de la bibliothèque ?')) { submit('delete'); }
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
