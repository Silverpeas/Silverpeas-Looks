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
<fmt:message var="auroraLabel1" key="look.home.ui.contentEditor.page.daccueil"/>
<fmt:message var="auroraLabel2" key="look.home.ui.contentEditor.zones.libres"/>
<fmt:message var="auroraLabel3" key="look.home.ui.contentEditor.edition"/>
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
    <title><fmt:message key="look.home.ui.contentEditor.modifier.une.zone.libre"/></title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-editor-v3-widget-chrome-v1"/>
    <view:includePlugin name="wysiwyg"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
    <view:script src="/look/jsp/js/homepage-content.js?v=15592-title"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <c:set var="homepageMessageGroups" value="content"/>
    <%@ include file="clientMessages.jspf" %>
    <view:browseBar>
      <view:browseBarElt label="${auroraLabel1}" link="${homeUrl}"/>
      <view:browseBarElt label="${auroraLabel2}" link="${manageUrl}"/>
      <view:browseBarElt label="${auroraLabel3}"/>
    </view:browseBar>
    <view:window browseBarVisible="false">
      <view:frame>
        <main class="homepage-content-editor" data-language="<c:out value='${homepageLanguage}'/>">
          <h1><fmt:message key="look.home.ui.contentEditor.modifier.une.zone.libre"/></h1>
          <p class="homepage-introduction"><fmt:message key="look.home.ui.contentEditor.redigez.votre.contenu.et.choisissez.son.emplacement.sur"/></p>
          <form id="homepage-content-form">
            <view:board>
              <fieldset class="homepage-settings">
                <legend><fmt:message key="look.home.ui.contentEditor.presentation.et.affichage"/></legend>
                <div class="homepage-field homepage-title-field">
                  <label for="homepage-title"><fmt:message key="look.home.ui.contentEditor.titre.de.la.zone"/></label>
                  <input id="homepage-title" maxlength="200" type="text" aria-describedby="homepage-title-help">
                  <small id="homepage-title-help"><fmt:message key="look.home.ui.contentEditor.facultatif.il.saffiche.au.dessus.du.contenu"/></small>
                </div>
                <label><input id="news-show-title" type="checkbox" name="showTitle" value="true" checked><fmt:message key="look.home.widget.showTitle"/></label>
                <div hidden>
                  <div class="homepage-field">
                    <label for="homepage-zone"><fmt:message key="look.home.ui.common.column"/></label>
                    <select id="homepage-zone"><%@ include file="layout-zone-options.jspf" %></select>
                  </div>
                  <div class="homepage-field">
                    <label for="homepage-order"><fmt:message key="look.home.ui.contentEditor.ordre.daffichage"/></label>
                    <input id="homepage-order" type="number" min="0" max="10000" value="10" required aria-describedby="homepage-order-help">
                    <small id="homepage-order-help"><fmt:message key="look.home.ui.contentEditor.les.plus.petits.numeros.saffichent.en.premier"/></small>
                  </div>
                </div>
                <div class="homepage-field homepage-enabled-field">
                  <label for="homepage-enabled"><input id="homepage-enabled" type="checkbox" checked><fmt:message key="look.home.ui.contentEditor.afficher.cette.zone"/></label>
                  <small><fmt:message key="look.home.ui.contentEditor.decochez.pour.masquer.la.zone.sans.perdre.son"/></small>
                </div>
              </fieldset>
            </view:board>
            <section class="homepage-writing" aria-labelledby="homepage-content-heading">
              <h2 id="homepage-content-heading"><label for="homepage-html"><fmt:message key="look.home.ui.contentEditor.contenu.de.la.zone"/></label></h2>
              <textarea id="homepage-html" rows="16"></textarea>
              <input id="homepage-image" type="file" accept="image/png,image/jpeg,image/gif,image/webp" hidden>
            </section>
            <div class="homepage-actions">
              <button id="homepage-save" class="sp_button" type="submit" disabled><fmt:message key="look.home.ui.common.save"/></button>
              <a id="homepage-manage" class="simple-button" href="<c:out value='${manageUrl}'/>"><fmt:message key="look.home.ui.common.back"/></a>
            </div>
          </form>
          <p id="homepage-status" class="homepage-feedback" role="status" aria-live="polite"></p>
        </main>
      </view:frame>
    </view:window>
  </view:sp-body-part>
</view:sp-page>
