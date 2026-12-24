/*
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
 */
package org.silverpeas.looks.aurora.homepage;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import org.silverpeas.core.web.util.viewgenerator.html.GraphicElementFactory;
import org.silverpeas.kernel.bundle.SettingBundle;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.Group;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.util.SilverpeasArrayList;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.mvc.controller.MainSessionController;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class HomepageContentServletTest {
  @TempDir
  Path root;
  private HomepageContentStore store;
  private HomepageContentServlet servlet;
  private HttpServletRequest request;
  private HttpServletResponse response;
  private HttpSession session;
  private MainSessionController controller;
  private UserDetail user;
  private StringWriter output;

  @BeforeEach
  void prepare() throws Exception {
    store = new HomepageContentStore(root);
    servlet = new HomepageContentServlet(store);
    request = mock(HttpServletRequest.class);
    response = mock(HttpServletResponse.class);
    session = mock(HttpSession.class);
    controller = mock(MainSessionController.class);
    user = mock(UserDetail.class);
    output = new StringWriter();
    when(response.getWriter()).thenReturn(new PrintWriter(output));
    when(request.getSession(false)).thenReturn(session);
    when(session.getAttribute(MainSessionController.MAIN_SESSION_CONTROLLER_ATT)).thenReturn(controller);
    when(session.getAttribute("AuroraHomepageContent.csrf")).thenReturn("test-token");
    when(controller.getCurrentUserDetail()).thenReturn(user);
    when(user.isActivatedState()).thenReturn(true);
    when(user.getId()).thenReturn("42");
    when(controller.getFavoriteLook()).thenReturn("Initial");
    var factory = mock(GraphicElementFactory.class);
    var skin = mock(SettingBundle.class);
    when(factory.getFavoriteLookSettings()).thenReturn(skin);
    when(skin.getBaseBundleName()).thenReturn("org.silverpeas.util.viewGenerator.settings.waves");
    when(session.getAttribute(GraphicElementFactory.GE_FACTORY_SESSION_ATT)).thenReturn(factory);
    when(request.getParameter("kind")).thenReturn("skins");
    when(request.getParameter("owner")).thenReturn("waves");
    when(request.getParameter("widget")).thenReturn("welcome");
    when(request.getParameter("language")).thenReturn("fr");
    var helper = mock(org.silverpeas.looks.aurora.LookAuroraHelper.class);
    var settings = mock(org.silverpeas.looks.aurora.LookSettings.class);
    when(settings.isDisplayEphemeris()).thenReturn(true);
    when(helper.getLookSettings()).thenReturn(settings);
    when(settings.getNoBookmarksFragmentURL()).thenReturn("");
    when(helper.getDefaultSearchConfiguration()).thenReturn(
        new HomepageContentStore.SearchConfiguration("taxonomy", "", false, false, false));
    when(helper.getDefaultSubscriptionsConfiguration()).thenReturn(
        new HomepageContentStore.SubscriptionsConfiguration(4, true));
    when(settings.isDisplayLastSubscribedNews()).thenReturn(true);
    when(helper.getDefaultFaqConfiguration()).thenReturn(
        new HomepageContentStore.FaqConfiguration("questionReply12", 2, "random"));
    when(helper.getDefaultUsersConfiguration()).thenReturn(
        new HomepageContentStore.UsersConfiguration("12", 5, true, "title phone"));
    when(helper.getDefaultEventsConfiguration()).thenReturn(
        new HomepageContentStore.EventsConfiguration("almanach12", 3, true, false, true, true));
    when(helper.getDefaultRssConfiguration()).thenReturn(
        new HomepageContentStore.RssConfiguration("rssAgregator12", "tabs"));
    when(helper.getDefaultPublicationsConfiguration()).thenReturn(
        new HomepageContentStore.PublicationsConfiguration("WA12", 3, true));
    when(helper.getDefaultNewsConfiguration(anyInt())).thenReturn(
        new HomepageContentStore.NewsConfiguration("", -1, false, "LIST", false, ""));
    when(session.getAttribute("Silverpeas_LookHelper")).thenReturn(helper);
  }

  @Test
  void extensionEditorRequiresPermissionAndCsrfAndSavesDeclaredFields() throws Exception {
    var context = mock(ServletContext.class);
    when(request.getServletContext()).thenReturn(context);
    String directory = "/WEB-INF/aurora/widgets/";
    String descriptor = directory + "acme-links.properties";
    when(context.getResourcePaths(directory)).thenReturn(java.util.Set.of(descriptor));
    when(context.getResourceAsStream(descriptor)).thenAnswer(call -> new ByteArrayInputStream(
        "title=Links\nrender=view.jsp\nfields=label".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    String render = "/WEB-INF/aurora/widget-views/acme-links/view.jsp";
    when(context.getResource(render)).thenReturn(java.net.URI.create("file:/app" + render).toURL());
    var dispatcher = mock(RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/extensionEditor.jsp")).thenReturn(dispatcher);
    String id = "addon-" + java.util.UUID.randomUUID();
    when(request.getContextPath()).thenReturn("");
    when(request.getParameter("action")).thenReturn("extensionEditor");
    when(request.getParameter("widget")).thenReturn(id);
    when(request.getParameter("type")).thenReturn("addon-acme-links");

    servlet.doGet(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    servlet.doGet(request, response);
    verify(dispatcher).forward(request, response);
    verify(request).setAttribute("auroraWidgetTitle", "Links");

    servlet.doPost(request, response);
    verify(response, times(2)).sendError(403);
    when(request.getParameter("csrf")).thenReturn("test-token");
    when(request.getParameter("revision")).thenReturn("");
    when(request.getParameter("title")).thenReturn("Documentation");
    when(request.getParameter("zone")).thenReturn("main");
    when(request.getParameter("setting.label")).thenReturn("Guide");
    when(request.getParameter("setting.extra")).thenReturn("Ignored");

    var page = new HomepagePage("skins", "waves");
    when(request.getParameter("previewWidget")).thenReturn("true");
    var preview = postWidgetPreview(page, "/look/jsp/Main.jsp?");
    assertEquals("", store.readWidget(page, id, "fr").getRevision());
    assertEquals(java.util.Map.of("label", "Guide"),
        preview.store().readWidget(page, id, "fr").getExtensionSettings());

    when(request.getParameter("previewWidget")).thenReturn(null);
    servlet.doPost(request, response);

    var widget = store.readWidget(new HomepagePage("skins", "waves"), id, "fr");
    assertEquals("Documentation", widget.getTitle());
    assertEquals(java.util.Map.of("label", "Guide"), widget.getExtensionSettings());
    verify(response).sendRedirect("/AuroraHomepageContent?action=manage&kind=skins&owner=waves&language=fr");
  }

  @Test
  void reordersWidgetsOnlyOnTheDisplayedAudienceAndRejectsStaleMoves() throws Exception {
    var fallback = new HomepagePage("skins", "waves");
    var audience = new HomepagePage("skins", "waves~12");
    store.saveGroupVariants(fallback, java.util.List.of("12", "34"));
    for (var page : java.util.List.of(fallback, audience, new HomepagePage("skins", "waves~34"))) {
      store.saveConfigured(page, "welcome", "fr", "Bienvenue", "<p>Public</p>", "",
          new HomepageContentStore.Layout("main", 1, true));
    }
    store.applyLayout(audience, HomepageLayout.Preset.EQUAL, null, null, store.layoutRevision(audience));
    store.saveConfigured(audience, "hidden", "fr", "Masqué", "<p>Privé</p>", "",
        new HomepageContentStore.Layout("right", 3, false));
    var homeRevision = store.layoutRevision(fallback);
    var audienceRevision = store.layoutRevision(audience);
    when(user.isAccessAdmin()).thenReturn(true);
    when(controller.getFavoriteLanguage()).thenReturn("fr");
    when(controller.getUserId()).thenReturn("42");
    when(request.getParameter("action")).thenReturn("reorderWidgets");
    when(request.getParameter("owner")).thenReturn(audience.reference());
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getParameter("layoutRevision")).thenReturn(audienceRevision);
    when(request.getParameterValues("widgets")).thenReturn(new String[]{"welcome"});
    when(request.getParameterValues("zones")).thenReturn(new String[]{"right"});
    when(request.getParameterValues("before")).thenReturn(new String[]{""});
    var organization = mock(OrganizationController.class);
    when(organization.getAllGroupIdsOfUser("42")).thenReturn(new String[]{"12"});

    try (var provider = mockStatic(OrganizationController.class)) {
      provider.when(OrganizationController::get).thenReturn(organization);
      servlet.doPost(request, response);
      verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);
      verify(response).setHeader("X-Aurora-Layout-Revision", store.layoutRevision(audience));
      assertEquals("right", store.read(audience, "welcome", "fr").layout().zone());
      assertFalse(store.read(audience, "hidden", "fr").layout().enabled());
      assertEquals(homeRevision, store.layoutRevision(fallback));
      assertEquals("main",
          store.read(new HomepagePage("skins", "waves~34"), "welcome", "fr").layout().zone());

      servlet.doPost(request, response);
      verify(response).sendError(HttpServletResponse.SC_CONFLICT);

      when(request.getParameter("owner")).thenReturn(fallback.reference());
      when(request.getParameter("layoutRevision")).thenReturn(homeRevision);
      servlet.doPost(request, response);
      verify(response, times(2)).sendError(HttpServletResponse.SC_CONFLICT);
      assertEquals(homeRevision, store.layoutRevision(fallback));
    }
  }

  @Test
  void layoutPreviewMovesWidgetWithoutPublishingTheLayout() throws Exception {
    var page = new HomepagePage("skins", "waves");
    var layout = new HomepageContentStore.Layout("main", 10, true);
    store.saveConfigured(page, "welcome", "fr", "Publié", "<p>Public</p>", "", layout);
    var published = store.read(page, "welcome", "fr");
    var layoutRevision = store.layoutRevision(page);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("");
    when(request.getParameter("action")).thenReturn("updateLayouts");
    when(request.getParameter("previewLayout")).thenReturn("true");
    when(request.getParameter("csrf")).thenReturn("test-token");
    when(request.getParameter("preset")).thenReturn("BANNER_TWO");
    when(request.getParameter("layoutRevision")).thenReturn(layoutRevision);
    when(request.getParameterValues("widgets")).thenReturn(new String[]{"welcome"});
    when(request.getParameterValues("revisions")).thenReturn(new String[]{published.revision()});
    when(request.getParameterValues("enabled")).thenReturn(new String[]{"true"});
    when(request.getParameterValues("zones")).thenReturn(new String[]{"right"});

    var preview = postWidgetPreview(page, "/look/jsp/Main.jsp?");

    assertEquals("right", preview.store().read(page, "welcome", "fr").layout().zone());
    assertEquals("main", store.read(page, "welcome", "fr").layout().zone());
    assertEquals(layoutRevision, store.layoutRevision(page));
  }

  @Test
  void widgetPreviewUsesTheSubmittedVariantWithoutPublishingHtml() throws Exception {
    var page = new HomepagePage("skins", "waves~12");
    store.saveGroupVariants(page, java.util.List.of("12"));
    var layout = new HomepageContentStore.Layout("main", 10, true);
    store.saveConfigured(page, "welcome", "fr", "Publié", "<p>Public</p>", "", layout);
    var published = store.read(page, "welcome", "fr");
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("");
    when(request.getParameter("owner")).thenReturn(page.reference());
    when(request.getParameter("action")).thenReturn("save");
    when(request.getParameter("previewWidget")).thenReturn("true");
    when(request.getParameter("title")).thenReturn("Brouillon");
    when(request.getParameter("html")).thenReturn("<p>Aperçu<script>alert(1)</script></p>");
    when(request.getParameter("revision")).thenReturn(published.revision());

    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getParameter("csrf")).thenReturn("test-token");
    var preview = postWidgetPreview(page, "/look/jsp/Main.jsp?");
    assertEquals("Brouillon", preview.store().read(page, "welcome", "fr").title());
    assertEquals("<p>Aperçu</p>", preview.store().read(page, "welcome", "fr").html());
    assertEquals(published, store.read(page, "welcome", "fr"));
    assertNull(HomepageContentServlet.widgetPreview(session, preview.token(),
        new HomepagePage("skins", "daylight")));
    assertNull(HomepageContentServlet.widgetPreview(mock(HttpSession.class), preview.token(), page));
  }

  @Test
  void widgetPreviewCanRenderANewSearchWidgetAndRechecksPermissions() throws Exception {
    var page = new HomepagePage("skins", "waves");
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("");
    when(request.getParameter("widget")).thenReturn("search-new");
    when(request.getParameter("action")).thenReturn("saveSearch");
    when(request.getParameter("previewWidget")).thenReturn("true");
    when(request.getParameter("csrf")).thenReturn("test-token");
    when(request.getParameter("title")).thenReturn("Recherche interne");
    when(request.getParameter("mode")).thenReturn("taxonomy");
    when(request.getParameter("template")).thenReturn("");
    when(request.getParameter("revision")).thenReturn("");
    when(request.getParameter("zone")).thenReturn("main");
    when(request.getParameter("order")).thenReturn("10");
    when(request.getParameter("enabled")).thenReturn("true");

    var preview = postWidgetPreview(page, "/look/jsp/Main.jsp?");
    assertEquals("", store.readWidget(page, "search-new", "fr").getRevision());
    assertEquals("Recherche interne", preview.store().readWidget(page, "search-new", "fr").getTitle());

    var dispatcher = mock(RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/searchWidget.jsp")).thenReturn(dispatcher);
    when(request.getParameter("action")).thenReturn("renderSearch");
    when(request.getParameter("auroraWidgetPreview")).thenReturn(preview.token());
    servlet.doGet(request, response);
    verify(dispatcher).forward(request, response);
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doGet(request, response);
    verify(response).sendError(403);
  }

  private HomepageContentServlet.WidgetPreview postWidgetPreview(HomepagePage page, String home)
      throws Exception {
    String sessionKey = "AuroraHomepageContent.widgetPreview";
    doAnswer(call -> {
      Object draft = call.getArgument(1);
      when(session.getAttribute(sessionKey)).thenReturn(draft);
      return null;
    }).when(session).setAttribute(eq(sessionKey), any());
    when(response.getStatus()).thenReturn(200);
    servlet.doPost(request, response);
    var location = org.mockito.ArgumentCaptor.forClass(String.class);
    verify(response).sendRedirect(location.capture());
    String prefix = home + "auroraWidgetPreview=";
    assertTrue(location.getValue().startsWith(prefix));
    var preview = HomepageContentServlet.widgetPreview(session,
        location.getValue().substring(prefix.length()), page);
    assertNotNull(preview);
    assertEquals(page, preview.page());
    return preview;
  }

  @Test
  void libraryRequiresSuperAdminAndProtectsChangesWithCsrf() throws Exception {
    when(request.getParameter("action")).thenReturn("appearanceLibrary");
    when(request.getParameter("operation")).thenReturn("save");
    when(request.getParameter("name")).thenReturn("RH");
    when(request.getParameter("css")).thenReturn("body { color: teal; }");
    servlet.doGet(request, response);
    servlet.doPost(request, response);
    verify(response, times(2)).sendError(403);

    when(user.isAccessAdmin()).thenReturn(true);
    servlet.doPost(request, response);
    verify(response, times(3)).sendError(403);

    when(request.getParameter("csrf")).thenReturn("test-token");
    servlet.doPost(request, response);
    var appearance = store.appearanceChoices().stream()
        .filter(choice -> !choice.isBuiltIn()).findFirst().orElseThrow();
    when(request.getParameter("item")).thenReturn(appearance.id());
    when(request.getParameter("format")).thenReturn("css");
    servlet.doGet(request, response);
    assertEquals(appearance.css(), output.toString());
    verify(response).setContentType("text/plain;charset=UTF-8");

    var page = new HomepagePage("skins", "waves");
    store.saveAppearance(page, appearance.css(), store.readAppearance(page).revision(),
        appearance.id());
    when(request.getParameter("revision")).thenReturn(appearance.revision());
    when(request.getParameter("propagateAppearance")).thenReturn("true");
    String updatedCss = "body { color: blue; }";
    when(request.getParameter("css")).thenReturn(updatedCss);
    servlet.doPost(request, response);
    assertEquals(updatedCss, store.readAppearance(page).css());

    when(request.getParameter("operation")).thenReturn("delete");
    when(request.getParameter("revision")).thenReturn(
        store.readAppearanceChoice(appearance.id()).revision());
    servlet.doPost(request, response);
    assertEquals(2, store.appearanceChoices().size());
  }

  @Test
  void spaceAppearanceRequiresSuperAdminAndCsrfButReadersReceiveCss() throws Exception {
    var page = new HomepagePage("spaces", "WA12");
    var organization = mock(OrganizationController.class);
    when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[]{"WA12"});
    when(organization.isSpaceAvailable("WA12", "42")).thenReturn(true);
    when(organization.getSpaceInstLightById("WA12")).thenReturn(
        mock(org.silverpeas.core.admin.space.SpaceInstLight.class));
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA12");
    when(request.getParameter("action")).thenReturn("appearance");
    when(request.getParameter("revision")).thenReturn(store.readAppearance(page).revision());
    String css = ".spaceHome { color: teal; }";
    when(request.getParameter("css")).thenReturn(css);

    try (var organizations = mockStatic(OrganizationController.class)) {
      organizations.when(OrganizationController::get).thenReturn(organization);
      servlet.doGet(request, response);
      servlet.doPost(request, response);
      verify(response, times(2)).sendError(403);
      when(user.isAccessAdmin()).thenReturn(true);
      servlet.doPost(request, response);
      verify(response, times(3)).sendError(403);

      when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
      servlet.doPost(request, response);
      assertEquals(css, store.readAppearance(page).css());

      when(user.isAccessAdmin()).thenReturn(false);
      when(request.getParameter("action")).thenReturn("appearanceCss");
      output.getBuffer().setLength(0);
      servlet.doGet(request, response);
      verify(response).setContentType("text/css;charset=UTF-8");
      assertEquals(css, output.toString());
    }
  }

  @Test
  void generalHomepageWidthRequiresAdminAndCsrfAndIsSavedForTheSkin() throws Exception {
    var page = new HomepagePage("skins", "waves");
    when(request.getParameter("action")).thenReturn("saveContentWidth");
    when(request.getContextPath()).thenReturn("");
    when(request.getParameter("contentWidth")).thenReturn("centered");
    when(request.getParameter("contentMaxWidth")).thenReturn("1024");

    servlet.doPost(request, response);
    when(user.isAccessAdmin()).thenReturn(true);
    servlet.doPost(request, response);
    verify(response, times(2)).sendError(403);
    assertEquals("appearance", store.readContentWidth(page));

    when(request.getParameter("csrf")).thenReturn("test-token");
    servlet.doPost(request, response);
    assertEquals("centered", store.readContentWidth(page));
    assertEquals(1024, store.readContentMaxWidth(page));
    verify(response).sendRedirect(
        "/AuroraHomepageContent?action=manage&kind=skins&owner=waves&language=fr&appearanceResult=widthSaved");
  }

  @Test
  void spaceManagerCanApplyLibraryCssButCannotSubmitArbitraryCss() throws Exception {
    var page = new HomepagePage("spaces", "WA12");
    var organization = mock(OrganizationController.class);
    when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[]{"WA12"});
    when(organization.getSpaceInstLightById("WA12")).thenReturn(
        mock(org.silverpeas.core.admin.space.SpaceInstLight.class));
    var choice = store.appearanceChoices().getFirst();
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA12");
    when(request.getParameter("action")).thenReturn("applyAppearance");
    when(request.getParameter("appearance")).thenReturn(choice.id());
    when(request.getParameter("css")).thenReturn(".spaceHome { color: red; }");
    when(request.getParameter("revision")).thenReturn(store.readAppearance(page).revision());

    try (var organizations = mockStatic(OrganizationController.class)) {
      organizations.when(OrganizationController::get).thenReturn(organization);
      servlet.doGet(request, response);
      verify(response).sendError(405);
      servlet.doPost(request, response);
      verify(response).sendError(403);

      when(request.getParameter("csrf")).thenReturn("test-token");
      servlet.doPost(request, response);
      assertEquals(choice.css(), store.readAppearance(page).css());

      when(request.getParameter("appearance")).thenReturn("default");
      servlet.doPost(request, response);
      verify(response).sendError(409);
      when(request.getParameter("revision")).thenReturn(store.readAppearance(page).revision());
      servlet.doPost(request, response);
      assertEquals("", store.readAppearance(page).css());

      when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[0]);
      servlet.doPost(request, response);
      verify(response, times(2)).sendError(403);
    }
  }

  @Test
  void onlyPlatformAdministratorsCanCreateTemplatesButSpaceManagersCanApplyThem() throws Exception {
    var source = new HomepagePage("spaces", "WA12");
    var target = new HomepagePage("spaces", "WA13");
    var layout = new HomepageContentStore.Layout("main", 4, true);
    store.saveConfigured(source, "intro", "fr", "Introduction", "<p>Bienvenue</p>", "", layout);
    var organization = mock(OrganizationController.class);
    var space = mock(org.silverpeas.core.admin.space.SpaceInstLight.class);
    when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[]{"WA12", "WA13"});
    when(organization.getSpaceInstLightById("WA12")).thenReturn(space);
    when(organization.getSpaceInstLightById("WA13")).thenReturn(space);
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA12");
    when(request.getParameter("action")).thenReturn("savePageTemplate");
    when(request.getParameter("csrf")).thenReturn("test-token");
    when(request.getParameter("name")).thenReturn("RH");
    try (var organizations = mockStatic(OrganizationController.class)) {
      organizations.when(OrganizationController::get).thenReturn(organization);
      servlet.doGet(request, response);
      servlet.doPost(request, response);
      verify(response, times(2)).sendError(403);
      assertTrue(store.pageTemplates().isEmpty());

      when(user.isAccessAdmin()).thenReturn(true);
      when(request.getParameter("csrf")).thenReturn("invalid-token");
      servlet.doPost(request, response);
      verify(response, times(3)).sendError(403);
      assertTrue(store.pageTemplates().isEmpty());

      when(request.getParameter("csrf")).thenReturn("test-token");
      var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
      when(request.getRequestDispatcher("/WEB-INF/homepage/savePageTemplate.jsp"))
          .thenReturn(dispatcher);
      servlet.doGet(request, response);
      verify(dispatcher).forward(request, response);
      servlet.doPost(request, response);
      assertEquals(1, store.pageTemplates().size());

      when(user.isAccessAdmin()).thenReturn(false);
      when(request.getParameter("action")).thenReturn("templateLibrary");
      when(request.getParameter("operation")).thenReturn("delete");
      when(request.getParameter("template")).thenReturn(store.pageTemplates().getFirst().id());
      servlet.doPost(request, response);
      verify(response, times(4)).sendError(403);
      assertEquals(1, store.pageTemplates().size());

      when(request.getParameter("action")).thenReturn("applyPageTemplate");
      when(request.getParameter("owner")).thenReturn("WA13");
      servlet.doPost(request, response);
      assertEquals("<p>Bienvenue</p>", store.read(target, "intro", "fr").html());
      servlet.doPost(request, response);
      verify(response).sendError(409);
      when(request.getParameter("replaceTemplate")).thenReturn("true");
      when(request.getParameter("layoutRevision")).thenReturn(store.layoutRevision(target));
      servlet.doPost(request, response);
      verify(response, times(2)).sendRedirect(contains("templateResult=applyPageTemplate"));


      when(user.isAccessAdmin()).thenReturn(true);
      when(request.getParameter("action")).thenReturn("templateLibrary");
      when(request.getParameter("operation")).thenReturn("duplicate");
      servlet.doPost(request, response);
      verify(response).sendError(400);
      assertEquals(1, store.pageTemplates().size());

      when(request.getParameter("operation")).thenReturn("delete");
      servlet.doPost(request, response);
      assertTrue(store.pageTemplates().isEmpty());
      assertEquals("<p>Bienvenue</p>", store.read(target, "intro", "fr").html());
    }
  }

  @Test
  void settingTheDefaultSpaceTemplateRequiresAnAdministratorAndCsrfToken() throws Exception {
    var source = new HomepagePage("spaces", "WA12");
    store.saveConfigured(source, "intro", "fr", "Introduction", "", "",
        new HomepageContentStore.Layout("main", 4, true));
    store.savePageTemplate(source, "RH");
    String id = store.pageTemplates().getFirst().id();
    when(request.getParameter("action")).thenReturn("templateLibrary");
    when(request.getParameter("operation")).thenReturn("default");
    when(request.getParameter("template")).thenReturn(id);
    when(request.getParameter("csrf")).thenReturn("test-token");
    servlet.doPost(request, response);
    assertNull(store.defaultSpaceTemplate());

    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("csrf")).thenReturn("invalid-token");
    servlet.doPost(request, response);
    verify(response, times(2)).sendError(403);
    assertNull(store.defaultSpaceTemplate());

    when(request.getParameter("csrf")).thenReturn("test-token");
    servlet.doPost(request, response);
    assertEquals(id, store.defaultSpaceTemplate());
  }

  @Test
  void settingTheDefaultSkinTemplateRequiresAKnownSkinAndCsrfToken() throws Exception {
    var source = new HomepagePage("skins", "waves");
    store.saveConfigured(source, "intro", "fr", "Introduction", "", "",
        new HomepageContentStore.Layout("main", 4, true));
    store.savePageTemplate(source, "Accueil général");
    String id = store.pageTemplates().getFirst().id();
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("templateLibrary");
    when(request.getParameter("operation")).thenReturn("defaultSkin");
    when(request.getParameter("template")).thenReturn(id);
    when(request.getParameter("skin")).thenReturn("unknown");
    when(request.getParameter("csrf")).thenReturn("test-token");
    servlet.doPost(request, response);
    verify(response).sendError(400);

    when(request.getParameter("skin")).thenReturn("waves");
    when(request.getParameter("csrf")).thenReturn("invalid-token");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    assertNull(store.defaultSkinTemplate("waves"));

    when(request.getParameter("csrf")).thenReturn("test-token");
    servlet.doPost(request, response);
    assertEquals(id, store.defaultSkinTemplate("waves"));
  }

  @Test
  void imageEndpointsRequireCsrfAndSupportBothHomepageKinds() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("loadImage");
    servlet.doGet(request, response);
    assertTrue(output.toString().contains("\"image\":\"\""));
    assertTrue(output.toString().contains("\"width\":\"original\""));
    when(request.getParameter("action")).thenReturn("saveImage");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getParameter("title")).thenReturn("Illustration");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("5");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("revision")).thenReturn("");
    String name = "12345678-1234-1234-1234-123456789abc.png";
    when(request.getParameter("image")).thenReturn(name);
    when(request.getParameter("alt")).thenReturn("Une illustration");
    when(request.getParameter("width")).thenReturn("wide");
    when(request.getParameter("alignment")).thenReturn("right");
    when(request.getParameter("ratio")).thenReturn("landscape");
    when(request.getParameter("fit")).thenReturn("cover");
    when(request.getParameter("cropX")).thenReturn("24");
    when(request.getParameter("cropY")).thenReturn("76");
    when(request.getParameter("cropZoom")).thenReturn("170");
    when(request.getParameter("pixelWidth")).thenReturn("640");
    when(request.getParameter("pixelHeight")).thenReturn("360");
    when(request.getParameter("url")).thenReturn("https://www.silverpeas.org/");
    when(request.getParameter("target")).thenReturn("_blank");
    for (var page : java.util.List.of(new HomepagePage("skins", "waves"), new HomepagePage("spaces", "WA1"))) {
      when(request.getParameter("kind")).thenReturn(page.kind());
      when(request.getParameter("owner")).thenReturn(page.owner());
      store.saveAsset(page, "welcome", name, new byte[]{1});
      servlet.doPost(request, response);
      var saved = store.readWidget(page, "welcome", "fr");
      assertEquals("image", saved.type());
      assertEquals(name, saved.imageConfiguration().fileName());
      assertEquals("_blank", saved.imageConfiguration().target());
      assertEquals("wide", saved.imageConfiguration().width());
      assertEquals("right", saved.imageConfiguration().alignment());
      assertEquals("landscape", saved.imageConfiguration().ratio());
      assertEquals("cover", saved.imageConfiguration().fit());
      assertEquals("--image-pixel-width:640;--image-pixel-height:360;"
          + "--image-crop-x:24%;--image-crop-y:76%;--image-crop-zoom:170%",
          saved.imageConfiguration().getDisplayStyle());
      assertTrue(output.toString().contains("\"cropZoom\":\"170\""));
      assertTrue(output.toString().contains("\"width\":\"wide\""));
      assertTrue(output.toString().contains("\"alt\":\"Une illustration\""));
    }
    assertTrue(HomepageContentServlet.spaceAction("imageEditor"));
    assertTrue(HomepageContentServlet.spaceAction("loadImage"));
    assertTrue(HomepageContentServlet.spaceAction("saveImage"));
    verify(response, never()).sendError(400);
    when(request.getParameter("revision")).thenReturn("stale");
    servlet.doPost(request, response);
    verify(response).sendError(409);
    when(user.isAccessAdmin()).thenReturn(false);
    when(request.getParameter("kind")).thenReturn("skins");
    when(request.getParameter("owner")).thenReturn("waves");
    servlet.doPost(request, response);
    verify(response, times(2)).sendError(403);
  }

  @Test
  void spaceAdminsEndpointsRejectGeneralHomeAndSaveForSpaceWithCsrf() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    for (String action : java.util.List.of("spaceAdminsEditor", "loadSpaceAdmins", "saveSpaceAdmins")) {
      when(request.getParameter("action")).thenReturn(action);
      if (action.startsWith("save")) { servlet.doPost(request, response); }
      else { servlet.doGet(request, response); }
    }
    verify(response, times(3)).sendError(400);
    assertTrue(HomepageContentServlet.spaceAction("spaceAdminsEditor"));
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(request.getParameter("title")).thenReturn("Explorer");
    when(request.getParameter("zone")).thenReturn("main");
    when(request.getParameter("order")).thenReturn("5");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("revision")).thenReturn("");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    servlet.doPost(request, response);
    var saved = store.readWidget(new HomepagePage("spaces", "WA1"), "welcome", "fr");
    assertEquals("spaceAdmins", saved.type());
    assertTrue(output.toString().contains("\"title\":\"Explorer\""));
  }

  @Test
  void navigationEndpointsRejectGeneralHomeAndSaveForSpaceWithCsrf() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    for (String action : java.util.List.of("navigationEditor", "loadNavigation", "saveNavigation")) {
      when(request.getParameter("action")).thenReturn(action);
      if (action.startsWith("save")) { servlet.doPost(request, response); }
      else { servlet.doGet(request, response); }
    }
    verify(response, times(3)).sendError(400);
    assertTrue(HomepageContentServlet.spaceAction("navigationEditor"));
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(request.getParameter("title")).thenReturn("Explorer");
    when(request.getParameter("zone")).thenReturn("main");
    when(request.getParameter("order")).thenReturn("5");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("apps")).thenReturn("true");
    when(request.getParameter("subspaces")).thenReturn("false");
    when(request.getParameter("appsHeading")).thenReturn("false");
    when(request.getParameter("revision")).thenReturn("");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    servlet.doPost(request, response);
    var saved = store.readWidget(new HomepagePage("spaces", "WA1"), "welcome", "fr");
    assertEquals("navigation", saved.type());
    assertTrue(saved.navigationConfiguration().apps());
    assertFalse(saved.navigationConfiguration().subspaces());
    assertFalse(saved.navigationConfiguration().appsHeading());
    assertTrue(saved.navigationConfiguration().subspacesHeading());
    assertTrue(output.toString().contains("\"title\":\"Explorer\""));
  }

  @Test
  void spacePublicationsIgnoreSubmittedForeignSource() throws Exception {
    prepareNewsSave();
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(request.getParameter("action")).thenReturn("savePublications");
    when(request.getParameter("spaceId")).thenReturn("WA999");
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    assertEquals("WA1", store.readWidget(new HomepagePage("spaces", "WA1"),
        "news-test", "fr").publicationsConfiguration().spaceId());
    assertTrue(store.widgets(new HomepagePage("spaces", "WA999"), "fr").isEmpty());
  }

  @Test
  void spaceManagementRequiresRightsOnThatSpaceAndKeepsCsrfProtection() throws Exception {
    var organization = mock(OrganizationController.class);
    when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[]{"1"});
    when(organization.isSpaceAvailable("WA1", "42")).thenReturn(true);
    try (var mocked = mockStatic(OrganizationController.class)) {
      mocked.when(OrganizationController::get).thenReturn(organization);
      assertTrue(servlet.isAllowed(controller, new HomepagePage("spaces", "WA1"), true, ""));
      assertFalse(servlet.isAllowed(controller, new HomepagePage("spaces", "WA2"), true, ""));
      assertTrue(servlet.isAllowed(controller, new HomepagePage("spaces", "WA1"), false, ""));
      when(request.getParameter("kind")).thenReturn("spaces");
      when(request.getParameter("owner")).thenReturn("WA1");
      when(request.getParameter("action")).thenReturn("save");
      servlet.doPost(request, response);
      verify(response).sendError(403);
      var page = new HomepagePage("spaces", "WA1");
      assertTrue(store.widgets(page, "fr").isEmpty());

      when(request.getContextPath()).thenReturn("");
      when(request.getParameter("previewWidget")).thenReturn("true");
      when(request.getParameter("csrf")).thenReturn("test-token");
      when(request.getParameter("title")).thenReturn("Accueil de l’espace");
      when(request.getParameter("html")).thenReturn("<p>Bienvenue</p>");
      when(request.getParameter("revision")).thenReturn("");
      var preview = postWidgetPreview(page, "/look/jsp/spaceHomePage.jsp?SpaceId=WA1&");
      assertEquals("<p>Bienvenue</p>", preview.store().read(page, "welcome", "fr").html());
      assertTrue(store.widgets(page, "fr").isEmpty());
    }
  }

  @Test
  void spaceEventsOnlyUseAccessibleCalendarsOfTheCurrentSpace() {
    var organization = mock(OrganizationController.class);
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
    when(helper.getUserId()).thenReturn("42");
    when(organization.getAvailCompoIdsAtRoot("WA1", "42"))
        .thenReturn(new String[]{"almanach1", "quickinfo1"});
    var calendar = mock(org.silverpeas.core.admin.component.model.ComponentInstLight.class);
    var news = mock(org.silverpeas.core.admin.component.model.ComponentInstLight.class);
    when(calendar.getName()).thenReturn("almanach");
    when(news.getName()).thenReturn("quickinfo");
    when(organization.getComponentInstLight("almanach1")).thenReturn(calendar);
    when(organization.getComponentInstLight("quickinfo1")).thenReturn(news);
    try (var mocked = mockStatic(OrganizationController.class)) {
      mocked.when(OrganizationController::get).thenReturn(organization);
      HomepageWidgets.events(new HomepagePage("spaces", "WA1"),
          new HomepageContentStore.EventsConfiguration("*", 4, true, true, false, true), helper);
      verify(helper).getConfiguredNextEvents(
          new HomepageContentStore.EventsConfiguration("almanach1", 4, true, false, false, true));
    }
  }

  @Test
  void spacesExposeOnlySupportedWidgetTypes() throws Exception {
    assertTrue(HomepageContentServlet.spaceAction("usersEditor"));
    assertTrue(HomepageContentServlet.spaceAction("loadUsers"));
    assertTrue(HomepageContentServlet.spaceAction("saveUsers"));
    assertTrue(HomepageContentServlet.spaceAction("shortcutsEditor"));
    assertFalse(HomepageContentServlet.spaceAction("rssEditor"));
    assertTrue(HomepageContentServlet.spaceAction("sources"));
    assertTrue(HomepageContentServlet.spaceAction("mediasEditor"));
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(request.getParameter("action")).thenReturn("weatherEditor");
    servlet.doGet(request, response);
    verify(response).sendError(400);
  }

  @Test
  void sourceSuggestionsRequireManagementPermissionAndUseAccessibleApplications() throws Exception {
    when(request.getParameter("action")).thenReturn("sources");
    when(request.getParameter("sourceType")).thenReturn("quickinfo");
    servlet.doGet(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    var organization = mock(OrganizationController.class);
    var app = mock(org.silverpeas.core.admin.component.model.ComponentInstLight.class);
    var space = mock(org.silverpeas.core.admin.space.SpaceInstLight.class);
    when(app.getLabel()).thenReturn("Actualités internes");
    when(app.getSpaceId()).thenReturn("WA12");
    when(space.getName()).thenReturn("Communication");
    when(organization.getComponentIdsForUser("42", "quickinfo")).thenReturn(new String[]{"quickinfo12"});
    when(organization.getComponentInstLight("quickinfo12")).thenReturn(app);
    when(organization.getSpaceInstLightById("WA12")).thenReturn(space);
    try (var mocked = mockStatic(OrganizationController.class)) {
      mocked.when(OrganizationController::get).thenReturn(organization);
      servlet.doGet(request, response);
      assertTrue(output.toString().contains("quickinfo12"));
      assertTrue(output.toString().contains("Actualités internes"));
      assertTrue(output.toString().contains("Communication"));
      when(request.getParameter("sourceType")).thenReturn("spaces");
      when(organization.getAllSpaceIds("42")).thenReturn(new String[]{"WA12"});
      output.getBuffer().setLength(0);
      servlet.doGet(request, response);
      assertTrue(output.toString().contains("WA12"));
      assertFalse(output.toString().contains("quickinfo12"));
    }
  }

  @Test
  void mediasSaveRequiresCsrfAccessibleSourceAndFreshRevisionOnBothHomepages() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("saveMedias");
    when(request.getParameter("widget")).thenReturn("medias-test");
    when(request.getParameter("title")).thenReturn("Galeries");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("3");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("size")).thenReturn("6");
    when(request.getParameter("sourceType")).thenReturn("gallery");
    when(request.getParameter("source")).thenReturn("gallery12");
    when(request.getParameter("revision")).thenReturn("");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    assertTrue(store.widgets(new HomepagePage("skins", "waves"), "fr").isEmpty());
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    var organization = mock(OrganizationController.class);
    when(organization.getComponentIdsForUser("42", "gallery")).thenReturn(new String[]{"gallery12"});
    when(organization.getAllSpaceIds("42")).thenReturn(new String[]{"WA2"});
    try (var provider = mockStatic(OrganizationController.class)) {
      provider.when(OrganizationController::get).thenReturn(organization);
      servlet.doPost(request, response);
      assertEquals("gallery12", store.readWidget(new HomepagePage("skins", "waves"), "medias-test", "fr").mediaConfiguration().source());
      servlet.doPost(request, response);
      verify(response).sendError(409);
      when(request.getParameter("kind")).thenReturn("spaces");
      when(request.getParameter("owner")).thenReturn("WA1");
      when(request.getParameter("sourceType")).thenReturn("spaces");
      when(request.getParameter("source")).thenReturn("WA2");
      servlet.doPost(request, response);
      assertEquals("WA2", store.readWidget(new HomepagePage("spaces", "WA1"), "medias-test", "fr").mediaConfiguration().source());
      when(request.getParameter("source")).thenReturn("WA99");
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response).sendError(403);
    }
  }

  private void prepareNewsSave() {
    when(request.getParameter("widget")).thenReturn("news-test");
    when(request.getParameter("title")).thenReturn("Actualités");
    when(request.getParameter("zone")).thenReturn("main");
    when(request.getParameter("order")).thenReturn("10");
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("saveNews");
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getParameter("index")).thenReturn("1");
    when(request.getParameter("source")).thenReturn("quickinfo12");
    when(request.getParameter("size")).thenReturn("5");
    when(request.getParameter("rendering")).thenReturn("LIST");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("importantOnly")).thenReturn("true");
    when(request.getParameter("revision")).thenReturn("");
  }

  @Test
  void deleteWidgetRequiresAdminCsrfAndCurrentRevision() throws Exception {
    store.save(new HomepagePage("skins", "waves"), "welcome", "fr", "Title", "Body", "");
    when(request.getParameter("action")).thenReturn("deleteWidget");
    when(request.getParameter("revision")).thenReturn("");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    reset(response);
    when(user.isAccessAdmin()).thenReturn(true);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    reset(response);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    servlet.doPost(request, response);
    verify(response).sendError(409);
    reset(response);
    when(response.getWriter()).thenReturn(new PrintWriter(output));
    when(request.getParameter("revision")).thenReturn(
        store.read(new HomepagePage("skins", "waves"), "welcome", "fr").revision());
    servlet.doPost(request, response);
    assertTrue(store.deletedWidgets(new HomepagePage("skins", "waves")).contains("welcome"));
    verify(response, never()).sendError(anyInt());
  }

  @Test
  void ephemerisEnforcesRightsCsrfAndRevisionAndReturnsSavedPlacement() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("saveEphemeris");
    when(request.getParameter("widget")).thenReturn("ephemeris-test");
    when(request.getParameter("title")).thenReturn("Aujourd’hui");
    when(request.getParameter("zone")).thenReturn("main");
    when(request.getParameter("order")).thenReturn("8");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var saved = store.readWidget(new HomepagePage("skins", "waves"), "ephemeris-test", "fr");
    assertEquals("ephemeris", saved.type());
    assertEquals("main", saved.getZone());
    assertTrue(output.toString().contains("\"order\":8"));
    servlet.doPost(request, response);
    verify(response).sendError(409);
  }

  @Test
  void publicationsEnforceRightsCsrfPersistSettingsAndRejectStaleRevision() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("savePublications");
    when(request.getParameter("widget")).thenReturn("publications-test");
    when(request.getParameter("title")).thenReturn("Documents");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("4");
    when(request.getParameter("spaceId")).thenReturn("WA12");
    when(request.getParameter("showMore")).thenReturn("false");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var saved = store.readWidget(new HomepagePage("skins", "waves"), "publications-test", "fr");
    assertEquals("right", saved.getZone());
    assertFalse(saved.publicationsConfiguration().showMore());
    assertTrue(output.toString().contains("\"spaceId\":\"WA12\""));
    servlet.doPost(request, response);
    verify(response).sendError(409);
  }

  @Test
  void dynamicNewsUsesTheSharedPlacementAndRevision() throws Exception {
    prepareNewsSave();
    var page = new HomepagePage("skins", "waves");
    store.applyLayout(page, HomepageLayout.Preset.EQUAL, null, null, store.layoutRevision(page));
    when(request.getParameter("widget")).thenReturn("news-fourth");
    when(request.getParameter("title")).thenReturn("Vie des équipes");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("7");
    when(request.getParameter("showMoreNews")).thenReturn("false");
    when(request.getParameter("showAllNews")).thenReturn("true");
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var widget = store.readWidget(new HomepagePage("skins", "waves"), "news-fourth", "fr");
    assertFalse(widget.newsConfiguration().showMoreNews());
    assertTrue(widget.newsConfiguration().showAllNews());
    assertEquals("news", widget.type());
    assertEquals("Vie des équipes", widget.getTitle());
    assertEquals("right", widget.getZone());
    assertEquals(7, widget.getOrder());
    assertTrue(widget.isEnabled());
    assertEquals("quickinfo12", widget.newsConfiguration().source());
    assertTrue(output.toString().contains("\"zone\":\"right\""));
    servlet.doPost(request, response);
    verify(response).sendError(409);
  }

  @Test
  void newsSaveEnforcesAdministratorCsrfAndRevision() throws Exception {
    prepareNewsSave();
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    assertTrue(store.widgets(new HomepagePage("skins", "waves"), "fr").isEmpty());
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    assertEquals("quickinfo12", store.readWidget(new HomepagePage("skins", "waves"), "news-test", "fr").newsConfiguration().source());
    assertTrue(output.toString().contains("revision"));
    servlet.doPost(request, response);
    verify(response).sendError(409);
  }

  @Test
  void newsEditorRedirectKeepsBlockIndex() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("/silverpeas");
    when(request.getParameter("action")).thenReturn("newsEditor");
    when(request.getParameter("owner")).thenReturn(null);
    when(request.getParameter("index")).thenReturn("3");
    servlet.doGet(request, response);
    verify(response).sendRedirect(contains("&index=3"));
  }

  @Test
  void indexedNewsEndpointsAreNoLongerAvailable() throws Exception {
    prepareNewsSave();
    when(request.getParameter("widget")).thenReturn(null);
    for (String action : java.util.List.of("loadNews", "newsEditor", "saveNews")) {
      clearInvocations(response);
      when(request.getParameter("action")).thenReturn(action);
      if ("saveNews".equals(action)) {
        servlet.doPost(request, response);
      } else {
        servlet.doGet(request, response);
      }
      verify(response).sendError(400);
    }
    assertTrue(store.widgets(new HomepagePage("skins", "waves"), "fr").isEmpty());
  }

  @Test
  void invalidNewsSaveCannotChangeStorage() throws Exception {
    prepareNewsSave();
    when(request.getParameter("size")).thenReturn("0");
    servlet.doPost(request, response);
    verify(response).sendError(400);
    assertTrue(store.widgets(new HomepagePage("skins", "waves"), "fr").isEmpty());
  }

  @Test
  void editorRequiresAnAuthenticatedSession() throws Exception {
    when(request.getSession(false)).thenReturn(null);
    servlet.doGet(request, response);
    verify(response).sendError(401);
  }

  @Test
  void regularUserCannotLoadEditorContentOrWrite() throws Exception {
    when(request.getParameter("action")).thenReturn("load");
    servlet.doGet(request, response);
    verify(response).sendError(403);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
  }

  @Test
  void savesAudiencePriorityAndKeepsTheSelectedVariant() throws Exception {
    var page = new HomepagePage("skins", "waves", "8");
    store.saveGroupVariants(page, java.util.List.of("8", "2"));
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("/silverpeas");
    when(request.getParameter("action")).thenReturn("saveGroupVariants");
    when(request.getParameter("owner")).thenReturn(page.reference());
    when(request.getParameter("csrf")).thenReturn("test-token");
    when(request.getParameter("groups")).thenReturn("2,8");
    try (var provider = mockStatic(OrganizationController.class)) {
      servlet.doPost(request, response);
    }
    assertEquals(java.util.List.of("2", "8"), store.groupVariants(page));
    verify(response).sendRedirect("/silverpeas/AuroraHomepageContent?action=manage&kind=skins"
        + "&owner=waves%7E8&language=fr&groupsSaved=true");
  }

  @Test
  void rejectsNewAudienceGroupsFromAnInvisibleDomain() throws Exception {
    var page = new HomepagePage("spaces", "WA12");
    when(user.isDomainRestricted()).thenReturn(true);
    when(user.getDomainId()).thenReturn("1");
    when(request.getParameter("kind")).thenReturn(page.kind());
    when(request.getParameter("owner")).thenReturn(page.owner());
    when(request.getParameter("action")).thenReturn("saveGroupVariants");
    when(request.getParameter("csrf")).thenReturn("test-token");
    when(request.getParameter("groups")).thenReturn("8");
    var organization = mock(OrganizationController.class);
    when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[]{"WA12"});
    var group = mock(Group.class);
    when(group.getDomainId()).thenReturn("2");
    when(organization.getGroup("8")).thenReturn(group);
    try (var provider = mockStatic(OrganizationController.class)) {
      provider.when(OrganizationController::get).thenReturn(organization);
      servlet.doPost(request, response);
    }
    assertTrue(store.groupVariants(page).isEmpty());
    verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
  }

  @Test
  void skinReadAccessIsLimitedToTheCurrentSkin() {
    assertTrue(servlet.isAllowed(controller, new HomepagePage("skins", "waves"), false, "waves"));
    assertFalse(servlet.isAllowed(controller, new HomepagePage("skins", "other"), false, "waves"));
    assertFalse(servlet.isAllowed(controller, new HomepagePage("skins", "waves"), true, "waves"));
  }

  @Test
  void spaceImagesUseSpaceReadRightsAndEditingUsesManageableSpaces() {
    var organization = mock(OrganizationController.class);
    try (var mocked = mockStatic(OrganizationController.class)) {
      mocked.when(OrganizationController::get).thenReturn(organization);
      when(organization.isSpaceAvailable("WA123", "42")).thenReturn(true);
      when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[]{"WA456"});
      assertTrue(servlet.isAllowed(controller, new HomepagePage("spaces", "WA123"), false, "waves"));
      assertFalse(servlet.isAllowed(controller, new HomepagePage("spaces", "WA123"), true, "waves"));
      assertFalse(servlet.isAllowed(controller, new HomepagePage("spaces", "WA456"), false, "waves"));
      assertTrue(servlet.isAllowed(controller, new HomepagePage("spaces", "WA456"), true, "waves"));
    }
  }

  @Test
  void administratorMustProvideCsrfTokenBeforeWriting() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("save");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    assertEquals("", store.read(new HomepagePage("skins", "waves"), "welcome", "fr").html());
  }

  @Test
  void saveSanitizesContentAndRejectsStaleRevision() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getParameter("action")).thenReturn("save");
    when(request.getParameter("revision")).thenReturn("");
    when(request.getParameter("title")).thenReturn("Bienvenue");
    when(request.getParameter("html")).thenReturn("<p>Bonjour</p><iframe src=\"https://example.org/embed\"></iframe><img src=\"/silverpeas/AuroraHomepageContent?action=asset&amp;name=image.png\"><script>alert(1)</script>");
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var content = store.read(new HomepagePage("skins", "waves"), "welcome", "fr");
    assertTrue(content.html().contains("Bonjour"));
    assertTrue(content.html().contains("<iframe"));
    assertTrue(content.html().contains("https://example.org/embed"));
    assertFalse(content.html().contains("<script"));
    assertTrue(content.html().contains("/silverpeas/AuroraHomepageContent"));
    servlet.doPost(request, response);
    verify(response).sendError(409);
  }

  @Test
  void previewIsSandboxed() throws Exception {
    when(request.getParameter("action")).thenReturn("view");
    servlet.doGet(request, response);
    verify(response).setHeader(eq("Content-Security-Policy"), eq("sandbox allow-same-origin; default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; frame-ancestors 'self'"));
    verify(response).setHeader("X-Content-Type-Options", "nosniff");
  }

  @Test
  void guessedImageUrlDoesNotBypassPagePermissions() throws Exception {
    when(request.getParameter("action")).thenReturn("asset");
    when(request.getParameter("owner")).thenReturn("other");
    servlet.doGet(request, response);
    verify(response).sendError(403);
  }
  @Test
  void uploadedRasterImageIsReencodedAndStoredUnderItsWidget() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getContextPath()).thenReturn("/silverpeas");
    when(request.getParameter("action")).thenReturn("upload");
    var bytes = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
    Part part = mock(Part.class);
    when(part.getSize()).thenReturn((long) bytes.size());
    when(part.getInputStream()).thenReturn(new ByteArrayInputStream(bytes.toByteArray()));
    when(request.getPart("image")).thenReturn(part);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    verify(part).delete();
    assertTrue(output.toString().contains("action=asset"));
    try (var images = Files.list(root.resolve("skins/waves/widgets/welcome/assets"))) {
      Path file = images.findFirst().orElseThrow();
      assertEquals(2, ImageIO.read(file.toFile()).getWidth());
      assertTrue(file.getFileName().toString().endsWith(".png"));
    }
  }

  @Test
  void svgUploadIsRejected() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getParameter("action")).thenReturn("upload");
    Part part = mock(Part.class);
    byte[] bytes = "<svg xmlns='http://www.w3.org/2000/svg'><script/></svg>".getBytes();
    when(part.getSize()).thenReturn((long) bytes.length);
    when(part.getInputStream()).thenReturn(new ByteArrayInputStream(bytes));
    when(request.getPart("image")).thenReturn(part);
    servlet.doPost(request, response);
    verify(response).sendError(400);
    verify(part).delete();
    assertFalse(Files.exists(root.resolve("skins/waves/widgets/welcome/assets")));
  }

  @Test
  void defaultAliasResolvesToTheActualAuroraBundle() {
    var factory = mock(GraphicElementFactory.class);
    var settings = mock(SettingBundle.class);
    when(factory.getFavoriteLookSettings()).thenReturn(settings);
    when(settings.getBaseBundleName()).thenReturn("org.silverpeas.util.viewGenerator.settings.Aurora");
    assertEquals("Aurora", HomepageContentServlet.skinId(factory));
  }

  @Test
  void editorRedirectsToTheEffectiveSkinInsteadOfTrustingTheUrl() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("/silverpeas");
    when(request.getParameter("action")).thenReturn("editor");
    when(request.getParameter("owner")).thenReturn("wrong-skin");
    servlet.doGet(request, response);
    verify(response).sendRedirect("/silverpeas/AuroraHomepageContent?action=editor&kind=skins&owner=waves&widget=welcome&language=fr");
  }

  @Test
  void managementRedirectsToEffectiveSkin() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getContextPath()).thenReturn("/silverpeas");
    when(request.getParameter("action")).thenReturn("manage");
    when(request.getParameter("owner")).thenReturn(null);
    servlet.doGet(request, response);
    verify(response).sendRedirect("/silverpeas/AuroraHomepageContent?action=manage&kind=skins&owner=waves&widget=welcome&language=fr");
  }

  @Test
  void managementListsWidgetsAndUsesFavoriteLanguageWhenMissing() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("manage");
    when(request.getParameter("language")).thenReturn(null);
    when(controller.getFavoriteLanguage()).thenReturn("fr");
    var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/manage.jsp")).thenReturn(dispatcher);
    var organization = mock(OrganizationController.class);
    var agents = mock(Group.class);
    var schools = mock(Group.class);
    when(agents.getId()).thenReturn("1");
    when(agents.getName()).thenReturn("Agents");
    when(schools.getId()).thenReturn("2");
    when(schools.getName()).thenReturn("Écoles");
    var groups = new SilverpeasArrayList<Group>();
    groups.add(schools);
    groups.add(agents);
    when(organization.<Group>searchGroups(any(), eq(false))).thenReturn(groups);
    try (var provider = mockStatic(OrganizationController.class)) {
      provider.when(OrganizationController::get).thenReturn(organization);
      servlet.doGet(request, response);
      verify(request).setAttribute(eq("homepageWidgets"), argThat(value ->
          value instanceof java.util.List<?> widgets && widgets.isEmpty()));
      verify(request).setAttribute(eq("newShortcutsWidgetId"), argThat(v -> v.toString().startsWith("shortcuts-")));
      verify(request).setAttribute(eq("newNewsWidgetId"), argThat(v -> v.toString().startsWith("news-")));
      verify(request).setAttribute(eq("newWidgetId"), argThat(v -> v.toString().startsWith("html-")));
      verify(request).setAttribute("homepageLanguage", "fr");
      verify(request).setAttribute("homepageActiveLayoutPreset", "SINGLE");
      verify(dispatcher).forward(request, response);

      var page = new HomepagePage("skins", "waves");
      store.applyLayout(page, HomepageLayout.Preset.WIDE_LEFT, null, null, store.layoutRevision(page));
      servlet.doGet(request, response);
      verify(request).setAttribute("homepageActiveLayoutPreset", "WIDE_LEFT");
      verify(request, times(2)).setAttribute("homepageAvailableGroups", java.util.List.of(agents, schools));
    }
  }

  @Test
  void saveIncludesPlacement() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    when(request.getParameter("action")).thenReturn("save");
    when(request.getParameter("revision")).thenReturn("");
    when(request.getParameter("title")).thenReturn("Zone");
    when(request.getParameter("html")).thenReturn("<p>Contenu</p>");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("24");
    when(request.getParameter("enabled")).thenReturn("false");
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    assertEquals(new HomepageContentStore.Layout("right", 24, false),
        store.read(new HomepagePage("skins", "waves"), "welcome", "fr").layout());
  }

  @Test
  void regularUserCannotManageEvenWhenOwnerIsOmitted() throws Exception {
    when(request.getParameter("action")).thenReturn("manage");
    when(request.getParameter("owner")).thenReturn(null);
    servlet.doGet(request, response);
    verify(response).sendError(403);
  }

  @Test
  void eventsAndRssRequireAdminCsrfAndFreshRevision() throws Exception {
    for (String type : java.util.List.of("Events", "Rss")) {
      prepareNewsSave();
      when(request.getParameter("action")).thenReturn("save" + type);
      when(request.getParameter("widget")).thenReturn(type.toLowerCase() + "-test");
      when(request.getParameter("title")).thenReturn("Titre");
      when(request.getParameter("zone")).thenReturn("main");
      when(request.getParameter("order")).thenReturn("2");
      when(request.getParameter("source")).thenReturn(type.equals("Events") ? "almanach12" : "rssAgregator12");
      when(request.getParameter("maxDays")).thenReturn("4");
      when(request.getParameter("rendering")).thenReturn("tabs");
      when(request.getParameter("includeToday")).thenReturn("false");
      when(request.getParameter("personal")).thenReturn("true");
      when(request.getParameter("showMore")).thenReturn("false");
      when(user.isAccessAdmin()).thenReturn(false);
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response).sendError(403);
      when(user.isAccessAdmin()).thenReturn(true);
      when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response).sendError(403);
      when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response, never()).sendError(anyInt());
      var saved = store.readWidget(new HomepagePage("skins", "waves"), type.toLowerCase() + "-test", "fr");
      assertEquals(type.toLowerCase(), saved.type());
      if (type.equals("Events")) {
        assertTrue(saved.eventsConfiguration().personal());
        assertFalse(saved.eventsConfiguration().includeToday());
        assertFalse(saved.eventsConfiguration().showMore());
      } else {
        assertEquals("tabs", saved.rssConfiguration().rendering());
      }
      servlet.doPost(request, response);
      verify(response).sendError(409);
    }
  }

  @Test
  void feedRenderingAllowsReadersOnActiveSkinAndSkipsHiddenAndMissingWidgets() throws Exception {
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
    var page = new HomepagePage("skins", "waves");
    var events = new HomepageContentStore.EventsConfiguration("*", 2, true, false, false, true);
    store.saveFeedWidget(page, "events-hidden", "fr", "", new HomepageContentStore.Layout("main", 2, false), "events", events, null, "");
    when(request.getParameter("action")).thenReturn("renderFeed");
    for (String id : java.util.List.of("events-hidden", "missing")) {
      when(request.getParameter("widget")).thenReturn(id);
      servlet.doGet(request, response);
      verify(helper, never()).getConfiguredNextEvents(any());
      verify(helper, never()).getConfiguredRSSFeeds(any());
    }
    verify(response, times(2)).setStatus(204);
    var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/feedWidget.jsp")).thenReturn(dispatcher);
    var visibleEvents = mock(org.silverpeas.looks.aurora.NextEvents.class);
    when(visibleEvents.getNextEventsDates()).thenReturn(java.util.List.of(mock(org.silverpeas.looks.aurora.NextEventsDate.class)));
    when(helper.getConfiguredNextEvents(any())).thenReturn(visibleEvents);
    var visibleRss = new org.silverpeas.looks.aurora.RSSFeeds(java.util.List.of(),
        java.util.List.of(mock(org.silverpeas.components.rssaggregator.model.RSSItem.class)));
    when(helper.getConfiguredRSSFeeds(any())).thenReturn(visibleRss);
    store.saveFeedWidget(page, "events-legacy", "fr", "Agenda",
        new HomepageContentStore.Layout("main", 1, true), "events", events, null, "");
    store.saveFeedWidget(page, "rss-legacy", "fr", "Veille",
        new HomepageContentStore.Layout("main", 2, true), "rss", null,
        new HomepageContentStore.RssConfiguration("rssAgregator12", "tabs"), "");
    when(request.getParameter("widget")).thenReturn("events-legacy");
    servlet.doGet(request, response);
    verify(helper).getConfiguredNextEvents(events);
    verify(dispatcher).forward(request, response);
    when(request.getParameter("widget")).thenReturn("rss-legacy");
    servlet.doGet(request, response);
    verify(helper).getConfiguredRSSFeeds(new HomepageContentStore.RssConfiguration("rssAgregator12", "tabs"));
    when(helper.getConfiguredRSSFeeds(any())).thenReturn(null);
    clearInvocations(response, dispatcher);
    servlet.doGet(request, response);
    verify(response).setStatus(204);
    verifyNoInteractions(dispatcher);
    when(request.getParameter("owner")).thenReturn("Aurora");
    servlet.doGet(request, response);
    verify(response).sendError(403);
  }

  @Test
  void selectedUsersSaveRequiresCsrfAndFreshRevision() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(request.getParameter("action")).thenReturn("saveSelectedUsers");
    when(request.getParameter("widget")).thenReturn("selected-test");
    when(request.getParameter("title")).thenReturn("Équipe");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("3");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("size")).thenReturn("100");
    when(request.getParameter("avatar")).thenReturn("true");
    when(request.getParameter("fields")).thenReturn("phone");
    when(request.getParameter("group")).thenReturn("");
    when(request.getParameter("userIds")).thenReturn("2 1");
    when(request.getParameter("revision")).thenReturn("");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    assertTrue(store.widgets(new HomepagePage("spaces", "WA1"), "fr").isEmpty());
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
    when(helper.getConfiguredSelectedUsers(eq("WA1"), any())).thenReturn(
        new org.silverpeas.looks.aurora.NewUsersList(java.util.List.of()));
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var saved = store.readWidget(new HomepagePage("spaces", "WA1"), "selected-test", "fr");
    assertEquals("selectedUsers", saved.type());
    assertEquals("2 1", saved.usersConfiguration().userIds());
    assertEquals("Équipe", saved.getTitle());
    servlet.doPost(request, response);
    verify(response).sendError(409);

    clearInvocations(response);
    when(request.getParameter("revision")).thenReturn(saved.getRevision());
    when(request.getParameter("group")).thenReturn("42");
    when(request.getParameter("presentation")).thenReturn("cards");
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var group = store.readWidget(new HomepagePage("spaces", "WA1"), "selected-test", "fr")
        .usersConfiguration();
    assertEquals("42", group.group());
    assertEquals("", group.userIds());
    assertEquals("cards", group.presentation());
  }

  @Test
  void generalSelectedUsersSaveRequiresCsrfAndFreshRevision() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("kind")).thenReturn("skins");
    when(request.getParameter("owner")).thenReturn("waves");
    when(request.getParameter("action")).thenReturn("saveSelectedUsers");
    when(request.getParameter("widget")).thenReturn("selected-test");
    when(request.getParameter("title")).thenReturn("Équipe");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("3");
    when(request.getParameter("enabled")).thenReturn("true");
    when(request.getParameter("group")).thenReturn("");
    when(request.getParameter("size")).thenReturn("100");
    when(request.getParameter("avatar")).thenReturn("true");
    when(request.getParameter("fields")).thenReturn("phone");
    when(request.getParameter("userIds")).thenReturn("2 1");
    when(request.getParameter("revision")).thenReturn("");
    servlet.doPost(request, response);
    verify(response).sendError(403);
    assertTrue(store.widgets(new HomepagePage("skins", "waves"), "fr").isEmpty());
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
    when(helper.getConfiguredSelectedUsers(eq(""), any())).thenReturn(
        new org.silverpeas.looks.aurora.NewUsersList(java.util.List.of()));
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var saved = store.readWidget(new HomepagePage("skins", "waves"), "selected-test", "fr");
    assertEquals("selectedUsers", saved.type());
    assertEquals("2 1", saved.usersConfiguration().userIds());
    assertEquals("Équipe", saved.getTitle());
    servlet.doPost(request, response);
    verify(response).sendError(409);
  }

  @Test
  void selectedUsersPanelFiltersRequestedIdsForTheSpace() throws Exception {
    when(request.getParameter("action")).thenReturn("selectableUsers");
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(request.getParameter("ids")).thenReturn("12 99");
    when(user.isAccessAdmin()).thenReturn(true);
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
        session.getAttribute("Silverpeas_LookHelper");
    var alice = new UserDetail();
    alice.setId("12");
    alice.setFirstName("Alice");
    alice.setLastName("Martin");
    var configuration = new HomepageContentStore.UsersConfiguration("", 100, false, "", "12 99");
    when(helper.getConfiguredSelectedUsers("WA1", configuration)).thenReturn(
        new org.silverpeas.looks.aurora.NewUsersList(java.util.List.of(alice)));

    servlet.doGet(request, response);

    verify(response, never()).sendError(anyInt());
    verify(helper).getConfiguredSelectedUsers("WA1", configuration);
    assertTrue(output.toString().contains("Alice"));
    assertTrue(output.toString().contains("12"));
    assertFalse(output.toString().contains("99"));
  }

  @Test
  void selectedUsersAutocompleteRequiresManagement() throws Exception {
    when(request.getParameter("action")).thenReturn("selectableUsers");
    when(request.getParameter("kind")).thenReturn("spaces");
    when(request.getParameter("owner")).thenReturn("WA1");
    when(user.isAccessAdmin()).thenReturn(false);
    var organization = mock(OrganizationController.class);
    when(organization.getUserManageableSpaceIds("42")).thenReturn(new String[0]);
    try (var organizations = mockStatic(OrganizationController.class)) {
      organizations.when(OrganizationController::get).thenReturn(organization);
      servlet.doGet(request, response);
    }
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("q")).thenReturn("al");
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
    var alice = new UserDetail();
    alice.setId("12");
    alice.setFirstName("Alice");
    alice.setLastName("Martin");
    when(helper.getSelectableUsers("WA1")).thenReturn(java.util.List.of(alice));
    clearInvocations(response);
    servlet.doGet(request, response);
    verify(response, never()).sendError(anyInt());
    assertTrue(output.toString().contains("Alice"));
    assertTrue(output.toString().contains("12"));
    when(request.getParameter("kind")).thenReturn("skins");
    when(request.getParameter("owner")).thenReturn("waves");
    when(helper.getSelectableUsers("")).thenReturn(java.util.List.of(alice));
    clearInvocations(response);
    servlet.doGet(request, response);
    verify(response, never()).sendError(anyInt());
    verify(helper).getSelectableUsers("");
  }

  @Test
  void generalHomepageUsersWidgetCanBeEditedAndSaved() throws Exception {
    prepareNewsSave();
    when(request.getParameter("widget")).thenReturn("users-test");
    when(request.getParameter("title")).thenReturn("Bienvenue à");
    when(request.getParameter("group")).thenReturn("");
    when(request.getParameter("fields")).thenReturn("");
    var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/usersEditor.jsp")).thenReturn(dispatcher);
    when(request.getParameter("action")).thenReturn("usersEditor");
    servlet.doGet(request, response);
    verify(dispatcher).forward(request, response);
    when(request.getParameter("action")).thenReturn("loadUsers");
    servlet.doGet(request, response);
    when(request.getParameter("action")).thenReturn("saveUsers");
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var widget = store.readWidget(new HomepagePage("skins", "waves"), "users-test", "fr");
    assertEquals("users", widget.type());
    assertEquals("Bienvenue à", widget.getTitle());
  }

  @Test
  void communitySettingsRequireAdminCsrfAndFreshRevision() throws Exception {
    for (String type : java.util.List.of("Faq")) {
      prepareNewsSave();
      when(request.getParameter("action")).thenReturn("save" + type);
      when(request.getParameter("widget")).thenReturn(type.toLowerCase() + "-test");
      when(request.getParameter("title")).thenReturn("Titre");
      when(request.getParameter("zone")).thenReturn("right");
      when(request.getParameter("order")).thenReturn("22");
      when(request.getParameter("source")).thenReturn("questionReply12");
      when(request.getParameter("size")).thenReturn("3");
      when(request.getParameter("selection")).thenReturn("first");
      when(request.getParameter("group")).thenReturn("42");
      when(request.getParameter("avatar")).thenReturn("false");
      when(request.getParameter("fields")).thenReturn("phone title");
      when(user.isAccessAdmin()).thenReturn(false);
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response).sendError(403);
      when(user.isAccessAdmin()).thenReturn(true);
      when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response).sendError(403);
      when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
      clearInvocations(response);
      servlet.doPost(request, response);
      verify(response, never()).sendError(anyInt());
      var saved = store.readWidget(new HomepagePage("skins", "waves"), type.toLowerCase() + "-test", "fr");
      assertEquals(type.toLowerCase(), saved.type());
      if (type.equals("Faq")) {
        assertEquals(new HomepageContentStore.FaqConfiguration("questionReply12", 3, "first"), saved.faqConfiguration());
      } else {
        assertEquals(new HomepageContentStore.UsersConfiguration("42", 3, false, "phone title"), saved.usersConfiguration());
      }
      servlet.doPost(request, response);
      verify(response).sendError(409);
      when(request.getParameter("action")).thenReturn("load" + type);
      clearInvocations(response);
      servlet.doGet(request, response);
      verify(response, never()).sendError(anyInt());
      when(user.isAccessAdmin()).thenReturn(false);
      when(request.getParameter("owner")).thenReturn("prima");
      servlet.doGet(request, response);
      verify(response).sendError(403);
      when(request.getParameter("owner")).thenReturn("waves");
    }
  }

  @Test
  void subscriptionsSaveRequiresAdminCsrfAndFreshRevisionAndLoadsTheSavedSettings() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("saveSubscriptions");
    when(request.getParameter("widget")).thenReturn("subscriptions-test");
    when(request.getParameter("title")).thenReturn("Mes abonnements");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("8");
    when(request.getParameter("size")).thenReturn("6");
    when(request.getParameter("showMore")).thenReturn("false");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var saved = store.readWidget(new HomepagePage("skins", "waves"), "subscriptions-test", "fr");
    assertEquals(new HomepageContentStore.SubscriptionsConfiguration(6, false), saved.subscriptionsConfiguration());
    servlet.doPost(request, response);
    verify(response).sendError(409);
    when(request.getParameter("action")).thenReturn("loadSubscriptions");
    clearInvocations(response);
    servlet.doGet(request, response);
    verify(response, never()).sendError(anyInt());
    assertTrue(output.toString().contains("\"size\":6"));
  }


  @Test
  void homeShortcutsSaveRequiresAdminCsrfAndFreshRevisionAndValidatesTheOrderedList() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("saveShortcuts");
    when(request.getParameter("widget")).thenReturn("shortcuts-test");
    when(request.getParameter("title")).thenReturn("Mes liens");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("8");
    when(request.getParameter("count")).thenReturn("1");
    when(request.getParameter("entry.0.label")).thenReturn("Documents & outils");
    when(request.getParameter("entry.0.url")).thenReturn("/silverpeas/Component/kmelia12");
    when(request.getParameter("entry.0.iconUrl")).thenReturn("/weblib/icon.png");
    when(request.getParameter("entry.0.target")).thenReturn("bottomFrame");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var page = new HomepagePage("skins", "waves");
    var saved = store.readWidget(page, "shortcuts-test", "fr");
    assertEquals("bottomFrame", saved.shortcutsConfiguration().entries().getFirst().target());
    assertEquals("right", saved.getZone());
    servlet.doPost(request, response);
    verify(response).sendError(409);
    when(request.getParameter("action")).thenReturn("loadShortcuts");
    clearInvocations(response);
    servlet.doGet(request, response);
    verify(response, never()).sendError(anyInt());
    assertTrue(output.toString().contains("\"entries\":[{\"label\":\"Documents & outils\""));
    when(request.getParameter("action")).thenReturn("saveShortcuts");
    when(request.getParameter("revision")).thenReturn(saved.content().revision());
    when(request.getParameter("entry.0.url")).thenReturn("javascript:alert(1)");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(400);
    assertEquals(saved.content().revision(), store.read(page, "shortcuts-test", "fr").revision());
    when(request.getParameter("count")).thenReturn("101");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(400);
  }
  @Test
  void searchSaveRequiresAdminCsrfAndFreshRevisionAndRejectsInvalidTemplates() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("saveSearch");
    when(request.getParameter("widget")).thenReturn("search-test");
    when(request.getParameter("title")).thenReturn("Recherche");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("30");
    when(request.getParameter("mode")).thenReturn("advanced");
    when(request.getParameter("template")).thenReturn("documents.xml");
    when(request.getParameter("labelsInside")).thenReturn("true");
    when(request.getParameter("period")).thenReturn("true");
    when(request.getParameter("space")).thenReturn("false");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var page = new HomepagePage("skins", "waves");
    var saved = store.readWidget(page, "search-test", "fr");
    assertEquals(new HomepageContentStore.SearchConfiguration("advanced", "documents.xml", true, true, false), saved.searchConfiguration());
    servlet.doPost(request, response);
    verify(response).sendError(409);
    when(request.getParameter("action")).thenReturn("loadSearch");
    servlet.doGet(request, response);
    assertTrue(output.toString().contains("\"mode\":\"advanced\""));
    when(request.getParameter("action")).thenReturn("saveSearch");
    when(request.getParameter("template")).thenReturn("../secret.xml");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(400);
    assertEquals(saved.content().revision(), store.read(page, "search-test", "fr").revision());
  }

  @Test
  void ordinaryReaderCanRenderOnlyVisibleSearchFromTheirActiveSkin() throws Exception {
    var page = new HomepagePage("skins", "waves");
    store.saveSearchWidget(page, "search-test", "fr", "Recherche",
        new HomepageContentStore.Layout("right", 30, true),
        new HomepageContentStore.SearchConfiguration("taxonomy", "", true, false, false), "");
    when(user.isAccessAdmin()).thenReturn(false);
    when(request.getParameter("action")).thenReturn("renderSearch");
    when(request.getParameter("widget")).thenReturn("search-test");
    var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/searchWidget.jsp")).thenReturn(dispatcher);
    servlet.doGet(request, response);
    verify(dispatcher).forward(request, response);
    verify(response, never()).sendError(anyInt());
    when(request.getParameter("owner")).thenReturn("other");
    servlet.doGet(request, response);
    verify(response).sendError(403);
    when(request.getParameter("owner")).thenReturn("waves");
    when(request.getParameter("widget")).thenReturn("search-missing");
    servlet.doGet(request, response);
    verify(response).setStatus(204);
  }

  @Test
  void weatherSaveRequiresAdminCsrfAndRevisionAndIgnoresSubmittedCities() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("saveWeather");
    when(request.getParameter("widget")).thenReturn("weather-test");
    when(request.getParameter("title")).thenReturn("Mes favoris");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("40");
    when(request.getParameter("cities")).thenReturn("2988507|Paris");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var page = new HomepagePage("skins", "waves");
    var saved = store.readWidget(page, "weather-test", "fr");
    assertEquals("weather", saved.type());
    servlet.doPost(request, response);
    verify(response).sendError(409);
    when(request.getParameter("action")).thenReturn("loadWeather");
    servlet.doGet(request, response);
    when(request.getParameter("action")).thenReturn("saveWeather");
    when(request.getParameter("zone")).thenReturn("invalid");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(400);
    assertEquals(saved.content().revision(), store.read(page, "weather-test", "fr").revision());
  }

  @Test
  void bookmarksSaveRequiresAdminCsrfAndRevisionAndReturnsEmptyStateOptions() throws Exception {
    prepareNewsSave();
    when(request.getParameter("action")).thenReturn("saveBookmarks");
    when(request.getParameter("widget")).thenReturn("bookmarks-test");
    when(request.getParameter("title")).thenReturn("Mes favoris");
    when(request.getParameter("zone")).thenReturn("right");
    when(request.getParameter("order")).thenReturn("40");
    when(request.getParameter("showWhenEmpty")).thenReturn("true");
    when(request.getParameter("emptyFragment")).thenReturn("/silverpeas/empty.html");
    when(user.isAccessAdmin()).thenReturn(false);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn(null);
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(403);
    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response, never()).sendError(anyInt());
    var page = new HomepagePage("skins", "waves");
    var saved = store.readWidget(page, "bookmarks-test", "fr");
    assertEquals(new HomepageContentStore.BookmarksConfiguration(true, "/silverpeas/empty.html"), saved.bookmarksConfiguration());
    servlet.doPost(request, response);
    verify(response).sendError(409);
    when(request.getParameter("action")).thenReturn("loadBookmarks");
    servlet.doGet(request, response);
    assertTrue(output.toString().contains("\"showWhenEmpty\":true"));
    assertTrue(output.toString().contains("\"emptyFragment\":\"/silverpeas/empty.html\""));
    when(request.getParameter("action")).thenReturn("saveBookmarks");
    when(request.getParameter("emptyFragment")).thenReturn("javascript:alert(1)");
    clearInvocations(response);
    servlet.doPost(request, response);
    verify(response).sendError(400);
    assertEquals(saved.content().revision(), store.read(page, "bookmarks-test", "fr").revision());
  }

  @Test
  void bookmarksRenderUsesTheReadersPersonalLinksAndRespectsVisibilityAndSkin() throws Exception {
    var page = new HomepagePage("skins", "waves");
    var config = new HomepageContentStore.BookmarksConfiguration(false, "");
    store.saveBookmarksWidget(page, "bookmarks-test", "fr", "Mes favoris",
        new HomepageContentStore.Layout("right", 40, true), config, "");
    when(user.isAccessAdmin()).thenReturn(false);
    when(request.getParameter("action")).thenReturn("renderBookmarks");
    when(request.getParameter("widget")).thenReturn("bookmarks-test");
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper) session.getAttribute("Silverpeas_LookHelper");
    var links = java.util.List.<org.silverpeas.core.mylinks.model.LinkDetail>of();
    when(helper.getBookmarks()).thenReturn(links);
    var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/bookmarksWidget.jsp")).thenReturn(dispatcher);
    servlet.doGet(request, response);
    verify(dispatcher).forward(request, response);
    verify(request).setAttribute("bookmarks", links);
    verify(request).setAttribute("showBookmarks", false);
    verify(response, never()).sendError(anyInt());
    var revision = store.read(page, "bookmarks-test", "fr").revision();
    store.saveBookmarksWidget(page, "bookmarks-test", "fr", "Mes favoris",
        new HomepageContentStore.Layout("right", 40, true), new HomepageContentStore.BookmarksConfiguration(true, ""), revision);
    clearInvocations(request);
    servlet.doGet(request, response);
    verify(request).setAttribute("showBookmarks", true);
    when(user.isAnonymous()).thenReturn(true);
    clearInvocations(request);
    servlet.doGet(request, response);
    verify(request).setAttribute("showBookmarks", false);
    var personalLink = new org.silverpeas.core.mylinks.model.LinkDetail(
        "My private link", "Description", "/Component/kmelia12", true, false);
    when(helper.getBookmarks()).thenReturn(java.util.List.of(personalLink));
    clearInvocations(request);
    servlet.doGet(request, response);
    verify(request).setAttribute("showBookmarks", true);
    verify(request).setAttribute(eq("bookmarksJson"), argThat(json ->
        json.toString().contains("My private link")));
    assertFalse(Files.readString(root.resolve("skins/waves/page.properties")).contains("My private link"));
    when(request.getParameter("owner")).thenReturn("other");
    clearInvocations(helper);
    servlet.doGet(request, response);
    verify(response).sendError(403);
    verify(helper, never()).getBookmarks();
    when(request.getParameter("owner")).thenReturn("waves");
    when(request.getParameter("widget")).thenReturn("bookmarks-missing");
    servlet.doGet(request, response);
    verify(response).setStatus(204);
    verify(helper, never()).getBookmarks();
    when(request.getParameter("widget")).thenReturn("bookmarks-test");
    revision = store.read(page, "bookmarks-test", "fr").revision();
    store.saveBookmarksWidget(page, "bookmarks-test", "fr", "Mes favoris",
        new HomepageContentStore.Layout("right", 40, false), config, revision);
    servlet.doGet(request, response);
    verify(helper, never()).getBookmarks();

  }


  @Test
  void rejectsNonSystemAdministratorsForLibraryReadsAndWrites() throws Exception {
    when(request.getParameter("kind")).thenReturn("spaces");
    for (String action : new String[]{"layoutLibraryAccess", "layoutLibrary"}) {
      when(request.getParameter("action")).thenReturn(action);
      servlet.doGet(request, response);
      servlet.doPost(request, response);
    }
    verify(response, times(4)).sendError(HttpServletResponse.SC_FORBIDDEN);
    verify(request, never()).getRequestDispatcher(anyString());
  }

  @Test
  void exposesLibraryToSystemAdministratorsAndProtectsWritesWithCsrf() throws Exception {
    when(user.isAccessAdmin()).thenReturn(true);
    when(request.getParameter("action")).thenReturn("layoutLibraryAccess");
    servlet.doGet(request, response);
    verify(response).setStatus(HttpServletResponse.SC_NO_CONTENT);

    when(request.getParameter("action")).thenReturn("layoutLibrary");
    when(request.getParameter("operation")).thenReturn("save");
    when(request.getParameter("name")).thenReturn("Actualités et liens");
    when(request.getParameter("description")).thenReturn("");
    when(request.getParameter("definition")).thenReturn("main:60,right:40");
    servlet.doPost(request, response);
    verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
    assertFalse(store.layoutChoices().stream().anyMatch(HomepageContentStore.LayoutChoice::isCustom));

    when(request.getHeader("X-Aurora-CSRF")).thenReturn("test-token");
    servlet.doPost(request, response);
    verify(response, times(2)).setStatus(HttpServletResponse.SC_NO_CONTENT);
    var dispatcher = mock(jakarta.servlet.RequestDispatcher.class);
    when(request.getRequestDispatcher("/WEB-INF/homepage/layoutLibrary.jsp")).thenReturn(dispatcher);
    servlet.doGet(request, response);
    verify(dispatcher).forward(request, response);
    var choice = store.layoutChoices().stream()
        .filter(HomepageContentStore.LayoutChoice::isCustom).findFirst().orElseThrow();
    var page = new HomepagePage("skins", "waves");
    store.applyLayoutChoice(page, "fr", java.util.List.of(), choice.id(), choice.getDefinition(),
        store.layoutRevision(page));

    when(request.getParameter("id")).thenReturn(choice.id());
    when(request.getParameter("revision")).thenReturn(store.layoutChoiceRevision(choice));
    when(request.getParameter("definition")).thenReturn("main:100");
    when(request.getParameter("propagateLayout")).thenReturn("true");
    servlet.doPost(request, response);
    verify(response, times(3)).setStatus(HttpServletResponse.SC_NO_CONTENT);
    assertEquals("main:100", store.readLayout(page).definition());
  }
}
