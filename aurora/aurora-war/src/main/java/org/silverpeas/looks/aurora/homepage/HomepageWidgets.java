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

import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.SilverpeasRole;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.looks.aurora.LookAuroraHelper;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.looks.aurora.NewsList;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Shared placement and rendering model for all homepage widget types. */
public final class HomepageWidgets {
  private HomepageWidgets() { }

  private static String defaultTitle(String type, String language) {
    return label("look.home.widget.defaultTitle." + type, language);
  }

  static String label(String key, String language) {
    return ResourceLocator.getLocalizationBundle(
        "org.silverpeas.looks.aurora.multilang.lookBundle", language).getString(key);
  }

  public static HomepageContentStore.Widget mediaWidget(HomepageContentStore store,
      HomepagePage page, String id, String language) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"medias".equals(saved.type())) { throw new IllegalArgumentException("Expected a media widget"); }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("medias", language), "", "",
            new HomepageContentStore.Layout("main", 50, true)), "medias", null, 0,
        null, null, null, null, null, null, null, null, null, null, null,
        new HomepageContentStore.MediaConfiguration("spaces", "spaces".equals(page.kind()) ? page.owner() : "", 6));
  }

  public static Map<String, List<org.silverpeas.components.gallery.model.Media>> medias(
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    Map<String, List<org.silverpeas.components.gallery.model.Media>> result = new LinkedHashMap<>();
    widgets.stream().filter(widget -> widget.isEnabled() && "medias".equals(widget.type()))
        .forEach(widget -> result.put(widget.id(), helper.getConfiguredMedias(widget.mediaConfiguration())));
    return result;
  }

  public static HomepageContentStore.Widget imageWidget(HomepageContentStore store,
      HomepagePage page, String id, String language) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"image".equals(saved.type())) {
        throw new IllegalArgumentException("Expected an image widget");
      }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("image", language), "", "",
            new HomepageContentStore.Layout("main", 10, true)),
        "image", null, 0, null, null, null, null, null, null, null, null, null, null,
        new HomepageContentStore.ImageConfiguration("", "", "", "_self"));
  }

  public static HomepageContentStore.Widget spaceAdminsWidget(HomepageContentStore store,
      HomepagePage page, String id, String language) throws IOException {
    if (!"spaces".equals(page.kind())) {
      throw new IllegalArgumentException("Space administrators are only available for spaces");
    }
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"spaceAdmins".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a space administrators widget");
      }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("spaceAdmins", language), "", "",
            new HomepageContentStore.Layout("right", 10, true)), "spaceAdmins", null, 0);
  }

  public static List<UserDetail> spaceAdmins(HomepagePage page,
      List<HomepageContentStore.Widget> widgets) {
    if (!"spaces".equals(page.kind()) || widgets.stream()
        .noneMatch(widget -> widget.isEnabled() && "spaceAdmins".equals(widget.type()))) {
      return List.of();
    }
    var profile = OrganizationController.get().getSpaceProfile(page.owner(), SilverpeasRole.MANAGER);
    return profile == null ? List.of() : profile.getAllUserIdsIncludingAllGroups().stream()
        .map(UserDetail::getById)
        .filter(Objects::nonNull)
        .toList();
  }

  public static HomepageContentStore.Widget navigationWidget(HomepageContentStore store,
      HomepagePage page, String id, String language) throws IOException {
    if (!"spaces".equals(page.kind())) {
      throw new IllegalArgumentException("Navigation is only available for spaces");
    }
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"navigation".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a navigation widget");
      }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("navigation", language), "", "",
            new HomepageContentStore.Layout("main", 10, true)),
        "navigation", null, 0, null, null, null, null, null, null, null, null, null,
        new HomepageContentStore.NavigationConfiguration(true, true));
  }

  public record NavigationItem(String id, String label, String description, boolean space, String icon) {
    public String getId() { return id; }
    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public boolean isSpace() { return space; }
    public String getIcon() { return icon; }
  }

  public static Map<String, List<NavigationItem>> navigation(HomepagePage page,
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    Map<String, List<NavigationItem>> result = new LinkedHashMap<>();
    if (!"spaces".equals(page.kind())) { return result; }
    widgets.stream().filter(widget -> widget.isEnabled() && "navigation".equals(widget.type()))
        .forEach(widget -> result.put(widget.id(), navigationItems(page.owner(),
            widget.navigationConfiguration(), helper.getUserId(), helper.getLanguage())));
    return result;
  }

  static List<NavigationItem> navigationItems(String spaceId,
      HomepageContentStore.NavigationConfiguration configuration, String userId, String language) {
    var organization = org.silverpeas.core.admin.service.OrganizationController.get();
    var items = new ArrayList<NavigationItem>();
    if (configuration.subspaces()) {
      java.util.Arrays.stream(organization.getAllowedSubSpaceIds(userId, spaceId))
          .map(organization::getSpaceInstLightById).filter(java.util.Objects::nonNull)
          .forEach(space -> items.add(new NavigationItem(space.getId(), space.getName(language),
              space.getDescription(language), true, "")));
    }
    if (configuration.apps()) {
      java.util.Arrays.stream(organization.getAvailCompoIdsAtRoot(spaceId, userId))
          .map(organization::getComponentInstLight).filter(java.util.Objects::nonNull)
          .filter(app -> !app.isHidden()).forEach(app -> items.add(new NavigationItem(app.getId(),
              app.getLabel(language), app.getDescription(language), false, app.getIcon(true))));
    }
    return List.copyOf(items);
  }

  public static int legacyIndex(String id) {
    return id != null && id.matches("news-legacy-[1-3]")
        ? Integer.parseInt(id.substring(id.length() - 1)) : 0;
  }

  public static HomepageContentStore.Widget newsWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"news".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a news widget");
      }
      return saved;
    }
    var news = new HomepageContentStore.NewsConfiguration("*", 10, false, "CAROUSEL", true, "");
    var content = new HomepageContentStore.Content(defaultTitle("news", language), "", "",
        new HomepageContentStore.Layout("main", 10, true));
    return new HomepageContentStore.Widget(id, content, "news", news, 0);
  }

  public static HomepageContentStore.Widget publicationsWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"publications".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a publications widget");
      }
      return saved;
    }
    var configuration = new HomepageContentStore.PublicationsConfiguration(
        "spaces".equals(page.kind()) ? page.owner() : "", 3, true);
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("publications", language), "", "",
            new HomepageContentStore.Layout("main", 40, true)),
        "publications", null, 0, configuration);
  }

  public static Map<String, List<PublicationDetail>> publications(HomepagePage page,
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    if (!"spaces".equals(page.kind())) {
      return publications(widgets, helper);
    }
    Map<String, List<PublicationDetail>> result = new LinkedHashMap<>();
    widgets.stream().filter(w -> w.isEnabled() && "publications".equals(w.type()))
        .forEach(w -> result.put(w.id(), helper.getLatestPublications(page.owner(),
            w.publicationsConfiguration().size())));
    return result;
  }

  public static Map<String, org.silverpeas.looks.aurora.NextEvents> eventsByWidget(
      HomepagePage page, List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    Map<String, org.silverpeas.looks.aurora.NextEvents> result = new LinkedHashMap<>();
    widgets.stream().filter(widget -> widget.isEnabled() && "events".equals(widget.type()))
        .forEach(widget -> result.put(widget.id(), events(page, widget.eventsConfiguration(), helper)));
    return result;
  }

  public static org.silverpeas.looks.aurora.NextEvents events(HomepagePage page,
      HomepageContentStore.EventsConfiguration configuration, LookAuroraHelper helper) {
    if ("spaces".equals(page.kind())) {
      String sources = String.join(" ", spaceCalendars(page.owner(), helper.getUserId()));
      configuration = new HomepageContentStore.EventsConfiguration(sources,
          configuration.maxDays(), configuration.includeToday(), false,
          configuration.importantOnly(), configuration.showMore());
    }
    return helper.getConfiguredNextEvents(configuration);
  }

  static List<String> spaceCalendars(String spaceId, String userId) {
    var organization = org.silverpeas.core.admin.service.OrganizationController.get();
    return java.util.Arrays.stream(organization.getAvailCompoIdsAtRoot(spaceId, userId))
        .filter(id -> {
          var app = organization.getComponentInstLight(id);
          return app != null && "almanach".equals(app.getName());
        }).toList();
  }

  public static Map<String, List<PublicationDetail>>
      publications(List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    return publications(widgets, helper, Map.of());
  }

  public static Map<String, List<PublicationDetail>> publications(List<HomepageContentStore.Widget> widgets,
      LookAuroraHelper helper, Map<String, Integer> limits) {
    Map<String, List<PublicationDetail>> result = new LinkedHashMap<>();
    for (var widget : widgets) {
      if ("publications".equals(widget.type()) && widget.isEnabled()) {
        var configuration = widget.publicationsConfiguration();
        result.put(widget.id(), helper.getLatestPublications(
            configuration.spaceId().isEmpty() ? null : configuration.spaceId(), limits.getOrDefault(widget.id(), configuration.size())));
      }
    }
    return result;
  }

  public static HomepageContentStore.Widget ephemerisWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"ephemeris".equals(saved.type())) {
        throw new IllegalArgumentException("Expected an ephemeris widget");
      }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("ephemeris", language), "", "",
            new HomepageContentStore.Layout("right", 0, true)), "ephemeris", null, 0);
  }

  public static HomepageContentStore.Widget feedWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper, String type)
      throws IOException {
    if (!List.of("events", "rss").contains(type)) {
      throw new IllegalArgumentException("Invalid feed type");
    }
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!type.equals(saved.type())) {
        throw new IllegalArgumentException("Unexpected widget type");
      }
      return saved;
    }
    boolean events = "events".equals(type);
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle(type, language), "", "",
            new HomepageContentStore.Layout(events ? "right" : "main", events ? 10 : 50, true)),
        type, null, 0, null, events ? new HomepageContentStore.EventsConfiguration("", 2, true, false, true, true) : null,
        events ? null : new HomepageContentStore.RssConfiguration("", "aggregate"));
  }

  public static HomepageContentStore.Widget communityWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper, String type)
      throws IOException {
    if (!List.of("faq", "users", "selectedUsers").contains(type)) {
      throw new IllegalArgumentException("Invalid community type");
    }
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!type.equals(saved.type())) {
        throw new IllegalArgumentException("Unexpected widget type");
      }
      return saved;
    }
    boolean faq = "faq".equals(type);
    String titleType = "users".equals(type) && "spaces".equals(page.kind()) ? "spaceUsers" : type;
    var users = faq ? null : new HomepageContentStore.UsersConfiguration("",
        "selectedUsers".equals(type) ? 100 : 5, true, "title phone fonction");
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle(titleType, language), "", "",
            new HomepageContentStore.Layout(faq ? "right" : "main", faq ? 20 : 60,
                faq || users.size() > 0)),
        type, null, 0, null, null, null,
        faq ? new HomepageContentStore.FaqConfiguration("", 1, "random") : null, users);
  }

  public static Map<String, org.silverpeas.looks.aurora.Questions> questions(
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    Map<String, org.silverpeas.looks.aurora.Questions> result = new LinkedHashMap<>();
    widgets.stream().filter(widget -> widget.isEnabled() && "faq".equals(widget.type()))
        .forEach(widget -> result.put(widget.id(), helper.getConfiguredQuestions(widget.faqConfiguration())));
    return result;
  }

  public static Map<String, org.silverpeas.looks.aurora.NewUsersList> users(
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    Map<String, org.silverpeas.looks.aurora.NewUsersList> result = new LinkedHashMap<>();
    widgets.stream().filter(widget -> widget.isEnabled() && "users".equals(widget.type()))
        .forEach(widget -> result.put(widget.id(), helper.getConfiguredNewUsers(widget.usersConfiguration())));
    return result;
  }

  public static Map<String, org.silverpeas.looks.aurora.NewUsersList> users(HomepagePage page,
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    boolean space = "spaces".equals(page.kind());
    Map<String, org.silverpeas.looks.aurora.NewUsersList> result = new LinkedHashMap<>();
    widgets.stream().filter(HomepageContentStore.Widget::isEnabled).forEach(widget -> {
      var configuration = widget.usersConfiguration();
      switch (widget.type()) {
        case "selectedUsers" -> result.put(widget.id(),
            helper.getConfiguredSelectedUsers(space ? page.owner() : "", configuration));
        case "users" -> result.put(widget.id(), space
            ? helper.getConfiguredSpaceNewUsers(page.owner(), configuration)
            : helper.getConfiguredNewUsers(configuration));
        default -> { }
      }
    });
    return result;
  }

  public static HomepageContentStore.Widget weatherWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"weather".equals(saved.type())) { throw new IllegalArgumentException("Expected a weather widget"); }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("weather", language), "", "",
            new HomepageContentStore.Layout("right", 5, true)),
        "weather", null, 0);
  }

  public static HomepageContentStore.Widget bookmarksWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"bookmarks".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a bookmarks widget");
      }
      return saved;
    }
    var configuration = new HomepageContentStore.BookmarksConfiguration(true, "");
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("bookmarks", language), "", "",
            new HomepageContentStore.Layout("right", 40, true)),
        "bookmarks", null, 0, null, null, null, null, null, null, null, null, configuration);
  }

  public static HomepageContentStore.Widget searchWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"search".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a search widget");
      }
      return saved;
    }
    var configuration = new HomepageContentStore.SearchConfiguration("taxonomy", "", false, false, false);
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("search", language), "", "",
            new HomepageContentStore.Layout("right", 30, true)),
        "search", null, 0, null, null, null, null, null, null, null, configuration);
  }

  public static HomepageContentStore.Widget shortcutsWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"shortcuts".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a home shortcuts widget");
      }
      return saved;
    }
    var entries = List.<HomepageContentStore.HomeShortcut>of();
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("shortcuts", language), "", "",
            new HomepageContentStore.Layout("main", 0, true)),
        "shortcuts", null, 0, null, null, null, null, null, null,
        new HomepageContentStore.ShortcutsConfiguration(entries));
  }

  public static HomepageContentStore.Widget subscriptionsWidget(HomepageContentStore store,
      HomepagePage page, String id, String language, LookAuroraHelper helper) throws IOException {
    var saved = store.readWidget(page, id, language);
    if (!saved.content().revision().isEmpty()) {
      if (!"subscriptions".equals(saved.type())) {
        throw new IllegalArgumentException("Expected a subscriptions widget");
      }
      return saved;
    }
    return new HomepageContentStore.Widget(id,
        new HomepageContentStore.Content(defaultTitle("subscriptions", language), "", "",
            new HomepageContentStore.Layout("main", 70, true)),
        "subscriptions", null, 0, null, null, null, null, null,
        new HomepageContentStore.SubscriptionsConfiguration(4, true));
  }

  public static Map<String, List<org.silverpeas.looks.aurora.AuroraNews>> subscriptions(
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) {
    return subscriptions(widgets, helper, Map.of());
  }

  public static Map<String, List<org.silverpeas.looks.aurora.AuroraNews>> subscriptions(
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper, Map<String, Integer> limits) {
    Map<String, List<org.silverpeas.looks.aurora.AuroraNews>> result = new LinkedHashMap<>();
    widgets.stream().filter(widget -> widget.isEnabled() && "subscriptions".equals(widget.type()))
        .forEach(widget -> {
          var configuration = widget.subscriptionsConfiguration();
          var limit = limits.get(widget.id());
          if (limit != null) {
            configuration = new HomepageContentStore.SubscriptionsConfiguration(limit, configuration.showMore());
          }
          result.put(widget.id(), helper.getConfiguredSubscriptions(configuration));
        });
    return result;
  }

  public static List<HomepageContentStore.Widget> all(HomepageContentStore store,
      HomepagePage page, String language, LookAuroraHelper helper) throws IOException {
    return all(store, page, language);
  }

  static List<HomepageContentStore.Widget> all(HomepageContentStore store,
      HomepagePage page, String language) throws IOException {
    var widgets = new ArrayList<>(store.widgets(page, language));
    var deleted = store.deletedWidgets(page);
    widgets.removeIf(widget -> deleted.contains(widget.id()));
    widgets.sort(Comparator.comparingInt(HomepageContentStore.Widget::getOrder)
        .thenComparing(HomepageContentStore.Widget::getId));
    return List.copyOf(widgets);
  }

  public static List<HomepageContentStore.Widget> visibleTo(
      List<HomepageContentStore.Widget> widgets, String userId) {
    if (widgets.stream().allMatch(widget -> widget.visibilityGroups().isEmpty() &&
        (widget.shortcutsConfiguration() == null || widget.shortcutsConfiguration().entries().stream()
            .allMatch(entry -> entry.visibilityGroups().isEmpty())))) {
      return widgets;
    }
    var groups = userId == null ? java.util.Set.<String>of()
        : new java.util.HashSet<>(java.util.Arrays.asList(
            org.silverpeas.core.admin.service.OrganizationController.get()
                .getAllGroupIdsOfUser(userId)));
    return widgets.stream().filter(widget -> widget.visibilityGroups().isEmpty()
        || widget.visibilityGroups().stream().anyMatch(groups::contains))
        .map(widget -> widget.visibleShortcuts(groups)).toList();
  }

  public static Map<String, NewsList> news(HomepageContentStore store, HomepagePage page,
      List<HomepageContentStore.Widget> widgets, LookAuroraHelper helper) throws IOException {
    Map<String, NewsList> news = new LinkedHashMap<>();
    for (var widget : widgets) {
      if ("news".equals(widget.type()) && widget.isEnabled()) {
        var configuration = widget.newsConfiguration();
        NewsList list;
        if ("spaces".equals(page.kind())) {
          list = helper.getNewsOfSpace(page.owner(), configuration.includeSubspaces(),
              configuration.importantOnly(), configuration.size());
          list.setRenderingType(NewsList.RenderingType.valueOf(configuration.rendering()));
        } else {
          list = helper.getConfiguredNews(1, configuration);
        }
        news.put(widget.id(), list);
      }
    }
    return news;
  }
}
