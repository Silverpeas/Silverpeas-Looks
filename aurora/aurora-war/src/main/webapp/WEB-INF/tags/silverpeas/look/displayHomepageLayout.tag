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
<%@ tag pageEncoding="UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ taglib tagdir="/WEB-INF/tags/silverpeas/look" prefix="viewTags" %>
<c:set var="layoutZones" value="${requestScope.homepageLayout.zoneIds}"/>
<div class="homepage-layout" data-row-gap="${requestScope.homepageLayout.rowGap}"
     data-column-gap="${requestScope.homepageLayout.columnGap}">
  <c:forEach items="${requestScope.homepageLayout.rows}" var="row" varStatus="rowStatus">
    <div class="homepage-layout-row" style="--homepage-layout-tracks: ${row.tracks}">
      <c:forEach items="${row.zones}" var="zone" varStatus="zoneStatus">
        <div class="homepage-layout-zone" data-homepage-zone="${zone.id}">
          <viewTags:displayHomepageWidgets widgets="${requestScope.homepageWidgets}"
              news="${requestScope.homepageNews}" publications="${requestScope.homepagePublications}"
              questions="${requestScope.homepageQuestions}" users="${requestScope.homepageUsers}"
              subscriptions="${requestScope.homepageSubscriptions}" zone="${zone.id}"
              layoutZones="${layoutZones}" fallbackForUnknownZones="${rowStatus.first and zoneStatus.first}"/>
        </div>
      </c:forEach>
    </div>
  </c:forEach>
</div>
<c:if test="${requestScope.homepageWidgetEditing}">
  <view:setBundle bundle="${sessionScope.Silverpeas_LookHelper.localizedBundle}" var="widgetEditBundle"/>
  <fmt:message var="widgetEditTitle" key="look.home.ui.manage.modifier" bundle="${widgetEditBundle}"/>
  <c:url value="/AuroraHomepageContent" var="widgetMoveEndpoint"/>
  <fmt:message var="widgetMoveError" key="look.home.ui.widgetMove.saveError" bundle="${widgetEditBundle}"/>
  <fmt:message var="widgetMoveConflict" key="look.home.ui.widgetMove.conflict" bundle="${widgetEditBundle}"/>
  <div class="homepage-widget-move-bar" hidden
       data-endpoint="<c:out value='${widgetMoveEndpoint}'/>"
       data-kind="<c:out value='${requestScope.homepageKind}'/>"
       data-owner="<c:out value='${requestScope.homepageOwner}'/>"
       data-revision="<c:out value='${requestScope.homepageLayoutRevision}'/>"
       data-csrf="<c:out value='${requestScope.homepageCsrf}'/>"
       data-save-error="<c:out value='${widgetMoveError}'/>"
       data-conflict-error="<c:out value='${widgetMoveConflict}'/>">
    <strong>
      <c:choose>
        <c:when test="${empty requestScope.homepageAudienceName}">
          <fmt:message key="look.home.ui.manage.accueil.par.defaut" bundle="${widgetEditBundle}"/>
        </c:when>
        <c:otherwise>
          <fmt:message key="look.home.ui.widgetMove.audience" bundle="${widgetEditBundle}">
            <fmt:param value="${fn:escapeXml(requestScope.homepageAudienceName)}"/>
          </fmt:message>
        </c:otherwise>
      </c:choose>
    </strong>
    <span role="status" data-widget-move-status></span>
  </div>
  <dialog class="homepage-widget-edit-dialog" aria-label="<c:out value='${widgetEditTitle}'/>">
    <form method="dialog">
      <button type="submit" class="simple-button"><fmt:message key="look.home.ui.common.back" bundle="${widgetEditBundle}"/></button>
    </form>
    <iframe title="<c:out value='${widgetEditTitle}'/>"></iframe>
  </dialog>
</c:if>
