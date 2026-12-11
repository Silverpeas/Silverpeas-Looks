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
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view"%>
<%@ taglib uri="jakarta.tags.core" prefix="c"%>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt"%>
<%@ taglib uri="silverpeas.tags.silverFunctions" prefix="silfn" %>
<%@ taglib tagdir="/WEB-INF/tags/silverpeas/look" prefix="viewTags" %>
<%@ page import="java.util.stream.Stream" %>
<%@ page import="org.silverpeas.looks.aurora.NewsList" %>
<%@ page import="org.silverpeas.looks.aurora.LookAuroraHelper" %>
<%@ page import="java.util.function.Predicate" %>

<c:set var="lookHelper" value="${sessionScope['Silverpeas_LookHelper']}"/>
<c:if test="${lookHelper != null}">
  <jsp:useBean id="lookHelper" type="org.silverpeas.looks.aurora.LookAuroraHelper"/>
</c:if>
<%@ page import="org.silverpeas.looks.aurora.homepage.HomepageContentStore" %>
<%@ page import="org.silverpeas.looks.aurora.homepage.HomepageContentServlet" %>
<%@ page import="org.silverpeas.looks.aurora.homepage.HomepagePage" %>
<%@ page import="org.silverpeas.looks.aurora.homepage.HomepageWidgets" %>
<%@ page import="org.silverpeas.looks.aurora.homepage.HomepageWidgetExtensions" %>
<%@ page import="org.silverpeas.core.web.util.viewgenerator.html.GraphicElementFactory" %>
<%@ page import="org.silverpeas.core.web.mvc.controller.MainSessionController" %>
<%
  MainSessionController homepageController = MainSessionController.getInstance(session);
  boolean personalHome = Boolean.TRUE.equals(request.getAttribute("auroraPersonalHomepage"));
  if (personalHome && (homepageController == null || homepageController.getCurrentUserDetail().isAnonymous())) {
    response.sendError(403);
    return;
  }
  GraphicElementFactory homepageFactory = (GraphicElementFactory) session.getAttribute(GraphicElementFactory.GE_FACTORY_SESSION_ATT);
  request.setAttribute("homepageKind", "skins");
  request.setAttribute("homepageAdmin", !personalHome && HomepageContentServlet.canManageTemplates(homepageController));
  HomepageContentStore homepageStore = HomepageContentStore.forInstallation();
  HomepagePage basePage = new HomepagePage("skins", HomepageContentServlet.skinId(homepageFactory));
  String widgetPreviewToken = personalHome ? null : request.getParameter("auroraWidgetPreview");
  HomepageContentServlet.WidgetPreview widgetPreview = (HomepageContentServlet.canManageTemplates(homepageController))
      ? HomepageContentServlet.widgetPreview(session, widgetPreviewToken, basePage) : null;
  if (widgetPreviewToken != null && widgetPreview == null) {
    response.sendError(404);
    return;
  }
  if (widgetPreview != null) {
    homepageStore = widgetPreview.store();
    request.setAttribute("auroraWidgetPreview", widgetPreview.token());
    request.setAttribute("auroraPreviewWidgetId", widgetPreview.widget());
  }
  String homepageLanguage = widgetPreview == null ? homepageController.getFavoriteLanguage()
      : widgetPreview.language();
  String previewReference = personalHome ? null : request.getParameter("auroraHomepagePreview");
  boolean homepagePreview = previewReference != null && HomepageContentServlet.canManageTemplates(homepageController);
  if (!homepagePreview && widgetPreview == null) {
    homepageStore.initializeSkinHomepage(basePage.owner());
  }
  HomepagePage homepagePage = widgetPreview != null ? widgetPreview.page()
      : homepagePreview
      ? homepageStore.pageForPreview(basePage, previewReference)
      : homepageStore.pageForUser(basePage,
          homepageController.getCurrentUserDetail().isAnonymous() ? null : homepageController.getUserId());
  response.setHeader("Cache-Control", "private, no-store");
  request.setAttribute("homepageLanguage", homepageLanguage);
  request.setAttribute("homepageBaseOwner", homepagePage.owner());
  request.setAttribute("homepageWidgetEditing", !personalHome && HomepageContentServlet.canManageTemplates(homepageController)
      && widgetPreview == null && previewReference == null);
  if (!personalHome) {
    HomepageContentServlet.prepareWidgetReordering(request, homepageStore, homepagePage);
  }
  request.setAttribute("homepageOwner", homepagePage.reference());
  LookAuroraHelper homepageHelper = (LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
  java.util.List<HomepageContentStore.Widget> homepageWidgets = HomepageWidgets.visibleTo(
      HomepageWidgets.all(
      homepageStore, homepagePage, homepageLanguage, homepageHelper),
      homepageController.getCurrentUserDetail().isAnonymous() ? null : homepageController.getUserId());
  if (personalHome) {
    java.util.Set<String> personalTypes = org.silverpeas.looks.aurora.homepage.PersonalWidgetLayout.inheritedWidgetTypes();
    homepageWidgets = homepageWidgets.stream().filter(widget -> personalTypes.contains(widget.getType())).toList();
    final String personalEventsId = "personal-calendar-events";
    request.setAttribute("personalEventsId", personalEventsId);
    HomepageContentStore.Content calendarContent = new HomepageContentStore.Content(
        homepageHelper.getLocalizedBundle().getString("look.home.ui.manage.prochains.evenements"), "", "", new HomepageContentStore.Layout("left", 0, true, true));
    homepageWidgets = new java.util.ArrayList<>(homepageWidgets);
    homepageWidgets.add(new HomepageContentStore.Widget(personalEventsId, calendarContent, "events", null, 0));
    homepageWidgets.add(HomepageWidgets.ephemerisWidget(homepageStore, homepagePage,
        "personal-ephemeris", homepageLanguage, homepageHelper));
    homepageWidgets.add(new HomepageContentStore.Widget("personal-reserved-files",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.personal.title.reserved-files"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "reserved-files", null, 0));
    homepageWidgets.add(new HomepageContentStore.Widget("personal-rss",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.home.ui.manage.flux.rss"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "personal-rss", null, 0));
    homepageWidgets.add(new HomepageContentStore.Widget("personal-tasks",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.personal.title.tasks"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "tasks", null, 0));
    homepageWidgets.add(new HomepageContentStore.Widget("recent-apps",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.personal.title.recent-apps"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "recent-apps", null, 0));
    homepageWidgets.add(new HomepageContentStore.Widget("personal-frequent-spaces",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.personal.title.frequent-spaces"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "frequent-spaces", null, 0));
    homepageWidgets.add(new HomepageContentStore.Widget("personal-recent-reads",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.personal.title.recent-reads"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "recent-reads", null, 0));
    homepageWidgets.add(new HomepageContentStore.Widget("personal-notifications",
        new HomepageContentStore.Content(homepageHelper.getLocalizedBundle().getString("look.personal.title.notifications"), "", "",
            new HomepageContentStore.Layout("left", 0, true, true)), "notifications", null, 0));
    homepageWidgets = org.silverpeas.looks.aurora.homepage.PersonalDashboard.prepare(
        request, response, homepageController.getUserId(), basePage.owner(), homepageWidgets);
    if (homepageWidgets == null) {
      return;
    }
    if (homepageWidgets.stream().anyMatch(widget -> personalEventsId.equals(widget.getId()))) {
      java.util.List<String> calendars = new java.util.ArrayList<>();
      org.silverpeas.core.admin.component.model.PersonalComponent.getByName("userCalendar")
          .ifPresent(calendar -> calendars.add(org.silverpeas.core.admin.component.model.PersonalComponentInstance
              .from(homepageController.getCurrentUserDetail(), calendar).getId()));
      request.setAttribute("personalNextEvents", LookAuroraHelper.readNextEvents(calendars, true,
          homepageHelper.getDefaultEventsConfiguration().maxDays(), false));
    }
  }
  java.util.Map<String, NewsList> homepageNews = HomepageWidgets.news(
      homepageStore, homepagePage, homepageWidgets, homepageHelper);
  request.setAttribute("homepageContentWidth", homepageStore.readContentWidth(homepagePage));
  request.setAttribute("homepageContentMaxWidth", homepageStore.readContentMaxWidth(homepagePage));
  request.setAttribute("homepageLayout", homepageStore.readLayout(homepagePage));
  request.setAttribute("homepageWidgetExtensions",
      HomepageWidgetExtensions.forPage(request.getServletContext(), homepagePage));
  request.setAttribute("homepageWidgets", homepageWidgets);
  request.setAttribute("homepageNews", homepageNews);
  request.setAttribute("homepageQuestions", HomepageWidgets.questions(homepageWidgets, homepageHelper));
  request.setAttribute("homepageSubscriptions", personalHome
      ? HomepageWidgets.subscriptions(homepageWidgets, homepageHelper,
          (java.util.Map<String, Integer>) request.getAttribute("personalLimits"))
      : HomepageWidgets.subscriptions(homepageWidgets, homepageHelper));
  request.setAttribute("homepageUsers", HomepageWidgets.users(homepagePage, homepageWidgets, homepageHelper));
  request.setAttribute("homepageMedias", HomepageWidgets.medias(homepageWidgets, homepageHelper));
  request.setAttribute("homepagePublications", HomepageWidgets.publications(homepageWidgets, homepageHelper,
      personalHome ? (java.util.Map<String, Integer>) request.getAttribute("personalLimits") : java.util.Map.of()));
  request.setAttribute("isAtLeastOneCarousel", homepageNews.values().stream()
      .filter(news -> !news.isEmpty()).anyMatch(news -> news.getRenderingType().isCarousel()) || homepageWidgets.stream()
      .filter(widget -> widget.isEnabled() && "rss".equals(widget.type()))
      .anyMatch(widget -> "carrousel".equals(widget.rssConfiguration().rendering())));
%>
<c:set var="settings" value="${lookHelper.lookSettings}"/>










<c:set var="extraJavascript" value="${settings.extraJavascriptForHome}"/>

<view:setBundle bundle="${lookHelper.localizedBundle}"/>

<c:url value="/AuroraHomepageContent" var="appearanceCssUrl">
  <c:param name="action" value="appearanceCss"/>
  <c:param name="kind" value="skins"/>
  <c:param name="owner" value="${homepageOwner}"/>
</c:url>
<view:sp-page>
<view:sp-head-part>

  <jsp:attribute name="atTop">
    <c:if test="${isAtLeastOneCarousel}">
    <view:link href="/look/jsp/css/responsiveslides.css"/>
    <view:link href="/look/jsp/css/themes.css"/>
    </c:if>
    <view:link href="/look/jsp/css/aurora.css?version=15592-faq-card-v4"/>
  </jsp:attribute>
  <jsp:body>
    <c:if test="${auroraPersonalHomepage}">
      <link rel="stylesheet" href="<c:url value='/look/jsp/css/homepage-content.css'/>">
      <script defer src="<c:url value='/look/jsp/js/personal-dashboard.js?v=9'/>"></script>
      <link rel="stylesheet" href="<c:url value='/look/jsp/css/personal-dashboard.css?v=4'/>">
    </c:if>
    <view:script src="/look/jsp/js/silverpeas-weather.js"/>
    <view:script src="/look/jsp/js/silverpeas-weather-yahoo.js"/>
    <view:script src="/look/jsp/js/silverpeas-weather-openweathermap.js"/>
    <view:script src="/look/jsp/js/silverpeas-weather-accuweather.js"/>
    <view:script src="/look/jsp/js/homepage-weather.js?version=15592-weather-v2"/>
    <view:link href="/look/jsp/css/homepage-weather.css?version=15592-weather-v2"/>

    <view:link href="/look/jsp/css/aurora.css?version=15592-faq-card-v4"/>
    <view:includePlugin name="pdc" />
    <view:includePlugin name="popup"/>
    <view:script src="/look/jsp/js/homepage-medias-carousel.js?version=15592-v2"/>
    <view:script src="/look/jsp/js/homepage-media-viewer.js?version=15592-v3"/>
    <view:link href="/look/jsp/css/homepage-medias.css?version=15592-viewer-v4"/>
    <view:link href="/look/jsp/css/homepage-image.css?version=15592-image-v7"/>
    <view:link href="/look/jsp/css/homepage-main.css?version=15592-widget-popup-v1"/>
    <view:link href="/look/jsp/css/homepage-layout.css?version=15592-widget-popup-v1"/>
    <c:if test="${homepageWidgetEditing}">
      <view:script src="/look/jsp/js/homepage-widget-edit.js?version=5"/>
    </c:if>
    <view:script src="/look/jsp/js/homepage-width.js?version=15592-width-v1"/>
    <script type="text/javascript" src="js/responsiveslides.min.js"></script>
    <view:script src="/look/jsp/js/homepage-feeds.js?version=15592-weather-v2"/>
    <script type="text/javascript" src="js/jquery.cookie.js"></script>
    <c:if test="${not empty extraJavascript}">
      <script type="text/javascript" src="${extraJavascript}"></script>
    </c:if>
    <view:script src="/look/jsp/js/homepage-search.js?version=15592-weather-v2"/>
    <view:script src="/look/jsp/js/homepage-main.js?version=15592-ephemeris-v1"/>
    <c:if test="${not empty auroraWidgetPreview}">
      <view:link href="/look/jsp/css/homepage-widget-preview.css?v=15592-v2"/>
    </c:if>
    <c:if test="${not empty auroraWidgetPreview or not empty param.auroraHomepagePreview}">
      <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v3"/>
    </c:if>
    <link rel="stylesheet" data-homepage-appearance href="<c:out value='${appearanceCssUrl}'/>">
  </jsp:body>
</view:sp-head-part>
<view:sp-body-part cssClass="main-home-page">
<div class="main-container">
  <%@ include file="/WEB-INF/homepage/widgetPreviewBanner.jspf" %>
  <c:if test="${homepageAdmin and empty auroraWidgetPreview}">
    <details class="homepage-administration">
      <summary aria-label="Configurer l’accueil général" title="Configurer l’accueil général">
        <%@ include file="/WEB-INF/homepage/editIcon.jspf" %>
      </summary>
      <ul>
        <c:forTokens items="manage,appearance,savePageTemplate" delims="," var="homepageAction">
          <c:url value="/AuroraHomepageContent" var="homepageActionUrl">
            <c:param name="action" value="${homepageAction}"/>
            <c:param name="kind" value="skins"/>
            <c:param name="owner" value="${homepageOwner}"/>
            <c:param name="language" value="${homepageLanguage}"/>
          </c:url>
          <li><a href="<c:out value='${homepageActionUrl}'/>">
            <c:choose>
              <c:when test="${homepageAction == 'manage'}">Modifier la page d’accueil</c:when>
              <c:when test="${homepageAction == 'appearance'}">Modifier l’apparence</c:when>
              <c:otherwise><fmt:message key="look.home.template.save.action"/></c:otherwise>
            </c:choose>
          </a></li>
        </c:forTokens>
      </ul>
    </details>
  </c:if>
  <div class="main wrapper homepage-space-columns"
       data-homepage-content-width="<c:out value='${homepageContentWidth}'/>"
       data-homepage-content-max-width="<c:out value='${homepageContentMaxWidth}'/>">
    <c:choose>
      <c:when test="${auroraPersonalHomepage}">
        <%@ include file="/WEB-INF/homepage/personalDashboard.jspf" %>
      </c:when>
      <c:otherwise><viewTags:displayHomepageLayout/></c:otherwise>
    </c:choose>
  </div>
</div>
</view:sp-body-part>
</view:sp-page>
