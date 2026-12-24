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
<c:choose>
  <c:when test="${homepageKind == 'spaces'}">
    <c:url value="/look/jsp/spaceHomePage.jsp" var="homeUrl">
      <c:param name="SpaceId" value="${homepageBaseOwner}"/>
    </c:url>
  </c:when>
  <c:otherwise><c:url value="/look/jsp/Main.jsp" var="homeUrl"/></c:otherwise>
</c:choose>
<fmt:message var="saveTemplateLabel" key="look.home.template.save.action"/>
<view:sp-page>
  <view:sp-head-part>
    <view:link href="/look/jsp/css/homepage-appearance.css?v=3"/>
  </view:sp-head-part>
  <view:sp-body-part>
    <view:browseBar spaceId="${homepageKind == 'spaces' ? homepageBaseOwner : null}">
      <view:browseBarElt label="${saveTemplateLabel}"/>
    </view:browseBar>
    <main class="homepage-appearance">
      <header>
        <h1><fmt:message key="look.home.template.save.title"/></h1>
        <a class="simple-button" href="<c:out value='${homeUrl}'/>"><fmt:message key="look.home.template.save.return"/></a>
      </header>
      <c:choose>
        <c:when test="${canSavePageTemplate}">
          <form method="post" action="<c:url value='/AuroraHomepageContent'/>">
            <input type="hidden" name="action" value="savePageTemplate">
            <input type="hidden" name="kind" value="${homepageKind}">
            <input type="hidden" name="owner" value="<c:out value='${homepageOwner}'/>">
            <input type="hidden" name="language" value="<c:out value='${param.language}'/>">
            <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
            <p><fmt:message key="${homepageKind == 'spaces' ? 'look.home.template.save.spaceHelp' : 'look.home.template.save.mainHelp'}"/></p>
            <div class="homepage-appearance-actions">
              <label for="homepage-template-name"><fmt:message key="look.home.template.save.name"/></label>
              <input id="homepage-template-name" name="name" required maxlength="${homepageTemplateNameLimit}">
              <button class="simple-button" type="submit">${saveTemplateLabel}</button>
            </div>
          </form>
        </c:when>
        <c:otherwise>
          <p><fmt:message key="look.home.template.save.unavailable"/></p>
        </c:otherwise>
      </c:choose>
    </main>
  </view:sp-body-part>
</view:sp-page>
