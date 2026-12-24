<%--
  ~ Copyright (C) 2000 - 2026 Silverpeas
  ~
  ~ This program is free software: you can redistribute it and/or modify
  ~ it under the terms of the GNU Affero General Public License as
  ~ published by the Free Software Foundation, either version 3 of the
  ~ License, or (at your option) any later version.
  ~
  ~ As a special exception to the terms and conditions of version 3.0 of
  ~ the GPL, you may redistribute this Program in connection with Free/Libre
  ~ Open Source Software ("FLOSS") applications as described in Silverpeas's
  ~ FLOSS exception.  You should have received a copy of the text describing
  ~ the FLOSS exception, and it is also available here:
  ~ "https://www.silverpeas.org/legal/floss_exception.html"
  ~
  ~ This program is distributed in the hope that it will be useful,
  ~ but WITHOUT ANY WARRANTY; without even the implied warranty of
  ~ MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
  ~ GNU Affero General Public License for more details.
  ~
  ~ You should have received a copy of the GNU Affero General Public License
  ~ along with this program.  If not, see <https://www.gnu.org/licenses/>.
  --%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>

<c:set var="lookHelper" value="${sessionScope['Silverpeas_LookHelper']}"/>
<view:setBundle bundle="${lookHelper.localizedBundle}"/>

<%@ attribute name="hideTitle" required="false" type="java.lang.Boolean" %>
<%@ attribute name="newUsers"
              required="true"
              type="org.silverpeas.looks.aurora.NewUsersList" %>

<%@ attribute name="id" type="java.lang.String" required="false" %>
<%@ attribute name="title" type="java.lang.String" required="false" %>
<%@ attribute name="presentation" type="java.lang.String" required="false" %>
<fmt:message var="labelNewUsers" key="look.home.users.new"/>

<c:if test="${not empty newUsers.users}">
  <div class="secteur-container homepage-users ${empty presentation ? '' : 'homepage-configured-users'}" data-presentation="<c:out value='${presentation}'/>" id="${empty id ? 'new-users-home' : id}">
    <c:if test="${not hideTitle}"><h4><c:out value="${empty title ? labelNewUsers : title}"/></h4></c:if>
    <div class="new-users-main-container">
      <ul class="new-users-list">
        <c:forEach var="user" items="${newUsers.users}">
          <li>
            <%-- The server owns this markup. Only legacy CKEditor cards need template restoration. --%>
            <div class="user-card" data-identitycard-version="1" rel="${user.id}">
              <c:if test="${newUsers.avatar}">
                <div class="avatar"><view:image src="${user.avatar}" alt="avatar" size="x140"/></div>
              </c:if>
              <span class="field userToZoom" rel="${user.id}"><c:out value="${user.firstName}"/> <c:out value="${user.lastName}"/></span>
              <c:forEach var="field" items="${newUsers.fields}">
                <span class="field ${field}"></span>
              </c:forEach>
            </div>
          </li>
        </c:forEach>
      </ul>
    </div>
  </div>
</c:if>
