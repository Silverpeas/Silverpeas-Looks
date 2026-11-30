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
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<view:setBundle bundle="${sessionScope['Silverpeas_LookHelper'].localizedBundle}"/>
<view:sp-page>
  <view:sp-head-part>
    <title><fmt:message key="look.home.template.library.title"/></title>
    <view:link href="/look/jsp/css/homepage-layout-library.css?v=4"/>
    <view:link href="/look/jsp/css/homepage-template-preview.css"/>
    <view:script src="/look/jsp/js/homepage-template-library.js?v=2"/>
  </view:sp-head-part>
  <view:sp-body-part>
    <fmt:message var="previewLoading" key="look.home.template.preview.loading"/>
    <fmt:message var="previewError" key="look.home.template.preview.error"/>
    <main class="layout-library" data-template-library
          data-preview-loading="<c:out value='${previewLoading}'/>"
          data-preview-error="<c:out value='${previewError}'/>">
      <h1><fmt:message key="look.home.template.library.title"/></h1>
      <div class="template-library-workspace">
        <section class="layout-library-panel template-library-panel" aria-labelledby="homepage-template-library-title">
          <h2 id="homepage-template-library-title"><fmt:message key="look.home.template.library.available"/></h2>
          <p><fmt:message key="look.home.template.library.help"/></p>
          <c:if test="${param.result == 'delete'}"><p role="status"><fmt:message key="look.home.template.library.deleted"/></p></c:if>
          <c:if test="${empty pageTemplates}"><p><fmt:message key="look.home.template.library.empty"/></p></c:if>
          <c:if test="${not empty pageTemplates}">
            <ul class="layout-library-list template-library-list">
              <c:forEach items="${pageTemplates}" var="template">
                <c:url var="previewUrl" value="/AuroraHomepageContent">
                  <c:param name="action" value="templateLibrary"/>
                  <c:param name="preview" value="${template.id}"/>
                </c:url>
                <fmt:message var="previewLabel" key="look.home.template.preview.named">
                  <fmt:param value="${template.name}"/>
                </fmt:message>
                <fmt:message var="deleteLabel" key="look.home.template.library.deleteNamed">
                  <fmt:param value="${template.name}"/>
                </fmt:message>
                <li class="template-library-entry">
                  <div>
                    <span class="template-library-name"><c:out value="${template.name}"/></span>
                    <small><fmt:message key="${template.kind == 'skins' ? 'look.home.template.kind.skins' : 'look.home.template.kind.spaces'}"/></small>
                  </div>
                  <a class="template-preview-link" href="<c:out value='${previewUrl}'/>"
                     aria-controls="template-preview-drawer"
                     aria-label="<c:out value='${previewLabel}'/>">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                         stroke-width="1.6" aria-hidden="true" focusable="false">
                      <path d="M2 12s4-6 10-6 10 6 10 6-4 6-10 6-10-6-10-6Z"/>
                      <circle cx="12" cy="12" r="2.5"/>
                    </svg>
                    <fmt:message key="look.home.template.preview.action"/>
                  </a>
                  <details class="template-library-item">
                    <summary aria-label="<c:out value='${deleteLabel}'/>">
                      <svg class="template-library-trash" width="20" height="20" viewBox="0 0 24 24"
                           fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"
                           stroke-linejoin="round" aria-hidden="true" focusable="false">
                        <path d="M4 7h16M9 7V4h6v3m3 0-1 13H7L6 7m4 4v5m4-5v5"/>
                      </svg>
                    </summary>
                    <div class="template-library-delete">
                      <p><fmt:message key="look.home.template.library.deleteHelp"/></p>
                      <form method="post" action="<c:url value='/AuroraHomepageContent'/>">
                        <input type="hidden" name="action" value="templateLibrary">
                        <input type="hidden" name="operation" value="delete">
                        <input type="hidden" name="template" value="<c:out value='${template.id}'/>">
                        <input type="hidden" name="csrf" value="<c:out value='${homepageCsrf}'/>">
                        <button type="submit"><fmt:message key="look.home.template.library.deleteConfirm"/></button>
                      </form>
                    </div>
                  </details>
                </li>
              </c:forEach>
            </ul>
          </c:if>
        </section>
        <aside id="template-preview-drawer" class="layout-library-panel template-preview-drawer"
               aria-labelledby="template-preview-heading" hidden>
          <fmt:message var="previewFullLabel" key="look.home.template.preview.fullNewTab"/>
          <fmt:message var="previewCloseLabel" key="look.home.template.preview.close"/>
          <header class="template-preview-toolbar">
            <h2 id="template-preview-heading"><fmt:message key="look.home.template.preview.title"/></h2>
            <a class="template-preview-link" data-preview-full target="_blank" rel="noopener"
               aria-label="<c:out value='${previewFullLabel}'/>" hidden><fmt:message key="look.home.template.preview.full"/></a>
            <button type="button" data-preview-close aria-label="<c:out value='${previewCloseLabel}'/>">×</button>
          </header>
          <p role="status" data-preview-status></p>
          <div data-template-preview></div>
        </aside>
      </div>
    </main>
  </view:sp-body-part>
</view:sp-page>
