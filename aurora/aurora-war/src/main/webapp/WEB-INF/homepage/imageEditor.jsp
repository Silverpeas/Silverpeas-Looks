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
    <title><fmt:message key="look.home.ui.imageEditor.configurer.limage"/></title>
    <view:link href="/look/jsp/css/homepage-content.css?version=15592-editor-v3-widget-chrome-v1"/>
    <view:link href="/look/jsp/css/homepage-image.css?version=15592-image-v7"/>
    <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v1"/>
    <view:script src="/look/jsp/js/homepage-image.js?v=15592-title"/>
  </view:sp-head-part>
  <view:sp-body-part cssClass="homepage-content-page homepage-widget-editor-page">
    <c:set var="homepageMessageGroups" value="image"/>
    <%@ include file="clientMessages.jspf" %>
    <view:window browseBarVisible="false"><view:frame>
      <main class="homepage-content-editor">
        <h1><fmt:message key="look.home.ui.imageEditor.configurer.limage"/></h1>
        <p id="news-context" class="homepage-introduction"></p>
        <form id="news-form" data-widget-type="image">
          <view:board>
            <fieldset class="homepage-settings">
              <legend><fmt:message key="look.home.ui.common.contentAndDisplay"/></legend>
              <div class="homepage-field">
                <label for="news-title"><fmt:message key="look.home.ui.imageEditor.nom.du.widget"/></label>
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
                <label for="image-file"><fmt:message key="look.home.ui.imageEditor.image"/></label>
                <input id="image-file" type="file" disabled accept="image/png,image/jpeg,image/gif,image/webp">
                <p><fmt:message key="look.home.ui.imageEditor.png.jpeg.gif.ou.webp.5.mo.maximum"/></p>
                <input id="image-name" type="hidden">
              </div>
              <div class="homepage-field" id="image-width-field">
                <label for="image-width"><fmt:message key="look.home.ui.imageEditor.display.width"/></label>
                <select id="image-width">
                  <option value="original"><fmt:message key="look.home.ui.imageEditor.display.width.original"/></option>
                  <option value="full"><fmt:message key="look.home.ui.imageEditor.display.width.full"/></option>
                  <option value="wide"><fmt:message key="look.home.ui.imageEditor.display.width.wide"/></option>
                  <option value="half"><fmt:message key="look.home.ui.imageEditor.display.width.half"/></option>
                </select>
              </div>
              <div class="homepage-field">
                <label for="image-pixel-width"><fmt:message key="look.home.ui.imageEditor.size.width"/></label>
                <input id="image-pixel-width" type="number" min="1" max="9999" step="1" aria-describedby="image-pixel-help">
              </div>
              <div class="homepage-field">
                <label for="image-pixel-height"><fmt:message key="look.home.ui.imageEditor.size.height"/></label>
                <input id="image-pixel-height" type="number" min="1" max="9999" step="1" aria-describedby="image-pixel-help">
                <p id="image-pixel-help"><fmt:message key="look.home.ui.imageEditor.size.help"/></p>
              </div>
              <div class="homepage-field" id="image-alignment-field">
                <label for="image-alignment"><fmt:message key="look.home.ui.imageEditor.display.alignment"/></label>
                <select id="image-alignment">
                  <option value="left"><fmt:message key="look.home.ui.imageEditor.display.alignment.left"/></option>
                  <option value="center"><fmt:message key="look.home.ui.imageEditor.display.alignment.center"/></option>
                  <option value="right"><fmt:message key="look.home.ui.imageEditor.display.alignment.right"/></option>
                </select>
              </div>
              <div class="homepage-field" id="image-ratio-field">
                <label for="image-ratio"><fmt:message key="look.home.ui.imageEditor.display.ratio"/></label>
                <select id="image-ratio">
                  <option value="original"><fmt:message key="look.home.ui.imageEditor.display.ratio.original"/></option>
                  <option value="landscape"><fmt:message key="look.home.ui.imageEditor.display.ratio.landscape"/></option>
                  <option value="square"><fmt:message key="look.home.ui.imageEditor.display.ratio.square"/></option>
                  <option value="portrait"><fmt:message key="look.home.ui.imageEditor.display.ratio.portrait"/></option>
                </select>
              </div>
              <div class="homepage-field" id="image-fit-field" hidden>
                <label for="image-fit"><fmt:message key="look.home.ui.imageEditor.display.fit"/></label>
                <select id="image-fit">
                  <option value="contain"><fmt:message key="look.home.ui.imageEditor.display.fit.contain"/></option>
                  <option value="cover"><fmt:message key="look.home.ui.imageEditor.display.fit.cover"/></option>
                </select>
              </div>
              <details id="image-crop-tools">
                <summary class="simple-button"><fmt:message key="look.home.ui.imageEditor.crop.open"/></summary>
                <p id="image-crop-requirements"><fmt:message key="look.home.ui.imageEditor.crop.requirements"/></p>
                <fieldset id="image-crop-controls" class="homepage-field" disabled>
                  <p><fmt:message key="look.home.ui.imageEditor.crop.help"/></p>
                  <label for="image-crop-zoom"><fmt:message key="look.home.ui.imageEditor.crop.zoom"/></label>
                  <input id="image-crop-zoom" type="range" min="100" max="300" value="100">
                  <label for="image-crop-x"><fmt:message key="look.home.ui.imageEditor.crop.x"/></label>
                  <input id="image-crop-x" type="range" min="0" max="100" value="50">
                  <label for="image-crop-y"><fmt:message key="look.home.ui.imageEditor.crop.y"/></label>
                  <input id="image-crop-y" type="range" min="0" max="100" value="50">
                  <button type="button" id="image-crop-reset" class="simple-button"><fmt:message key="look.home.ui.imageEditor.crop.reset"/></button>
                </fieldset>
              </details>
              <div id="image-preview-frame" class="homepage-image-frame" hidden>
                <img id="image-preview" alt="">
              </div>
              <div class="homepage-field">
                <label for="image-alt"><fmt:message key="look.home.ui.imageEditor.texte.alternatif"/></label>
                <input id="image-alt" type="text" maxlength="200" aria-describedby="image-alt-help">
                <p id="image-alt-help"><fmt:message key="look.home.ui.imageEditor.decrivez.limage.pour.les.personnes.qui.ne.peuvent"/></p>
              </div>
              <div class="homepage-field">
                <label for="image-url"><fmt:message key="look.home.ui.imageEditor.lien.facultatif"/></label>
                <input id="image-url" type="text" maxlength="2048" placeholder="https://…">
              </div>
              <div class="homepage-field">
                <label for="image-target"><fmt:message key="look.home.ui.imageEditor.ouvrir.le.lien.dans"/></label>
                <select id="image-target"><option value="_self"><fmt:message key="look.home.ui.imageEditor.la.meme.fenetre"/></option><option value="_blank"><fmt:message key="look.home.ui.imageEditor.un.nouvel.onglet"/></option><option value="_top"><fmt:message key="look.home.ui.imageEditor.la.fenetre.principale"/></option><option value="_parent"><fmt:message key="look.home.ui.imageEditor.la.fenetre.parente"/></option></select>
              </div>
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
