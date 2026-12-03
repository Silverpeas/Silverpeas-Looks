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

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.User;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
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

  private static HomepageContentStore.Content content(String title, String html, String zone,
      boolean enabled) {
    return new HomepageContentStore.Content(title, html, "",
        new HomepageContentStore.Layout(zone, 0, enabled));
  }
}
