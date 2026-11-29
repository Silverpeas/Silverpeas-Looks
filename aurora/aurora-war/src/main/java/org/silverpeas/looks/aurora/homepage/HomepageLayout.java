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

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** The ordered rows and widget zones of an Aurora homepage. */
public record HomepageLayout(List<Row> rows, Spacing rowGap, Spacing columnGap) {

  public enum Spacing { DEFAULT, TIGHT, COMFORTABLE, WIDE }

  public HomepageLayout(List<Row> rows) {
    this(rows, Spacing.DEFAULT, Spacing.DEFAULT);
  }

  public String getRowGap() {
    return rowGap.name();
  }

  public String getColumnGap() {
    return columnGap.name();
  }

  public static final HomepageLayout DEFAULT = new HomepageLayout(
      List.of(new Row(List.of(new Zone("main", 100)))));

  public enum Preset {
    SINGLE("Une colonne", "main:100"),
    EQUAL("Deux colonnes 50/50", "main:50,right:50"),
    WIDE_LEFT("Deux colonnes 70/30", "main:70,right:30"),
    WIDE_RIGHT("Deux colonnes 30/70", "main:30,right:70"),
    THREE("Trois colonnes", "main:34,middle:33,right:33"),
    BANNER_TWO("Bandeau et deux colonnes", "banner:100;main:50,right:50"),
    BANNER_THREE("Bandeau et trois colonnes", "banner:100;main:34,middle:33,right:33");

    private final String label;
    private final String definition;

    Preset(String label, String definition) {
      this.label = label;
      this.definition = definition;
    }

    public String getId() {
      return name();
    }

    public String getLabel() {
      return label;
    }

    String definition() {
      return definition;
    }

    public HomepageLayout getLayout() {
      return parse(definition);
    }
  }

  String definition() {
    String tracks = rows.stream().map(row -> row.zones().stream()
        .map(zone -> zone.id() + ":" + zone.width()).collect(Collectors.joining(",")))
        .collect(Collectors.joining(";"));
    if (rowGap == Spacing.DEFAULT && columnGap == Spacing.DEFAULT) {
      return tracks;
    }
    return tracks + "|" + rowGap.name() + "|" + columnGap.name();
  }

  static HomepageLayout parse(String definition) {
    String[] parts = definition.split("\\|", -1);
    if (parts.length != 1 && parts.length != 3) {
      throw new IllegalArgumentException("Invalid homepage layout spacing");
    }
    var rows = java.util.Arrays.stream(parts[0].split(";", -1)).map(row ->
        new Row(java.util.Arrays.stream(row.split(",", -1)).map(column -> {
          String[] zone = column.split(":", -1);
          if (zone.length != 2) {
            throw new IllegalArgumentException("Invalid homepage zone");
          }
          return new Zone(zone[0], Integer.parseInt(zone[1]));
        }).toList())).toList();
    return parts.length == 1 ? new HomepageLayout(rows)
        : new HomepageLayout(rows, Spacing.valueOf(parts[1]), Spacing.valueOf(parts[2]));
  }

  public List<String> getOrderedZoneIds() {
    return rows.stream().flatMap(row -> row.zones().stream()).map(Zone::id).toList();
  }

  public HomepageLayout {
    java.util.Objects.requireNonNull(rowGap);
    java.util.Objects.requireNonNull(columnGap);
    rows = List.copyOf(rows);
    if (rows.isEmpty()) {
      throw new IllegalArgumentException("A homepage layout must contain at least one row");
    }
    var identifiers = new HashSet<String>();
    for (Row row : rows) {
      for (Zone zone : row.zones()) {
        if (!identifiers.add(zone.id())) {
          throw new IllegalArgumentException("Duplicate homepage zone: " + zone.id());
        }
      }
    }
  }

  public List<Row> getRows() {
    return rows;
  }

  public Set<String> getZoneIds() {
    return rows.stream().flatMap(row -> row.zones().stream()).map(Zone::id)
        .collect(Collectors.toUnmodifiableSet());
  }

  public record Row(List<Zone> zones) {

    public List<Zone> getZones() {
      return zones;
    }

    public String getTracks() {
      return zones.stream().map(zone -> "minmax(0," + zone.width() + "fr)")
          .collect(Collectors.joining(" "));
    }

    public Row {
      zones = List.copyOf(zones);
      if (zones.isEmpty() || zones.stream().mapToInt(Zone::width).sum() != 100) {
        throw new IllegalArgumentException("Homepage row widths must add up to 100");
      }
    }
  }

  public record Zone(String id, int width) {

    public String getId() {
      return id;
    }

    public Zone {
      HomepagePage.validateIdentifier(id);
      if (width < 1 || width > 100) {
        throw new IllegalArgumentException("Invalid homepage zone width");
      }
    }
  }
}
