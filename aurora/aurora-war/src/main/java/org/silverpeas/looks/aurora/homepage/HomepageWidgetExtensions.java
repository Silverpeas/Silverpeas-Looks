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

import jakarta.servlet.ServletContext;
import org.silverpeas.kernel.logging.SilverLogger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/** Widget definitions contributed by WARs assembled into the Silverpeas web application. */
public final class HomepageWidgetExtensions {
  private static final String DIRECTORY = "/WEB-INF/aurora/widgets/";
  private static final String CACHE_KEY = HomepageWidgetExtensions.class.getName();
  private static final String TYPE_PREFIX = "addon-";

  private HomepageWidgetExtensions() {
  }

  public static Map<String, Definition> forPage(ServletContext context, HomepagePage page) {
    if (context == null) {
      return Map.of();
    }
    var definitions = new TreeMap<String, Definition>();
    installed(context).forEach((type, definition) -> {
      if (definition.kinds().contains(page.kind())) {
        definitions.put(type, definition);
      }
    });
    return Collections.unmodifiableMap(definitions);
  }

  private static Map<String, Definition> installed(ServletContext context) {
    synchronized (context) {
      if (context.getAttribute(CACHE_KEY) instanceof Registry registry) {
        return registry.definitions();
      }
      var registry = new Registry(discover(context));
      context.setAttribute(CACHE_KEY, registry);
      return registry.definitions();
    }
  }

  static Map<String, Definition> discover(ServletContext context) {
    var paths = context.getResourcePaths(DIRECTORY);
    var definitions = new TreeMap<String, Definition>();
    if (paths == null) {
      return Collections.unmodifiableMap(definitions);
    }
    for (String path : paths.stream().sorted().toList()) {
      if (!path.endsWith(".properties")) {
        continue;
      }
      try (var stream = context.getResourceAsStream(path)) {
        if (stream == null) {
          throw new IOException("Missing widget descriptor");
        }
        var properties = new Properties();
        properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        String id = path.substring(DIRECTORY.length(), path.length() - ".properties".length());
        var definition = definition(id, properties);
        if (context.getResource(definition.renderPage()) == null ||
            !definition.editorPage().isEmpty() && context.getResource(definition.editorPage()) == null) {
          throw new IllegalArgumentException("Missing widget JSP");
        }
        definitions.put(definition.type(), definition);
      } catch (IOException | IllegalArgumentException e) {
        SilverLogger.getLogger(HomepageWidgetExtensions.class)
            .warn("Invalid Aurora widget descriptor: " + path + " (" + e.getMessage() + ")");
      }
    }
    return Collections.unmodifiableMap(definitions);
  }

  static Definition definition(String id, Properties properties) {
    if (!id.matches("[a-z][a-z0-9]*(?:-[a-z0-9]+)+") || id.length() > 64) {
      throw new IllegalArgumentException("Expected a namespaced widget identifier");
    }
    String title = properties.getProperty("title", "").strip();
    String category = properties.getProperty("category", "content");
    var kinds = words(properties, "kinds", "skins spaces", "skins|spaces", 2);
    var zones = words(properties, "zones", "", "[A-Za-z0-9][A-Za-z0-9_-]{0,79}", 30);
    var fields = words(properties, "fields", "", "[a-z][a-zA-Z0-9_-]{0,39}", 20);
    if (title.isEmpty() || title.length() > 200 ||
        !List.of("content", "community", "services").contains(category) || kinds.isEmpty()) {
      throw new IllegalArgumentException("Invalid widget title, category or page kinds");
    }
    String directory = "/WEB-INF/aurora/widget-views/" + id + "/";
    return new Definition(TYPE_PREFIX + id, category, kinds, zones, fields,
        jsp(properties, "render", directory, false), jsp(properties, "editor", directory, true),
        properties.stringPropertyNames().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
            key -> key, properties::getProperty)));
  }

  private static List<String> words(Properties properties, String key, String fallback,
      String pattern, int limit) {
    String value = properties.getProperty(key, fallback).strip();
    var words = value.isEmpty() ? List.<String>of()
        : Arrays.stream(value.split("\\s+")).distinct().toList();
    if (words.size() > limit || words.stream().anyMatch(word -> !word.matches(pattern))) {
      throw new IllegalArgumentException("Invalid widget property: " + key);
    }
    return words;
  }

  private static String jsp(Properties properties, String key, String directory, boolean optional) {
    String file = properties.getProperty(key, "").strip();
    if (optional && file.isEmpty()) {
      return "";
    }
    if (!file.matches("[A-Za-z0-9_-]+[.]jsp")) {
      throw new IllegalArgumentException("Invalid widget JSP: " + key);
    }
    return directory + file;
  }

  public static boolean isExtension(String type) {
    return type.startsWith(TYPE_PREFIX);
  }

  static boolean isInstanceId(String widget) {
    return widget != null && widget.matches("addon-[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
  }

  static void validateInstanceId(String widget) {
    if (!isInstanceId(widget)) {
      throw new IllegalArgumentException("Invalid extension widget instance identifier");
    }
  }

  private record Registry(Map<String, Definition> definitions) {
  }

  public record Definition(String type, String category, List<String> kinds, List<String> zones,
      List<String> fields, String renderPage, String editorPage, Map<String, String> labels) {
    public String getRenderPage() {
      return renderPage;
    }

    String label(String key, String language, String fallback) {
      String locale = language.toLowerCase(java.util.Locale.ROOT);
      String value = labels.getOrDefault(key + "." + locale,
          labels.getOrDefault(key + "." + locale.split("-", 2)[0],
              labels.getOrDefault(key, fallback))).strip();
      return value.isEmpty() || value.length() > 200 ? fallback : value;
    }

    String title(String language) {
      return label("title", language, labels.get("title").strip());
    }

    List<String> availableZones(List<String> layoutZones) {
      return zones.isEmpty() ? layoutZones : layoutZones.stream().filter(zones::contains).toList();
    }
  }
}
