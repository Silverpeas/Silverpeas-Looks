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
package org.silverpeas.looks.aurora.service.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Weather data shared with mobile clients, independent of the configured provider. */
public record MobileWeatherForecast(int day, long min, long max, int icon, String description) {

  private static final ObjectMapper JSON = new ObjectMapper();

  public static List<MobileWeatherForecast> days(WeatherForecastData data) throws IOException {
    return days(data, Instant.now());
  }

  static List<MobileWeatherForecast> days(WeatherForecastData data, Instant now) throws IOException {
    if (data.getData().isBlank()) {
      return List.of();
    }
    JsonNode root = JSON.readTree(data.getData());
    return switch (data.getWeatherService()) {
      case "OpenWeatherMap" -> hourly(root, now);
      case "AccuWeather" -> daily(root.path("DailyForecasts"), true);
      case "Yahoo" -> daily(root.path("forecasts"), false);
      default -> List.of();
    };
  }

  private static List<MobileWeatherForecast> hourly(JsonNode root, Instant now) {
    var forecasts = new ArrayList<MobileWeatherForecast>();
    var offset = ZoneOffset.ofTotalSeconds(root.path("city").path("timezone").asInt());
    LocalDate today = now.atOffset(offset).toLocalDate();
    for (JsonNode entry : root.path("list")) {
      var date = Instant.ofEpochSecond(entry.path("dt").asLong()).atOffset(offset);
      int day = date.toLocalDate().equals(today) ? 0
          : date.toLocalDate().equals(today.plusDays(1)) ? 1 : -1;
      if (day < 0 || (day == 1 && date.getHour() < 8) ||
          (!forecasts.isEmpty() && forecasts.getLast().day() == day)) {
        continue;
      }
      var conditions = entry.path("weather").path(0);
      var temperature = entry.path("main");
      add(forecasts, day, temperature.path("temp_min"), temperature.path("temp_max"),
          openWeatherIcon(conditions.path("icon").asText()), conditions.path("description"));
      if (day == 1) {
        break;
      }
    }
    return forecasts;
  }

  private static List<MobileWeatherForecast> daily(JsonNode days, boolean accuWeather) {
    var forecasts = new ArrayList<MobileWeatherForecast>();
    for (int day = 0; day < Math.min(2, days.size()); day++) {
      var entry = days.path(day);
      if (accuWeather) {
        var conditions = entry.path("Day");
        var temperature = entry.path("Temperature");
        add(forecasts, day, temperature.path("Minimum").path("Value"),
            temperature.path("Maximum").path("Value"),
            accuWeatherIcon(conditions.path("Icon").asInt()), conditions.path("IconPhrase"));
      } else {
        add(forecasts, day, entry.path("low"), entry.path("high"), entry.path("code").asInt(3200),
            entry.path("text"));
      }
    }
    return forecasts;
  }

  private static void add(List<MobileWeatherForecast> forecasts, int day, JsonNode min,
      JsonNode max, int icon, JsonNode description) {
    if (min.isNumber() && max.isNumber()) {
      forecasts.add(new MobileWeatherForecast(day, Math.round(min.asDouble()),
          Math.round(max.asDouble()), icon >= 0 && icon <= 47 ? icon : 3200,
          description.asText()));
    }
  }

  private static int openWeatherIcon(String icon) {
    return switch (icon) {
      case "01d" -> 32;
      case "01n" -> 33;
      case "02d" -> 30;
      case "02n" -> 29;
      case "03d", "03n", "04d", "04n" -> 26;
      case "09d", "09n" -> 9;
      case "10d", "10n" -> 12;
      case "11d", "11n" -> 4;
      case "13d", "13n" -> 16;
      case "50d", "50n" -> 21;
      default -> 3200;
    };
  }

  private static int accuWeatherIcon(int icon) {
    return switch (icon) {
      case 1, 2 -> 32;
      case 3, 4, 5 -> 30;
      case 6 -> 28;
      case 7, 8 -> 26;
      case 11 -> 21;
      case 12, 13, 14, 18, 39, 40 -> 12;
      case 15, 16, 17, 41, 42 -> 4;
      case 19, 20, 21, 22, 23, 24, 29, 43, 44 -> 16;
      case 25, 26 -> 10;
      case 30 -> 36;
      case 31 -> 25;
      case 32 -> 23;
      case 33, 34 -> 33;
      case 35, 36, 37, 38 -> 29;
      default -> 3200;
    };
  }
}
