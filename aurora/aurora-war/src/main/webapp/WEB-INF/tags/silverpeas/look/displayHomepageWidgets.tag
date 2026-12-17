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
<%@ tag pageEncoding="UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib tagdir="/WEB-INF/tags/silverpeas/look" prefix="viewTags" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ attribute name="publications" required="true" type="java.util.Map" %>
<%@ attribute name="news" required="true" type="java.util.Map" %>
<%@ attribute name="widgets" required="true" type="java.util.List" %>
<%@ attribute name="zone" required="true" type="java.lang.String" %>
<%@ attribute name="questions" type="java.util.Map" required="false" %>
<%@ attribute name="users" type="java.util.Map" required="false" %>
<%@ attribute name="subscriptions" type="java.util.Map" required="false" %>
<%@ attribute name="fallbackForUnknownZones" type="java.lang.Boolean" required="false" %>
<%@ attribute name="layoutZones" type="java.util.Set" required="false" %>
<view:setBundle bundle="${sessionScope.Silverpeas_LookHelper.localizedBundle}" var="widgetTitleBundle"/>
<c:forEach items="${widgets}" var="widget">
  <c:if test="${widget.enabled and (widget.zone == zone or (fallbackForUnknownZones and not layoutZones.contains(widget.zone)))}">
    <c:set var="renderedWidget">
    <c:choose>
      <c:when test="${widget.extension}">
        <c:set var="extension" value="${requestScope.homepageWidgetExtensions[widget.type]}"/>
        <c:if test="${not empty extension}">
          <section id="homepage-widget-<c:out value='${widget.id}'/>" class="secteur-container">
            <c:if test="${widget.titleVisible and not empty widget.title}"><h4><c:out value="${widget.title}"/></h4></c:if>
            <c:set var="auroraWidgetId" value="${widget.id}" scope="request"/>
            <c:set var="auroraWidgetSettings" value="${widget.extensionSettings}" scope="request"/>
            <jsp:include page="${extension.renderPage}"/>
            <c:remove var="auroraWidgetId" scope="request"/>
            <c:remove var="auroraWidgetSettings" scope="request"/>
          </section>
        </c:if>
      </c:when>
      <c:when test="${widget.type == 'spaceAdmins' and homepageKind == 'spaces'}">
        <fmt:message var="defaultWidgetTitle" key="look.home.widget.defaultTitle.spaceAdmins" bundle="${widgetTitleBundle}"/>
        <div class="secteur-container homepage-space-admins" id="homepage-widget-${widget.id}">
          <c:if test="${widget.titleVisible}"><h4><c:out value="${empty widget.title ? defaultWidgetTitle : widget.title}"/></h4></c:if>
          <c:choose>
            <c:when test="${empty requestScope.homepageSpaceAdmins}">
              <p class="homepage-space-admins-empty">Aucun responsable n’est défini pour cet espace.</p>
            </c:when>
            <c:otherwise>
              <ul class="homepage-space-admins-list">
                <c:forEach var="admin" items="${requestScope.homepageSpaceAdmins}">
                  <li>
                    <view:image css="avatar" src="${admin.avatar}" type="avatar"/>
                    <view:username userId="${admin.id}"/>
                  </li>
                </c:forEach>
              </ul>
            </c:otherwise>
          </c:choose>
        </div>
      </c:when>
      <c:when test="${widget.type == 'medias'}">
        <fmt:message var="defaultWidgetTitle" key="look.home.widget.defaultTitle.medias" bundle="${widgetTitleBundle}"/>
        <viewTags:displayHomepageMedias hideTitle="${not widget.titleVisible}" showMediaNames="${widget.mediaConfiguration.showMediaNames}" display="${widget.mediaConfiguration.display}" medias="${requestScope.homepageMedias[widget.id]}" title="${empty widget.title ? defaultWidgetTitle : widget.title}" id="homepage-widget-${widget.id}"/>
      </c:when>
      <c:when test="${widget.type == 'news'}">
        <viewTags:displayNews delegatedNews="${widget.newsConfiguration.delegated}"
            hideTitle="${not widget.titleVisible}" listOfNews="${news[widget.id]}" id="homepage-widget-${widget.id}" title="${widget.title}" spaceId="${homepageKind == 'spaces' ? homepageBaseOwner : ''}" showMoreNews="${widget.newsConfiguration.showMoreNews}" showAllNews="${widget.newsConfiguration.showAllNews}" includeSubspaces="${widget.newsConfiguration.includeSubspaces}"/>
      </c:when>
      <c:when test="${widget.type == 'publications'}">
        <fmt:message var="defaultWidgetTitle" key="look.home.widget.defaultTitle.publications" bundle="${widgetTitleBundle}"/>
        <viewTags:displayPublications hideTitle="${not widget.titleVisible}" lookHelper="${sessionScope['Silverpeas_LookHelper']}"
            publications="${publications[widget.id]}" id="homepage-widget-${widget.id}"
            title="${empty widget.title ? defaultWidgetTitle : widget.title}" spaceId="${homepageKind == 'spaces' ? homepageBaseOwner : ''}" showMore="${widget.publicationsConfiguration.showMore}"/>
      </c:when>
      <c:when test="${widget.type == 'image'}">
        <c:if test="${not empty widget.imageConfiguration.fileName}">
          <c:url value="/AuroraHomepageContent" var="homepageImageUrl">
            <c:param name="action" value="asset"/>
            <c:param name="kind" value="${empty homepageKind ? 'skins' : homepageKind}"/>
            <c:param name="owner" value="${homepageOwner}"/>
            <c:param name="widget" value="${widget.id}"/>
            <c:param name="name" value="${widget.imageConfiguration.fileName}"/>
          </c:url>
          <div class="secteur-container homepage-image" id="homepage-widget-${widget.id}">
            <c:if test="${widget.imageTitleVisible and not empty widget.title}"><h4><c:out value="${widget.title}"/></h4></c:if>
            <div class="${widget.imageConfiguration.displayClass}" style="<c:out value='${widget.imageConfiguration.displayStyle}'/>">
              <c:choose>
                <c:when test="${not empty widget.imageConfiguration.url}">
                  <a aria-label="<c:out value='${empty widget.imageConfiguration.alt ? widget.title : widget.imageConfiguration.alt}'/>" href="<c:out value='${widget.imageConfiguration.url}'/>" target="<c:out value='${widget.imageConfiguration.target}'/>" rel="noopener noreferrer">
                    <img src="<c:out value='${homepageImageUrl}'/>" alt="<c:out value='${widget.imageConfiguration.alt}'/>" loading="lazy"/>
                  </a>
                </c:when>
                <c:otherwise><img src="<c:out value='${homepageImageUrl}'/>" alt="<c:out value='${widget.imageConfiguration.alt}'/>" loading="lazy"/></c:otherwise>
              </c:choose>
            </div>
          </div>
        </c:if>
      </c:when>
      <c:when test="${widget.type == 'navigation' and homepageKind == 'spaces'}">
        <fmt:message var="defaultWidgetTitle" key="look.home.widget.defaultTitle.navigation" bundle="${widgetTitleBundle}"/>
        <c:if test="${not empty homepageNavigation[widget.id]}">
          <section class="secteur-container homepage-navigation" id="homepage-widget-${widget.id}">
            <c:if test="${widget.titleVisible}"><h4><c:out value="${empty widget.title ? defaultWidgetTitle : widget.title}"/></h4></c:if>
            <c:forTokens items="spaces,apps" delims="," var="group">
              <c:set var="hasNavigationGroup" value="${false}"/>
              <c:forEach var="item" items="${homepageNavigation[widget.id]}">
                <c:if test="${item.space == (group == 'spaces')}"><c:set var="hasNavigationGroup" value="${true}"/></c:if>
              </c:forEach>
              <c:if test="${hasNavigationGroup}">
                <div class="homepage-navigation-group">
                  <c:if test="${group == 'spaces' ? widget.navigationConfiguration.subspacesHeading : widget.navigationConfiguration.appsHeading}">
                    <h5>${group == 'spaces' ? 'Sous-espaces' : 'Applications'}</h5>
                  </c:if>
                  <ul class="homepage-navigation-${group}">
                    <c:forEach var="item" items="${homepageNavigation[widget.id]}">
                      <c:if test="${item.space == (group == 'spaces')}">
                        <li>
                          <c:url value="/Space/${item.id}" var="navigationUrl"/>
                          <c:if test="${not item.space}"><c:url value="/Component/${item.id}" var="navigationUrl"/></c:if>
                          <a href="<c:out value='${navigationUrl}'/>" data-navigation-id="<c:out value='${item.id}'/>" data-navigation-kind="${item.space ? 'space' : 'component'}">
                            <c:if test="${not item.space and not empty item.icon}"><img src="<c:out value='${item.icon}'/>" alt=""/></c:if>
                            <span><c:out value="${item.label}"/></span>
                          </a>
                          <c:if test="${not empty item.description}"><p><c:out value="${item.description}"/></p></c:if>
                        </li>
                      </c:if>
                    </c:forEach>
                  </ul>
                </div>
              </c:if>
            </c:forTokens>
          </section>
        </c:if>
      </c:when>
      <c:when test="${widget.type == 'weather'}">
        <viewTags:displayHomepageWeather widget="${widget}"/>
      </c:when>
      <c:when test="${widget.type == 'bookmarks'}">
        <c:url value="/AuroraHomepageContent" var="bookmarksUrl">
          <c:param name="action" value="renderBookmarks"/>
          <c:if test="${not empty personalLimits[widget.id]}">
            <c:param name="personalLimit" value="${personalLimits[widget.id]}"/>
          </c:if>
          <c:param name="kind" value="${empty homepageKind ? 'skins' : homepageKind}"/>
          <c:param name="owner" value="${homepageOwner}"/>
          <c:param name="widget" value="${widget.id}"/>
          <c:param name="language" value="${homepageLanguage}"/>
          <c:if test="${not empty auroraWidgetPreview and (empty auroraPreviewWidgetId or widget.id eq auroraPreviewWidgetId)}">
            <c:param name="auroraWidgetPreview" value="${auroraWidgetPreview}"/>
          </c:if>
        </c:url>
        <section id="homepage-content-${widget.id}" class="secteur-container homepage-bookmarks">
          <c:if test="${widget.titleVisible and not empty widget.title}"><h4><c:out value="${widget.title}"/></h4></c:if>
          <iframe class="homepage-search-frame homepage-bookmarks-frame" title="<c:out value='${empty widget.title ? "Favoris personnels" : widget.title}'/>"
              src="<c:out value='${bookmarksUrl}'/>"></iframe>
        </section>
      </c:when>
      <c:when test="${widget.type == 'search'}">
        <c:url value="/AuroraHomepageContent" var="searchUrl">
          <c:param name="action" value="renderSearch"/>
          <c:param name="kind" value="${empty homepageKind ? 'skins' : homepageKind}"/>
          <c:param name="owner" value="${homepageOwner}"/>
          <c:param name="widget" value="${widget.id}"/>
          <c:param name="language" value="${homepageLanguage}"/>
          <c:if test="${not empty auroraWidgetPreview and (empty auroraPreviewWidgetId or widget.id eq auroraPreviewWidgetId)}">
            <c:param name="auroraWidgetPreview" value="${auroraWidgetPreview}"/>
          </c:if>
        </c:url>
        <section id="homepage-content-${widget.id}" class="secteur-container homepage-search">
          <c:if test="${widget.titleVisible and not empty widget.title}"><h4><c:out value="${widget.title}"/></h4></c:if>
          <iframe class="homepage-search-frame" title="<c:out value='${empty widget.title ? "Recherche" : widget.title}'/>"
              src="<c:out value='${searchUrl}'/>"></iframe>
        </section>
      </c:when>
      <c:when test="${widget.type == 'shortcuts'}">
        <viewTags:displayShortcuts hideTitle="${not widget.titleVisible}" shortcuts="${widget.shortcutsConfiguration.entries}"
            presentation="${widget.shortcutsConfiguration.presentation}"
            id="homepage-content-${widget.id}" title="${widget.title}"/>
      </c:when>
      <c:when test="${widget.type == 'subscriptions'}">
        <viewTags:displayNewsSubscribed hideTitle="${not widget.titleVisible}" enabled="${true}" listOfNews="${subscriptions[widget.id]}"
            id="homepage-content-${widget.id}" title="${widget.title}"
            showMore="${widget.subscriptionsConfiguration.showMore}"/>
      </c:when>
      <c:when test="${widget.type == 'faq'}">
        <viewTags:displayFAQ hideTitle="${not widget.titleVisible}" questions="${questions[widget.id]}" id="homepage-content-${widget.id}" title="${widget.title}"/>
      </c:when>
      <c:when test="${widget.type == 'selectedUsers' or widget.type == 'users'}">
        <fmt:message var="selectedUsersEmpty" key="look.home.selectedUsers.empty"/>
        <c:choose>
          <c:when test="${empty users[widget.id].users}">
            <div class="secteur-container homepage-users" id="homepage-content-${widget.id}">
              <c:if test="${widget.titleVisible}"><h4><c:out value="${widget.title}"/></h4></c:if>
              <p>${widget.type == 'selectedUsers' ? selectedUsersEmpty : (homepageKind == 'spaces' ? 'Aucun nouvel utilisateur à afficher pour cet espace.' : 'Aucun nouvel utilisateur à afficher.')}</p>
            </div>
          </c:when>
          <c:otherwise>
            <viewTags:displayNewUsers hideTitle="${not widget.titleVisible}" newUsers="${users[widget.id]}" id="homepage-content-${widget.id}" title="${widget.title}"
                presentation="${widget.type == 'selectedUsers' ? widget.usersConfiguration.presentation : ''}"/>
          </c:otherwise>
        </c:choose>
      </c:when>
      <c:when test="${widget.type == 'events' and homepageKind == 'spaces'}">
        <viewTags:displayNextEvents hideTitle="${not widget.titleVisible}" nextEvents="${requestScope.homepageEvents[widget.id]}"
            dateFormat="${sessionScope['Silverpeas_LookHelper'].lookSettings.eventDateFormat}"
            id="homepage-content-${widget.id}" title="${widget.title}"
            showMore="${widget.eventsConfiguration.showMore}"/>
      </c:when>
      <c:when test="${widget.type == 'events' or widget.type == 'rss'}">
        <c:url value="/AuroraHomepageContent" var="feedUrl">
          <c:param name="action" value="renderFeed"/>
          <c:if test="${not empty personalLimits[widget.id]}">
            <c:param name="personalLimit" value="${personalLimits[widget.id]}"/>
          </c:if>
          <c:param name="kind" value="${empty homepageKind ? 'skins' : homepageKind}"/>
          <c:param name="owner" value="${homepageOwner}"/>
          <c:param name="widget" value="${widget.id}"/>
          <c:param name="language" value="${homepageLanguage}"/>
          <c:if test="${not empty auroraWidgetPreview and (empty auroraPreviewWidgetId or widget.id eq auroraPreviewWidgetId)}">
            <c:param name="auroraWidgetPreview" value="${auroraWidgetPreview}"/>
          </c:if>
        </c:url>
        <div id="homepage-widget-${widget.id}" class="homepage-feed-part" data-feed-url="<c:out value='${feedUrl}'/>"></div>
      </c:when>
      <c:when test="${widget.type == 'ephemeris'}">
        <viewTags:displayEphemeris id="homepage-widget-${widget.id}" hideTitle="${not widget.titleVisible}" title="${widget.title}"/>
      </c:when>
      <c:otherwise>
        <section id="homepage-widget-${widget.id}" class="secteur-container">
          <c:if test="${widget.titleVisible and not empty widget.title}"><h4><c:out value="${widget.title}"/></h4></c:if>
          <div class="rich-content">${widget.html}</div>
        </section>
      </c:otherwise>
    </c:choose>
    </c:set>
    ${renderedWidget}
    <c:if test="${requestScope.homepageWidgetEditing and not empty fn:trim(renderedWidget)}">
      <c:url value="/AuroraHomepageContent" var="widgetEditUrl">
        <c:param name="action" value="${widget.editorAction}"/>
        <c:param name="kind" value="${homepageKind}"/>
        <c:param name="owner" value="${homepageOwner}"/>
        <c:param name="widget" value="${widget.id}"/>
        <c:param name="language" value="${homepageLanguage}"/>
      </c:url>
      <view:setBundle bundle="${sessionScope.Silverpeas_LookHelper.localizedBundle}" var="widgetEditBundle"/>
      <fmt:message var="editWidgetLabel" key="look.home.ui.manage.modifier" bundle="${widgetEditBundle}"/>
      <fmt:message var="moveWidgetLabel" key="look.home.ui.widgetMove.handle" bundle="${widgetEditBundle}"/>
      <c:set var="moveZones"><c:if test="${not empty requestScope.homepageWidgetExtensions[widget.type]}">
        <c:forEach items="${requestScope.homepageWidgetExtensions[widget.type].zones()}"
            var="moveZone"><c:out value="${moveZone}"/> </c:forEach>
      </c:if></c:set>
      <template class="homepage-widget-edit-action" data-widget-id="<c:out value='${widget.id}'/>"
                data-move-zones="<c:out value='${moveZones}'/>">
        <button type="button" class="homepage-widget-edit-button"
                data-editor-url="<c:out value='${widgetEditUrl}'/>"
                aria-haspopup="dialog" aria-label="<c:out value='${editWidgetLabel} ${widget.title}'/>"
                title="<c:out value='${editWidgetLabel} ${widget.title}'/>">
          <%@ include file="/WEB-INF/homepage/editIcon.jspf" %>
        </button>
        <button type="button" class="homepage-widget-move-handle" draggable="true"
                aria-keyshortcuts="ArrowUp ArrowDown ArrowLeft ArrowRight"
                aria-label="<c:out value='${moveWidgetLabel} ${widget.title}'/>"
                title="<c:out value='${moveWidgetLabel}'/>">
          <svg width="18" height="18" viewBox="0 0 18 18" fill="currentColor" aria-hidden="true">
            <circle cx="6" cy="4" r="1.5"/><circle cx="12" cy="4" r="1.5"/>
            <circle cx="6" cy="9" r="1.5"/><circle cx="12" cy="9" r="1.5"/>
            <circle cx="6" cy="14" r="1.5"/><circle cx="12" cy="14" r="1.5"/>
          </svg>
        </button>
      </template>
    </c:if>
  </c:if>
</c:forEach>
