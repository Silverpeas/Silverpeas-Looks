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

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

/** Read-only HTML fragments that can be displayed independently of Aurora's desktop scripts. */
public record HomepageMobileView(String kind, String owner, List<Row> rows) {

  private static final PolicyFactory FRAGMENT_POLICY = Sanitizers.FORMATTING
      .and(Sanitizers.BLOCKS)
      .and(new HtmlPolicyBuilder()
          .allowUrlProtocols("http", "https", "mailto")
          .allowElements("a", "img", "table", "thead", "tbody", "tfoot", "tr", "th", "td")
          .allowAttributes("href").onElements("a")
          .allowAttributes("src", "alt").onElements("img")
          .toFactory());

  static HomepageMobileView render(HomepagePage page, HomepageLayout layout,
      List<HomepageContentStore.Widget> widgets) {
    var byZone = new LinkedHashMap<String, List<Widget>>();
    layout.getOrderedZoneIds().forEach(zone -> byZone.put(zone, new ArrayList<>()));
    var firstZone = byZone.firstEntry().getValue();
    for (var widget : widgets) {
      if (!widget.isEnabled()) {
        continue;
      }
      String html = renderFragment(widget);
      if (!html.isBlank()) {
        byZone.getOrDefault(widget.getZone(), firstZone)
            .add(new Widget(widget.id(), widget.type(), widget.getTitle(), html));
      }
    }
    var rows = layout.rows().stream().map(row -> new Row(row.zones().stream()
        .map(zone -> new Zone(zone.id(), zone.width(), List.copyOf(byZone.get(zone.id()))))
        .toList())).toList();
    return new HomepageMobileView(page.kind(), page.owner(), rows);
  }

  private static String renderFragment(HomepageContentStore.Widget widget) {
    String html = switch (widget.type()) {
      case "html" -> widget.getHtml();
      case "shortcuts" -> widget.shortcutsConfiguration().entries().stream()
          .map(link -> "<li><a href=\"" + escape(link.url()) + "\">"
              + escape(link.label()) + "</a></li>")
          .collect(Collectors.joining("", "<ul>", "</ul>"));
      default -> "";
    };
    return FRAGMENT_POLICY.sanitize(html);
  }

  private static String escape(String text) {
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;");
  }

  public record Row(List<Zone> zones) {
  }

  public record Zone(String id, int width, List<Widget> widgets) {
  }

  public record Widget(String id, String type, String title, String html) {
  }
}
