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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public final class PersonalDashboard {
  private PersonalDashboard() {
  }

  /** Returns the visible selection, or null once the POST response has been sent. */
  public static List<HomepageContentStore.Widget> prepare(HttpServletRequest request,
      HttpServletResponse response, String user, String skin,
      List<HomepageContentStore.Widget> widgets) throws IOException {
    var manager = org.silverpeas.core.admin.space.PersonalSpaceManager.get();
    String space = manager.getOrCreatePersonalSpace(
        org.silverpeas.core.admin.user.model.User.getCurrentRequester()).getId();
    return prepare(request, response, user, space, skin, widgets);
  }

  private static Path preferenceFile(Path root, String user) {
    if (!user.matches("[0-9]+")) throw new IllegalArgumentException("Invalid user");
    return root.resolve("homepages/personalspaces/preferences").resolve(user + ".personal");
  }

  public static boolean startsOnPersonalPage(Path root, String user) {
    return java.nio.file.Files.isRegularFile(preferenceFile(root, user));
  }

  static void saveStartPage(Path root, String user, String choice) throws IOException {
    Path file = preferenceFile(root, user);
    switch (choice) {
      case "general" -> java.nio.file.Files.deleteIfExists(file);
      case "personal" -> {
        java.nio.file.Files.createDirectories(file.getParent());
        try {
          java.nio.file.Files.createFile(file);
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
          // The same preference has already been saved.
        }
      }
      default -> throw new IllegalArgumentException("Invalid homepage choice");
    }
  }

  static List<HomepageContentStore.Widget> prepare(HttpServletRequest request,
      HttpServletResponse response, String user, String space, String skin,
      List<HomepageContentStore.Widget> widgets) throws IOException {
    Path root = Path.of(System.getProperty("SILVERPEAS_DATA_HOME"));
    var catalog = widgets.stream().filter(HomepageContentStore.Widget::isEnabled).toList();
    var available = catalog.stream().map(HomepageContentStore.Widget::id).toList();
    var session = request.getSession();
    String token;
    synchronized (session) {
      token = (String) session.getAttribute("Aurora.personalLayoutToken");
      if (token == null) {
        token = UUID.randomUUID().toString();
        session.setAttribute("Aurora.personalLayoutToken", token);
      }
    }
    var types = new java.util.LinkedHashMap<String, String>();
    if (available.contains("recent-apps")) {
      String language = org.silverpeas.core.admin.user.model.UserDetail.getCurrentRequester()
          .getUserPreferences().getLanguage();
      org.silverpeas.core.admin.component.model.WAComponent.getAll().stream()
          .sorted(java.util.Comparator.comparing(app -> app.getLabel(language)))
          .forEach(app -> types.put(app.getName(), app.getLabel(language)));
    }
    request.setAttribute("applicationTypes", types);
    if ("POST".equals(request.getMethod())) {
      if (!token.equals(request.getParameter("personalToken"))) {
        response.sendError(403);
        return null;
      }
      String[] left = request.getParameterValues("left");
      String[] right = request.getParameterValues("right");
      try {
        var limits = new java.util.HashMap<String, Integer>();
        for (var widget : catalog) {
          String value = request.getParameter("limit." + widget.id());
          if (value != null && List.of("events", "publications", "bookmarks", "notifications", "subscriptions",
              "recent-reads", "frequent-spaces").contains(widget.type())) {
            limits.put(widget.id(), PersonalWidgetLayout.parseLimit(value));
          }
        }
        var appTypes = new java.util.HashMap<String, String>();
        var feeds = new java.util.HashMap<String, String>();
        for (String[] column : new String[][] { left, right }) {
          if (column == null) continue;
          for (String id : column) {
            if (PersonalWidgetLayout.recentApps(id)) {
              String type = request.getParameter("appType." + id);
              if (type != null && !types.containsKey(type)) throw new IllegalArgumentException();
              if (type != null) appTypes.put(id, type);
              String limit = request.getParameter("limit." + id);
              if (limit != null) limits.put(id, PersonalWidgetLayout.parseLimit(limit));
              continue;
            }
            if (!id.equals("personal-rss") && !PersonalWidgetLayout.rssInstance(id)) continue;
            String source = request.getParameter("feed." + id);
            if (source != null && source.matches("rssAgregator[0-9]+:[0-9]+")) feeds.put(id, source);
            else if (!id.equals("personal-rss") || source != null) throw new IllegalArgumentException();
            String limit = request.getParameter("limit." + id);
            if (limit != null) limits.put(id, PersonalWidgetLayout.parseLimit(limit));
          }
        }
        new PersonalWidgetLayout(left == null ? List.of() : List.of(left),
            right == null ? List.of() : List.of(right), limits, feeds, appTypes).save(root, space, user, available);
      } catch (IllegalArgumentException ex) {
        response.sendError(400);
        return null;
      }
      response.sendRedirect(request.getContextPath() + "/look/jsp/PersonalHomepage.jsp");
      return null;
    }
    var layout = PersonalWidgetLayout.load(root, space, user, skin, available);
    request.setAttribute("personalDefaultLimit", PersonalWidgetLayout.defaultLimit());
    request.setAttribute("personalLimitMax", PersonalWidgetLayout.maximumLimit());
    request.setAttribute("personalLimits", layout.limits());
    var byId = catalog.stream().collect(Collectors.toMap(HomepageContentStore.Widget::id, w -> w));
    var chosen = new java.util.HashSet<>(layout.left());
    chosen.addAll(layout.right());
    request.setAttribute("personalToken", token);
    request.setAttribute("personalColumns", List.of(layout.left(), layout.right()));
    request.setAttribute("personalAvailable", available.stream().filter(id -> !chosen.contains(id)).toList());
    request.setAttribute("personalCatalog", byId);
    request.setAttribute("personalFeeds", layout.feeds());
    request.setAttribute("personalAppTypes", layout.appTypes());
    var instances = new java.util.HashMap<>(byId);
    for (String id : chosen) {
      if (PersonalWidgetLayout.recentApps(id)) instances.put(id, byId.get("recent-apps"));
      if (PersonalWidgetLayout.rssInstance(id)) instances.put(id, byId.get("personal-rss"));
    }
    request.setAttribute("personalWidgets", instances);
    if (available.contains("personal-rss")) prepareFeeds(request, user);
    return catalog.stream().filter(w -> chosen.contains(w.id())).toList();
  }

  private static void prepareFeeds(HttpServletRequest request, String user) {
    var names = new java.util.LinkedHashMap<String, String>();
    var items = new java.util.HashMap<String, List<org.silverpeas.components.rssaggregator.model.RSSItem>>();
    var space = org.silverpeas.core.admin.space.PersonalSpaceManager.get().getPersonalSpace(user);
    if (space != null) {
      for (var app : space.getAllComponentsInst()) {
        if (!"rssAgregator".equals(app.getName())) continue;
        var config = new HomepageContentStore.RssConfiguration(app.getId(), "aggregate");
        var appTypes = new java.util.HashMap<String, String>();
        var feeds = org.silverpeas.looks.aurora.LookAuroraHelper.readConfiguredRSSFeeds(config, user);
        if (feeds == null) continue;
        for (var channel : feeds.getChannels()) {
          String key = app.getId() + ":" + channel.getPK().getId();
          String title = channel.getFeed() == null ? null : channel.getFeed().getTitle();
          names.put(key, title == null || title.isBlank() ? channel.getUrl() : title);
        }
        for (var item : feeds.getAggregatedItems()) {
          String key = app.getId() + ":" + item.getChannelId();
          items.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(item);
        }
      }
    }
    request.setAttribute("personalFeedNames", names);
    request.setAttribute("personalFeedItems", items);
  }
}
