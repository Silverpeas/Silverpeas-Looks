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
<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<view:setBundle bundle="${sessionScope['Silverpeas_LookHelper'].localizedBundle}"/>
<fmt:message var="auroraLabel1" key="look.home.ui.layoutLibrary.espacements.de.la.disposition"/>
<fmt:message var="auroraLabel2" key="look.home.ui.layoutLibrary.ajouter.une.ligne"/>
<view:sp-page>
<view:sp-head-part>
    <script src="<c:url value='/look/jsp/js/homepage-messages.js'/>"></script>
  <title><fmt:message key="look.home.ui.layoutLibrary.dispositions.des.pages.daccueil"/></title>
  <link rel="stylesheet" href="<c:url value='/look/jsp/css/homepage-layout.css?version=15592-spacing-v2'/>">
  <link rel="stylesheet" href="<c:url value='/look/jsp/css/homepage-layout-library.css?v=7'/>">
  <view:script src="/look/jsp/js/homepage-layout-library.js?v=15592-propagation"/>
</view:sp-head-part>
<view:sp-body-part>
    <c:set var="homepageMessageGroups" value="layout-library"/>
    <%@ include file="clientMessages.jspf" %>
<main class="layout-library">
  <h1><fmt:message key="look.home.ui.layoutLibrary.dispositions.des.pages.daccueil"/></h1>
  <div class="layout-library-columns">
    <section class="layout-library-panel" aria-labelledby="layout-library-list">
      <h2 id="layout-library-list"><fmt:message key="look.home.ui.common.library"/></h2>
      <button type="button" data-new><fmt:message key="look.home.ui.layoutLibrary.nouvelle.disposition"/></button>
      <ul class="layout-library-list">
        <c:forEach items="${layoutLibrary}" var="entry">
          <li>
            <button type="button" class="layout-library-entry" data-id="${entry.id}"
                data-definition="${entry.definition}" data-custom="${entry.custom}"
                data-revision="${layoutLibraryRevisions[entry.id]}"
                data-description="<c:out value='${entry.description}'/>">
              <span data-entry-name><c:out value="${entry.label}"/></span>
            </button>
          </li>
        </c:forEach>
      </ul>
    </section>
    <section class="layout-library-panel" aria-labelledby="layout-library-editor">
      <h2 id="layout-library-editor"><fmt:message key="look.home.ui.layoutLibrary.editeur.de.disposition"/></h2>
      <form action="<c:url value='/AuroraHomepageContent?action=layoutLibrary'/>"
            method="post" data-csrf="${homepageCsrf}">
        <label><fmt:message key="look.home.ui.common.name"/> <input name="name" required maxlength="120"></label>
        <label><fmt:message key="look.home.ui.layoutLibrary.description"/> <textarea name="description" maxlength="1000" rows="2"></textarea></label>
        <fieldset class="layout-library-preview">
          <legend><fmt:message key="look.home.ui.layoutLibrary.structure.de.la.page"/></legend>
          <div class="layout-library-controls" role="group" aria-label="<c:out value='${auroraLabel1}'/>">
            <label><fmt:message key="look.home.ui.layoutLibrary.entre.les.lignes"/>
              <select name="rowGap">
                <option value="DEFAULT"><fmt:message key="look.home.ui.layoutLibrary.par.defaut"/></option>
                <option value="TIGHT"><fmt:message key="look.home.ui.layoutLibrary.serre"/></option>
                <option value="COMFORTABLE"><fmt:message key="look.home.ui.layoutLibrary.confortable"/></option>
                <option value="WIDE"><fmt:message key="look.home.ui.layoutLibrary.large"/></option>
              </select>
            </label>
            <label><fmt:message key="look.home.ui.layoutLibrary.entre.les.colonnes"/>
              <select name="columnGap">
                <option value="DEFAULT"><fmt:message key="look.home.ui.layoutLibrary.par.defaut"/></option>
                <option value="TIGHT"><fmt:message key="look.home.ui.layoutLibrary.serre"/></option>
                <option value="COMFORTABLE"><fmt:message key="look.home.ui.layoutLibrary.confortable"/></option>
                <option value="WIDE"><fmt:message key="look.home.ui.layoutLibrary.large"/></option>
              </select>
            </label>
          </div>
          <div data-rows></div>
          <div class="layout-library-controls" role="group" aria-label="<c:out value='${auroraLabel2}'/>">
            <button type="button" data-add="1"><fmt:message key="look.home.ui.layoutLibrary.1.colonne"/></button>
            <button type="button" data-add="2"><fmt:message key="look.home.ui.layoutLibrary.2.colonnes"/></button>
            <button type="button" data-add="3"><fmt:message key="look.home.ui.layoutLibrary.3.colonnes"/></button>
          </div>
        </fieldset>
        <label hidden data-propagate-layout>
          <input type="checkbox" name="propagateLayout" disabled>
          <fmt:message key="look.home.ui.layoutLibrary.appliquer.aux.pages.utilisatrices"/>
        </label>
        <div class="layout-library-controls">
          <button type="submit" data-save><fmt:message key="look.home.ui.common.save"/></button>
          <button type="button" data-delete hidden><fmt:message key="look.home.ui.common.delete"/></button>
          <button type="button" data-copy><fmt:message key="look.home.ui.layoutLibrary.dupliquer"/></button>
        </div>
        <p role="status" aria-live="polite"></p>
      </form>
    </section>
  </div>
</main>
</view:sp-body-part>
</view:sp-page>
