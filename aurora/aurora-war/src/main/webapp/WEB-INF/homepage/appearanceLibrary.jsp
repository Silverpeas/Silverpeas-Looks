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
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<view:setBundle bundle="${sessionScope['Silverpeas_LookHelper'].localizedBundle}"/>
<c:url value="/AuroraHomepageContent" var="endpoint"/>
<c:url value="/AuroraHomepageContent" var="libraryUrl">
  <c:param name="action" value="appearanceLibrary"/>
</c:url>
<c:url value="/look/jsp/js/homepage-appearance.min.js?v=15592-appearance-modes" var="editorScript"/>
<view:sp-page>
  <view:sp-head-part>
    <script src="<c:url value='/look/jsp/js/homepage-messages.js'/>"></script>
    <title><fmt:message key="look.home.ui.appearanceLibrary.apparences.des.pages.daccueil"/></title>
    <view:link href="/look/jsp/css/homepage-layout-library.css?v=4"/>
    <view:link href="/look/jsp/css/homepage-appearance.css?v=2"/>
    <script defer src="<c:out value='${editorScript}'/>"></script>
  </view:sp-head-part>
  <view:sp-body-part>
    <c:set var="homepageMessageGroups" value="appearance"/>
    <%@ include file="clientMessages.jspf" %>
    <main class="layout-library appearance-library">
      <h1><fmt:message key="look.home.ui.appearanceLibrary.apparences.des.pages.daccueil"/></h1>
      <c:if test="${param.result == 'saved'}"><p role="status"><fmt:message key="look.home.ui.appearanceLibrary.lapparence.a.ete.enregistree"/></p></c:if>
      <c:if test="${param.result == 'deleted'}"><p role="status"><fmt:message key="look.home.ui.appearanceLibrary.lapparence.a.ete.supprimee"/></p></c:if>
      <div class="layout-library-columns">
        <nav class="layout-library-panel" aria-labelledby="appearances-list-title">
          <h2 id="appearances-list-title"><fmt:message key="look.home.ui.common.library"/></h2>
          <a class="appearance-library-new" href="<c:out value='${libraryUrl}'/>"><fmt:message key="look.home.ui.appearanceLibrary.nouvelle.apparence"/></a>
          <ul class="layout-library-list">
            <c:forEach items="${appearances}" var="appearance">
              <c:url value="/AuroraHomepageContent" var="editUrl">
                <c:param name="action" value="appearanceLibrary"/>
                <c:param name="item" value="${appearance.id}"/>
              </c:url>
              <li>
                <a class="appearance-library-entry" href="<c:out value='${editUrl}'/>"
                   aria-current="${editedAppearance.id == appearance.id ? 'page' : 'false'}">
                  <span><c:out value="${appearance.name}"/></span>
                  <c:if test="${appearance.builtIn}"><small>Aurora</small></c:if>
                </a>
              </li>
            </c:forEach>
          </ul>
        </nav>
        <section class="layout-library-panel" aria-labelledby="appearance-editor-title">
          <h2 id="appearance-editor-title">
            <fmt:message key="${empty editedAppearance ? 'look.home.ui.appearanceLibrary.nouvelle.apparence' : (editedAppearance.builtIn ? 'look.home.ui.appearanceLibrary.copy' : 'look.home.ui.appearanceLibrary.edit')}"/>
          </h2>
          <form method="post" action="<c:out value='${endpoint}'/>" data-appearance-library-editor>
            <input type="hidden" name="action" value="appearanceLibrary">
            <input type="hidden" name="operation" value="save">
            <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
            <input type="hidden" name="item" value="<c:out value='${editedAppearance.builtIn ? "" : editedAppearance.id}'/>">
            <input type="hidden" name="revision" value="<c:out value='${editedAppearance.revision}'/>">
            <label for="appearance-name"><fmt:message key="look.home.ui.common.name"/></label>
            <input id="appearance-name" name="name" required maxlength="100"
                   value="<c:out value='${editedAppearance.name}'/><c:if test='${editedAppearance.builtIn}'> (copie)</c:if>">
            <label id="homepage-css-label" for="homepage-css"><fmt:message key="look.home.ui.appearanceLibrary.feuille.de.style.css"/></label>
            <p id="homepage-css-help"><fmt:message key="look.home.ui.appearanceLibrary.pour.essayer.cette.feuille.sur.une.page.chargez"/></p>
            <textarea id="homepage-css" name="css" aria-describedby="homepage-css-help"
                      maxlength="${homepageCssLimit}" rows="14" spellcheck="false">
<c:out value="${editedAppearance.css}"/></textarea>
            <c:if test="${not empty editedAppearance and not editedAppearance.builtIn}">
              <label>
                <input type="checkbox" name="propagateAppearance" value="true">
                <fmt:message key="look.home.ui.appearance.propagate"/>
              </label>
            </c:if>
            <button type="submit" data-save><fmt:message key="look.home.ui.common.save"/></button>
            <p role="status" data-css-status></p>
          </form>
          <c:if test="${not empty editedAppearance and not editedAppearance.builtIn}">
            <details class="appearance-library-delete">
              <summary>
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                     stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M4 7h16M9 7V4h6v3m3 0-1 13H7L6 7m4 4v5m4-5v5"/>
                </svg>
                <fmt:message key="look.home.ui.appearanceLibrary.supprimer.lapparence"/>
              </summary>
              <p><fmt:message key="look.home.ui.appearanceLibrary.les.espaces.ou.elle.a.ete.appliquee.conservent"/></p>
              <form method="post" action="<c:out value='${endpoint}'/>">
                <input type="hidden" name="action" value="appearanceLibrary">
                <input type="hidden" name="operation" value="delete">
                <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
                <input type="hidden" name="item" value="<c:out value='${editedAppearance.id}'/>">
                <input type="hidden" name="revision" value="<c:out value='${editedAppearance.revision}'/>">
                <button type="submit"><fmt:message key="look.home.ui.appearanceLibrary.confirmer.la.suppression"/></button>
              </form>
            </details>
          </c:if>
        </section>
      </div>
    </main>
  </view:sp-body-part>
</view:sp-page>
