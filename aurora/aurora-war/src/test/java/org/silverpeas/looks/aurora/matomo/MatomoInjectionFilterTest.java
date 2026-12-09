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
package org.silverpeas.looks.aurora.matomo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MatomoInjectionFilterTest {

  private static final String MATOMO_SCRIPT = "<script>/* matomo */</script>";

  @Test
  void shouldNormalizeMatomoUrl() {
    assertEquals("https://matomo.fr/", MatomoInjectionFilter.normalizeMatomoUrl("https://matomo.fr"));
    assertEquals("https://matomo.fr/", MatomoInjectionFilter.normalizeMatomoUrl("https://matomo.fr/"));
    assertEquals("https://matomo.fr/stats/",
        MatomoInjectionFilter.normalizeMatomoUrl("https://matomo.fr/stats"));
    assertEquals("https://matomo.fr/stats/",
        MatomoInjectionFilter.normalizeMatomoUrl(" https://matomo.fr/stats/ "));
    assertEquals("//localhost:8080/",
        MatomoInjectionFilter.normalizeMatomoUrl("//localhost:8080"));
    assertEquals("//localhost:8080/",
        MatomoInjectionFilter.normalizeMatomoUrl("//localhost:8080/"));
  }

  @Test
  void shouldRejectInvalidMatomoUrl() {
    for (String url : new String[] {null, "", " ", "matomo.fr", "https://",
        "ftp://matomo.fr", "https://matomo.fr/?query=1", "https://matomo.fr/#fragment",
        "https://user@matomo.fr", "https://matomo.fr/invalid path"}) {
      assertNull(MatomoInjectionFilter.normalizeMatomoUrl(url), url);
    }
  }

  @Test
  void shouldInjectTheScriptOnceJustBeforeTheEndOfTheBodyOfAPage() {
    String page = """
        <html><head><script src="a.js"></script><script>init();</script></head>
        <body><p>content</p><script>run();</script></body></html>""";

    String result = MatomoInjectionFilter.injectScript(page, MATOMO_SCRIPT, false);

    assertEquals(page.replace("</body>", MATOMO_SCRIPT + "</body>"), result);
  }

  @Test
  void shouldInjectTheScriptBeforeTheLastEndOfBodyWhateverItsCase() {
    String page = """
        <HTML><BODY><script>const html = '<body></body>';</script></BODY></HTML>""";

    String result = MatomoInjectionFilter.injectScript(page, MATOMO_SCRIPT, false);

    assertEquals("""
        <HTML><BODY><script>const html = '<body></body>';</script>%s</BODY></HTML>"""
        .formatted(MATOMO_SCRIPT), result);
  }

  @Test
  void shouldAppendTheScriptOnceToTheBodyPartFragment() {
    String fragment = "<div id=\"body\"></div><script>a();</script><script>b();</script>";

    String result = MatomoInjectionFilter.injectScript(fragment, MATOMO_SCRIPT, true);

    assertEquals(fragment + MATOMO_SCRIPT, result);
  }

  @Test
  void shouldNotInjectTheScriptIntoAContentWithoutBody() {
    String fragment = "<div>content</div><script>a();</script>";

    String result = MatomoInjectionFilter.injectScript(fragment, MATOMO_SCRIPT, false);

    assertEquals(fragment, result);
  }
}
