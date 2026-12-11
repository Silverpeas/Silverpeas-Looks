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
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<view:setBundle bundle="${sessionScope['Silverpeas_LookHelper'].localizedBundle}"/>
<fmt:message var="auroraLabel1" key="look.home.ui.selectedUsersEditor.utilisateurs.selectionnes"/>
<fmt:message var="auroraLabel2" key="look.home.ui.selectedUsersEditor.title.phone.fonction"/>
<c:url value="/look/jsp/Main.jsp" var="homeUrl"/>
<c:url value="/AuroraHomepageContent" var="manageUrl">
  <c:param name="action" value="manage"/>
  <c:param name="kind" value="${param.kind}"/>
  <c:param name="owner" value="${param.owner}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<view:sp-page>
  <view:sp-head-part>
    <script src="<c:url value='/look/jsp/js/homepage-messages.js'/>"></script>
    <title><fmt:message key="look.home.ui.selectedUsersEditor.configurer.les.utilisateurs.selectionnes"/></title>
    <view:includePlugin name="listOfUsersAndGroups"/>
    <view:link href="/look/jsp/css/homepage-content.css?version=15630-widget-chrome-v1"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
    <view:script src="/look/jsp/js/homepage-news.js?v=15592-title"/>
    <view:script src="/look/jsp/js/homepage-selected-users.js?v=15630"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <c:set var="homepageMessageGroups" value="news,selected-users"/>
    <%@ include file="clientMessages.jspf" %>
    <view:window browseBarVisible="false"><view:frame>
      <main class="homepage-content-editor">
        <h1><fmt:message key="look.home.ui.selectedUsersEditor.configurer.les.utilisateurs.selectionnes"/></h1>
        <p id="news-context" class="homepage-introduction"></p>
        <form id="news-form" data-widget-type="selectedUsers">
          <view:board>
            <fieldset class="homepage-settings homepage-selected-users-settings">
              <legend><fmt:message key="look.home.ui.common.contentAndDisplay"/></legend>
              <div class="homepage-field">
                <label for="news-title"><fmt:message key="look.home.ui.common.title"/></label>
                <input id="news-title" type="text" maxlength="200">
              </div>
              <label><input id="news-show-title" type="checkbox" name="showTitle" value="true" checked><fmt:message key="look.home.widget.showTitle"/></label>
              <div hidden>
                <div class="homepage-field">
                  <label for="news-zone"><fmt:message key="look.home.ui.common.column"/></label>
                  <select id="news-zone"><%@ include file="layout-zone-options.jspf" %></select>
                </div>
                <div class="homepage-field">
                  <label for="news-order"><fmt:message key="look.home.ui.common.order"/></label>
                  <input id="news-order" type="number" min="0" max="10000" required>
                </div>
              </div>
              <div class="homepage-field">
                <label for="selected-users-source"><fmt:message key="look.home.selectedUsers.source"/></label>
                <select id="selected-users-source">
                  <option value="manual"><fmt:message key="look.home.selectedUsers.manual"/></option>
                  <option value="group"><fmt:message key="look.home.selectedUsers.group"/></option>
                </select>
              </div>
              <fmt:message var="groupLabel" key="look.home.selectedUsers.group"/>
              <div id="selected-users-group" class="homepage-field homepage-user-picker" hidden>
                <p class="homepage-user-picker-label"><c:out value="${groupLabel}"/></p>
                <div id="selected-users-group-picker" data-label="<c:out value='${groupLabel}'/>"></div>
                <label for="news-size"><fmt:message key="look.home.selectedUsers.limit"/></label>
                <input id="news-size" type="number" min="1" max="100" required>
              </div>
              <input id="news-group" type="hidden" value="">
              <div id="selected-users-manual" class="homepage-field homepage-user-picker" role="group" aria-labelledby="selected-users-label">
                <p id="selected-users-label" class="homepage-user-picker-label"><fmt:message key="look.home.ui.selectedUsersEditor.utilisateurs.selectionnes"/></p>
                <div id="selected-users-picker" data-label="<c:out value='${auroraLabel1}'/>"></div>
                <ul id="selected-users-list" class="homepage-selected-users" aria-label="<c:out value='${auroraLabel1}'/>"></ul>
                <p id="selected-users-status" role="status" aria-live="polite"></p>
                <input id="news-user-ids" type="hidden" value="">
              </div>
              <div class="homepage-field">
                <label for="news-presentation"><fmt:message key="look.home.selectedUsers.presentation"/></label>
                <select id="news-presentation">
                  <option value="list"><fmt:message key="look.home.selectedUsers.list"/></option>
                  <option value="cards"><fmt:message key="look.home.selectedUsers.cards"/></option>
                  <option value="tiles"><fmt:message key="look.home.selectedUsers.tiles"/></option>
                </select>
              </div>
              <div class="homepage-field">
                <label for="news-fields"><fmt:message key="look.home.ui.selectedUsersEditor.champs.de.profil.supplementaires"/></label>
                <input id="news-fields" type="text" maxlength="500" placeholder="<c:out value='${auroraLabel2}'/>" pattern="[A-Za-z][A-Za-z0-9_-]*( [A-Za-z][A-Za-z0-9_-]*)*" aria-describedby="news-fields-help">
                <p id="news-fields-help" class="homepage-help"><fmt:message key="look.home.ui.selectedUsersEditor.identifiants.des.champs.de.profil.separes.par.des"/></p>
              </div>
              <div class="homepage-checkbox-options">
                <label><input id="news-avatar" type="checkbox"> <fmt:message key="look.home.ui.selectedUsersEditor.afficher.les.avatars"/></label>
                <label><input id="news-enabled" type="checkbox"> <fmt:message key="look.home.ui.common.showWidget"/></label>
              </div>
            </fieldset>
          </view:board>
          <div class="homepage-actions">
            <button class="sp_button" id="news-save" type="submit" disabled><fmt:message key="look.home.ui.common.save"/></button>
            <a class="simple-button" href="<c:out value='${manageUrl}'/>"><fmt:message key="look.home.ui.common.back"/></a>
          </div>
          <p id="news-status" role="status" aria-live="polite"></p>
        </form>
      </main>
    </view:frame></view:window>
  </view:sp-body-part>
</view:sp-page>
