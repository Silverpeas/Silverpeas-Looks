<%--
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
 --%>
<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<view:sp-page>
<view:sp-head-part>
  <title>Dispositions des pages d’accueil</title>
  <view:link href="/look/jsp/css/homepage-layout-library.css?v=1"/>
  <view:script src="/look/jsp/js/homepage-layout-library.js?v=3"/>
</view:sp-head-part>
<view:sp-body-part>
<main class="layout-library">
  <h1>Dispositions des pages d’accueil</h1>
  <div class="layout-library-columns">
    <section class="layout-library-panel" aria-labelledby="layout-library-list">
      <h2 id="layout-library-list">Bibliothèque</h2>
      <button type="button" data-new>Nouvelle disposition</button>
      <ul class="layout-library-list">
        <c:forEach items="${layoutLibrary}" var="entry">
          <li>
            <button type="button" class="layout-library-entry" data-id="${entry.id}"
                data-definition="${entry.definition}" data-custom="${entry.custom}"
                data-revision="${layoutLibraryRevisions[entry.id]}"
                data-description="<c:out value='${entry.description}'/>">
              <c:out value="${entry.label}"/>
            </button>
          </li>
        </c:forEach>
      </ul>
    </section>
    <section class="layout-library-panel" aria-labelledby="layout-library-editor">
      <h2 id="layout-library-editor">Éditeur de disposition</h2>
      <form action="<c:url value='/AuroraHomepageContent?action=layoutLibrary'/>"
            method="post" data-csrf="${homepageCsrf}">
        <label>Nom <input name="name" required maxlength="120"></label>
        <label>Description <textarea name="description" maxlength="1000" rows="2"></textarea></label>
        <div data-rows></div>
        <button type="button" data-add>Ajouter une ligne</button>
        <fieldset class="layout-library-preview">
          <legend>Aperçu</legend>
          <label><input type="checkbox" data-mobile> Affichage mobile</label>
          <div data-preview aria-label="Aperçu des zones"></div>
        </fieldset>
        <div class="layout-library-controls">
          <button type="submit" data-save>Enregistrer</button>
          <button type="button" data-copy>Dupliquer</button>
          <button type="button" data-delete>Supprimer</button>
        </div>
        <p role="status" aria-live="polite"></p>
      </form>
    </section>
  </div>
</main>
</view:sp-body-part>
</view:sp-page>
