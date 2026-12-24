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
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.components.questionreply.model.Question;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.looks.aurora.LookAuroraHelper;
import org.silverpeas.looks.aurora.Questions;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HomepageMobileResourceTest {

  @Test
  void rejectsDirectAccessToAudienceVariants() {
    var resource = new HomepageMobileResource();
    assertThrows(BadRequestException.class, () -> resource.skinHomepage("waves~17"));
    assertThrows(BadRequestException.class, () -> resource.spaceHomepage("WA23~17"));
  }

  @Test
  void checksSpaceAccessBeforeReadingItsHomepage() {
    var organization = mock(OrganizationController.class);
    var user = mock(User.class);
    when(user.getId()).thenReturn("4");
    var resource = new HomepageMobileResource() {
      @Override
      protected User getUser() {
        return user;
      }

      @Override
      protected OrganizationController getOrganisationController() {
        return organization;
      }
    };

    assertThrows(ForbiddenException.class, () -> resource.spaceHomepage("23"));
    verify(organization).isSpaceAvailable("WA23", "4");
    verifyNoMoreInteractions(organization);
  }

  @Test
  void includesAddonJspWithAStandardServletRequestWrapper() throws Exception {
    var page = new HomepagePage("spaces", "WA23");
    var widget = new HomepageContentStore.Widget("addon-1",
        content("Bonjour", "", "banner", true), "addon-demo-bonjour", null, 0);
    var context = mock(ServletContext.class);
    var request = mock(HttpServletRequest.class);
    var dispatcher = mock(RequestDispatcher.class);
    var definition = mock(HomepageWidgetExtensions.Definition.class);
    var resource = spy(new HomepageMobileResource());
    String jsp = "/WEB-INF/aurora/widget-views/demo-bonjour/render.jsp";
    doReturn(request).when(resource).getHttpServletRequest();
    doReturn(mock(HttpServletResponse.class)).when(resource).getHttpServletResponse();
    when(request.getServletContext()).thenReturn(context);
    when(definition.renderPage()).thenReturn(jsp);
    when(request.getRequestDispatcher(jsp)).thenReturn(dispatcher);
    doAnswer(invocation -> {
      var includedRequest = assertInstanceOf(HttpServletRequestWrapper.class,
          invocation.getArgument(0));
      assertEquals(request, includedRequest.getRequest());
      invocation.<ServletResponse>getArgument(1).getWriter().write("<p>Bonjour</p>");
      return null;
    }).when(dispatcher).include(any(), any());

    try (var extensions = mockStatic(HomepageWidgetExtensions.class)) {
      extensions.when(() -> HomepageWidgetExtensions.forPage(context, page))
          .thenReturn(Map.of(widget.type(), definition));
      var viewer = mock(User.class);
      assertEquals("<p>Bonjour</p>", resource.renderExtension(page, "fr", widget, viewer));
      verify(request).setAttribute("auroraWidgetViewer", viewer);
    }
  }

  @Test
  void mobileDelegatedNewsChecksViewerAccessBeforeReadingPublication() {
    var organization = mock(OrganizationController.class);
    var service = mock(org.silverpeas.components.delegatednews.service.DelegatedNewsService.class);
    var item = mock(org.silverpeas.components.delegatednews.model.DelegatedNews.class);
    when(item.getInstanceId()).thenReturn("quickinfo12");
    when(service.getAllValidDelegatedNews()).thenReturn(List.of(item));
    try (var organizations = mockStatic(OrganizationController.class);
         var services = mockStatic(org.silverpeas.components.delegatednews.service.DelegatedNewsService.class)) {
      organizations.when(OrganizationController::get).thenReturn(organization);
      services.when(org.silverpeas.components.delegatednews.service.DelegatedNewsService::get)
          .thenReturn(service);
      var config = new HomepageContentStore.NewsConfiguration("delegated", 2, false, "LIST", true, "");
      assertTrue(org.silverpeas.looks.aurora.LookAuroraHelper.readNewsFromSources(config, "4").isEmpty());
      verify(organization).isComponentAvailableToUser("quickinfo12", "4");
      verify(item, org.mockito.Mockito.never()).getPublicationDetail();
    }
  }

  @Test
  void includesAndSanitizesHtmlFromAddons(@TempDir Path directory) {
    var page = new HomepagePage("spaces", "WA23");
    var first = new HomepageContentStore.Widget("addon-1",
        content("Annonce", "", "banner", true), "addon-demo-annonce", null, 0);
    var second = new HomepageContentStore.Widget("addon-2",
        new HomepageContentStore.Content("Bonjour", "", "",
            new HomepageContentStore.Layout("banner", 10, true, false)), "addon-demo-bonjour", null, 1);
    var missing = new HomepageContentStore.Widget("addon-3",
        content("Absent", "", "banner", true), "addon-demo-missing", null, 2);

    var view = HomepageMobileView.render(page, HomepageLayout.Preset.BANNER_TWO.getLayout(),
        List.of(first, second, missing), mock(User.class), "fr", new HomepageContentStore(directory),
        null, widget -> switch (widget.id()) {
          case "addon-1" -> "<p onclick='run()'>Élus</p><script>run()</script>";
          case "addon-2" -> "<a href='/silverpeas/Publication/12'>Bonjour</a>";
          default -> "";
        });

    var widgets = view.rows().getFirst().zones().getFirst().widgets();
    assertEquals(List.of("addon-demo-annonce", "addon-demo-bonjour"),
        widgets.stream().map(HomepageMobileView.Widget::type).toList());
    assertEquals("Annonce", widgets.getFirst().title());
    assertEquals("", widgets.getLast().title());
    assertEquals("<p>Élus</p>", widgets.getFirst().html());
    assertTrue(widgets.getLast().html().contains("/silverpeas/Publication/12"));
  }

  @Test
  void rendersShortcutPresentationsInSanitizedMobileFragments() {
    var page = new HomepagePage("skins", "waves");
    var layout = HomepageLayout.Preset.BANNER_TWO.getLayout();
    var link = new HomepageContentStore.HomeShortcut("Formation", "/training", "/training.jpg",
        "_blank", "Catalogue <script>alert(1)</script>");
    for (String presentation : List.of("icons", "buttons", "cards", "launcher", "banners")) {
      var shortcuts = new HomepageContentStore.Widget("shortcuts-1", content("Raccourcis", "",
          "banner", true), "shortcuts", null, 0, null, null, null, null, null, null,
          new HomepageContentStore.ShortcutsConfiguration(List.of(link), presentation, List.of()));
      var view = HomepageMobileView.render(page, layout, List.of(shortcuts));
      var html = view.rows().getFirst().zones().getFirst().widgets().getFirst().html();
      var fragment = Jsoup.parseBodyFragment(html);
      assertEquals(1, fragment.select("ul.homepage-shortcuts-" + presentation).size());
      assertEquals("/training", fragment.select("a").attr("href"));
      assertEquals("buttons".equals(presentation) ? 0 : 1, fragment.select("img").size());
      boolean showDescription = "cards".equals(presentation) || "banners".equals(presentation);
      assertEquals(showDescription ? link.description() : "",
          fragment.select("small").text());
      assertTrue(fragment.select("script").isEmpty());
    }
  }

  @Test
  void returnsOrderedMobileFragmentsAndOmitsDisabledOrUnsupportedWidgets() {
    var page = new HomepagePage("skins", "waves");
    var layout = HomepageLayout.Preset.BANNER_TWO.getLayout();
    var html = new HomepageContentStore.Widget("html-1", content("Texte",
        "<p onclick='run()'>Bonjour</p><script>run()</script><iframe src='/frame'></iframe>",
        "banner", true));
    var shortcut = new HomepageContentStore.HomeShortcut("RH <équipe>",
        "/silverpeas/Publication/12?x=1&y=2", "", "");
    var shortcuts = new HomepageContentStore.Widget("shortcuts-1", content("Raccourcis", "",
        "right", true), "shortcuts", null, 0, null, null, null, null, null, null,
        new HomepageContentStore.ShortcutsConfiguration(List.of(shortcut)));
    var orphan = new HomepageContentStore.Widget("html-2", content("Autre", "<p>Suite</p>",
        "old-zone", true));
    var disabled = new HomepageContentStore.Widget("html-3", content("Masqué", "<p>Masqué</p>",
        "main", false));
    var unsupported = new HomepageContentStore.Widget("addon-1",
        content("Extension", "<p>Addon</p>", "main", true), "addon-demo-hello", null, 0);

    var view = HomepageMobileView.render(page, layout,
        List.of(html, shortcuts, orphan, disabled, unsupported));

    var banner = view.rows().getFirst().zones().getFirst();
    assertEquals(List.of("html-1", "html-2"),
        banner.widgets().stream().map(HomepageMobileView.Widget::id).toList());
    assertEquals("<p>Bonjour</p>", banner.widgets().getFirst().html());
    assertTrue(view.rows().get(1).zones().getFirst().widgets().isEmpty());
    var right = view.rows().get(1).zones().get(1);
    assertEquals(50, right.width());
    String links = right.widgets().getFirst().html();
    assertTrue(links.contains("RH &lt;équipe&gt;"));
    assertTrue(links.contains("/silverpeas/Publication/12"));
    assertFalse(links.contains("target="));
  }

  @Test
  void embedsOnlyUploadedImagesBelongingToTheRenderedWidget(@TempDir Path directory)
      throws IOException {
    var page = new HomepagePage("spaces", "WA6");
    var store = new HomepageContentStore(directory);
    String filename = "f6f282f6-03ad-442d-8042-d27cbb6abdcc.png";
    var asset = "/silverpeas/AuroraHomepageContent?kind=spaces&owner=WA6&widget=";
    var suffix = "&action=asset&name=" + filename;
    byte[] image = {1, 2, 3};
    store.saveAsset(page, "html-1", filename, image);
    store.saveAsset(page, "shortcuts-1", filename, image);
    var html = new HomepageContentStore.Widget("html-1", content("Texte",
        "<img src='" + asset + "html-1" + suffix + "' alt='Logo'>"
            + "<img src='" + asset + "shortcuts-1" + suffix + "'>"
            + "<img src='data:image/png;base64,AAAA'>", "main", true));
    var shortcut = new HomepageContentStore.HomeShortcut("Lien", "/silverpeas/Publication/12",
        asset + "shortcuts-1" + suffix, "");
    var shortcuts = new HomepageContentStore.Widget("shortcuts-1",
        content("Raccourcis", "", "main", true), "shortcuts", null, 0, null, null, null, null,
        null, null, new HomepageContentStore.ShortcutsConfiguration(List.of(shortcut)));

    var view = HomepageMobileView.render(page, HomepageLayout.Preset.BANNER_TWO.getLayout(),
        List.of(html, shortcuts), mock(User.class), "fr", store);

    var rendered = view.rows().get(1).zones().getFirst().widgets();
    String freeZone = rendered.getFirst().html();
    assertEquals(1, freeZone.split("data:image/png;base64,", -1).length - 1);
    assertTrue(freeZone.contains("data:image/png;base64,AQID"));
    assertTrue(rendered.get(1).html().contains("data:image/png;base64,AQID"));
  }

  @Test
  void rendersUploadedImageWidgetsWithOptionalLinks(@TempDir Path directory) throws IOException {
    var page = new HomepagePage("spaces", "WA6~17");
    var store = new HomepageContentStore(directory);
    String filename = "f6f282f6-03ad-442d-8042-d27cbb6abdcc.png";
    var linked = imageWidget("image-1", filename, "Élus & mairie", "/silverpeas/Publication/12");
    var standalone = imageWidget("image-2", filename, "Mairie", "");
    when(standalone.imageConfiguration()).thenReturn(new HomepageContentStore.ImageConfiguration(
        filename, "Mairie", "", "_self", "half", "center", "portrait", "cover", "25", "70", "160", "640", "360"));
    var missing = imageWidget("image-3", filename, "", "");
    var empty = imageWidget("image-4", "", "", "");
    store.saveAsset(page, linked.id(), filename, new byte[]{1, 2, 3});
    store.saveAsset(page, standalone.id(), filename, new byte[]{4, 5, 6});

    var view = HomepageMobileView.render(page, HomepageLayout.Preset.BANNER_TWO.getLayout(),
        List.of(linked, standalone, missing, empty), mock(User.class), "fr", store);

    var widgets = view.rows().get(1).zones().getFirst().widgets();
    assertEquals(List.of("image-1", "image-2"),
        widgets.stream().map(HomepageMobileView.Widget::id).toList());
    assertTrue(widgets.getFirst().html().startsWith("<a href=\"/silverpeas/Publication/12\">"));
    assertTrue(widgets.getFirst().html().contains("data:image/png;base64,AQID"));
    assertTrue(widgets.getFirst().html().contains("alt=\"Élus &amp; mairie\""));
    var frame = Jsoup.parseBodyFragment(widgets.getLast().html()).selectFirst(
        "div.homepage-image-frame.image-width-half.image-align-center.image-ratio-portrait.image-fit-cover");
    assertTrue(frame != null);
    assertEquals("--image-pixel-width:640;--image-pixel-height:360;"
        + "--image-crop-x:25%;--image-crop-y:70%;--image-crop-zoom:160%", frame.attr("style"));
    assertEquals("Mairie", frame.select("img").attr("alt"));
    assertTrue(widgets.getLast().html().contains("data:image/png;base64,BAUG"));
  }

  private static HomepageContentStore.Widget imageWidget(String id, String filename, String alt,
      String url) {
    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.id()).thenReturn(id);
    when(widget.type()).thenReturn("image");
    when(widget.getTitle()).thenReturn("Image");
    when(widget.getZone()).thenReturn("main");
    when(widget.isEnabled()).thenReturn(true);
    when(widget.imageConfiguration())
        .thenReturn(new HomepageContentStore.ImageConfiguration(filename, alt, url, "_self"));
    return widget;
  }

  @Test
  void linksToTheQuestionDirectlyWithoutTheDesktopPermalinkRedirect(@TempDir Path directory) {
    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.type()).thenReturn("faq");
    when(widget.getZone()).thenReturn("main");
    when(widget.isEnabled()).thenReturn(true);
    var user = mock(User.class);
    when(user.getId()).thenReturn("4");
    var question = mock(Question.class);
    when(question.getInstanceId()).thenReturn("questionReply7");
    when(question.getURL()).thenReturn("searchResult?Type=Question&Id=42");
    when(question.getTitle()).thenReturn("Congés");
    var questions = new Questions();
    questions.add(question);
    try (var helper = mockStatic(LookAuroraHelper.class); var urls = mockStatic(URLUtil.class)) {
      helper.when(() -> LookAuroraHelper.readConfiguredQuestions(null, "4")).thenReturn(questions);
      urls.when(URLUtil::getApplicationURL).thenReturn("/silverpeas");
      var view = HomepageMobileView.render(new HomepagePage("skins", "waves"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(widget), user, "fr",
          new HomepageContentStore(directory));
      String fragment = view.rows().get(1).zones().getFirst().widgets().getFirst().html();
      assertTrue(fragment.replace("&#61;", "=").contains(
          "/silverpeas/RquestionReply/questionReply7/searchResult?Type=Question&amp;Id=42"),
          fragment);
      assertTrue(fragment.contains("Congés"));
    }
  }

  @Test
  void rendersOnlyAvailableNavigationEntries(@TempDir Path directory) {
    var organization = mock(OrganizationController.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
    var user = mock(User.class);
    when(user.getId()).thenReturn("4");
    when(organization.getAllowedSubSpaceIds("4", "WA1")).thenReturn(new String[]{"WA2"});
    when(organization.getSpaceInstLightById("WA2").getId()).thenReturn("WA2");
    when(organization.getSpaceInstLightById("WA2").getName("fr")).thenReturn("Ressources");
    when(organization.getAvailCompoIdsAtRoot("WA1", "4"))
        .thenReturn(new String[]{"kmelia1", "kmelia2"});
    when(organization.getComponentInstLight("kmelia1").getId()).thenReturn("kmelia1");
    when(organization.getComponentInstLight("kmelia1").getLabel("fr")).thenReturn("Documents");
    when(organization.getComponentInstLight("kmelia2").isHidden()).thenReturn(true);
    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.id()).thenReturn("navigation-1");
    when(widget.type()).thenReturn("navigation");
    when(widget.getTitle()).thenReturn("Navigation");
    when(widget.getZone()).thenReturn("main");
    when(widget.isEnabled()).thenReturn(true);
    when(widget.navigationConfiguration())
        .thenReturn(new HomepageContentStore.NavigationConfiguration(true, true, false, false));

    try (var organizationLookup = mockStatic(OrganizationController.class);
         var urls = mockStatic(URLUtil.class)) {
      organizationLookup.when(OrganizationController::get).thenReturn(organization);
      urls.when(URLUtil::getApplicationURL).thenReturn("/silverpeas");
      var view = HomepageMobileView.render(new HomepagePage("spaces", "WA1"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(widget), user, "fr",
          new HomepageContentStore(directory));
      var html = view.rows().get(1).zones().getFirst().widgets().getFirst().html();
      assertTrue(html.contains("/silverpeas/Space/WA2"));
      assertTrue(html.contains("/silverpeas/Component/kmelia1"));
      assertFalse(html.contains("kmelia2"));
    }
  }

  @Test
  void rendersAvatarAndOnlyConfiguredProfileFields(@TempDir Path directory) {
    var organization = mock(OrganizationController.class);
    var viewer = mock(User.class);
    var member = mock(User.class);
    var profile = mock(UserFull.class);
    when(viewer.getId()).thenReturn("4");
    when(member.getId()).thenReturn("7");
    when(member.getState()).thenReturn(org.silverpeas.core.admin.user.constant.UserState.VALID);
    when(member.getDisplayedName()).thenReturn("Camille Martin");
    when(member.getSmallAvatar()).thenReturn("/display/avatar/camille.jpg");
    when(organization.getAvailCompoIds("WA1", "4")).thenReturn(new String[]{"kmelia1"});
    when(organization.getAllUsers("kmelia1")).thenReturn(new User[]{member});
    when(organization.getUserFull("7")).thenReturn(profile);
    when(profile.getPropertiesNames()).thenReturn(new String[]{"phone", "mobile"});
    when(profile.getValue("phone")).thenReturn("01 23 45 67 89");
    when(profile.getValue("mobile")).thenReturn("unselected");
    when(profile.getDefinedExtraFormValues("fr")).thenReturn(Map.of("fonction", "R&D"));

    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.id()).thenReturn("users-1");
    when(widget.type()).thenReturn("users");
    when(widget.getTitle()).thenReturn("Nouveaux utilisateurs");
    when(widget.getZone()).thenReturn("main");
    when(widget.isEnabled()).thenReturn(true);
    when(widget.usersConfiguration())
        .thenReturn(new HomepageContentStore.UsersConfiguration("", 5, true, "fonction phone"));

    try (var organizationLookup = mockStatic(OrganizationController.class);
         var urls = mockStatic(URLUtil.class)) {
      organizationLookup.when(OrganizationController::get).thenReturn(organization);
      urls.when(URLUtil::getApplicationURL).thenReturn("/silverpeas");
      var view = HomepageMobileView.render(new HomepagePage("spaces", "WA1"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(widget), viewer, "fr",
          new HomepageContentStore(directory));
      var html = view.rows().get(1).zones().getFirst().widgets().getFirst().html();
      assertTrue(html.contains("/silverpeas/display/avatar/camille.jpg"));
      assertTrue(html.contains("Camille Martin<br />R&amp;D<br />01 23 45 67 89"));
      assertFalse(html.contains("unselected"));
    }
  }

  @Test
  void rendersOnlyAvailableSelectedUsersInConfiguredOrder(@TempDir Path directory) {
    var organization = mock(OrganizationController.class);
    var viewer = mock(User.class);
    var first = mock(User.class);
    var second = mock(User.class);
    var other = mock(User.class);
    when(viewer.getId()).thenReturn("4");
    when(first.getId()).thenReturn("7");
    when(first.getDisplayedName()).thenReturn("Camille");
    when(first.getState()).thenReturn(org.silverpeas.core.admin.user.constant.UserState.VALID);
    when(second.getId()).thenReturn("8");
    when(second.getDisplayedName()).thenReturn("Dominique");
    when(second.getState()).thenReturn(org.silverpeas.core.admin.user.constant.UserState.VALID);
    when(other.getId()).thenReturn("9");
    when(other.getDisplayedName()).thenReturn("Morgan");
    when(other.getState()).thenReturn(org.silverpeas.core.admin.user.constant.UserState.VALID);
    when(organization.getAvailCompoIds("WA1", "4")).thenReturn(new String[]{"kmelia1"});
    when(organization.getAllUsers("kmelia1")).thenReturn(new User[]{first, other, second, first});
    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.id()).thenReturn("selected-users-1");
    when(widget.type()).thenReturn("selectedUsers");
    when(widget.getZone()).thenReturn("main");
    when(widget.isEnabled()).thenReturn(true);
    when(widget.usersConfiguration())
        .thenReturn(new HomepageContentStore.UsersConfiguration("", 0, false, "", "8 10 7 8"));

    try (var organizationLookup = mockStatic(OrganizationController.class)) {
      organizationLookup.when(OrganizationController::get).thenReturn(organization);
      var view = HomepageMobileView.render(new HomepagePage("spaces", "WA1"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(widget), viewer, "fr",
          new HomepageContentStore(directory));
      var rendered = view.rows().get(1).zones().getFirst().widgets().getFirst();
      assertEquals("selectedUsers", rendered.type());
      assertEquals("<ul><li>Dominique</li><li>Camille</li></ul>", rendered.html());
    }
  }

  @Test
  void exposesSearchWidgetsForNativeRenderingWithoutHtml() {
    var enabled = new HomepageContentStore.Widget("search-1",
        content("Recherche", "", "main", true), "search", null, 0);
    var disabled = new HomepageContentStore.Widget("search-2",
        content("Masqué", "", "main", false), "search", null, 0);

    var advanced = new HomepageContentStore.Widget("search-3",
        content("Recherche avancée", "", "main", true), "search", null, 0,
        null, null, null, null, null, null, null,
        new HomepageContentStore.SearchConfiguration("advanced", "search.xml", false, false, false));

    var view = HomepageMobileView.render(new HomepagePage("skins", "waves"),
        HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(enabled, disabled, advanced));

    assertEquals(List.of(
            new HomepageMobileView.Widget("search-1", "search", "Recherche", "", null, true),
            new HomepageMobileView.Widget("search-3", "search", "Recherche avancée", "", null, false)),
        view.rows().get(1).zones().getFirst().widgets());
  }

  @Test
  void exposesConfiguredCitiesOnlyForEnabledWeatherWidgets(@TempDir Path directory) {
    var enabled = new HomepageContentStore.Widget("weather-1",
        content("Météo", "", "main", true), "weather", null, 0);
    var disabled = new HomepageContentStore.Widget("weather-2",
        content("Masqué", "", "main", false), "weather", null, 0);
    var page = new HomepagePage("skins", "waves");
    var layout = HomepageLayout.Preset.BANNER_TWO.getLayout();
    var cities = List.of(new org.silverpeas.looks.aurora.service.weather.City("1", "Grenoble"));
    var weather = new HomepageMobileView.Weather(cities, "Aujourd’hui", "Demain", "Indisponible");

    var view = HomepageMobileView.render(page, layout, List.of(enabled, disabled),
        mock(User.class), "fr", new HomepageContentStore(directory), weather);

    assertEquals(List.of(new HomepageMobileView.Widget("weather-1", "weather", "Météo", "",
        weather)), view.rows().get(1).zones().getFirst().widgets());
    assertTrue(HomepageMobileView.render(page, layout, List.of(enabled))
        .rows().get(1).zones().getFirst().widgets().isEmpty());
  }

  @Test
  void rendersSpaceManagersIncludingGroupMembers(@TempDir Path directory) {
    var organization = mock(OrganizationController.class);
    var profile = mock(org.silverpeas.core.admin.service.SpaceProfile.class);
    var manager = mock(UserDetail.class);
    when(organization.getSpaceProfile("WA1",
        org.silverpeas.core.admin.user.model.SilverpeasRole.MANAGER)).thenReturn(profile);
    when(profile.getAllUserIdsIncludingAllGroups()).thenReturn(java.util.Set.of("7"));
    when(manager.getDisplayedName()).thenReturn("Camille & Morgan");
    when(manager.getSmallAvatar()).thenReturn("/display/avatar/camille.jpg");
    var widget = new HomepageContentStore.Widget("spaceAdmins-1",
        content("Responsables", "", "main", true), "spaceAdmins", null, 0);

    try (var organizationLookup = mockStatic(OrganizationController.class);
         var users = mockStatic(UserDetail.class)) {
      organizationLookup.when(OrganizationController::get).thenReturn(organization);
      users.when(() -> UserDetail.getById("7")).thenReturn(manager);
      var view = HomepageMobileView.render(new HomepagePage("spaces", "WA1"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(widget), mock(User.class), "fr",
          new HomepageContentStore(directory));
      var rendered = view.rows().get(1).zones().getFirst().widgets().getFirst();
      assertEquals("spaceAdmins", rendered.type());
      assertTrue(rendered.html().contains("/display/avatar/camille.jpg"));
      assertTrue(rendered.html().contains("Camille &amp; Morgan"));
    }
  }

  @Test
  void rendersSubspaceNewsUsingTheMobileReader(@TempDir Path directory) {
    var viewer = mock(User.class);
    when(viewer.getId()).thenReturn("4");
    var configuration = new HomepageContentStore.NewsConfiguration("", 5, true, "LIST", true,
        "", true, true, true);
    var widget = new HomepageContentStore.Widget("news-1", content("Actualités", "", "main", true),
        "news", configuration, 0);
    var item = mock(org.silverpeas.looks.aurora.AuroraNews.class);
    when(item.getPermalink()).thenReturn("/silverpeas/Publication/12");
    when(item.getTitle()).thenReturn("Actualité du sous-espace");
    var news = mock(org.silverpeas.looks.aurora.NewsList.class);
    when(news.getNews()).thenReturn(List.of(item));
    try (var helper = mockStatic(LookAuroraHelper.class)) {
      helper.when(() -> LookAuroraHelper.getNewsOfSpace("WA1", "4", true, true, 5))
          .thenReturn(news);
      var view = HomepageMobileView.render(new HomepagePage("spaces", "WA1"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(widget), viewer, "fr",
          new HomepageContentStore(directory));
      assertTrue(view.rows().get(1).zones().getFirst().widgets().getFirst().html()
          .contains("Actualité du sous-espace"));
    }
  }

  @Test
  void rendersConfiguredNewsAndEphemerisOnTheGeneralHomepage(@TempDir Path directory) {
    var viewer = mock(User.class);
    when(viewer.getId()).thenReturn("4");
    var news = new HomepageContentStore.Widget("news-1", content("Actualités", "", "main", true),
        "news", new HomepageContentStore.NewsConfiguration("quickinfo3", 5, false, "SLIDER", true, ""),
        0);
    var ephemeris = new HomepageContentStore.Widget("ephemeris-1",
        content("Éphémérides", "", "main", true), "ephemeris", null, 0);
    var item = mock(org.silverpeas.looks.aurora.AuroraNews.class);
    when(item.getPermalink()).thenReturn("/silverpeas/Publication/12");
    when(item.getTitle()).thenReturn("Actualité du jour");
    when(item.getDescription()).thenReturn("Un résumé <à vérifier>");
    var newsList = mock(org.silverpeas.looks.aurora.NewsList.class);
    when(newsList.getNews()).thenReturn(List.of(item));

    try (var helper = mockStatic(org.silverpeas.looks.aurora.LookAuroraHelper.class)) {
      helper.when(() -> org.silverpeas.looks.aurora.LookAuroraHelper.readNewsFromSources(
          news.newsConfiguration(), "4")).thenReturn(newsList);
      var view = HomepageMobileView.render(new HomepagePage("skins", "waves"),
          HomepageLayout.Preset.BANNER_TWO.getLayout(), List.of(news, ephemeris), viewer, "fr",
          new HomepageContentStore(directory));
      var rendered = view.rows().get(1).zones().getFirst().widgets();
      assertEquals(List.of("news", "ephemeris"),
          rendered.stream().map(HomepageMobileView.Widget::type).toList());
      var slider = Jsoup.parseBodyFragment(rendered.getFirst().html())
          .selectFirst("ul.homepage-news-slider");
      assertNotNull(slider);
      assertEquals("Actualité précédente", slider.attr("data-previous"));
      assertEquals("Actualité du jour", slider.selectFirst("li a").text());
      assertEquals("Un résumé <à vérifier>", slider.selectFirst("li p").text());
      assertTrue(rendered.getLast().html().contains(java.time.Year.now().toString()));
      var ephemerisText = Jsoup.parseBodyFragment(rendered.getLast().html()).text();
      assertTrue(ephemerisText.contains(
          "Nous fêtons les " + HomepageEphemeris.nameOn(java.time.LocalDate.now())), ephemerisText);
    }
  }

  @Test
  void rendersSubscriptionsForTheCurrentViewer(@TempDir Path directory) {
    var viewer = mock(User.class);
    when(viewer.getId()).thenReturn("4");
    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.id()).thenReturn("subscriptions-1");
    when(widget.type()).thenReturn("subscriptions");
    when(widget.getZone()).thenReturn("main");
    when(widget.isEnabled()).thenReturn(true);
    var configuration = new HomepageContentStore.SubscriptionsConfiguration(3, false);
    when(widget.subscriptionsConfiguration()).thenReturn(configuration);
    var item = mock(org.silverpeas.looks.aurora.AuroraNews.class);
    when(item.getTitle()).thenReturn("Actualités de la collectivité");
    when(item.getPermalink()).thenReturn("/silverpeas/Publication/12");
    when(item.getThumbnailURL()).thenReturn("/silverpeas/thumbnail.jpg");

    try (var helper = mockStatic(org.silverpeas.looks.aurora.LookAuroraHelper.class)) {
      var subscriptions = helper.when(() ->
          org.silverpeas.looks.aurora.LookAuroraHelper.readConfiguredSubscriptions(configuration, "4"));
      subscriptions.thenReturn(List.of(item), List.of());
      var page = new HomepagePage("skins", "waves");
      var layout = HomepageLayout.Preset.BANNER_TWO.getLayout();
      var store = new HomepageContentStore(directory);

      var view = HomepageMobileView.render(page, layout, List.of(widget), viewer, "fr", store);
      var rendered = view.rows().get(1).zones().getFirst().widgets().getFirst();
      assertEquals("subscriptions", rendered.type());
      var fragment = Jsoup.parseBodyFragment(rendered.html());
      assertEquals("Actualités de la collectivité", fragment.select("li").text());
      assertEquals("/silverpeas/Publication/12", fragment.select("a").attr("href"));
      assertEquals("/silverpeas/thumbnail.jpg", fragment.select("img").attr("src"));

      var empty = HomepageMobileView.render(page, layout, List.of(widget), viewer, "fr", store);
      assertTrue(empty.rows().get(1).zones().getFirst().widgets().isEmpty());
    }
  }

  @Test
  void resolvesLeapDayAndChristmasFromTheEphemerisCalendar() {
    assertEquals("Auguste", HomepageEphemeris.nameOn(java.time.LocalDate.of(2028, 2, 29)));
    assertEquals("Noël", HomepageEphemeris.nameOn(java.time.LocalDate.of(2026, 12, 25)));
  }

  private static HomepageContentStore.Content content(String title, String html, String zone,
      boolean enabled) {
    return new HomepageContentStore.Content(title, html, "",
        new HomepageContentStore.Layout(zone, 0, enabled));
  }
}
