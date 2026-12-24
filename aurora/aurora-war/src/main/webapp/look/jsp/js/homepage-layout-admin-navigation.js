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

(function() {
  const shell = window.top;
  if (shell.auroraLayoutNavigationInstalled) { return; }
  // The banner is loaded as HTML and its external script is evaluated separately.
  const labels = document.getElementById('aurora-homepage-admin-labels')?.dataset;
  if (!labels) { return; }
  shell.auroraLayoutNavigationInstalled = true;
  const context = typeof webContext === 'string' ? webContext : '/silverpeas';
  const endpoint = new URL(context + '/AuroraHomepageContent', window.location.origin);
  const entries = [
    {id: 'aurora-layout-library-tab', action: 'layoutLibrary', label: labels.layouts},
    {id: 'aurora-template-library-tab', action: 'templateLibrary', label: labels.templates},
    {id: 'aurora-appearance-library-tab', action: 'appearanceLibrary', label: labels.appearances}
  ];
  endpoint.searchParams.set('action', 'layoutLibraryAccess');
  const documents = new WeakSet();
  const frames = new WeakSet();
  const menus = new WeakSet();
  let access;

  function inspect(doc) {
    if (!doc?.documentElement || documents.has(doc)) { return; }
    documents.add(doc);
    function visit(frame) {
      if (frame.contentDocument) { inspect(frame.contentDocument); }
    }
    function update() {
      const page = doc.defaultView;
      const header = doc.querySelector('#sp-admin-layout-header-part');
      const mainMenu = header?.querySelector('.sp_menuAdmin');
      if (mainMenu && page?.spAdminLayout && !menus.has(mainMenu)) {
        menus.add(mainMenu);
        access ??= fetch(endpoint, {cache: 'no-store'}).then(response => response.status === 204)
          .catch(() => false);
        access.then(allowed => {
          if (!allowed || !mainMenu.isConnected) { return; }
          const nativeTab = mainMenu.querySelector('li.select');
          const nativeSubmenu = header.querySelector('.sp_sousMenuAdmin');
          const tab = doc.createElement('li');
          const tabLink = doc.createElement('a');
          const tabLabel = doc.createElement('span');
          tabLink.target = 'AdminBodyContentFrame';
          tabLabel.textContent = labels.title;
          tabLink.append(tabLabel);
          tab.append(tabLink);

          const submenu = doc.createElement('nav');
          submenu.className = 'sp_sousMenuAdmin';
          submenu.setAttribute('aria-label', labels.title);
          submenu.hidden = true;
          const links = entries.map(entry => {
            const library = new URL(endpoint);
            library.searchParams.set('action', entry.action);
            const link = doc.createElement('a');
            link.id = entry.id;
            link.href = library.href;
            link.target = tabLink.target;
            link.textContent = entry.label;
            submenu.append(link);
            return link;
          });

          function open(link) {
            nativeSubmenu?.setAttribute('hidden', '');
            nativeTab?.classList.remove('select');
            tab.classList.add('select');
            tabLabel.classList.add('textePetitBold');
            submenu.hidden = false;
            links.forEach(entry => {
              entry.classList.toggle('select', entry === link);
              if (entry === link) {
                entry.setAttribute('aria-current', 'page');
              } else {
                entry.removeAttribute('aria-current');
              }
            });
            page.spAdminLayout.getBody().load(link.href);
          }

          tabLink.href = links[0].href;
          tabLink.addEventListener('click', event => {
            event.preventDefault();
            if (submenu.hidden) { open(links[0]); }
          });
          links.forEach(link => link.addEventListener('click', event => {
            event.preventDefault();
            open(link);
          }));
          mainMenu.addEventListener('click', event => {
            if (submenu.hidden || tab.contains(event.target) || !event.target.closest('a')) {
              return;
            }
            submenu.hidden = true;
            tab.classList.remove('select');
            tabLabel.classList.remove('textePetitBold');
            nativeTab?.classList.add('select');
            nativeSubmenu?.removeAttribute('hidden');
          }, true);
          mainMenu.append(tab);
          (nativeSubmenu || mainMenu).after(submenu);
        });
      }
      doc.querySelectorAll('iframe, frame').forEach(frame => {
        if (!frames.has(frame)) {
          frames.add(frame);
          frame.addEventListener('load', () => visit(frame));
        }
        visit(frame);
      });
    }
    new MutationObserver(update).observe(doc.documentElement, {childList: true, subtree: true});
    update();
  }

  inspect(shell.document);
})();
