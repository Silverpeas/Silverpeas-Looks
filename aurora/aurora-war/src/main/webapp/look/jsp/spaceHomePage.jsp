<%--

    Copyright (C) 2000 - 2026 Silverpeas

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation, either version 3 of the
    License, or (at your option) any later version.

    As a special exception to the terms and conditions of version 3.0 of
    the GPL, you may redistribute this Program in connection with Free/Libre
    Open Source Software ("FLOSS") applications as described in Silverpeas's
    FLOSS exception.  You should have received a copy of the text describing
    the FLOSS exception, and it is also available here:
    "https://www.silverpeas.org/legal/floss_exception.html"

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.

--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="org.silverpeas.core.web.look.LookHelper" %>
<%@ page import="org.silverpeas.core.web.util.viewgenerator.html.GraphicElementFactory" %>
<%@ page import="org.silverpeas.core.web.util.viewgenerator.html.operationpanes.OperationPaneType" %>
<%@ page import="org.silverpeas.core.admin.service.OrganizationController" %>
<%@ page import="org.silverpeas.core.web.mvc.controller.MainSessionController" %>
<%@ page import="org.silverpeas.looks.aurora.LookAuroraHelper" %>
<%@ page import="org.silverpeas.looks.aurora.homepage.*" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib uri="silverpeas.tags.viewGenerator" prefix="view" %>
<%@ taglib tagdir="/WEB-INF/tags/silverpeas/look" prefix="viewTags" %>
<view:timeout/>
<%
  response.setHeader("Cache-Control", "no-store");
  MainSessionController controller = MainSessionController.getInstance(session);
  LookAuroraHelper helper = (LookAuroraHelper) LookHelper.getLookHelper(session);
  String pageOwner = request.getParameter("SpaceId");
  OrganizationController organization = OrganizationController.get();
  if (controller == null || pageOwner == null ||
      !organization.isSpaceAvailable(pageOwner, controller.getUserId())) {
    response.sendError(403);
    return;
  }
  org.silverpeas.core.admin.space.SpaceInstLight space = organization.getSpaceInstLightById(pageOwner);
  if (space == null) {
    response.sendError(404);
    return;
  }
  HomepageContentStore store = HomepageContentStore.forInstallation();
  HomepagePage basePage = new HomepagePage("spaces", space.getId());
  boolean homepageAdmin = controller.getCurrentUserDetail().isAccessAdmin() ||
      java.util.Arrays.stream(organization.getUserManageableSpaceIds(controller.getUserId()))
          .anyMatch(id -> new HomepagePage("spaces", id).owner().equals(basePage.owner()));
  String widgetPreviewToken = request.getParameter("auroraWidgetPreview");
  HomepageContentServlet.WidgetPreview widgetPreview = (homepageAdmin && controller.getCurrentUserDetail().isActivatedState())
      ? HomepageContentServlet.widgetPreview(session, widgetPreviewToken, basePage) : null;
  if (widgetPreviewToken != null && widgetPreview == null) {
    response.sendError(404);
    return;
  }
  if (widgetPreview != null) {
    store = widgetPreview.store();
    request.setAttribute("auroraWidgetPreview", widgetPreview.token());
    request.setAttribute("auroraPreviewWidgetId", widgetPreview.widget());
  }
  String homepageLanguage = widgetPreview == null ? controller.getFavoriteLanguage()
      : widgetPreview.language();
  String previewReference = request.getParameter("auroraHomepagePreview");
  HomepagePage homepagePage = widgetPreview != null ? widgetPreview.page()
      : previewReference != null && homepageAdmin &&
      controller.getCurrentUserDetail().isActivatedState()
      ? store.pageForPreview(basePage, previewReference)
      : store.pageForUser(basePage,
          controller.getCurrentUserDetail().isAnonymous() ? null : controller.getUserId());
  java.util.List<HomepageContentStore.Widget> widgets = HomepageWidgets.visibleTo(
      HomepageWidgets.all(store, homepagePage, homepageLanguage, helper),
      controller.getCurrentUserDetail().isAnonymous() ? null : controller.getUserId());
  request.setAttribute("homepageKind", homepagePage.kind());
  response.setHeader("Cache-Control", "private, no-store");
  request.setAttribute("homepageWidgetEditing", homepageAdmin && controller.getCurrentUserDetail().isActivatedState()
      && widgetPreview == null && previewReference == null);
  HomepageContentServlet.prepareWidgetReordering(request, store, homepagePage);
  request.setAttribute("homepageOwner", homepagePage.reference());
  request.setAttribute("homepageBaseOwner", homepagePage.owner());
  request.setAttribute("homepageLanguage", homepageLanguage);
  request.setAttribute("homepageContentWidth", store.readContentWidth(homepagePage));
  request.setAttribute("homepageContentMaxWidth", store.readContentMaxWidth(homepagePage));
  request.setAttribute("homepageLayout", store.readLayout(homepagePage));
  request.setAttribute("homepageWidgetExtensions",
      HomepageWidgetExtensions.forPage(request.getServletContext(), homepagePage));
  request.setAttribute("homepageWidgets", widgets);
  request.setAttribute("homepageNews", HomepageWidgets.news(store, homepagePage, widgets, helper));
  request.setAttribute("homepageUsers", HomepageWidgets.users(homepagePage, widgets, helper));
  request.setAttribute("homepageSpaceAdmins", HomepageWidgets.spaceAdmins(homepagePage, widgets));
  request.setAttribute("homepageNavigation", HomepageWidgets.navigation(homepagePage, widgets, helper));
  request.setAttribute("homepageMedias", HomepageWidgets.medias(widgets, helper));
  request.setAttribute("homepageEvents", HomepageWidgets.eventsByWidget(homepagePage, widgets, helper));
  request.setAttribute("homepagePublications", HomepageWidgets.publications(homepagePage, widgets, helper));
  request.setAttribute("homepageSuperAdmin", controller.getCurrentUserDetail().isActivatedState() &&
      controller.getCurrentUserDetail().isAccessAdmin());
  request.setAttribute("homepageAdmin", homepageAdmin);
  GraphicElementFactory factory = (GraphicElementFactory) session.getAttribute(GraphicElementFactory.GE_FACTORY_SESSION_ATT);
  factory.setSpaceIdForCurrentRequest(homepagePage.owner());
