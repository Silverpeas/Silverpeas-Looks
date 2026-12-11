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
// Home shortcuts only. Toolbar shortcuts keep their separate configuration.
window.AuroraHomeShortcuts = (() => {
  const keys = ['label', 'url', 'iconUrl', 'target', 'description'];
  let rows = [];
  let groupPicker;
  const values = () => rows.map(row => ({...Object.fromEntries(keys.map(key => [key, row.inputs[key].value.trim()])),
    visibilityGroups: row.picker.getSelectedGroupIds().join(',')}));
  let uploadImage;
  let draggedIndex = null;
  let uploading = false;
  const icon = path => {
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('aria-hidden', 'true');
    svg.setAttribute('fill', 'none');
    svg.setAttribute('stroke', 'currentColor');
    svg.setAttribute('stroke-width', '1.8');
    svg.setAttribute('stroke-linecap', 'round');
    svg.setAttribute('stroke-linejoin', 'round');
    const shape = document.createElementNS('http://www.w3.org/2000/svg', 'path');
    shape.setAttribute('d', path);
    svg.append(shape);
    return svg;
  };
  const iconButton = (label, path) => {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'simple-button homepage-shortcut-icon-button';
    button.title = label;
    button.setAttribute('aria-label', label);
    button.append(icon(path));
    return button;
  };
  const load = (entries, upload = uploadImage) => {
    uploadImage = upload;
    draggedIndex = null;
    const container = document.getElementById('shortcut-entries');
    container.replaceChildren();
    rows = [];
    entries.forEach((entry, index) => {
      const fieldset = document.createElement('tr');
      const cell = () => {
        const element = document.createElement('td');
        fieldset.append(element);
        return element;
      };
      const handle = iconButton(window.auroraHomepageMessage("shortcuts-editor.deplacer-le-raccourci") + (index + 1) + window.auroraHomepageMessage("shortcuts-editor.fleches-haut-et-bas-au-clavier"),
        'M9 5h.01M15 5h.01M9 12h.01M15 12h.01M9 19h.01M15 19h.01');
      handle.className += ' homepage-shortcut-grip';
      handle.draggable = true;
      const reorder = destination => {
        if (uploading || destination < 0 || destination >= rows.length || destination === index) { return; }
        const entries = values();
        entries.splice(destination, 0, entries.splice(index, 1)[0]);
        load(entries);
        rows[destination].handle.focus();
      };
      handle.addEventListener('keydown', event => {
        if (event.key === 'ArrowUp' || event.key === 'ArrowDown') {
          event.preventDefault();
          reorder(index + (event.key === 'ArrowUp' ? -1 : 1));
        }
      });
      handle.addEventListener('dragstart', event => {
        if (uploading) { event.preventDefault(); return; }
        draggedIndex = index;
        event.dataTransfer.effectAllowed = 'move';
        event.dataTransfer.setData('text/plain', String(index));
        event.dataTransfer.setDragImage(fieldset, 20, 20);
        fieldset.classList.add('is-dragging');
      });
      const clearDrag = () => {
        draggedIndex = null;
        rows.forEach(item => item.element.classList.remove('is-dragging', 'is-drop-target'));
      };
      handle.addEventListener('dragend', clearDrag);
      fieldset.addEventListener('dragover', event => {
        if (draggedIndex === null || uploading || draggedIndex === index) { return; }
        event.preventDefault();
        event.dataTransfer.dropEffect = 'move';
        fieldset.classList.add('is-drop-target');
      });
      fieldset.addEventListener('dragleave', () => fieldset.classList.remove('is-drop-target'));
      fieldset.addEventListener('drop', event => {
        if (draggedIndex === null || uploading) { return; }
        event.preventDefault();
        const source = draggedIndex;
        clearDrag();
        rows[source].reorder(index);
      });
      cell().append(handle);
      const row = {inputs: {}, element: fieldset, handle, reorder};
      rows.push(row);
      const labels = {label: window.auroraHomepageMessage("shortcuts-editor.libelle"), url: 'URL', description: window.auroraHomepageMessage("shortcuts-editor.description"), target: window.auroraHomepageMessage("shortcuts-editor.cible")};
      ['label', 'url', 'description', 'target'].forEach(key => {
        const wrapper = cell();
        const input = document.createElement(key === 'target' ? 'select' : 'input');
        input.id = 'shortcut-' + index + '-' + key;
        input.setAttribute('aria-label', labels[key] + ' du raccourci ' + (index + 1));
        if (key === 'target') {
          const options = new Map([
            ['', window.auroraHomepageMessage("shortcuts-editor.targetDefault")], ['_self', window.auroraHomepageMessage("shortcuts-editor.targetSameFrame")], ['_blank', window.auroraHomepageMessage("shortcuts-editor.targetNewTab")],
            ['bottomFrame', window.auroraHomepageMessage("shortcuts-editor.zone-de-contenu-silverpeas")], ['_top', window.auroraHomepageMessage("shortcuts-editor.fenetre-entiere")],
            ['_parent', window.auroraHomepageMessage("shortcuts-editor.cadre-parent")]
          ]);
          // Preserve named frames already configured, even when they are custom.
          if (entry.target && !options.has(entry.target)) { options.set(entry.target, entry.target); }
          options.forEach((text, value) => {
            const option = document.createElement('option');
            option.value = value;
            option.textContent = text;
            input.append(option);
          });
        } else {
          input.type = 'text';
          input.maxLength = {label: 200, url: 2048, description: 300}[key];
          input.required = key === 'url';
        }
        input.value = entry[key] || '';
        row.inputs[key] = input;
        wrapper.append(input);
      });
      // The stored URL is retained internally; only image import is exposed.
      row.inputs.iconUrl = {value: entry.iconUrl || ''};
      const iconCell = cell();
      const image = document.createElement('input');
      image.type = 'file';
      image.accept = 'image/png,image/jpeg,image/gif,image/webp';
      image.id = 'shortcut-' + index + '-image';
      image.hidden = true;
      const imageLabel = iconButton(window.auroraHomepageMessage("shortcuts-editor.importer-licone-du-raccourci") + (index + 1),
        'M12 16V3m-5 5 5-5 5 5M4 15v5a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-5');
      imageLabel.addEventListener('click', () => image.click());
      const preview = document.createElement('img');
      preview.className = 'homepage-shortcut-preview';
      preview.alt = window.auroraHomepageMessage("shortcuts-editor.apercu-de-licone");
      const refreshPreview = () => {
        preview.hidden = !row.inputs.iconUrl.value;
        preview.src = row.inputs.iconUrl.value;
      };
      refreshPreview();
      const message = document.createElement('p');
      message.setAttribute('role', 'status');
      image.addEventListener('change', async () => {
        if (!image.files.length) { return; }
        uploading = true;
        const controls = rows.flatMap(item => item.controls);
        const disabled = controls.map(control => control.disabled);
        controls.forEach(control => { control.disabled = true; });
        document.getElementById('shortcut-add').disabled = true;
        message.textContent = window.auroraHomepageMessage("shortcuts-editor.envoi-de-limage");
        try {
          row.inputs.iconUrl.value = await uploadImage(image.files[0]);
          refreshPreview();
          message.textContent = window.auroraHomepageMessage("shortcuts-editor.image-importee-enregistrez-le-widget-pour-appliquer");
        } catch (error) { message.textContent = error.message; }
        finally {
          uploading = false;
          image.value = '';
          controls.forEach((control, index) => { control.disabled = disabled[index]; });
          document.getElementById('shortcut-add').disabled = rows.length >= 100;
        }
      });
      iconCell.className = 'homepage-shortcut-icon';
      const imageControls = document.createElement('div');
      imageControls.className = 'homepage-shortcut-image-controls';
      imageControls.append(preview, imageLabel, image);
      iconCell.append(imageControls, message);
      const groupCell = document.createElement('div');
      cell().append(groupCell);
      groupCell.id = 'shortcut-' + index + '-groups';
      const actions = document.createElement('div');
      actions.className = 'homepage-shortcut-actions';
      const remove = iconButton(window.auroraHomepageMessage("shortcuts-editor.supprimer-le-raccourci") + (index + 1),
        'M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7');
      remove.className += ' homepage-shortcut-remove';
      remove.addEventListener('click', () => {
        const entries = values();
        entries.splice(index, 1);
        load(entries);
        document.getElementById('shortcut-add').focus();
      });
      actions.append(remove);
      row.controls = [...Object.values(row.inputs).filter(input => input !== row.inputs.iconUrl),
        handle, imageLabel, image, remove];
      cell().append(actions);
      container.append(fieldset);
      row.picker = createPicker(groupCell.id, entry.visibilityGroups);
    });
    const add = document.getElementById('shortcut-add');
    add.disabled = rows.length >= 100;
    add.onclick = () => {
      if (rows.length >= 100) { return; }
      load([...values(), {label: '', url: '', iconUrl: '', target: ''}]);
      rows[rows.length - 1].inputs.label.focus();
    };
  };
  const serialize = body => {
    const entries = values();
    body.set('visibilityGroups', groupPicker.getSelectedGroupIds().join(','));
    body.set('count', entries.length);
    entries.forEach((entry, index) => [...keys, 'visibilityGroups'].forEach(key => body.set('entry.' + index + '.' + key, entry[key])));
  };
  const createPicker = (rootContainerId, groups) => new window.UserGroupSelect({
      rootContainerId,
      selectionType: 'GROUP',
      multiple: true,
      initialGroupIds: groups ? groups.split(',') : []
    });
  const initializeVisibility = groups => {
    groupPicker = createPicker('shortcut-visibility-groups', groups);
  };
  return {load, serialize, initializeVisibility};
})();
