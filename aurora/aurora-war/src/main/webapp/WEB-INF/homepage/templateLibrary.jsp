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
<view:sp-page>
  <view:sp-head-part>
    <title>Gabarits des pages d’accueil</title>
    <view:link href="/look/jsp/css/homepage-layout-library.css?v=3"/>
  </view:sp-head-part>
  <view:sp-body-part>
    <main class="layout-library">
      <h1>Gabarits des pages d’accueil</h1>
      <section class="layout-library-panel template-library-panel" aria-labelledby="homepage-template-library-title">
        <h2 id="homepage-template-library-title">Gabarits disponibles</h2>
        <p>Pour créer un gabarit, ouvrez la configuration d’une page d’accueil d’espace et enregistrez-la comme gabarit.</p>
        <c:if test="${param.result == 'delete'}"><p role="status">Le gabarit a été supprimé.</p></c:if>
        <c:if test="${empty pageTemplates}"><p>Aucun gabarit enregistré.</p></c:if>
        <c:if test="${not empty pageTemplates}">
          <ul class="layout-library-list template-library-list">
            <c:forEach items="${pageTemplates}" var="template">
              <li>
                <details class="template-library-item">
                  <summary aria-label="Supprimer le gabarit « <c:out value='${template.name}'/> »">
                    <span><c:out value="${template.name}"/></span>
                    <svg class="template-library-trash" width="20" height="20" viewBox="0 0 24 24"
                         fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"
                         stroke-linejoin="round" aria-hidden="true" focusable="false">
                      <path d="M4 7h16M9 7V4h6v3m3 0-1 13H7L6 7m4 4v5m4-5v5"/>
                    </svg>
                  </summary>
                  <div class="template-library-delete">
                    <p>Le gabarit disparaîtra du catalogue. Les pages déjà créées seront conservées.</p>
                    <form method="post" action="<c:url value='/AuroraHomepageContent'/>">
                      <input type="hidden" name="action" value="templateLibrary">
                      <input type="hidden" name="operation" value="delete">
                      <input type="hidden" name="template" value="<c:out value='${template.id}'/>">
                      <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
                      <button type="submit">Confirmer la suppression</button>
                    </form>
                  </div>
                </details>
              </li>
            </c:forEach>
          </ul>
        </c:if>
      </section>
    </main>
  </view:sp-body-part>
</view:sp-page>
