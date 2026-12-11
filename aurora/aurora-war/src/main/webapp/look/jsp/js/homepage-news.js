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
window.addEventListener('DOMContentLoaded', async () => {
  const status = document.getElementById('news-status');
  const save = document.getElementById('news-save');
  const widgetType = document.getElementById('news-form').dataset.widgetType;
  const community = ['spaceAdmins', 'navigation', 'faq', 'users', 'selectedUsers', 'subscriptions', 'shortcuts', 'search', 'bookmarks', 'weather'].includes(widgetType);
  const configurationAction = prefix => prefix + widgetType[0].toUpperCase() + widgetType.slice(1);
  const feed = ['events', 'rss'].includes(widgetType);
  const ephemeris = widgetType === 'ephemeris';
  const commonFields = {title: 'title', zone: 'zone', order: 'order', enabled: 'enabled', showTitle: 'show-title'};
  const publications = document.getElementById('news-space');
  const fields = widgetType === 'navigation' ? {
    ...commonFields, apps: 'apps', subspaces: 'subspaces',
    appsHeading: 'apps-heading', subspacesHeading: 'subspaces-heading'
  } : ['spaceAdmins', 'weather'].includes(widgetType) ? commonFields : widgetType === 'bookmarks' ? {...commonFields, showWhenEmpty: 'show-when-empty', emptyFragment: 'empty-fragment'} : widgetType === 'search' ? {...commonFields, mode: 'mode', template: 'template', labelsInside: 'labels-inside', period: 'period', space: 'space'} : widgetType === 'shortcuts' ? {...commonFields, presentation: 'presentation'} : widgetType === 'subscriptions' ? {...commonFields, size: 'size', showMore: 'show-more'} : community ? {...commonFields, size: 'size', ...(widgetType === 'faq'
    ? {source: 'source', selection: 'selection'} : {group: 'group', avatar: 'avatar', fields: 'fields', ...(widgetType === 'selectedUsers' ? {userIds: 'user-ids', presentation: 'presentation'} : {})})} : feed ? {...commonFields, source: 'source', ...(widgetType === 'events'
    ? {maxDays: 'max-days', includeToday: 'include-today', personal: 'personal', importantOnly: 'important', showMore: 'show-more'}
    : {rendering: 'rendering'})} : ephemeris ? {title: 'title', zone: 'zone', order: 'order', enabled: 'enabled', showTitle: 'show-title'} : publications ? {title: 'title', zone: 'zone', order: 'order', enabled: 'enabled', showTitle: 'show-title',
    spaceId: 'space', size: 'size', showMore: 'show-more'} : {source: 'source', size: 'size', rendering: 'rendering',
    ...(document.getElementById('news-include-subspaces') ? {includeSubspaces: 'include-subspaces'} : {}),
    showMoreNews: 'show-more', showAllNews: 'show-all', importantOnly: 'important', enabled: 'enabled', showTitle: 'show-title', title: 'title', zone: 'zone', order: 'order'};
  const control = key => document.getElementById('news-' + fields[key]);
  const endpoint = action => {
    const url = new URL(window.location.href);
    url.searchParams.set('action', action);
    return url;
  };
  const request = (action, body, csrf, parameters) => new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    const url = endpoint(action);
    Object.entries(parameters || {}).forEach(([key, value]) => url.searchParams.set(key, value));
    xhr.open(body ? 'POST' : 'GET', url.pathname + url.search);
    if (body) {
      if (!((typeof FormData !== 'undefined' && body instanceof FormData))) {
        xhr.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded;charset=UTF-8');
      }
      xhr.setRequestHeader('X-Aurora-CSRF', csrf);
    }
    xhr.onload = () => {
      if (xhr.status !== 200) {
        reject(new Error(xhr.status === 409 ? window.auroraHomepageMessage("news.ce-bloc-a-ete-modifie-ailleurs-rechargez")
          : window.auroraHomepageMessage("news.operation-impossible-0", xhr.status)));
        return;
      }
      try { resolve(JSON.parse(xhr.responseText)); }
      catch (error) { reject(new Error(window.auroraHomepageMessage("news.reponse-invalide-verifiez-votre-session"))); }
    };
    xhr.onerror = () => reject(new Error(window.auroraHomepageMessage("news.impossible-de-joindre-le-serveur")));
    xhr.ontimeout = () => reject(new Error(window.auroraHomepageMessage("news.le-serveur-ne-repond-pas")));
    xhr.timeout = 60000;
    xhr.send((typeof FormData !== 'undefined' && body instanceof FormData) ? body : body ? body.toString() : null);
  });
  let waitForUserSelection;
  const spacePage = new URL(window.location.href).searchParams.get('kind') === 'spaces';
  const applications = document.getElementById('news-applications');
  const refreshSearch = () => {
    if (widgetType !== 'search') { return; }
    const advanced = control('mode').value === 'advanced';
    document.getElementById('search-advanced-settings').hidden = !advanced;
    document.getElementById('search-taxonomy-settings').hidden = advanced;
    control('template').required = advanced;
  };
  if (widgetType === 'search') { control('mode').addEventListener('change', refreshSearch); }
  const refreshSource = () => {
    if (spacePage || community || feed || ephemeris || publications) { return; }
    const selected = control('source').value === 'applications';
    document.getElementById('news-applications-field').hidden = !selected;
    applications.required = selected;
    const search = document.getElementById('news-applications-search');
    if (search) { search.disabled = !selected; }
  };
  if (!community && !feed && !ephemeris && !publications) { control('source').addEventListener('change', refreshSource); }
  let revision;
  let csrf;
  document.getElementById('news-context').textContent = window.auroraHomepageMessage("news.choisissez-le-contenu-et-lemplacement-de-ce");
  try {
    const data = await request(community ? configurationAction('load') : feed ? (widgetType === 'events' ? 'loadEvents' : 'loadRss') : ephemeris ? 'loadEphemeris' : publications ? 'loadPublications' : 'loadNews');
    if (widgetType === 'shortcuts') {
      window.AuroraHomeShortcuts.initializeVisibility(data.visibilityGroups);
      window.AuroraHomeShortcuts.load(data.entries, async file => {
        if (file.size > 5242880) { throw new Error(window.auroraHomepageMessage("news.uploadTooLarge")); }
        save.disabled = true;
        try {
          const body = new FormData();
          body.append('image', file);
          return (await request('upload', body, data.csrf)).url;
        } finally { save.disabled = false; }
      });
    }
    revision = data.revision;
    csrf = data.csrf;
    Object.keys(fields).forEach(key => {
      const input = control(key);
      if (input.type === 'checkbox') { input.checked = data[key]; }
      else if (key !== 'zone' || revision || !input.selectedOptions[0]?.defaultSelected) { input.value = data[key]; }
    });
    if (widgetType === 'selectedUsers') {
      waitForUserSelection = window.AuroraSelectedUsers.load(data.selectedUsers, request);
      window.AuroraSelectedUsers.configureSource();
    }
    if (!community && !feed && !ephemeris && !publications && data.source && !['*', 'delegated', 'taxonomy'].includes(data.source)) {
      control('source').value = 'applications';
      applications.value = data.source;
    }
    if (window.AuroraHomepageSources) { await window.AuroraHomepageSources.initialize(request); }
    refreshSource();
    refreshSearch();
    status.textContent = data.configured ? ''
      : window.auroraHomepageMessage("news.les-modifications-seront-appliquees-apres-enregistrement");
    save.disabled = false;
  } catch (error) { status.textContent = error.message; }
  document.getElementById('news-form').addEventListener('submit', async event => {
    event.preventDefault();
    if (save.disabled) { return; }
    save.disabled = true;
    if (waitForUserSelection) { await waitForUserSelection(); }
    const body = new URLSearchParams({revision});
    Object.keys(fields).forEach(key => {
      const input = control(key);
      body.set(key, input.type === 'checkbox' ? input.checked : input.value);
    });
    if (!community && !feed && !ephemeris && !publications && control('source').value === 'applications') {
      body.set('source', applications.value.trim().replace(/\s+/g, ' '));
    }
    if (widgetType === 'shortcuts') { window.AuroraHomeShortcuts.serialize(body); }
    if (widgetType === 'selectedUsers' && !window.AuroraSelectedUsers.serializeSource(body)) {
      status.textContent = document.getElementById('selected-users-group-picker').dataset.label;
      save.disabled = false;
      return;
    }
    if (widgetType === 'bookmarks') { body.set('emptyFragment', control('emptyFragment').value.trim()); }
    if (widgetType === 'search') { body.set('template', control('template').value.trim()); }
    if (community) {
      ['source', 'group', 'fields'].filter(key => fields[key] && !(widgetType === 'selectedUsers' && key === 'group')).forEach(key =>
        body.set(key, control(key).value.trim().replace(/\s+/g, ' ')));
    }
    if (feed) { body.set('source', control('source').value.trim().replace(/\s+/g, ' ')); }
    try {
      const action = community ? configurationAction('save')
        : feed ? (widgetType === 'events' ? 'saveEvents' : 'saveRss')
        : ephemeris ? 'saveEphemeris' : publications ? 'savePublications' : 'saveNews';
      if (window.AuroraWidgetPreview.submit(event, endpoint(action), body, csrf)) { return; }
      const data = await request(action, body, csrf);
      revision = data.revision;
      window.location.href = endpoint('manage').toString();
    } catch (error) { status.textContent = error.message; }
    finally { save.disabled = false; }
  });
});
