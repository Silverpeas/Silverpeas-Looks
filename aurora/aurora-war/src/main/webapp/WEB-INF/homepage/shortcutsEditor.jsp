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
    <title><fmt:message key="look.home.ui.shortcutsEditor.configurer.les.raccourcis.de.la.page.daccueil"/></title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-shortcut-group-layout-v2-widget-chrome-v1"/>
    <view:includePlugin name="listOfUsersAndGroups"/>
    <view:script src="/look/jsp/js/homepage-shortcuts-editor.js?v=15592-shortcut-groups"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
    <view:script src="/look/jsp/js/homepage-news.js?v=15592-title"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <c:set var="homepageMessageGroups" value="news,shortcuts-editor"/>
    <%@ include file="clientMessages.jspf" %>
    <view:window browseBarVisible="false"><view:frame>
      <main class="homepage-content-editor">
        <h1><fmt:message key="look.home.ui.shortcutsEditor.configurer.les.raccourcis.de.la.page.daccueil"/></h1>
        <p id="news-context" class="homepage-introduction"></p>
        <form id="news-form" data-widget-type="shortcuts">
          <view:board>
            <fieldset class="homepage-settings">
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
                <label for="news-presentation"><fmt:message key="look.home.ui.shortcutsEditor.presentation"/></label>
                <select id="news-presentation">
                  <option value="links"><fmt:message key="look.home.ui.shortcutsEditor.liens"/></option>
                  <option value="tiles"><fmt:message key="look.home.ui.shortcutsEditor.tuiles"/></option>
                  <option value="icons"><fmt:message key="look.home.ui.shortcutsEditor.iconList"/></option>
                  <option value="buttons"><fmt:message key="look.home.ui.shortcutsEditor.buttons"/></option>
                  <option value="cards"><fmt:message key="look.home.ui.shortcutsEditor.cards"/></option>
                  <option value="launcher"><fmt:message key="look.home.ui.shortcutsEditor.launcher"/></option>
                  <option value="banners"><fmt:message key="look.home.ui.shortcutsEditor.banners"/></option>
                </select>
              </div>
              <fieldset class="homepage-field">
                <legend><fmt:message key="look.home.ui.shortcutsEditor.visibilityGroups"/></legend>
                <p><fmt:message key="look.home.ui.shortcutsEditor.visibilityHelp"/></p>
                <div id="shortcut-visibility-groups"></div>
              </fieldset>
              <p><fmt:message key="look.home.ui.shortcutsEditor.ajoutez.vos.liens.et.glissez.la.poignee.pour"/></p>
              <div class="homepage-shortcuts-table-wrapper">
                <table class="homepage-shortcuts-table">
                  <caption><fmt:message key="look.home.ui.shortcutsEditor.raccourcis.de.la.page.daccueil"/></caption>
                  <thead><tr>
                    <th scope="col" class="homepage-shortcut-order-heading"><span class="homepage-visually-hidden"><fmt:message key="look.home.ui.common.order"/></span></th><th scope="col"><fmt:message key="look.home.ui.shortcutsEditor.libelle"/></th><th scope="col">URL</th>
                    <th scope="col"><fmt:message key="look.home.ui.shortcutsEditor.description"/></th>
                    <th scope="col"><fmt:message key="look.home.ui.shortcutsEditor.cible"/></th><th scope="col"><fmt:message key="look.home.ui.shortcutsEditor.icone"/></th><th scope="col"><span class="shortcut-groups-heading"><fmt:message key="look.home.ui.shortcutsEditor.visibilityGroups"/></span></th><th scope="col"><span class="homepage-visually-hidden"><fmt:message key="look.home.ui.shortcutsEditor.actions"/></span></th>
                  </tr></thead>
                  <tbody id="shortcut-entries"></tbody>
                </table>
              </div>
              <button class="sp_button" id="shortcut-add" type="button" disabled><fmt:message key="look.home.ui.shortcutsEditor.ajouter.un.raccourci"/></button>
              <label><input id="news-enabled" type="checkbox"> <fmt:message key="look.home.ui.common.showWidget"/></label>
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
