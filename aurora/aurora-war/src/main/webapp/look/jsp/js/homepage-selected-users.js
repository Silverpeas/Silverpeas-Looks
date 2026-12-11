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
window.AuroraSelectedUsers = {
  configureSource() {
    const source = document.getElementById('selected-users-source');
    const group = document.getElementById('news-group');
    const groupSection = document.getElementById('selected-users-group');
    const manualSection = document.getElementById('selected-users-manual');
    const limit = document.getElementById('news-size');
    const picker = document.getElementById('selected-users-group-picker');
    source.value = group.value ? 'group' : 'manual';
    const refresh = () => {
      groupSection.hidden = source.value !== 'group';
      manualSection.hidden = !groupSection.hidden;
      limit.disabled = groupSection.hidden;
    };
    source.addEventListener('change', refresh);
    refresh();
    new window.UserGroupSelect({
      rootContainerId: picker.id,
      selectionType: 'GROUP',
      multiple: false,
      initialGroupIds: group.value ? [group.value] : [],
      userPanelButtonLabel: picker.dataset.label,
      onChange(selection) {
        group.value = selection.getSelectedGroupIds()[0] || '';
      }
    });
  },

  serializeSource(body) {
    if (document.getElementById('selected-users-source').value === 'group') {
      body.set('userIds', '');
      return Boolean(body.get('group'));
    }
    body.set('group', '');
    body.set('size', '100');
    return true;
  },

  load(initial, request) {
    const picker = document.getElementById('selected-users-picker');
    const list = document.getElementById('selected-users-list');
    const value = document.getElementById('news-user-ids');
    const status = document.getElementById('selected-users-status');
    let selected = initial || [];
    const render = () => {
      value.value = selected.map(user => user.id).join(' ');
      list.replaceChildren();
      selected.forEach(user => {
        const item = document.createElement('li');
        const label = document.createElement('span');
        label.textContent = user.label;
        const remove = document.createElement('button');
        remove.type = 'button';
        remove.className = 'simple-button';
        remove.textContent = '×';
        remove.setAttribute('aria-label', window.auroraHomepageMessage("selected-users.retirer") + user.label);
        remove.addEventListener('click', () => {
          selected = selected.filter(person => person.id !== user.id);
          render();
          picker.querySelector('input:not([type="hidden"])')?.focus();
        });
        item.append(label, remove);
        list.append(item);
      });
    };
    let pending = Promise.resolve();
    new window.UserGroupSelect({
      rootContainerId: picker.id,
      selectionType: 'USER',
      multiple: true,
      noSelectionClear: true,
      userPanelButtonLabel: picker.dataset.label,
      onChange(selection) {
        const ids = [...new Set(selection.getSelectedUserIds().map(String))];
        if (!ids.length) { return pending; }
        selection.removeAll();
        pending = pending.then(async () => {
          const existing = new Set(selected.map(user => user.id));
          const candidates = ids.filter(id => !existing.has(id));
          if (!candidates.length) { return; }
          const remaining = 100 - selected.length;
          if (!remaining) {
            status.textContent = window.auroraHomepageMessage("selected-users.100-utilisateurs-maximum");
            return;
          }
          const requested = candidates.slice(0, 100);
          const data = await request('selectableUsers', null, null, {ids: requested.join(' ')});
          selected.push(...data.users.slice(0, 100 - selected.length));
          render();
          status.textContent = candidates.length > requested.length || data.users.length > remaining
            ? window.auroraHomepageMessage("selected-users.100-utilisateurs-maximum")
            : data.users.length !== requested.length
              ? window.auroraHomepageMessage("selected-users.selection-ineligible") : '';
        }).catch(error => { status.textContent = error.message; });
        return pending;
      }
    });
    render();
    return () => pending;
  }
};
