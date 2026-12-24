<%--
  ~ Copyright (C) 2000 - 2026 Silverpeas
  ~
  ~ This program is free software: you can redistribute it and/or modify
  ~ it under the terms of the GNU Affero General Public License as
  ~ published by the Free Software Foundation, either version 3 of the
  ~ License, or (at your option) any later version.
  ~
  ~ As a special exception to the terms and conditions of version 3.0 of
  ~ the GPL, you may redistribute this Program in connection with Free/Libre
  ~ Open Source Software ("FLOSS") applications as described in Silverpeas's
  ~ FLOSS exception.  You should have received a copy of the text describing
  ~ the FLOSS exception, and it is also available here:
  ~ "https://www.silverpeas.org/legal/floss_exception.html"
  ~
  ~ This program is distributed in the hope that it will be useful,
  ~ but WITHOUT ANY WARRANTY; without even the implied warranty of
  ~ MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
  ~ GNU Affero General Public License for more details.
  ~
  ~ You should have received a copy of the GNU Affero General Public License
  ~ along with this program.  If not, see <https://www.gnu.org/licenses/>.
  --%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>

<c:set var="lookHelper" value="${sessionScope['Silverpeas_LookHelper']}"/>

<c:set var="settings" value="${lookHelper.lookSettings}"/>
<%@ attribute name="delegatedNews" required="false" type="java.lang.Boolean" %>
<c:set var="delegated" value="${delegatedNews == null ? settings.delegatedNews : delegatedNews}"/>

<view:setBundle bundle="${lookHelper.localizedBundle}"/>

<%@ attribute name="hideTitle" required="false" type="java.lang.Boolean" %>
<%@ attribute name="listOfNews"
              required="true"
              type="org.silverpeas.looks.aurora.NewsList" %>

<%@ attribute name="id"
              required="false"
              type="java.lang.String" %>

<%@ attribute name="title" required="false" type="java.lang.String" %>
<%@ attribute name="showMoreNews" required="false" type="java.lang.Boolean" %>
<%@ attribute name="showAllNews" required="false" type="java.lang.Boolean" %>
<%@ attribute name="includeSubspaces" required="false" type="java.lang.Boolean" %>
<view:script src="/look/jsp/js/homepage-news-display.js?version=15592-news-v5"/>

<c:set var="imageSize" value="${listOfNews.imageSize}"/>
<c:set var="manualSlider" value="${listOfNews.renderingType.slider}"/>
<c:set var="carousel" value="${listOfNews.renderingType.carousel or manualSlider}"/>
<fmt:message var="previousNews" key="look.home.news.slider.previous"/>
<fmt:message var="nextNews" key="look.home.news.slider.next"/>

<c:if test="${empty id}">
  <c:set var="id" value="carrousel-actualite"/>
</c:if>

<%@ attribute name="spaceId" required="false" type="java.lang.String" %>
<c:url var="homepageMoreUrl" value="/look/jsp/listOfAppsNews.jsp">
  <c:if test="${not empty spaceId}">
    <c:param name="SpaceId" value="${spaceId}"/>
    <c:if test="${includeSubspaces}"><c:param name="includeSubspaces" value="true"/></c:if>
  </c:if>
  <c:param name="delegated" value="${delegated}"/>
</c:url>

<fmt:message var="labelNews" key="look.home.news"/>
<fmt:message var="labelNewsMore" key="look.home.news.more"/>
<fmt:message var="labelDelegatedNewsMore" key="look.delegated.news.all"/>

<c:set var="newsClass" value="${listOfNews.renderingType.cards ? 'homepage-news-cards' : 'list-news'}"/>
<c:if test="${carousel}">
  <c:set var="newsClass" value="rslides"/>
</c:if>

<c:if test="${not empty listOfNews.news}">
  <div class="secteur-container homepage-news ${carousel ? 'homepage-news-carousel' : ''}" id="${id}">
    <c:if test="${not hideTitle}"><h4><c:out value="${empty title ? labelNews : title}"/></h4></c:if>
    <div class="homepage-news-items">
      <ul class="${newsClass}" data-manual="${manualSlider}"
          data-previous="<c:out value='${previousNews}'/>" data-next="<c:out value='${nextNews}'/>">
        <c:forEach var="news" items="${listOfNews.news}">
          <c:set var="tpCSS" value="${news.taxonomyPositionAsString}"/>
          <li class="news-${news.appShortcut.target} ${tpCSS}">
            <a class="sp-permalink" href="${news.permalink}">
              <c:choose>
                <c:when test="${not empty news.thumbnailURL}">
                  <view:image src="${news.thumbnailURL}" alt="" size="${imageSize}"/>
                </c:when>
                <c:otherwise>
                  <view:image src="/look/jsp/imgDesign/emptyNews.png" alt="" />
                </c:otherwise>
              </c:choose>
            </a>
            <div class="caption">
              <h2><a class="sp-permalink" href="${news.permalink}">${news.title}</a></h2>
              <div class="homepage-news-meta">
                <span class="news-date"><view:formatDate value="${news.date}"/></span>
                <view:componentPath componentId="${news.news.componentInstanceId}" includeComponent="false"/>
                <c:if test="${empty listOfNews.uniqueAppURL}">
                  <a class="sp-link" href="${news.appShortcut.url}" title="${labelNewsMore}"><span class="news-app">${news.appShortcut.altText}</span></a>
                </c:if>
              </div>
              <c:if test="${not empty news.description}">
                <p class="homepage-news-summary">${news.description}</p>
              </c:if>
            </div>
          </li>
        </c:forEach>
      </ul>
      <c:if test="${manualSlider and fn:length(listOfNews.news) gt 1}">
        <div class="homepage-news-slider-controls" hidden>
          <span aria-live="polite"></span>
        </div>
      </c:if>
    </div>
    <c:if test="${not empty id and showAllNews != false}">
      <div id="moreNews-link-page">
        <a title="${labelDelegatedNewsMore}"
           href="<c:out value='${homepageMoreUrl}'/>"
           class="link-more"><span>${labelDelegatedNewsMore}</span></a>
      </div>
    </c:if>

    <c:if test="${showMoreNews != false and not empty listOfNews.buttons}">
      <div class="news-link-taxonomy">
        <c:forEach var="button" items="${listOfNews.buttons}">
          <a title="${labelNewsMore}" href="listOfNews.jsp?TaxonomyPosition=${button.param}&Label=${button.label}" class="link-more ${button.paramAsCSS}">${button.label}</a>
        </c:forEach>
      </div>
    </c:if>
    <c:if test="${showMoreNews != false}">
      <c:choose>
      <c:when test="${not empty listOfNews.uniqueAppURL}">
        <a title="${labelNewsMore}" href="${listOfNews.uniqueAppURL}" class="link-more sp-link"><span>${labelNewsMore}</span></a>
      </c:when>
      <c:otherwise>
        <div id="news-link-apps">
          <c:forEach items="${listOfNews.appShortcuts}" var="appNewsShortcut">
            <a title="${labelNewsMore}" href="${appNewsShortcut.url}" class="link-more sp-link" id="link-app-${appNewsShortcut.target}"><span>${appNewsShortcut.altText}</span></a>
          </c:forEach>
        </div>
      </c:otherwise>
      </c:choose>
    </c:if>
  </div>

</c:if>
