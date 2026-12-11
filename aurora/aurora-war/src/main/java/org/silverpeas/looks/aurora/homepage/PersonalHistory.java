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

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.silverstatistics.access.service.StatisticService;

public final class PersonalHistory {
  private PersonalHistory() {
  }

  public static Map<String, String> recentReads(UserDetail user, int maximum) {
    var links = new LinkedHashMap<String, String>();
    var history = StatisticService.get().getLastHistoryOfObjectsForUser(user.getId(), 1,
        "Publication", maximum);
    for (var entry : history) {
      var ref = entry.getResourceReference();
      var publication = PublicationService.get().getDetail(new PublicationPK(ref.getId(),
          ref.getComponentName()));
      if (publication != null && publication.canBeAccessedBy(user)) {
        links.put(publication.getPermalink(), publication.getTitle());
      }
    }
    return links;
  }

  public static Map<String, String> recentApplications(UserDetail user, String type, int maximum)
      throws SQLException {
    var links = new LinkedHashMap<String, String>();
    String sql = """
        SELECT componentId FROM (
          SELECT componentId, dateStat FROM SB_Stat_Access WHERE userId = ?
          UNION ALL
          SELECT componentId, dateStat FROM SB_Stat_AccessCumul WHERE userId = ?
        ) accesses GROUP BY componentId ORDER BY MAX(dateStat) DESC, componentId
        """;
    var organization = OrganizationController.get();
    try (var connection = DBUtil.openConnection(); var query = connection.prepareStatement(sql)) {
      int userId = Integer.parseInt(user.getId());
      query.setInt(1, userId);
      query.setInt(2, userId);
      try (var rows = query.executeQuery()) {
        while (links.size() < maximum && rows.next()) {
          String id = rows.getString(1);
          if (!organization.isComponentAvailableToUser(id, user.getId())) continue;
          var app = organization.getComponentInst(id);
          if (app != null && (type == null || type.isEmpty() || type.equals(app.getName()))) {
            links.put(app.getPermalink(), app.getLabel(user.getUserPreferences().getLanguage()));
          }
        }
      }
    }
    return links;
  }

  public static Map<String, String> frequentSpaces(UserDetail user, int maximum) throws SQLException {
    var links = new LinkedHashMap<String, String>();
    String sql = """
        SELECT spaceId FROM (
          SELECT spaceId, countAccess FROM SB_Stat_Access WHERE userId = ?
          UNION ALL
          SELECT spaceId, countAccess FROM SB_Stat_AccessCumul WHERE userId = ?
        ) accesses GROUP BY spaceId ORDER BY SUM(countAccess) DESC, spaceId
        """;
    try (var connection = DBUtil.openConnection(); var query = connection.prepareStatement(sql)) {
      int userId = Integer.parseInt(user.getId());
      query.setInt(1, userId);
      query.setInt(2, userId);
      var organization = OrganizationController.get();
      try (var rows = query.executeQuery()) {
        while (links.size() < maximum && rows.next()) {
          String id = rows.getString(1);
          if (!id.matches("(?:WA)?[0-9]+")) continue;
          var space = organization.getSpaceInstById(id);
          if (space != null && !space.isRemoved() && !space.isPersonalSpace() && space.canBeAccessedBy(user)) {
            links.put(space.getPermalink(), space.getName(user.getUserPreferences().getLanguage()));
          }
        }
      }
    }
    return links;
  }
}
