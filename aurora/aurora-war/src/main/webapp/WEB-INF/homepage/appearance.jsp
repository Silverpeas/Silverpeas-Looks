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
  <c:param name="kind" value="spaces"/>
  <c:param name="owner" value="${homepageOwner}"/>
</c:url>
<c:url value="/AuroraHomepageContent" var="manageUrl">
  <c:param name="action" value="manage"/>
  <c:param name="kind" value="spaces"/>
  <c:param name="owner" value="${homepageOwner}"/>
</c:url>
<c:url value="/look/jsp/spaceHomePage.jsp" var="previewUrl">
  <c:param name="SpaceId" value="${homepageOwner}"/>
</c:url>
<c:url value="/look/jsp/js/homepage-appearance.min.js?v=3" var="editorScript"/>
<view:sp-page>
  <view:sp-head-part>
    <view:link href="/look/jsp/css/homepage-appearance.css?v=3"/>
    <script defer src="<c:out value='${editorScript}'/>"></script>
  </view:sp-head-part>
  <view:sp-body-part>
    <view:browseBar spaceId="${homepageOwner}">
      <view:browseBarElt label="CSS avancé"/>
    </view:browseBar>
    <main class="homepage-appearance">
      <header>
        <h1>Apparence de la page d’accueil</h1>
        <a class="simple-button" href="<c:out value='${manageUrl}'/>">Retour à la configuration</a>
      </header>
      <form action="<c:out value='${appearanceUrl}'/>" method="post"
            data-csrf="<c:out value='${homepageCsrf}'/>"
            data-revision="<c:out value='${homepageCssRevision}'/>"
            data-css-limit="${homepageCssLimit}">
        <div class="homepage-appearance-toolbar">
          <c:if test="${not empty appearances}">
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
          </c:if>
          <button class="homepage-appearance-apply" type="submit" disabled>Appliquer à la page</button>
        </div>
        <p role="status" data-css-status></p>
        <label id="homepage-css-label" for="homepage-css">Feuille de style CSS</label>
        <p id="homepage-css-help">Utilisez <code>.spaceHome</code> pour la page, <code>.homepage-layout-zone</code>
          pour les zones et <code>.secteur-container</code> pour les blocs. Pour les ressources, utilisez des URL absolues.</p>
        <div>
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
          <label>Largeur
            <select data-preview-width>
              <option value="full">Disponible</option>
              <option value="390">Mobile (390 px)</option>
            </select>
          </label>
        </div>
        <iframe class="homepage-appearance-preview" src="<c:out value='${previewUrl}'/>"
                title="Aperçu de la page d’accueil"></iframe>
      </section>
    </main>
  </view:sp-body-part>
</view:sp-page>
