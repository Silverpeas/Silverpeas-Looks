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
<%@ tag import="java.time.LocalDate,org.silverpeas.looks.aurora.homepage.HomepageEphemeris" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ attribute name="hideTitle" required="false" type="java.lang.Boolean" %>
<%@ attribute name="id" required="true" type="java.lang.String" %>
<%@ attribute name="title" required="false" type="java.lang.String" %>
<c:set var="ephemerisSettings" value="${sessionScope['Silverpeas_LookHelper'].lookSettings}"/>
<c:set var="ephemerisNow" value="<%=new java.util.Date()%>"/>
<c:set var="ephemerisTitle" value="${title}"/>
<c:if test="${empty ephemerisTitle}">
  <view:setBundle bundle="${sessionScope.Silverpeas_LookHelper.localizedBundle}" var="ephemerisBundle"/>
  <fmt:message bundle="${ephemerisBundle}" key="look.home.widget.defaultTitle.ephemeris" var="ephemerisTitle"/>
</c:if>
<section id="${id}" class="secteur-container weather homepage-ephemeris">
  <h4><c:if test="${not hideTitle}"><span class="title"><c:out value="${ephemerisTitle}"/></span></c:if>
    <span class="date-today"><fmt:formatDate value="${ephemerisNow}" pattern="${ephemerisSettings.dateFormat}"/></span>
  </h4>
  <div class="homepage-ephemeris-name"><c:out value="<%=HomepageEphemeris.nameOn(LocalDate.now())%>"/></div>
</section>
