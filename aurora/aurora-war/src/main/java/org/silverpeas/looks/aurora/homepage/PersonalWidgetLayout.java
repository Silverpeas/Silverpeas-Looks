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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;

/** Ordered widget identifiers for the two columns of one user's personal space. */
public record PersonalWidgetLayout(List<String> left, List<String> right, java.util.Map<String, Integer> limits,
    java.util.Map<String, String> feeds, java.util.Map<String, String> appTypes) {
  public static java.util.Set<String> inheritedWidgetTypes() {
    return java.util.Arrays.stream(settings().getString("personal.widget.inheritedTypes", "").split(","))
        .map(String::trim).filter(type -> !type.isEmpty()).collect(java.util.stream.Collectors.toSet());
  }

  static int maximumLimit() {
    return Math.max(1, settings().getInteger("personal.widget.limit.max", 100));
  }

  static int defaultLimit() {
    return Math.max(1, Math.min(maximumLimit(), settings().getInteger("personal.widget.limit.default", 5)));
  }

  private static org.silverpeas.kernel.bundle.SettingBundle settings() {
    return org.silverpeas.kernel.bundle.ResourceLocator.getSettingBundle("org.silverpeas.looks.aurora.settings.homepage");
  }

  public PersonalWidgetLayout(List<String> left, List<String> right, java.util.Map<String, Integer> limits,
      java.util.Map<String, String> feeds) {
    this(left, right, limits, feeds, java.util.Map.of());
  }
  public PersonalWidgetLayout(List<String> left, List<String> right, java.util.Map<String, Integer> limits) {
    this(left, right, limits, java.util.Map.of());
  }
  public PersonalWidgetLayout(List<String> left, List<String> right) {
    this(left, right, java.util.Map.of());
  }

  static int parseLimit(String value) {
    int limit = Integer.parseInt(value);
    if (limit < 1 || limit > maximumLimit()) throw new IllegalArgumentException("Invalid widget limit");
    return limit;
  }

  public PersonalWidgetLayout {
    left = List.copyOf(left);
    right = List.copyOf(right);
    limits = java.util.Map.copyOf(limits);
    feeds = java.util.Map.copyOf(feeds);
    appTypes = java.util.Map.copyOf(appTypes);
  }

  static Path file(Path root, String space, String user) {
    if (!space.matches("WA[0-9]+") || !user.matches("[0-9]+")) {
      throw new IllegalArgumentException("Invalid personal homepage owner");
    }
    return root.resolve("homepages").resolve("personalspaces").resolve(space + "-" + user + ".properties");
  }

  public static PersonalWidgetLayout load(Path root, String space, String user, String skin,
      List<String> available) throws IOException {
    Path file = file(root, space, user);
    if (Files.notExists(file)) {
      if (!skin.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("Invalid skin");
      Path legacy = root.resolve("personal-widget-layouts").resolve(skin).resolve(user + ".txt");
      var left = new ArrayList<String>();
      var right = new ArrayList<String>();
      if (Files.exists(legacy)) {
        var column = left;
        for (String id : Files.readAllLines(legacy)) {
          if (id.isEmpty()) column = right;
          else column.add(id);
        }
      } else {
        for (int i = 0; i < available.size(); i++) {
          (i % 2 == 0 ? left : right).add(available.get(i));
        }
      }
      new PersonalWidgetLayout(left, right).write(file, false);
    }
    var properties = new Properties();
    try (var reader = Files.newBufferedReader(file)) {
      properties.load(reader);
    }
    var seen = new HashSet<String>();
    var columns = new ArrayList<List<String>>();
    for (String name : List.of("left", "right")) {
      var column = new ArrayList<String>();
      for (int i = 0; properties.containsKey(name + "." + i); i++) {
        String id = properties.getProperty(name + "." + i);
        if (allowed(id, available) && seen.add(id)) column.add(id);
      }
      columns.add(column);
    }
    var appTypes = new java.util.HashMap<String, String>();
    var feeds = new java.util.HashMap<String, String>();
    var limits = new java.util.HashMap<String, Integer>();
    for (var column : columns) {
      for (String id : column) {
        String type = properties.getProperty("appType." + id);
        if (type != null) appTypes.put(id, type);
        String feed = properties.getProperty("feed." + id);
        if (feed != null) feeds.put(id, feed);
        String value = properties.getProperty("limit." + id);
        if (value != null) {
          limits.put(id, Math.max(1, Math.min(Integer.parseInt(value), maximumLimit())));
        }
      }
    }
    return new PersonalWidgetLayout(columns.get(0), columns.get(1), limits, feeds, appTypes);
  }

  public void save(Path root, String space, String user, List<String> available) throws IOException {
    var seen = new HashSet<String>();
    for (var column : List.of(left, right)) {
      for (String id : column) {
        if (!allowed(id, available) || !seen.add(id)) {
          throw new IllegalArgumentException("Unknown or duplicate widget");
        }
      }
    }
    write(file(root, space, user), true);
  }

  static boolean rssInstance(String id) {
    return id.matches("personal-rss-[1-9][0-9]{0,8}");
  }

  static boolean recentApps(String id) {
    return id.matches("recent-apps(?:-[1-9][0-9]{0,8})?");
  }

  private static boolean allowed(String id, List<String> available) {
    return available.contains(id) || (recentApps(id) && available.contains("recent-apps")) || (rssInstance(id) && available.contains("personal-rss"));
  }

  private void write(Path file, boolean replace) throws IOException {
    var properties = new Properties();
    for (int i = 0; i < left.size(); i++) properties.setProperty("left." + i, left.get(i));
    for (int i = 0; i < right.size(); i++) properties.setProperty("right." + i, right.get(i));
    appTypes.forEach((id, type) -> properties.setProperty("appType." + id, type));
    feeds.forEach((id, feed) -> properties.setProperty("feed." + id, feed));
    limits.forEach((id, limit) -> properties.setProperty("limit." + id, limit.toString()));
    Files.createDirectories(file.getParent());
    Path tmp = Files.createTempFile(file.getParent(), "widgets-", ".tmp");
    try {
      try (var writer = Files.newBufferedWriter(tmp)) {
        properties.store(writer, null);
      }
      if (replace) {
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } else {
        // Publish the complete initial layout only if no concurrent request saved one first.
        try {
          Files.createLink(file, tmp);
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
          // The caller reads the winning layout.
        }
      }
    } finally {
      Files.deleteIfExists(tmp);
    }
  }
}
