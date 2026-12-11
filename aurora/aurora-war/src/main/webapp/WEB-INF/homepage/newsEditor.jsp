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
    <title><fmt:message key="look.home.ui.newsEditor.configurer.les.actualites"/></title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-checkbox-options-v1-widget-chrome-v1"/>
    <view:script src="/look/jsp/js/homepage-source-picker.js?v=15592-labels"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
    <view:script src="/look/jsp/js/homepage-news.js?v=15592-title"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <c:set var="homepageMessageGroups" value="news,source-picker"/>
    <%@ include file="clientMessages.jspf" %>
    <view:window browseBarVisible="false"><view:frame>
      <main class="homepage-content-editor">
        <h1><fmt:message key="look.home.ui.newsEditor.configurer.les.actualites"/></h1>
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
              <c:if test="${param.kind == 'spaces'}"><p><fmt:message key="look.home.ui.newsEditor.le.contenu.provient.de.cet.espace"/></p></c:if>
              <div ${param.kind == 'spaces' ? 'hidden' : ''}>
              <div class="homepage-field">
                <label for="news-source"><fmt:message key="look.home.ui.newsEditor.source"/></label>
                <select id="news-source">
                  <option value=""><fmt:message key="look.home.ui.newsEditor.aucune.source"/></option>
                  <option value="*"><fmt:message key="look.home.ui.newsEditor.toutes.les.applications.dactualites"/></option>
                  <option value="delegated"><fmt:message key="look.home.ui.newsEditor.actualites.deleguees"/></option>
                  <option value="taxonomy"><fmt:message key="look.home.ui.newsEditor.plan.de.classement.actuel"/></option>
                  <option value="applications"><fmt:message key="look.home.ui.newsEditor.applications.selectionnees"/></option>
                </select>
              </div>
              <div id="news-applications-field" class="homepage-field" hidden>
                <label for="news-applications-search"><fmt:message key="look.home.ui.newsEditor.applications.dactualites"/></label>
                <input id="news-applications" type="hidden">
                <div class="${param.kind == 'spaces' ? '' : 'homepage-source-picker'}" data-source-type="quickinfo" data-source-field="news-applications" data-source-multiple="true">
                  <input id="news-applications-search" type="search" placeholder="<c:out value='${auroraLabel1}'/>" autocomplete="off" aria-label="<c:out value='${auroraLabel2}'/>" list="news-applications-suggestions">
                  <datalist id="news-applications-suggestions"></datalist>
                  <div class="homepage-source-selection"></div>
                  <small role="status"></small>
                </div>
                <small><fmt:message key="look.home.ui.newsEditor.recherchez.puis.selectionnez.une.ou.plusieurs.applications"/></small>
              </div>
              </div>
              <div class="homepage-field">
                <label for="news-size"><fmt:message key="look.home.ui.newsEditor.nombre.maximal.dactualites"/></label>
                <input id="news-size" type="number" min="-1" max="100" required>
                <small><fmt:message key="look.home.ui.newsEditor.de.1.a.100.ou.1.pour.ne"/></small>
              </div>
              <div class="homepage-field">
                <label for="news-rendering"><fmt:message key="look.home.ui.newsEditor.presentation"/></label>
                <select id="news-rendering">
                  <option value="CAROUSEL"><fmt:message key="look.home.ui.newsEditor.carrousel"/></option>
                  <option value="LIST"><fmt:message key="look.home.ui.newsEditor.liste"/></option>
                  <option value="CARDS"><fmt:message key="look.home.ui.newsEditor.cards"/></option>
                  <option value="SLIDER"><fmt:message key="look.home.ui.newsEditor.slider"/></option>
                </select>
              </div>
              <div class="homepage-checkbox-options">
                <c:if test="${param.kind == 'spaces'}">
                  <label><input id="news-include-subspaces" type="checkbox">
                    <fmt:message key="look.home.ui.newsEditor.includeSubspaces"/>
                  </label>
                </c:if>
                <label><input id="news-important" type="checkbox"> <fmt:message key="look.home.ui.newsEditor.actualites.importantes.uniquement.hors.actualites.deleguees"/></label>
                <label><input id="news-show-more" type="checkbox"> <fmt:message key="look.home.ui.newsEditor.afficher.dactualites.liens.vers.les.applications.et.le"/></label>
                <label><input id="news-show-all" type="checkbox"> <fmt:message key="look.home.ui.newsEditor.afficher.voir.les.actualites"/></label>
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
