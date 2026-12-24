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

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Path;
import org.owasp.encoder.Encode;
import org.silverpeas.core.web.look.LookHelper;
import org.silverpeas.looks.aurora.LookAuroraHelper;
import org.silverpeas.looks.aurora.matomo.ContentResponseWrapper;

/** Extends the profile form only after the profile controller has selected its settings view. */
public class ProfileStartPageFilter implements Filter {
  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    var http = (HttpServletRequest) request;
    var session = http.getSession(false);
    if (!"MySettings".equals(request.getAttribute("View")) || session == null ||
        !(LookHelper.getLookHelper(session) instanceof LookAuroraHelper helper)) {
      chain.doFilter(request, response);
      return;
    }
    Path root = Path.of(System.getProperty("SILVERPEAS_DATA_HOME"));
    String user = helper.getUserId();
    String choice = request.getParameter("auroraStartPage");
    if (choice != null && "POST".equals(http.getMethod()) &&
        (http.getContextPath() + "/RMyProfil/jsp/UpdateMySettings").equals(
            request.getAttribute(RequestDispatcher.FORWARD_REQUEST_URI))) {
      if (!"general".equals(choice) && !"personal".equals(choice)) {
        ((HttpServletResponse) response).sendError(400);
        return;
      }
      PersonalDashboard.saveStartPage(root, user, choice);
    }
    var captured = new ContentResponseWrapper((HttpServletResponse) response);
    chain.doFilter(request, captured);
    var labels = helper.getLocalizedBundle();
    String row = renderRow(PersonalDashboard.startsOnPersonalPage(root, user),
        labels.getString("look.personal.startPage"), labels.getString("look.personal.startPage.general"),
        labels.getString("look.personal.startPage.personal"));
    response.getWriter().write(captured.toString().replace("<tr id=\"defaultSpace\">",
        row + "<tr id=\"defaultSpace\">"));
  }

  static String renderRow(boolean personal, String label, String generalLabel, String personalLabel) {
    return """
        <tr><td class="txtlibform"><label for="auroraStartPage">%s</label></td>
        <td><select id="auroraStartPage" name="auroraStartPage">
        <option value="general"%s>%s</option><option value="personal"%s>%s</option>
        </select></td></tr>
        """.formatted(Encode.forHtml(label), personal ? "" : " selected", Encode.forHtml(generalLabel),
            personal ? " selected" : "", Encode.forHtml(personalLabel));
  }
}
