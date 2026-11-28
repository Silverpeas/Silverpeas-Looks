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
  shell.auroraLayoutNavigationInstalled = true;
  const context = typeof webContext === 'string' ? webContext : '/silverpeas';
  const endpoint = new URL(context + '/AuroraHomepageContent', window.location.origin);
  const editor = new URL(endpoint);
  editor.searchParams.set('action', 'layoutLibrary');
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
      const submenu = header?.querySelector('.sp_sousMenuAdmin');
      const hasTools = submenu && [...submenu.querySelectorAll('a[onclick]')].some(link =>
        /loadOperation\(\s*(?:4[2-9]|5[0-4])\s*\)/.test(link.getAttribute('onclick')));
      const otherTab = mainMenu && [...mainMenu.querySelectorAll('a[onclick]')].some(link =>
        /loadService\(\s*4\s*\)/.test(link.getAttribute('onclick')));
      const menu = hasTools ? submenu : !otherTab ? mainMenu : null;
      if (menu && page?.spAdminLayout && !menus.has(menu)) {
        menus.add(menu);
        access ??= fetch(endpoint, {cache: 'no-store'}).then(response => response.status === 204)
          .catch(() => false);
        access.then(allowed => {
          if (!allowed || !menu.isConnected || menu.querySelector('#aurora-layout-library-tab')) {
            return;
          }
          const link = doc.createElement('a');
          link.id = 'aurora-layout-library-tab';
          link.href = editor.href;
          link.target = 'AdminBodyContentFrame';
          link.textContent = 'Dispositions des pages d’accueil';
          link.addEventListener('click', event => {
            event.preventDefault();
            page.spAdminLayout.getBody().getContent().load(link.href).catch(() => {
              const frame = doc.querySelector('iframe[name="AdminBodyContentFrame"]');
              if (frame) { frame.src = link.href; }
            });
          });
          if (menu === mainMenu) {
            const item = doc.createElement('li');
            item.append(link);
            menu.append(item);
          } else {
            menu.append(link);
          }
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
