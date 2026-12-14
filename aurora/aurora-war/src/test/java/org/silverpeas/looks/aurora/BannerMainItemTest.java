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
package org.silverpeas.looks.aurora;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BannerMainItemTest {
  @Test
  void directLinksNeverUseMegaMenusAndDynamicEntriesKeepTheSkinStyle() {
    for (boolean global : new boolean[]{true, false}) {
      for (boolean mega : new boolean[]{true, false}) {
        var direct = new BannerMainItem(null, "direct", global, mega);
        assertFalse(direct.isDynamic());
        assertFalse(direct.isMegaMenu());
        var dynamic = new BannerMainItem(null, "dynamic", global, mega);
        assertTrue(dynamic.isDynamic());
        assertEquals(mega, dynamic.isMegaMenu());
        var inherited = new BannerMainItem(null, "inherit", global, mega);
        assertEquals(global, inherited.isDynamic());
        assertEquals(global && mega, inherited.isMegaMenu());
      }
    }
  }
}