%>
<c:set var="lookHelper" value="${sessionScope['Silverpeas_LookHelper']}"/>
<%@ taglib uri="jakarta.tags.fmt" prefix="fmt" %>
<view:setBundle bundle="${lookHelper.localizedBundle}"/>
<fmt:message var="saveTemplateLabel" key="look.home.template.save.action"/>
<c:url value="/AuroraHomepageContent" var="manageHomepageUrl">
  <c:param name="action" value="manage"/>
  <c:param name="kind" value="spaces"/>
  <c:param name="owner" value="${homepageOwner}"/>
  <c:param name="language" value="${homepageLanguage}"/>
</c:url>
<c:if test="${homepageSuperAdmin}">
  <c:url value="/AuroraHomepageContent" var="advancedAppearanceUrl">
    <c:param name="action" value="appearance"/>
    <c:param name="kind" value="spaces"/>
    <c:param name="owner" value="${homepageOwner}"/>
  </c:url>
  <c:url value="/AuroraHomepageContent" var="saveTemplateUrl">
    <c:param name="action" value="savePageTemplate"/>
    <c:param name="kind" value="spaces"/>
    <c:param name="owner" value="${homepageOwner}"/>
    <c:param name="language" value="${homepageLanguage}"/>
  </c:url>
</c:if>
<c:url value="/AuroraHomepageContent" var="appearanceCssUrl">
  <c:param name="action" value="appearanceCss"/>
  <c:param name="kind" value="spaces"/>
  <c:param name="owner" value="${homepageOwner}"/>
</c:url>
<view:sp-page>
  <view:sp-head-part>
    <view:link href="/look/jsp/css/aurora.css?version=15592-faq-card-v4"/>
    <view:link href="/look/jsp/css/responsiveslides.css"/>
    <view:link href="/look/jsp/css/themes.css"/>
    <view:link href="/look/jsp/css/homepage-main.css?version=15592-widget-popup-v1"/>
    <view:link href="/look/jsp/css/homepage-layout.css?version=15592-widget-popup-v1"/>
    <c:if test="${homepageWidgetEditing}">
      <view:includePlugin name="popup"/>
      <view:script src="/look/jsp/js/homepage-widget-edit.js?version=5"/>
    </c:if>
    <view:script src="/look/jsp/js/homepage-width.js?version=15592-width-v1"/>
    <view:link href="/look/jsp/css/homepage-space.css?version=15592-qvf-v1"/>
    <view:script src="/look/jsp/js/homepage-medias-carousel.js?version=15592-v2"/>
    <view:script src="/look/jsp/js/homepage-media-viewer.js?version=15592-v3"/>
    <view:link href="/look/jsp/css/homepage-medias.css?version=15592-viewer-v4"/>
    <view:link href="/look/jsp/css/homepage-image.css?version=15592-image-v7"/>
    <view:includePlugin name="pdc"/>
    <view:includePlugin name="lightslideshow"/>
    <view:script src="/look/jsp/js/responsiveslides.min.js"/>
    <view:script src="/look/jsp/js/homepage-feeds.js"/>
    <view:script src="/look/jsp/js/homepage-search.js"/>
    <view:script src="/look/jsp/js/homepage-space.js?version=15592-width-v1"/>
    <c:if test="${not empty auroraWidgetPreview}">
      <view:link href="/look/jsp/css/homepage-widget-preview.css?v=15592-v2"/>
    </c:if>
    <c:if test="${not empty auroraWidgetPreview or not empty param.auroraHomepagePreview}">
      <view:script src="/look/jsp/js/homepage-widget-preview.js?v=15592-v3"/>
    </c:if>
    <link rel="stylesheet" data-homepage-appearance href="<c:out value='${appearanceCssUrl}'/>">
  </view:sp-head-part>
  <view:sp-body-part cssClass="spaceHome">
    <view:browseBar spaceId="${homepageBaseOwner}"/>
    <view:operationPane type="<%=OperationPaneType.space%>">
      <c:if test="${homepageAdmin and empty auroraWidgetPreview}">
        <view:operation action="${manageHomepageUrl}" altText="Modifier la page d’accueil"/>
      </c:if>
      <c:if test="${not empty advancedAppearanceUrl and empty auroraWidgetPreview}">
        <view:operation action="${advancedAppearanceUrl}" altText="Modifier l’apparence"/>
        <view:operation action="${saveTemplateUrl}" altText="${saveTemplateLabel}"/>
      </c:if>
    </view:operationPane>
    <view:window>
      <%@ include file="/WEB-INF/homepage/widgetPreviewBanner.jspf" %>
      <div class="main-home-page homepage-space-columns"
           data-homepage-content-width="<c:out value='${homepageContentWidth}'/>"
           data-homepage-content-max-width="<c:out value='${homepageContentMaxWidth}'/>">
        <viewTags:displayHomepageLayout/>
      </div>
    </view:window>
  </view:sp-body-part>
</view:sp-page>
