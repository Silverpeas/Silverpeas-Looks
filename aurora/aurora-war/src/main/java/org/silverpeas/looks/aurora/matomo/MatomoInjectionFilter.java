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

import org.silverpeas.core.web.look.LookHelper;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;

import jakarta.inject.Inject;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Servlet {@link Filter} responsible for injecting the Matomo tracking script into generated JSP
 * pages.
 * <p>
 * The script is dynamically built using a Silverpeas template and enriched with contextual
 * information such as the current user, space and component identifiers.
 * </p>
 * <p>
 * The injection is performed just before the closing {@code </body>} tag of the HTML response.
 * </p>
 * <p>
 * The tracking never prevents Silverpeas from working: any error in it (configuration, detection
 * of the content viewed, building or injection of the script) is logged and the request is then
 * served without tracking. Only the errors of the request processing itself are propagated.
 * </p>
 */
public class MatomoInjectionFilter implements Filter {

  @Inject
  private TrackableContentProvider contentProvider;

  // Configuration settings related to Matomo integration.
  private SettingBundle settings;
  private String matomoUrl;

  @Override
  public void init(FilterConfig filterConfig) throws ServletException {
    Filter.super.init(filterConfig);
    try {
      this.settings =
          ResourceLocator.getSettingBundle("org.silverpeas.statistics.settings.matomo");
      if (settings.getBoolean("matomo.enable")) {
        matomoUrl = normalizeMatomoUrl(settings.getString("matomo.url", ""));
        if (matomoUrl == null) {
          SilverLogger.getLogger(this)
              .warn("Invalid matomo.url configuration; Matomo tracking disabled");
        }
      }
    } catch (RuntimeException e) {
      matomoUrl = null;
      SilverLogger.getLogger(this)
          .error("Matomo configuration cannot be read; Matomo tracking disabled", e);
    }
  }

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {

    // If Matomo tracking is disabled, continue without wrapping the response.
    if (matomoUrl == null) {
      chain.doFilter(request, response);
      return;
    }

    HttpServletRequest httpReq = (HttpServletRequest) request;
    Optional<TrackedPage> trackedPage = getTrackedPage(httpReq);
    if (trackedPage.isEmpty()) {
      chain.doFilter(request, response);
      return;
    }

    // Wrap the response to capture the generated HTML content.
    ContentResponseWrapper responseWrapper =
        new ContentResponseWrapper((HttpServletResponse) response);
    chain.doFilter(request, responseWrapper);

    String content = withTrackingScript(responseWrapper.toString(), httpReq, trackedPage.get());

    // Write the content back to the original response output stream.
    byte[] bytes = content.getBytes(response.getCharacterEncoding());
    response.setContentLength(bytes.length);
    response.getOutputStream().write(bytes);
  }

  /**
   * Gets the page to track for the specified request, if any: either the body part of the look,
   * or a page in which a trackable content is viewed. If the page cannot be determined, the error
   * is logged and the request isn't tracked.
   * @param request the incoming request.
   * @return optionally the page to track.
   */
  private Optional<TrackedPage> getTrackedPage(HttpServletRequest request) {
    try {
      boolean isBodyPart = request.getRequestURI().contains(settings.getString("bodypart.jsp"));
      TrackableContent content = contentProvider.get(request);
      return isBodyPart || content.isContent() ?
          Optional.of(new TrackedPage(content, isBodyPart)) :
          Optional.empty();
    } catch (RuntimeException e) {
      SilverLogger.getLogger(this)
          .error("Matomo tracking of the request {0} failed; the request isn't tracked",
              new Object[]{request.getRequestURI()}, e);
      return Optional.empty();
    }
  }

  /**
   * Injects the Matomo tracking script into the specified content of the tracked page. If the
   * script cannot be built or injected, the error is logged and the content is left unchanged.
   * @param content the content generated for the request.
   * @param request the incoming request.
   * @param trackedPage the page to track.
   * @return the content with the tracking script, or the content unchanged on error.
   */
  private String withTrackingScript(String content, HttpServletRequest request,
      TrackedPage trackedPage) {
    try {
      String matomoScript = MatomoScriptBuilder.build(request, trackedPage.content(),
          getCurrentUserId(request), matomoUrl, settings.getString("matomo.siteId"));
      return injectScript(content, matomoScript, trackedPage.isBodyPart());
    } catch (RuntimeException e) {
      SilverLogger.getLogger(this)
          .error("Matomo script injection for the request {0} failed; the page is served " +
              "without tracking", new Object[]{request.getRequestURI()}, e);
      return content;
    }
  }

  /**
   * Injects once the specified script into the given HTML content: just before the closing tag
   * of the body of a page, or at the end of the body part, which is an HTML fragment loaded into
   * the main page. Any other content is left unchanged.
   * @param content the HTML content.
   * @param script the script to inject.
   * @param isBodyPart is the content the body part of the look?
   * @return the HTML content with the script injected.
   */
  static String injectScript(String content, String script, boolean isBodyPart) {
    Matcher matcher = MatomoInjectionPoints.END_TAG_BODY.matcher(content);
    int endOfBody = -1;
    while (matcher.find()) {
      endOfBody = matcher.start();
    }
    if (endOfBody >= 0) {
      return content.substring(0, endOfBody) + script + content.substring(endOfBody);
    }
    return isBodyPart ? content + script : content;
  }

  static String normalizeMatomoUrl(String url) {
    if (url == null || url.isBlank()) {
      return null;
    }
    String normalized = url.trim();
    try {
      URI uri = new URI(normalized);
      String scheme = uri.getScheme();
      if (uri.getHost() == null || uri.getRawUserInfo() != null ||
          uri.getRawQuery() != null || uri.getRawFragment() != null ||
          (scheme == null ? !normalized.startsWith("//") :
              !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)))) {
        return null;
      }
      return normalized.endsWith("/") ? normalized : normalized + "/";
    } catch (URISyntaxException e) {
      return null;
    }
  }

  /**
   * A page to track.
   * @param content the content viewed in the page, if any.
   * @param isBodyPart is the page the body part of the look?
   */
  private record TrackedPage(TrackableContent content, boolean isBodyPart) {
  }

  public String getCurrentUserId(HttpServletRequest request) {
    String userId = "";
    LookHelper helper = getLookHelper(request);
    if (helper != null) userId = helper.getUserId();
    return userId;
  }

  private LookHelper getLookHelper(HttpServletRequest request) {
    if (request == null) return null;
    HttpSession session = request.getSession(false);
    if (session == null) return null;
    Object attr = session.getAttribute("Silverpeas_LookHelper");
    if (attr == null) return null;
    return (LookHelper) attr;
  }

}
