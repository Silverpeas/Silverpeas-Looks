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
  const body = spLayout.getBody();
  body.ready(function() {
    const navigation = body.getNavigation();
    const container = navigation.getContainer();
    const {navigationEnabled, navigationParameters, navigationSettingsUrl} = container.dataset;
    const enabledByDefault = navigationEnabled === 'true';
    const toggles = body.getToggles();
    let visible = false;
    // Only the collapsed mode keeps a temporary user choice within a space.
    let folded = null;
    let activeSpace = '';
    let revision = 0;

    function display(show, collapseByDefault = false) {
      folded = collapseByDefault ? (folded ?? true) : null;
      visible = show;
      if (folded) {
        navigation.hide(false);
        toggles.showNavigationToggle();
        toggles.navigationToggle.reduce();
      } else if (show) {
        toggles.navigationToggle.enlarge();
        navigation.show();
      } else {
        navigation.hide(true);
      }
    }

    async function applySpaceSetting(spaceId) {
      const current = ++revision;
      const url = new URL(navigationSettingsUrl, document.baseURI);
      url.search = new URLSearchParams({action: 'spaceNavigation', kind: 'spaces', owner: spaceId});
      let setting = 'inherit';
      try {
        const response = await fetch(url, {cache: 'no-store'});
        if (response.ok) {
          setting = (await response.text()).trim();
        }
      } catch {
        // Keep the skin setting if the space setting is temporarily unavailable.
      }
      if (current === revision && container.isConnected) {
        applyVisibility(setting);
      }
    }

    function applyVisibility(setting) {
      if (setting === 'collapsed') {
        display(true, true);
      } else {
        display(setting === 'show' || (setting !== 'hide' && enabledByDefault));
      }
    }

    function spaceKey(id) {
      return String(id).replace(/^WA/, '');
    }

    // Record the user's intent before the platform handles the click and emits 'show'.
    toggles.getContainer().addEventListener('click', function(event) {
      if (folded !== null && event.target.closest('#navigation-toggle')) {
        folded = navigation.isShown();
      }
    }, true);
    // Core refreshes the toggle after each content load and hides it for a closed pane.
    body.getContent().addEventListener('load', function() {
      if (folded) {
        toggles.showNavigationToggle();
      }
    }, 'aurora-space-navigation-content');
    navigation.addEventListener('show', function() {
      if (folded) {
        navigation.hide(false);
      } else if (!visible) {
        navigation.hide(true);
      }
    }, 'aurora-space-navigation-show');
    navigation.addEventListener('start-load', function(event) {
      const context = event.detail.data;
      // The tree can initialize without a space id after openMySpace has opened the menu.
      if (activeSpace === '-10' && context.src && context.src.Init === '1' &&
          !context.currentSpaceId && !context.currentComponentId &&
          !context.contentNotRelatedToSpaceOrPersonalSpace &&
          container.querySelector('#spacePerso.spaceLevelPersoOn')) {
        return;
      }
      const previousSpace = activeSpace;
      if (context.currentSpaceId || context.contentNotRelatedToSpaceOrPersonalSpace ||
          !context.currentComponentId) {
        activeSpace = context.currentSpaceId || '';
      }
      if (spaceKey(activeSpace) !== spaceKey(previousSpace)) {
        folded = null;
      }
      if (context.isPersonalSpace || activeSpace === '-10') {
        ++revision;
        display(true);
      } else if (activeSpace) {
        applySpaceSetting(activeSpace);
      } else {
        ++revision;
        display(Boolean(context.currentComponentId) && enabledByDefault);
      }
    }, 'aurora-space-navigation');

    container.addEventListener('aurora-navigation-setting-saved', function(event) {
      const {owner, visibility} = event.detail;
      if (spaceKey(activeSpace) === spaceKey(owner)) {
        // The redirected management page already contains the persisted value.
        // Ignore any read started before the save.
        ++revision;
        folded = null;
        applyVisibility(visibility);
      }
    });
    navigation.load(JSON.parse(navigationParameters));
  });
})();
