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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HomepageWidgetExtensionsTest {
  private static final String DESCRIPTORS = "/WEB-INF/aurora/widgets/";
  private static final String VIEWS = "/WEB-INF/aurora/widget-views/";

  @TempDir
  Path root;

  @Test
  void discoversTwoWidgetsInTheSameApplicationAndFiltersByPageKind() throws Exception {
    var context = mock(ServletContext.class);
    String links = DESCRIPTORS + "acme-links.properties";
    String notices = DESCRIPTORS + "acme-notices.properties";
    when(context.getResourcePaths(DESCRIPTORS)).thenReturn(Set.of(links, notices));
    when(context.getResourceAsStream(links)).thenAnswer(call -> descriptor("""
        title=Links
        title.fr=Liens utiles
        category=services
        fields=label
        zones=main right
        render=view.jsp
        editor=edit.jsp
        """));
    when(context.getResourceAsStream(notices)).thenAnswer(call -> descriptor("""
        title=Notices
        kinds=spaces
        render=view.jsp
        """));
    for (String view : List.of("acme-links/view.jsp", "acme-links/edit.jsp", "acme-notices/view.jsp")) {
      when(context.getResource(VIEWS + view)).thenReturn(URI.create("file:/app" + VIEWS + view).toURL());
    }

    var skin = HomepageWidgetExtensions.forPage(context, new HomepagePage("skins", "waves"));
    assertEquals(Set.of("addon-acme-links"), skin.keySet());
    var definition = skin.get("addon-acme-links");
    assertEquals("Liens utiles", definition.title("fr-CA"));
    assertEquals("Links", definition.title("en"));
    assertEquals(List.of("right", "main"), definition.availableZones(List.of("right", "banner", "main")));
    assertEquals(VIEWS + "acme-links/edit.jsp", definition.editorPage());
    var space = HomepageWidgetExtensions.forPage(context, new HomepagePage("spaces", "1"));
    assertEquals(Set.of("addon-acme-links", "addon-acme-notices"), space.keySet());
  }

  @Test
  void rejectsJspPathsOutsideTheWidgetDirectory() {
    var properties = new Properties();
    properties.setProperty("title", "Links");
    properties.setProperty("render", "../other/view.jsp");
    assertThrows(IllegalArgumentException.class,
        () -> HomepageWidgetExtensions.definition("acme-links", properties));
  }

  @Test
  void savesSettingsPerWidgetAndDetectsStaleEdits() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "waves");
    var properties = new Properties();
    properties.setProperty("title", "Links");
    properties.setProperty("render", "view.jsp");
    properties.setProperty("fields", "label");
    properties.setProperty("zones", "main");
    var definition = HomepageWidgetExtensions.definition("acme-links", properties);
    String first = "addon-" + UUID.randomUUID();
    String second = "addon-" + UUID.randomUUID();

    assertThrows(IllegalArgumentException.class, () -> store.saveExtensionWidget(page, first, "fr",
        definition, "Links", "right", Map.of(), ""));
    assertThrows(IllegalArgumentException.class, () -> store.saveExtensionWidget(page, first, "fr",
        definition, "Links", "main", Map.of("undeclared", "value"), ""));
    store.saveExtensionWidget(page, first, "fr", definition, "Links", "main",
        Map.of("label", "Documentation"), "", false);
    store.saveExtensionWidget(page, second, "fr", definition, "More links", "main",
        Map.of("label", "Support"), "");
    var reloaded = new HomepageContentStore(root);
    var widget = reloaded.readWidget(page, first, "fr");
    assertTrue(widget.isExtension());
    assertFalse(widget.isTitleVisible());
    assertEquals("Links", widget.getTitle());
    assertTrue(reloaded.readWidget(page, second, "fr").isTitleVisible());
    assertEquals("addon-acme-links", widget.type());
    assertEquals(Map.of("label", "Documentation"), widget.getExtensionSettings());
    assertEquals(Map.of("label", "Support"),
        reloaded.readWidget(page, second, "fr").getExtensionSettings());

    reloaded.saveExtensionWidget(page, first, "fr", definition, "Links", "main",
        Map.of("label", "Guide"), widget.getRevision());
    assertThrows(ConcurrentModificationException.class, () -> reloaded.saveExtensionWidget(
        page, first, "fr", definition, "Links", "main", Map.of("label", "Stale"),
        widget.getRevision()));
    var updated = reloaded.readWidget(page, first, "fr");
    reloaded.deleteWidget(page, first, "fr", updated.getRevision());
    assertTrue(reloaded.deletedWidgets(page).contains(first));
    assertThrows(ConcurrentModificationException.class, () -> reloaded.saveExtensionWidget(
        page, first, "fr", definition, "Links", "main", Map.of(), updated.getRevision()));
  }

  private static ByteArrayInputStream descriptor(String text) {
    return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
  }
}
