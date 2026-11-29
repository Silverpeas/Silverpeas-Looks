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
<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<c:url value="/AuroraHomepageContent" var="appearanceUrl">
  <c:param name="action" value="appearance"/>
  <c:param name="kind" value="${homepageKind}"/>
  <c:param name="owner" value="${homepageOwner}"/>
</c:url>
<c:choose>
  <c:when test="${homepageKind == 'spaces'}">
    <c:url value="/look/jsp/spaceHomePage.jsp" var="previewUrl">
      <c:param name="SpaceId" value="${homepageBaseOwner}"/>
      <c:param name="auroraHomepagePreview" value="${homepageOwner}"/>
    </c:url>
  </c:when>
  <c:otherwise>
    <c:url value="/look/jsp/Main.jsp" var="previewUrl">
      <c:param name="auroraHomepagePreview" value="${homepageOwner}"/>
    </c:url>
  </c:otherwise>
</c:choose>
<c:url value="/look/jsp/js/homepage-appearance.min.js?v=7" var="editorScript"/>
<view:sp-page>
  <view:sp-head-part>
    <view:link href="/look/jsp/css/homepage-appearance.css?v=4"/>
    <script defer src="<c:out value='${editorScript}'/>"></script>
  </view:sp-head-part>
  <view:sp-body-part>
    <main class="homepage-appearance">
      <header>
        <h1>Apparence de la page d’accueil</h1>
        <div class="homepage-appearance-preview-tools">
          <button class="simple-button" type="button" data-open-preview>Ouvrir l’aperçu dans un nouvel onglet</button>
          <a class="simple-button" href="<c:out value='${previewUrl}'/>">Retour à la page d’accueil</a>
        </div>
      </header>
      <div class="homepage-appearance-workspace">
        <form action="<c:out value='${appearanceUrl}'/>" method="post"
              data-csrf="<c:out value='${homepageCsrf}'/>"
              data-revision="<c:out value='${homepageCssRevision}'/>"
              data-css-limit="${homepageCssLimit}">
          <div class="homepage-appearance-toolbar">
            <c:url value="/AuroraHomepageContent" var="libraryCssUrl">
              <c:param name="action" value="appearanceLibrary"/>
              <c:param name="format" value="css"/>
            </c:url>
            <div class="homepage-appearance-actions" data-library-css-url="<c:out value='${libraryCssUrl}'/>">
              <label for="homepage-appearance-choice">Apparence de la bibliothèque</label>
              <select id="homepage-appearance-choice">
                <option value="">Choisir une apparence</option>
                <c:forEach items="${appearances}" var="appearance">
                  <option value="<c:out value='${appearance.id}'/>"><c:out value="${appearance.name}"/></option>
                </c:forEach>
              </select>
              <button class="simple-button" type="button" data-load-appearance disabled>Charger dans l’aperçu</button>
            </div>
            <button class="homepage-appearance-apply" type="submit" disabled>Appliquer à la page</button>
          </div>
          <div class="homepage-appearance-actions">
            <label for="homepage-appearance-name">Nom de la nouvelle apparence</label>
            <input id="homepage-appearance-name" type="text" maxlength="100">
            <button class="simple-button" type="submit" data-save-library disabled>Créer dans la bibliothèque</button>
          </div>
          <div data-library-edit hidden>
            <div class="homepage-appearance-actions">
              <span data-library-edit-name></span>
              <button class="simple-button" type="submit" data-update-library disabled>Enregistrer les modifications</button>
            </div>
          </div>
          <p role="status" data-css-status></p>
          <label id="homepage-css-label" for="homepage-css">Feuille de style CSS</label>
          <p id="homepage-css-help">Utilisez <code>${homepageKind == 'spaces' ? '.spaceHome' : 'body.main-home-page'}</code> pour la page, <code>.homepage-layout-zone</code>
            pour les zones et <code>.secteur-container</code> pour les blocs. Pour les ressources, utilisez des URL absolues.</p>
          <div class="homepage-appearance-source">
            <textarea id="homepage-css" aria-describedby="homepage-css-help" name="css"
                      maxlength="${homepageCssLimit}" rows="12" spellcheck="false">
<c:out value="${homepageCss}"/></textarea>
          </div>
          <div class="homepage-appearance-actions">
            <button class="simple-button" type="button" data-reset-css disabled>Rétablir l’apparence par défaut</button>
          </div>
        </form>
        <section aria-labelledby="homepage-appearance-preview">
          <div class="homepage-appearance-preview-header">
            <h2 id="homepage-appearance-preview">Aperçu</h2>
          </div>
          <iframe class="homepage-appearance-preview" src="<c:out value='${previewUrl}'/>"
                  title="Aperçu de la page d’accueil"></iframe>
        </section>
      </div>
    </main>
  </view:sp-body-part>
</view:sp-page>
