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

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponseWrapper;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.web.rs.RESTWebService;
import org.silverpeas.core.web.rs.annotation.Authenticated;
import org.silverpeas.core.web.util.viewgenerator.html.GraphicElementFactory;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.looks.aurora.service.weather.MobileWeatherForecast;
import org.silverpeas.looks.aurora.service.weather.WeatherCache;
import org.silverpeas.looks.aurora.service.weather.WeatherServiceRequester;
import org.silverpeas.looks.aurora.service.weather.WeatherSettings;

import org.silverpeas.core.admin.user.model.User;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

@WebService
@Authenticated
@Path(HomepageMobileResource.RESOURCE_PATH)
@Produces(MediaType.APPLICATION_JSON)
public class HomepageMobileResource extends RESTWebService {

  static final String RESOURCE_PATH = "aurora/homepages";

  @Inject
  private WeatherSettings weatherSettings;
  @Inject
  private WeatherCache weatherCache;

  @GET
  @Path("weather")
  public Response weather(@QueryParam("city") String cityId) throws IOException {
    configureWeather();
    if (weatherSettings.getCities().stream().noneMatch(city -> city.getId().equals(cityId))) {
      throw new NotFoundException();
    }
    String service = weatherSettings.getService();
    var data = weatherCache.get(service + ":" + getLanguage() + ":" + cityId,
        () -> WeatherServiceRequester.getForService(service).request(cityId));
    return Response.ok(MobileWeatherForecast.days(data))
        .header("Cache-Control", "private, no-store")
        .build();
  }

  @GET
  @Path("skins/{skinId}")
  public Response skinHomepage(@PathParam("skinId") String skinId) throws IOException {
    var page = homepage("skins", skinId);
    var looks = ResourceLocator.getSettingBundle(
        "org.silverpeas.util.viewGenerator.settings.lookSettings");
    boolean installed = looks.keySet().stream().map(key -> looks.getString(key, ""))
        .filter(bundle -> bundle.endsWith("." + page.owner()))
        .anyMatch(bundle -> ResourceLocator.getSettingBundle(bundle)
            .getString("loginHomepage", "").endsWith("/look/jsp/Main.jsp"));
    if (!installed) {
      throw new NotFoundException();
    }
    var store = HomepageContentStore.forInstallation();
    store.initializeSkinHomepage(page.owner());
    return readHomepage(page, store);
  }

  @GET
  @Path("spaces/{spaceId}")
  public Response spaceHomepage(@PathParam("spaceId") String spaceId) throws IOException {
    var page = homepage("spaces", spaceId);
    if (!getOrganisationController().isSpaceAvailable(page.owner(), getUser().getId())) {
      throw new ForbiddenException();
    }
    if (getOrganisationController().getSpaceInstLightById(page.owner()) == null) {
      throw new NotFoundException();
    }
    return readHomepage(page, HomepageContentStore.forInstallation());
  }

  static HomepagePage homepage(String kind, String id) {
    try {
      return new HomepagePage(kind, id, null);
    } catch (IllegalArgumentException e) {
      throw new BadRequestException(e.getMessage());
    }
  }

  private Response readHomepage(HomepagePage basePage, HomepageContentStore store)
      throws IOException {
    var user = getUser();
    String userId = user.isAnonymous() ? null : user.getId();
    var page = store.pageForUser(basePage, userId);
    String language = getLanguage();
    var widgets = HomepageWidgets.visibleTo(HomepageWidgets.all(store, page, language), userId);
    return Response.ok(HomepageMobileView.render(page, store.readLayout(page), widgets,
        user, language, store, weatherDetails(widgets),
        widget -> renderExtension(page, language, widget, user)))
        .header("Cache-Control", "private, no-store")
        .build();
  }

  String renderExtension(HomepagePage page, String language, HomepageContentStore.Widget widget,
      User viewer) {
    // The JAX-RS request proxy does not implement ServletRequestWrapper.
    var request = new HttpServletRequestWrapper(getHttpServletRequest());
    var definition = HomepageWidgetExtensions.forPage(request.getServletContext(), page)
        .get(widget.type());
    if (definition == null) {
      return "";
    }

    var attributes = Map.of(
        "homepageKind", page.kind(),
        "homepageOwner", page.reference(),
        "homepageBaseOwner", page.owner(),
        "homepageLanguage", language,
        "auroraWidgetViewer", viewer,
        "auroraWidgetId", widget.id(),
        "auroraWidgetSettings", widget.getExtensionSettings());
    var previous = new HashMap<String, Object>();
    attributes.forEach((name, value) -> previous.put(name, request.getAttribute(name)));
    var output = new StringWriter();
    var writer = new PrintWriter(output);
    var response = new HttpServletResponseWrapper(getHttpServletResponse()) {
      @Override
      public PrintWriter getWriter() {
        return writer;
      }

      @Override
      public void flushBuffer() {
        writer.flush();
      }
    };
    try {
      attributes.forEach(request::setAttribute);
      request.getRequestDispatcher(definition.renderPage()).include(request, response);
      return output.toString();
    } catch (IOException | ServletException | RuntimeException e) {
      SilverLogger.getLogger(this).error("Could not render Aurora widget " + widget.id(), e);
      return "";
    } finally {
      previous.forEach((name, value) -> {
        if (value == null) {
          request.removeAttribute(name);
        } else {
          request.setAttribute(name, value);
        }
      });
    }
  }

  private HomepageMobileView.Weather weatherDetails(
      List<HomepageContentStore.Widget> widgets) {
    if (widgets.stream().noneMatch(widget -> widget.isEnabled() && "weather".equals(widget.type()))) {
      return null;
    }
    configureWeather();
    var cities = weatherSettings.getCities();
    if (cities.isEmpty()) {
      return null;
    }
    var labels = ResourceLocator.getLocalizationBundle(
        "org.silverpeas.looks.aurora.multilang.lookBundle", getLanguage());
    return new HomepageMobileView.Weather(cities,
        labels.getString("look.home.weather.today"),
        labels.getString("look.home.weather.tomorrow"),
        labels.getString("look.message.weatherUnvailable"));
  }

  private void configureWeather() {
    var look = GraphicElementFactory.getLookSettings(getUser().getUserPreferences().getLook());
    String file = look.getString("home.weather.settings", "");
    weatherSettings.setSettingsFile(file.isBlank() ? WeatherSettings.DEFAULT_SETTINGS : file);
  }

  @Override
  protected String getResourceBasePath() {
    return RESOURCE_PATH;
  }

  @Override
  public String getComponentId() {
    return null;
  }
}
