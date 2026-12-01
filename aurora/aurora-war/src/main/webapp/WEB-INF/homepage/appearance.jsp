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
<fmt:message var="auroraLabel1" key="look.home.ui.appearance.apercu.de.la.page.daccueil"/>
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
<c:url value="/look/jsp/js/homepage-appearance.min.js?v=15592-appearance-local-css" var="editorScript"/>
<view:sp-page>
  <view:sp-head-part>
    <script src="<c:url value='/look/jsp/js/homepage-messages.js'/>"></script>
    <view:link href="/look/jsp/css/homepage-appearance.css?v=7"/>
    <script defer src="<c:out value='${editorScript}'/>"></script>
  </view:sp-head-part>
  <view:sp-body-part>
    <c:set var="homepageMessageGroups" value="appearance"/>
    <%@ include file="clientMessages.jspf" %>
    <main class="homepage-appearance">
      <header>
        <h1><fmt:message key="look.home.ui.appearance.apparence.de.la.page.daccueil"/></h1>
        <div class="homepage-appearance-preview-tools">
          <button class="simple-button" type="button" data-open-preview><fmt:message key="look.home.ui.appearance.ouvrir.lapercu.dans.un.nouvel.onglet"/></button>
          <a class="simple-button" href="<c:out value='${previewUrl}'/>"><fmt:message key="look.home.template.save.return"/></a>
        </div>
      </header>
      <div class="homepage-appearance-workspace">
        <form action="<c:out value='${appearanceUrl}'/>" method="post"
              data-csrf="<c:out value='${homepageCsrf}'/>"
              data-revision="<c:out value='${homepageCssRevision}'/>"
              data-css-limit="${homepageCssLimit}">
          <c:url value="/AuroraHomepageContent" var="libraryCssUrl">
            <c:param name="action" value="appearanceLibrary"/>
            <c:param name="format" value="css"/>
          </c:url>
          <div class="homepage-appearance-mode" data-appearance-select
               data-library-css-url="<c:out value='${libraryCssUrl}'/>">
            <label for="homepage-appearance-choice"><fmt:message key="look.home.ui.appearance.apparence.de.la.bibliotheque"/></label>
            <select id="homepage-appearance-choice">
              <option value=""><fmt:message key="look.home.ui.appearance.current"/></option>
              <c:forEach items="${appearances}" var="appearance">
                <option value="<c:out value='${appearance.id}'/>"><c:out value="${appearance.name}"/></option>
              </c:forEach>
            </select>
            <p data-current-appearance><fmt:message key="look.home.ui.appearance.applied"/></p>
            <div class="homepage-appearance-actions">
              <button class="homepage-appearance-apply" type="submit" data-apply-appearance disabled><fmt:message key="look.home.ui.appearance.appliquer.a.la.page"/></button>
              <button class="simple-button" type="button" data-edit-appearance hidden><fmt:message key="look.home.ui.appearance.editCss"/></button>
              <button class="simple-button" type="button" data-copy-appearance hidden><fmt:message key="look.home.ui.appearance.copy"/></button>
            </div>
          </div>
          <div class="homepage-appearance-mode" data-appearance-copy hidden>
            <label for="homepage-appearance-name"><fmt:message key="look.home.ui.appearance.nom.de.la.nouvelle.apparence"/></label>
            <input id="homepage-appearance-name" type="text" maxlength="100">
            <div class="homepage-appearance-actions">
              <button class="homepage-appearance-apply" type="submit" data-save-library disabled><fmt:message key="look.home.ui.appearance.copy"/></button>
              <button class="simple-button" type="button" data-cancel-mode><fmt:message key="look.home.ui.appearance.cancel"/></button>
            </div>
          </div>
          <div class="homepage-appearance-mode" data-appearance-edit hidden>
            <h2 data-library-edit-name hidden></h2>
            <h2 data-local-edit-name hidden><fmt:message key="look.home.ui.appearance.current"/></h2>
            <label id="homepage-css-label" for="homepage-css"><fmt:message key="look.home.ui.appearance.feuille.de.style.css"/></label>
            <details>
              <summary><fmt:message key="look.home.ui.appearance.cssHelp"/></summary>
              <p id="homepage-css-help"><fmt:message key="look.home.ui.appearance.utilisez"/>
                <code>${homepageKind == 'spaces' ? '.spaceHome' : 'body.main-home-page'}</code>
                <fmt:message key="look.home.ui.appearance.pour.la.page"/> <code>.homepage-layout-zone</code>
                <fmt:message key="look.home.ui.appearance.pour.les.zones.et"/> <code>.secteur-container</code>
                <fmt:message key="look.home.ui.appearance.pour.les.blocs.pour.les.ressources.utilisez.des"/></p>
            </details>
            <div class="homepage-appearance-source">
              <textarea id="homepage-css" aria-describedby="homepage-css-help" name="css"
                        maxlength="${homepageCssLimit}" rows="12" spellcheck="false">
<c:out value="${homepageCss}"/></textarea>
            </div>
            <label hidden>
              <input type="checkbox" data-propagate-appearance>
              <fmt:message key="look.home.ui.appearance.propagate"/>
            </label>
            <div class="homepage-appearance-actions">
              <button class="homepage-appearance-apply" type="submit" data-save-page-css hidden disabled><fmt:message key="look.home.ui.appearance.savePageCss"/></button>
              <button class="homepage-appearance-apply" type="submit" data-update-library hidden disabled><fmt:message key="look.home.ui.appearance.saveLibrary"/></button>
              <button class="simple-button" type="button" data-cancel-mode><fmt:message key="look.home.ui.appearance.cancel"/></button>
            </div>
          </div>
          <p role="status" data-css-status></p>
        </form>
        <section aria-labelledby="homepage-appearance-preview">
          <div class="homepage-appearance-preview-header">
            <h2 id="homepage-appearance-preview"><fmt:message key="look.home.ui.appearance.apercu"/></h2>
          </div>
          <iframe class="homepage-appearance-preview" src="<c:out value='${previewUrl}'/>"
                  title="<c:out value='${auroraLabel1}'/>"></iframe>
        </section>
      </div>
    </main>
  </view:sp-body-part>
</view:sp-page>
