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
<fmt:message var="auroraLabel1" key="look.home.ui.common.searchByName"/>
<fmt:message var="auroraLabel2" key="look.home.ui.common.searchSource"/>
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
    <title><fmt:message key="look.home.ui.publicationsEditor.configurer.les.dernieres.publications"/></title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-source-picker-v1-widget-chrome-v1"/>
    <view:script src="/look/jsp/js/homepage-source-picker.js?v=15592-labels"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
    <view:script src="/look/jsp/js/homepage-news.js?v=15592-title"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <c:set var="homepageMessageGroups" value="news,source-picker"/>
    <%@ include file="clientMessages.jspf" %>
    <view:window browseBarVisible="false"><view:frame>
      <main class="homepage-content-editor">
        <h1><fmt:message key="look.home.ui.publicationsEditor.configurer.les.dernieres.publications"/></h1>
        <p id="news-context" class="homepage-introduction"></p>
        <form id="news-form">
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
              <c:if test="${param.kind == 'spaces'}"><p><fmt:message key="look.home.ui.publicationsEditor.le.contenu.provient.de.cet.espace"/></p></c:if>
              <div ${param.kind == 'spaces' ? 'hidden' : ''}>
              <div class="homepage-field">
                <label for="news-space-search"><fmt:message key="look.home.ui.publicationsEditor.espace.source"/></label>
                <input id="news-space" type="hidden">
                <div class="${param.kind == 'spaces' ? '' : 'homepage-source-picker'}" data-source-type="spaces" data-source-field="news-space" data-source-multiple="false">
                  <input id="news-space-search" type="search" placeholder="<c:out value='${auroraLabel1}'/>" autocomplete="off" aria-label="<c:out value='${auroraLabel2}'/>" list="news-space-suggestions">
                  <datalist id="news-space-suggestions"></datalist>
                  <div class="homepage-source-selection"></div>
                  <small role="status"></small>
                </div>
                <small><fmt:message key="look.home.ui.publicationsEditor.sans.selection.tous.les.espaces.accessibles.sont.utilises"/></small>
              </div>
              </div>
              <div class="homepage-field">
                <label for="news-size"><fmt:message key="look.home.ui.publicationsEditor.nombre.maximal.de.publications"/></label>
                <input id="news-size" type="number" min="1" max="100" required>
              </div>
              <label><input id="news-show-more" type="checkbox"> <fmt:message key="look.home.ui.publicationsEditor.afficher.le.lien.vers.toutes.les.dernieres.publications"/></label>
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
