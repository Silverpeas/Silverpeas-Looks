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

import jakarta.ws.rs.core.MediaType;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobileWeatherForecastTest {

  @Test
  void usesCityTimeAndSkipsNightForecastsForTomorrow() throws Exception {
    Instant now = Instant.parse("2026-12-04T18:00:00Z");
    var data = new WeatherForecastData("OpenWeatherMap", """
        {"city":{"timezone":3600},"list":[
        {"dt":%d,"main":{"temp_min":5.2,"temp_max":8.7},
        "weather":[{"icon":"01n","description":"ciel dégagé"}]},
        {"dt":%d,"main":{"temp_min":1,"temp_max":2},"weather":[{"icon":"01n"}]},
        {"dt":%d,"main":{"temp_min":6,"temp_max":10},"weather":[{"icon":"02d"}]}]}
        """.formatted(now.getEpochSecond(), now.plusSeconds(8 * 3600).getEpochSecond(),
        now.plusSeconds(15 * 3600).getEpochSecond()), MediaType.APPLICATION_JSON_TYPE);
    var days = MobileWeatherForecast.days(data, now);
    assertEquals(2, days.size());
    assertEquals(new MobileWeatherForecast(0, 5, 9, 33, "ciel dégagé"), days.getFirst());
    assertEquals(new MobileWeatherForecast(1, 6, 10, 30, ""), days.getLast());
  }

  @Test
  void normalizesDailyProviders() throws Exception {
    var accuWeather = new WeatherForecastData("AccuWeather", """
        {"DailyForecasts":[{"Temperature":{"Minimum":{"Value":3},"Maximum":{"Value":7}},
        "Day":{"Icon":11,"IconPhrase":"Brouillard"}}]}
        """, MediaType.APPLICATION_JSON_TYPE);
    var yahoo = new WeatherForecastData("Yahoo", """
        {"forecasts":[{"low":3,"high":7,"code":21,"text":"Brouillard"}]}
        """, MediaType.APPLICATION_JSON_TYPE);
    var expected = new MobileWeatherForecast(0, 3, 7, 21, "Brouillard");
    assertEquals(expected, MobileWeatherForecast.days(accuWeather).getFirst());
    assertEquals(expected, MobileWeatherForecast.days(yahoo).getFirst());
  }

  @Test
  void emptyProviderResponseProducesNoForecast() throws Exception {
    assertTrue(MobileWeatherForecast.days(new WeatherForecastData("OpenWeatherMap", "",
        MediaType.APPLICATION_JSON_TYPE)).isEmpty());
  }
}
