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
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<view:setBundle bundle="${sessionScope['Silverpeas_LookHelper'].localizedBundle}"/>
<c:url value="/AuroraHomepageContent" var="manageUrl">
  <c:param name="action" value="manage"/>
  <c:param name="kind" value="${homepageKind}"/>
  <c:param name="owner" value="${homepageOwner}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<view:sp-page>
  <view:sp-head-part>
    <title><c:out value="${auroraWidgetTitle}"/></title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-extension-v5-widget-chrome-v1"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <view:window browseBarVisible="false"><view:frame>
      <main class="homepage-content-editor">
        <h1><c:out value="${auroraWidgetTitle}"/></h1>
        <form id="homepage-extension-form" method="post" action="<c:url value='/AuroraHomepageContent'/>">
          <input type="hidden" name="action" value="extensionEditor">
          <input type="hidden" name="kind" value="<c:out value='${homepageKind}'/>">
          <input type="hidden" name="owner" value="<c:out value='${homepageOwner}'/>">
          <input type="hidden" name="language" value="<c:out value='${homepageLanguage}'/>">
          <input type="hidden" name="widget" value="<c:out value='${auroraWidgetId}'/>">
          <input type="hidden" name="type" value="<c:out value='${auroraWidgetType}'/>">
          <input type="hidden" name="revision" value="<c:out value='${auroraWidgetRevision}'/>">
          <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
          <view:board>
            <fieldset class="homepage-settings">
              <legend><fmt:message key="look.home.ui.common.contentAndDisplay"/></legend>
              <div class="homepage-field">
                <label for="extension-title"><fmt:message key="look.home.ui.imageEditor.nom.du.widget"/></label>
                <input id="extension-title" name="title" maxlength="200" value="<c:out value='${auroraWidgetTitle}'/>">
              </div>
              <label><input id="news-show-title" type="checkbox" name="showTitle" value="true" ${auroraWidgetTitleVisible ? 'checked' : ''}><fmt:message key="look.home.widget.showTitle"/></label>
              <input type="hidden" name="showTitle" value="false">
              <div hidden>
                <label for="extension-zone"><fmt:message key="look.home.ui.common.column"/></label>
                <select id="extension-zone" name="zone">
                  <c:forEach items="${auroraWidgetZones}" var="zone">
                    <option value="<c:out value='${zone}'/>" ${zone == auroraWidgetZone ? 'selected' : ''}><c:out value="${zone}"/></option>
                  </c:forEach>
                </select>
              </div>
              <c:choose>
                <c:when test="${not empty auroraWidgetEditorPage}">
                  <jsp:include page="${auroraWidgetEditorPage}"/>
                </c:when>
                <c:otherwise>
                  <c:forEach items="${auroraWidgetFields}" var="field">
                    <div class="homepage-field">
                      <label for="extension-field-${field.key}"><c:out value="${field.value}"/></label>
                      <input id="extension-field-${field.key}" name="setting.${field.key}" maxlength="2000"
                          value="<c:out value='${auroraWidgetSettings[field.key]}'/>">
                    </div>
                  </c:forEach>
                </c:otherwise>
              </c:choose>
            </fieldset>
          </view:board>
          <div class="homepage-actions">
            <button type="submit" class="sp_button"><fmt:message key="look.home.ui.common.save"/></button>
            <a class="simple-button" href="<c:out value='${manageUrl}'/>"><fmt:message key="look.home.ui.common.back"/></a>
          </div>
        </form>
      </main>
    </view:frame></view:window>
  </view:sp-body-part>
</view:sp-page>
