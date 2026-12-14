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

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.Group;
import org.silverpeas.core.admin.user.model.GroupsSearchCriteria;
import org.silverpeas.core.util.JSONCodec;
import org.silverpeas.core.web.mvc.controller.MainSessionController;
import org.silverpeas.core.web.util.viewgenerator.html.GraphicElementFactory;
import java.net.URLEncoder;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Management and protected delivery of homepage HTML widgets. */
@WebServlet("/AuroraHomepageContent")
@MultipartConfig(maxFileSize = 5242880, maxRequestSize = 6291456)
public class HomepageContentServlet extends HttpServlet {
  private static final long serialVersionUID = 1L;
  private static final String TOKEN = "AuroraHomepageContent.csrf";
  private static final String WIDGET_PREVIEW = "AuroraHomepageContent.widgetPreview";
  private static final java.util.Set<String> WIDGET_SAVE_ACTIONS = java.util.Set.of(
      "save", "saveNews", "saveWeather", "saveBookmarks", "saveSpaceAdmins", "saveNavigation",
      "saveSearch", "saveImage", "saveShortcuts", "saveSubscriptions", "saveFaq", "saveUsers",
      "saveSelectedUsers", "saveEvents", "saveRss", "saveEphemeris", "saveMedias",
      "savePublications", "extensionEditor");
  private static final java.util.Set<String> WIDGET_RENDER_ACTIONS =
      java.util.Set.of("renderBookmarks", "renderSearch", "renderFeed");
  private transient HomepageContentStore store;

  public record WidgetPreview(String token, HomepagePage page, String widget, String language,
      HomepageContentStore store) {
  }

  private record WidgetPreviews(java.util.List<WidgetPreview> entries) {
  }

  public static WidgetPreview widgetPreview(HttpSession session, String token, HomepagePage page)
      throws IOException {
    if (token == null || !(session.getAttribute(WIDGET_PREVIEW) instanceof WidgetPreviews previews)) {
      return null;
    }
    var preview = previews.entries().stream().filter(entry -> entry.token().equals(token)
        && entry.page().defaultPage().equals(page.defaultPage())).findFirst().orElse(null);
    if (preview != null && preview.page().groupId() != null
        && !preview.store().groupVariants(page).contains(preview.page().groupId())) {
      return null;
    }
    return preview;
  }

  private void rememberPreview(HttpSession session, WidgetPreview preview) {
    synchronized (session) {
      var entries = new java.util.ArrayList<WidgetPreview>();
      entries.add(preview);
      if (session.getAttribute(WIDGET_PREVIEW) instanceof WidgetPreviews previous) {
        previous.entries().stream().limit(3).forEach(entries::add);
      }
      session.setAttribute(WIDGET_PREVIEW, new WidgetPreviews(java.util.List.copyOf(entries)));
    }
  }

  public HomepageContentServlet() {
    // Required by the servlet container.
  }

  HomepageContentServlet(HomepageContentStore store) {
    this.store = store;
  }

  @Override
  public void init() throws ServletException {
    String dataHome = System.getProperty("SILVERPEAS_DATA_HOME");
    if (dataHome == null || dataHome.isBlank()) {
      throw new ServletException("SILVERPEAS_DATA_HOME must be configured");
    }
    store = HomepageContentStore.forInstallation();
  }

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
    handle(request, response, false);
  }

  @Override
  protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
    handle(request, response, true);
  }

  private void handle(HttpServletRequest request, HttpServletResponse response, boolean write)
      throws IOException {
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("X-Content-Type-Options", "nosniff");
    request.setCharacterEncoding(StandardCharsets.UTF_8.name());
    try {
      HttpSession session = request.getSession(false);
      MainSessionController controller = session == null ? null : MainSessionController.getInstance(session);
      if (controller == null) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
        return;
      }
      String action = request.getParameter("action");
      boolean layoutPreview = write && "true".equals(request.getParameter("previewLayout"));
      boolean widgetPreview = write && "true".equals(request.getParameter("previewWidget"));
      boolean previewWrite = layoutPreview || widgetPreview;
      if ((layoutPreview && (!"updateLayouts".equals(action) || widgetPreview))
          || (widgetPreview && !WIDGET_SAVE_ACTIONS.contains(action == null ? "" : action))) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      if ("appearanceLibrary".equals(action)) {
        if (!canManageTemplates(controller)) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else {
          appearanceLibrary(request, response, write, csrfToken(session));
        }
        return;
      }
      if ("templateLibrary".equals(action)) {
        if (!canManageTemplates(controller)) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if (!write && request.getParameter("preview") != null) {
          request.setAttribute("templatePreview",
              store.pageTemplatePreview(request.getParameter("preview")));
          String view = "fragment".equals(request.getParameter("view"))
              ? "templatePreviewFragment.jsp" : "templatePreview.jsp";
          request.getRequestDispatcher("/WEB-INF/homepage/" + view).forward(request, response);
        } else if (!write) {
          var templates = store.pageTemplates();
          request.setAttribute("pageTemplates", templates);
          if (templates.stream().anyMatch(template -> "skins".equals(template.kind()))) {
            Map<String, String> defaults = new TreeMap<>();
            for (String skin : homepageSkins(session)) {
              defaults.put(skin, store.defaultSkinTemplate(skin));
            }
            request.setAttribute("skinTemplateDefaults", defaults);
          }
          request.setAttribute("defaultSpaceTemplate", store.defaultSpaceTemplate());
          request.setAttribute("homepageCsrf", csrfToken(session));
          request.getRequestDispatcher("/WEB-INF/homepage/templateLibrary.jsp")
              .forward(request, response);
        } else if (validToken(csrfToken(session), request.getParameter("csrf"))) {
          String operation = request.getParameter("operation");
          String template = request.getParameter("template");
          if ("delete".equals(operation)) {
            store.deletePageTemplate(template);
          } else if ("default".equals(operation) && template != null) {
            store.setDefaultSpaceTemplate(template);
          } else if ("defaultSkin".equals(operation) && template != null) {
            String skin = request.getParameter("skin");
            if (skin == null || !homepageSkins(session).contains(skin)) {
              throw new IllegalArgumentException("Unknown homepage skin");
            }
            store.setDefaultSkinTemplate(skin, template);
          } else {
            throw new IllegalArgumentException("Invalid template operation");
          }
          response.sendRedirect(request.getContextPath() +
              "/AuroraHomepageContent?action=templateLibrary&result=" + operation);
        } else {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
        return;
      }
      if ("layoutLibrary".equals(action) || "layoutLibraryAccess".equals(action)) {
        if (!controller.getCurrentUserDetail().isAccessAdmin()) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
          return;
        }
        if ("layoutLibraryAccess".equals(action) && !write) {
          response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } else if ("layoutLibrary".equals(action)) {
          layoutLibrary(request, response, write, csrfToken(session));
        } else {
          response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
        return;
      }
      String kind = request.getParameter("kind");
      String owner = request.getParameter("owner");
      HomepagePage page = owner == null ? null : new HomepagePage(kind, owner);
      String activeSkin = "";
      if ("skins".equals(kind)) {
        var factory = (GraphicElementFactory) session.getAttribute(GraphicElementFactory.GE_FACTORY_SESSION_ATT);
        if (factory == null) {
          response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
          return;
        }
        activeSkin = skinId(factory);
        if (("mediasEditor".equals(action) || "editor".equals(action) || "manage".equals(action) || "newsEditor".equals(action) || "publicationsEditor".equals(action) || "ephemerisEditor".equals(action) || "eventsEditor".equals(action) || "rssEditor".equals(action) || "faqEditor".equals(action) || "usersEditor".equals(action) || "selectedUsersEditor".equals(action) || "subscriptionsEditor".equals(action) || "weatherEditor".equals(action) || "bookmarksEditor".equals(action) || "searchEditor".equals(action) || "shortcutsEditor".equals(action) || "imageEditor".equals(action)) && (page == null || !activeSkin.equals(page.owner()))) {
          if (!controller.getCurrentUserDetail().isAccessAdmin()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
          }
          response.sendRedirect(request.getContextPath() + "/AuroraHomepageContent?action=" + action + "&kind=skins&owner="
              + activeSkin + "&widget=" + encode(request.getParameter("widget"))
              + "&language=" + encode(request.getParameter("language"))
              + ("newsEditor".equals(action) ? "&index=" + encode(request.getParameter("index")) : ""));
          return;
        }
      }
      if (page == null) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      if (!"spaces".equals(page.kind()) && java.util.List.of("spaceAdminsEditor", "loadSpaceAdmins", "saveSpaceAdmins", "navigationEditor", "loadNavigation", "saveNavigation").contains(action == null ? "" : action)) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      boolean spaceNavigation = "spaceNavigation".equals(action);
      if (spaceNavigation && !"spaces".equals(page.kind())) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      boolean edit = write || !spaceNavigation && !"asset".equals(action) && !"view".equals(action) && !"renderFeed".equals(action) && !"renderSearch".equals(action) && !"renderBookmarks".equals(action) && !"appearanceCss".equals(action);
      if (!isAllowed(controller, page, edit, activeSkin)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
      }
      if ("spaces".equals(page.kind()) && !spaceAction(action)) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      request.setAttribute("homepageKind", page.kind());
      request.setAttribute("homepageOwner", page.reference());
      request.setAttribute("homepageBaseOwner", page.owner());
      if (page.groupId() != null && !store.groupVariants(page).contains(page.groupId())) {
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
        return;
      }
      if (page.groupId() != null && !edit && !isAllowed(controller, page, true, activeSkin)
          && !page.equals(store.pageForUser(page, controller.getCurrentUserDetail().isAnonymous()
              ? null : controller.getUserId()))) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
      }
      String csrf = csrfToken(session);
      if (spaceNavigation) {
        spaceNavigation(request, response, page, write, csrf);
        return;
      }
      if ("reorderWidgets".equals(action)) {
        if (!write) {
          response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } else if (!controller.getCurrentUserDetail().isActivatedState()
            || !validToken(csrf, request.getHeader("X-Aurora-CSRF"))
            || ("skins".equals(kind) && !page.owner().equals(activeSkin))
            || !isAllowed(controller, page, false, activeSkin)) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else {
          reorderWidgets(request, response, page, controller);
        }
        return;
      }
      if ("saveGroupVariants".equals(action)) {
        if (!write) {
          response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
          return;
        }
        if (!validToken(csrf, request.getParameter("csrf"))) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
          return;
        }
        String value = request.getParameter("groups");
        if (value == null || value.length() > 4096) {
          throw new IllegalArgumentException("Invalid homepage groups");
        }
        var groups = value.isBlank() ? java.util.List.<String>of()
            : Arrays.stream(value.split(",", -1)).map(String::strip).toList();
        var existing = store.groupVariants(page);
        validateGroups(groups, existing, controller.getCurrentUserDetail());
        store.saveGroupVariants(page, groups);
        var editedPage = page.groupId() != null && groups.contains(page.groupId())
            ? page : page.defaultPage();
        response.sendRedirect(request.getContextPath() + "/AuroraHomepageContent?action=manage&kind="
            + page.kind() + "&owner=" + encode(editedPage.reference())
            + "&language=" + encode(request.getParameter("language")) + "&groupsSaved=true");
        return;
      }
      if ("appearance".equals(action) || "appearanceCss".equals(action)) {
        appearance(request, response, controller, page, action, write, csrf);
        return;
      }
      boolean changeWidth = "saveContentWidth".equals(action);
      if (changeWidth || "applyAppearance".equals(action)) {
        if (!write) {
          response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } else if (!validToken(csrf, request.getParameter("csrf"))) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if ("spaces".equals(page.kind()) &&
            OrganizationController.get().getSpaceInstLightById(page.owner()) == null) {
          response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } else {
          if (changeWidth) {
            store.saveContentWidth(page, request.getParameter("contentWidth"),
                request.getParameter("contentMaxWidth"));
          } else {
            String choice = request.getParameter("appearance");
            String css = "default".equals(choice) ? "" : store.readAppearanceChoice(choice).css();
            store.saveAppearance(page, css, request.getParameter("revision"),
                "default".equals(choice) ? null : choice);
          }
          response.sendRedirect(request.getContextPath() +
              "/AuroraHomepageContent?action=manage&kind=" + page.kind() + "&owner=" + encode(page.reference()) +
              "&language=" + encode(request.getParameter("language")) +
              "&appearanceResult=" + (changeWidth ? "widthSaved" : "applied"));
        }
        return;
      }
      if ("savePageTemplate".equals(action) || "applyPageTemplate".equals(action)) {
        boolean save = "savePageTemplate".equals(action);
        if (save && !canManageTemplates(controller)) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if (!write && !save) {
          response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } else if (write && !validToken(csrf, request.getParameter("csrf"))) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if ("spaces".equals(page.kind()) &&
            OrganizationController.get().getSpaceInstLightById(page.owner()) == null) {
          response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } else {
          if (!write) {
            request.setAttribute("homepageCsrf", csrf);
            request.setAttribute("homepageTemplateNameLimit", store.templateNameLimit());
            request.setAttribute("canSavePageTemplate", !store.canApplyPageTemplate(page));
            request.getRequestDispatcher("/WEB-INF/homepage/savePageTemplate.jsp")
                .forward(request, response);
            return;
          }
          if (save) {
            store.savePageTemplate(page, request.getParameter("name"));
          } else {
            store.applyPageTemplate(page, request.getParameter("template"),
                "true".equals(request.getParameter("replaceTemplate"))
                    ? java.util.Objects.requireNonNullElse(request.getParameter("layoutRevision"), "")
                    : null);
          }
          response.sendRedirect(request.getContextPath() +
              "/AuroraHomepageContent?action=manage&kind=" + page.kind() + "&owner=" + encode(page.reference()) +
              "&language=" + encode(request.getParameter("language")) + "&templateResult=" + action);
        }
        return;
      }
      boolean extensionEditor = "extensionEditor".equals(action);
      if (previewWrite && "skins".equals(page.kind()) && !page.owner().equals(activeSkin)) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
      if (write && ((previewWrite && !controller.getCurrentUserDetail().isActivatedState())
          || !validToken(csrf, extensionEditor || previewWrite ? request.getParameter("csrf")
              : request.getHeader("X-Aurora-CSRF")))) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
      }
      String widget = request.getParameter("widget");
      String language = request.getParameter("language");
      if (language == null || language.isBlank()) {
        language = controller.getFavoriteLanguage();
      }
      if (!"asset".equals(action) &&
          (language == null || !language.matches("[a-z]{2,3}(-[A-Za-z]{2,8})?"))) {
        throw new IllegalArgumentException("Invalid language");
      }
      request.setAttribute("homepageLanguage", language);
      String previewToken = request.getParameter("auroraWidgetPreview");
      if (!write && previewToken != null) {
        var preview = widgetPreview(session, previewToken, page);
        if (!controller.getCurrentUserDetail().isActivatedState() ||
            !isAllowed(controller, page, true, activeSkin) ||
            "skins".equals(page.kind()) && !page.owner().equals(activeSkin)) {
          response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if (preview == null || !preview.page().equals(page) ||
            (preview.widget() != null && !preview.widget().equals(widget)) || !preview.language().equals(language) ||
            !WIDGET_RENDER_ACTIONS.contains(action == null ? "" : action)) {
          response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } else {
          read(request, response, page, widget, language, action, csrf, preview.store());
        }
      } else if (previewWrite) {
        if (widgetPreview) {
          HomepagePage.validateIdentifier(widget);
        }
        var draft = store.forWidgetPreview();
        if (extensionEditor) {
          extensionEditor(request, response, page, widget, language, true, csrf, draft, true);
        } else if (!HomepageWidgetExtensions.isInstanceId(widget)) {
          write(request, response, page, widget, language, action, draft, true);
        } else {
          response.sendError(HttpServletResponse.SC_BAD_REQUEST);
          return;
        }
        if (response.getStatus() == HttpServletResponse.SC_OK && !response.isCommitted()) {
          var preview = new WidgetPreview(UUID.randomUUID().toString(), page, widget, language, draft);
          rememberPreview(session, preview);
          String home = "spaces".equals(page.kind())
              ? "/look/jsp/spaceHomePage.jsp?SpaceId=" + encode(page.owner()) + "&"
              : "/look/jsp/Main.jsp?";
          response.sendRedirect(request.getContextPath() + home + "auroraWidgetPreview=" + preview.token());
        }
      } else if (extensionEditor) {
        extensionEditor(request, response, page, widget, language, write, csrf, store, false);
      } else if (HomepageWidgetExtensions.isInstanceId(widget) &&
          !"deleteWidget".equals(action) && !"moveWidget".equals(action)) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
      } else if (write) {
        write(request, response, page, widget, language, action, store, false);
      } else {
        read(request, response, page, widget, language, action, csrf, store);
      }
    } catch (HomepageContentStore.DuplicateAppearanceNameException e) {
      response.setContentType("text/plain;charset=UTF-8");
      response.setStatus(HttpServletResponse.SC_CONFLICT);
      response.setHeader("X-Aurora-Appearance-Error", "duplicate-name");
      response.getWriter().write(e.getMessage());
    } catch (IllegalArgumentException e) {
      response.sendError(HttpServletResponse.SC_BAD_REQUEST);
    } catch (ConcurrentModificationException e) {
      response.sendError(HttpServletResponse.SC_CONFLICT);
    } catch (NoSuchFileException e) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
    } catch (IllegalStateException e) {
      response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
    } catch (ServletException e) {
      response.sendError(HttpServletResponse.SC_BAD_REQUEST);
    } catch (IOException e) {
      SilverLogger.getLogger(this).error(e);
      response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }
  }

  private void appearanceLibrary(HttpServletRequest request, HttpServletResponse response,
      boolean write, String csrf) throws IOException, ServletException {
    String id = request.getParameter("item");
    if (!write && "css".equals(request.getParameter("format"))) {
      response.setContentType("text/plain;charset=UTF-8");
      var appearance = store.readAppearanceChoice(id);
      response.setHeader("X-Aurora-Appearance-Revision", appearance.revision());
      response.getWriter().write(appearance.css());
      return;
    }
    if (!write) {
      request.setAttribute("appearances", store.appearanceChoices());
      if (id != null && !id.isEmpty()) {
        request.setAttribute("editedAppearance", store.readAppearanceChoice(id));
      }
      request.setAttribute("homepageCssLimit", store.cssLimit());
      request.setAttribute("homepageCsrf", csrf);
      request.getRequestDispatcher("/WEB-INF/homepage/appearanceLibrary.jsp").forward(request, response);
      return;
    }
    if (!validToken(csrf, request.getParameter("csrf"))) {
      response.sendError(HttpServletResponse.SC_FORBIDDEN);
      return;
    }
    String operation = request.getParameter("operation");
    String result = switch (operation) {
      case "save" -> "saved&item=" + encode(store.saveAppearanceChoice(id,
          request.getParameter("name"), request.getParameter("css"), request.getParameter("revision"),
          propagateAppearance(request)).id());
      case "delete" -> {
        store.deleteAppearanceChoice(id, request.getParameter("revision"));
        yield "deleted";
      }
      case null, default -> throw new IllegalArgumentException("Invalid appearance operation");
    };
    response.sendRedirect(request.getContextPath() +
        "/AuroraHomepageContent?action=appearanceLibrary&result=" + result);
  }

  private boolean propagateAppearance(HttpServletRequest request) {
    return "true".equals(request.getParameter("propagateAppearance"));
  }

  private void appearance(HttpServletRequest request, HttpServletResponse response,
      MainSessionController controller, HomepagePage page, String action, boolean write, String csrf)
      throws IOException, ServletException {
    if ("appearanceCss".equals(action)) {
      if (write) {
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
      } else {
        response.setContentType("text/css;charset=UTF-8");
        response.getWriter().write(store.readAppearance(page).css());
      }
      return;
    }
    if (!canManageTemplates(controller)) {
      response.sendError(HttpServletResponse.SC_FORBIDDEN);
      return;
    }
    if ("spaces".equals(page.kind()) &&
        OrganizationController.get().getSpaceInstLightById(page.owner()) == null) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
      return;
    }
    if (!write) {
      var appearance = store.readAppearance(page);
      request.setAttribute("appearances", store.appearanceChoices());
      request.setAttribute("homepageCss", appearance.css());
      request.setAttribute("homepageCssRevision", appearance.revision());
      request.setAttribute("homepageCssLimit", store.cssLimit());
      request.setAttribute("homepageCsrf", csrf);
      request.getRequestDispatcher("/WEB-INF/homepage/appearance.jsp").forward(request, response);
    } else if (validToken(csrf, request.getHeader("X-Aurora-CSRF"))) {
      String css = request.getParameter("css");
      String libraryName = request.getParameter("libraryName");
      String id = request.getParameter("libraryItem");
      String result;
      if (id != null || libraryName != null) {
        boolean propagate = id != null && propagateAppearance(request);
        boolean pageRevisionCurrent = propagate &&
            store.readAppearance(page).revision().equals(request.getParameter("revision"));
        var appearance = store.saveAppearanceChoice(id,
            id == null ? libraryName : store.readAppearanceChoice(id).name(),
            css, request.getParameter("libraryRevision"), propagate);
        if (pageRevisionCurrent) {
          var updatedPage = store.readAppearance(page);
          if (updatedPage.css().equals(css)) {
            response.setHeader("X-Aurora-Page-Appearance-Revision", updatedPage.revision());
          }
        }
        response.setHeader("X-Aurora-Appearance-Revision", appearance.revision());
        result = appearance.id();
      } else {
        result = store.saveAppearance(page, css, request.getParameter("revision"),
            request.getParameter("sourceAppearance")).revision();
      }
      response.setContentType("text/plain;charset=UTF-8");
      response.getWriter().write(result);
    } else {
      response.sendError(HttpServletResponse.SC_FORBIDDEN);
    }
  }

  private HomepageContentStore.LayoutChoice currentLayoutChoice(HomepagePage page)
      throws IOException {
    return new HomepageContentStore.LayoutChoice("CURRENT", "Disposition actuelle", "",
        store.readLayout(page));
  }

  private void layoutLibrary(HttpServletRequest request, HttpServletResponse response,
      boolean write, String csrf) throws IOException, ServletException {
    if (!write) {
      var choices = store.layoutChoices();
      request.setAttribute("layoutLibrary", choices);
      request.setAttribute("layoutLibraryRevisions", choices.stream().collect(
          java.util.stream.Collectors.toMap(HomepageContentStore.LayoutChoice::id,
              store::layoutChoiceRevision)));
      request.setAttribute("homepageCsrf", csrf);
      request.getRequestDispatcher("/WEB-INF/homepage/layoutLibrary.jsp").forward(request, response);
      return;
    }
    if (!validToken(csrf, request.getHeader("X-Aurora-CSRF"))) {
      response.sendError(HttpServletResponse.SC_FORBIDDEN);
      return;
    }
    String id = request.getParameter("id");
    String revision = request.getParameter("revision");
    switch (request.getParameter("operation")) {
      case "save" -> store.saveLayoutChoice(id == null ? "" : id, request.getParameter("name"),
          request.getParameter("description"), request.getParameter("definition"), revision,
          "true".equals(request.getParameter("propagateLayout")));
      case "delete" -> store.deleteLayoutChoice(id, revision);
      case null, default -> throw new IllegalArgumentException("Invalid layout library operation");
    }
    response.setStatus(HttpServletResponse.SC_NO_CONTENT);
  }

  private void spaceNavigation(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, boolean write, String csrf) throws IOException {
    if (!write) {
      response.setContentType("text/plain;charset=UTF-8");
      response.getWriter().write(store.readSpaceNavigation(page));
    } else if (!validToken(csrf, request.getParameter("csrf"))) {
      response.sendError(HttpServletResponse.SC_FORBIDDEN);
    } else if (OrganizationController.get().getSpaceInstLightById(page.owner()) == null) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
    } else {
      boolean bannerChanged = store.saveSpaceNavigation(page, request.getParameter("visibility"),
          request.getParameter("banner"));
      response.sendRedirect(request.getContextPath() +
          "/AuroraHomepageContent?action=manage&kind=spaces&owner=" + encode(page.reference()) +
          "&language=" + encode(request.getParameter("language")) + "&navigationSaved=true" +
          (bannerChanged ? "&bannerChanged=true" : ""));
    }
  }

  static boolean spaceAction(String action) {
    return java.util.Set.of("spaceNavigation", "extensionEditor", "saveGroupVariants", "appearance", "appearanceCss", "applyAppearance", "saveContentWidth", "savePageTemplate", "applyPageTemplate", "mediasEditor", "loadMedias", "saveMedias", "sources", "selectedUsersEditor", "loadSelectedUsers", "saveSelectedUsers", "selectableUsers", "usersEditor", "loadUsers", "saveUsers", "manage", "editor", "load", "save", "upload", "asset", "view",
        "applyLayout", "moveWidget", "reorderWidgets", "updateLayouts", "deleteWidget", "newsEditor", "loadNews", "saveNews", "publicationsEditor",
        "loadPublications", "savePublications", "eventsEditor", "loadEvents", "saveEvents",
        "shortcutsEditor", "loadShortcuts", "saveShortcuts", "searchEditor", "loadSearch",
        "saveSpaceAdmins", "loadSpaceAdmins", "spaceAdminsEditor", "saveSearch", "imageEditor", "loadImage", "saveImage", "navigationEditor", "loadNavigation", "saveNavigation", "renderFeed", "renderSearch").contains(action == null ? "" : action);
  }

  public static boolean canManageTemplates(MainSessionController controller) {
    var user = controller.getCurrentUserDetail();
    return user != null && user.isActivatedState() && user.isAccessAdmin();
  }

  boolean isAllowed(MainSessionController controller, HomepagePage page, boolean edit, String activeSkin) {
    var user = controller.getCurrentUserDetail();
    if (user == null || !user.isActivatedState() && !user.isAnonymous()) {
      return false;
    }
    if (user.isAccessAdmin()) {
      return true;
    }
    if ("skins".equals(page.kind())) {
      return !edit && page.owner().equals(activeSkin);
    }
    var organization = OrganizationController.get();
    if (edit) {
      return Arrays.stream(organization.getUserManageableSpaceIds(user.getId()))
          .map(id -> new HomepagePage("spaces", id).owner()).anyMatch(page.owner()::equals);
    }
    return organization.isSpaceAvailable(page.owner(), user.getId());
  }

  private java.util.Set<String> homepageSkins(HttpSession session) {
    var factory = (GraphicElementFactory) session.getAttribute(
        GraphicElementFactory.GE_FACTORY_SESSION_ATT);
    var skins = new java.util.TreeSet<String>();
    if (factory != null) {
      skins.add(skinId(factory));
      for (String look : factory.getAvailableLooks()) {
        String bundle = factory.getLookSettings().getString(look, "");
        if (!bundle.isBlank() && ResourceLocator.getSettingBundle(bundle)
            .getString("loginHomepage", "").endsWith("/look/jsp/Main.jsp")) {
          skins.add(skinId(bundle));
        }
      }
    }
    return skins;
  }

  public static String skinId(GraphicElementFactory factory) {
    return skinId(factory.getFavoriteLookSettings().getBaseBundleName());
  }

  private static String skinId(String bundle) {
    String id = bundle.substring(bundle.lastIndexOf('.') + 1);
    HomepagePage.validateIdentifier(id);
    return id;
  }

  private String encode(String value) {
    return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
  }

  public static void prepareWidgetReordering(HttpServletRequest request, HomepageContentStore store,
      HomepagePage page) throws IOException {
    if (!Boolean.TRUE.equals(request.getAttribute("homepageWidgetEditing"))) {
      return;
    }
    request.setAttribute("homepageCsrf", csrfToken(request.getSession(false)));
    request.setAttribute("homepageLayoutRevision", store.layoutRevision(page));
    if (page.groupId() != null) {
      Group group = OrganizationController.get().getGroup(page.groupId());
      request.setAttribute("homepageAudienceName", group == null ? page.groupId() : group.getName());
    }
  }

  private void reorderWidgets(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, MainSessionController controller) throws IOException {
    String[] widgets = request.getParameterValues("widgets");
    String[] zones = request.getParameterValues("zones");
    String[] anchors = request.getParameterValues("before");
    if (widgets == null || zones == null || anchors == null || widgets.length == 0
        || widgets.length != zones.length || widgets.length != anchors.length) {
      throw new IllegalArgumentException("Invalid widget moves");
    }
    var moves = new java.util.ArrayList<HomepageContentStore.WidgetMove>();
    for (int i = 0; i < widgets.length; i++) {
      moves.add(new HomepageContentStore.WidgetMove(widgets[i], zones[i], anchors[i]));
    }
    var extensions = HomepageWidgetExtensions.forPage(request.getServletContext(), page);
    synchronized (store) {
      if (!page.equals(store.pageForUser(page, controller.getUserId()))) {
        throw new ConcurrentModificationException("Homepage audience changed");
      }
      store.reorderWidgets(page, controller.getFavoriteLanguage(), controller.getUserId(), moves,
          extensions, request.getParameter("layoutRevision"));
      response.setHeader("X-Aurora-Layout-Revision", store.layoutRevision(page));
    }
    response.setStatus(HttpServletResponse.SC_NO_CONTENT);
  }

  private void write(HttpServletRequest request, HttpServletResponse response, HomepagePage page,
      String widget, String language, String action, HomepageContentStore store, boolean preview)
      throws IOException, ServletException {
    String requestedZone = request.getParameter("zone");
    if (requestedZone != null && !"moveWidget".equals(action)) {
      store.validatePlacementZone(page, requestedZone);
    }
    if ("applyLayout".equals(action) || "moveWidget".equals(action)) {
      String presetId = request.getParameter("preset");
      if ("applyLayout".equals(action) && presetId == null) {
        throw new IllegalArgumentException("Missing layout preset");
      }
      var preset = "applyLayout".equals(action) ? HomepageLayout.Preset.valueOf(presetId) : null;
      store.applyLayout(page, preset, preset == null ? widget : null,
          request.getParameter("zone"), request.getParameter("layoutRevision"));
      json(response, "{}");
    } else if ("updateLayouts".equals(action)) {
      String presetId = request.getParameter("preset");
      String[] ids = request.getParameterValues("widgets");
      String[] revisions = request.getParameterValues("revisions");
      String[] enabled = request.getParameterValues("enabled");
      String[] zones = request.getParameterValues("zones");
      if (presetId != null && ids == null && revisions == null && enabled == null && zones == null) {
        ids = revisions = enabled = zones = new String[0];
      }
      if (ids == null || revisions == null || enabled == null
          || ids.length != revisions.length || ids.length != enabled.length
          || (presetId != null && (zones == null || zones.length != ids.length))) {
        throw new IllegalArgumentException("Invalid layouts");
      }
      var updates = new java.util.ArrayList<HomepageContentStore.LayoutUpdate>();
      for (int i = 0; i < ids.length; i++) {
        if (!"true".equals(enabled[i]) && !"false".equals(enabled[i])) {
          throw new IllegalArgumentException("Invalid visibility");
        }
        updates.add(new HomepageContentStore.LayoutUpdate(ids[i], revisions[i], i + 1,
            Boolean.parseBoolean(enabled[i]), presetId == null ? null : zones[i]));
      }
      store.applyLayoutChoice(page, language, updates, presetId,
          request.getParameter("layoutDefinition"), request.getParameter("layoutRevision"));
      if (!preview) {
        json(response, "{}");
      }
    } else if ("deleteWidget".equals(action)) {
      store.deleteWidget(page, widget, language, request.getParameter("revision"));
      json(response, "{}");
    } else if ("saveNews".equals(action)) {
      if (widget != null && !widget.isBlank()) {
        store.saveNewsWidget(page, widget, language, request.getParameter("title"),
            submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))),
            new HomepageContentStore.NewsConfiguration(
                "spaces".equals(page.kind()) ? "*" : request.getParameter("source"),
                Integer.parseInt(request.getParameter("size")),
                Boolean.parseBoolean(request.getParameter("importantOnly")),
                request.getParameter("rendering"), Boolean.parseBoolean(request.getParameter("enabled")),
                request.getParameter("revision"), option(request, "showMoreNews"),
                option(request, "showAllNews"), "spaces".equals(page.kind()) &&
                Boolean.parseBoolean(request.getParameter("includeSubspaces"))), 0);
        if (!preview) {
          newsWidgetResponse(request, response, page, widget, language, "");
        }
      } else {
        throw new IllegalArgumentException("Missing news widget");
      }
    } else if ("saveWeather".equals(action)) {
      store.saveWeatherWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, option(request, "enabled")),
          request.getParameter("revision"));
      if (!preview) {
        weatherResponse(request, response, page, widget, language, "");
      }
    } else if ("saveBookmarks".equals(action)) {
      store.saveBookmarksWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, option(request, "enabled")),
          new HomepageContentStore.BookmarksConfiguration(option(request, "showWhenEmpty"),
              request.getParameter("emptyFragment")), request.getParameter("revision"));
      if (!preview) {
        bookmarksResponse(request, response, page, widget, language, "");
      }
    } else if ("saveSpaceAdmins".equals(action)) {
      store.saveSpaceAdminsWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, option(request, "enabled")),
          request.getParameter("revision"));
      if (!preview) {
        spaceAdminsResponse(response, page, widget, language, "");
      }
    } else if ("saveNavigation".equals(action)) {
      store.saveNavigationWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, option(request, "enabled")),
          new HomepageContentStore.NavigationConfiguration(option(request, "apps"),
              option(request, "subspaces"), option(request, "appsHeading"),
              option(request, "subspacesHeading")), request.getParameter("revision"));
      if (!preview) {
        navigationResponse(response, page, widget, language, "");
      }
    } else if ("saveSearch".equals(action)) {
      store.saveSearchWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, option(request, "enabled")),
          new HomepageContentStore.SearchConfiguration(request.getParameter("mode"),
              request.getParameter("template"), option(request, "labelsInside"),
              option(request, "period"), option(request, "space")), request.getParameter("revision"));
      if (!preview) {
        searchResponse(request, response, page, widget, language, "");
      }
    } else if ("saveImage".equals(action)) {
      store.saveImageWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, option(request, "enabled")),
          new HomepageContentStore.ImageConfiguration(request.getParameter("image"),
              request.getParameter("alt"), request.getParameter("url"), request.getParameter("target"),
              request.getParameter("width"), request.getParameter("alignment"),
              request.getParameter("ratio"), request.getParameter("fit"),
              request.getParameter("cropX"), request.getParameter("cropY"),
              request.getParameter("cropZoom"), request.getParameter("pixelWidth"),
              request.getParameter("pixelHeight")),
          request.getParameter("revision"));
      if (!preview) {
        imageResponse(response, page, widget, language, "");
      }
    } else if ("saveShortcuts".equals(action)) {
      int count = Integer.parseInt(request.getParameter("count"));
      if (count < 0 || count > 100) {
        throw new IllegalArgumentException("Invalid shortcut count");
      }
      var existingWidget = HomepageWidgets.shortcutsWidget(store, page, widget, language,
          (org.silverpeas.looks.aurora.LookAuroraHelper)
              request.getSession(false).getAttribute("Silverpeas_LookHelper"));
      boolean hasRestrictedEntries = existingWidget.shortcutsConfiguration().entries().stream()
          .anyMatch(entry -> !entry.visibilityGroups().isEmpty());
      var entries = java.util.stream.IntStream.range(0, count).mapToObj(index -> {
        String prefix = "entry." + index;
        String groups = request.getParameter(prefix + ".visibilityGroups");
        if (groups == null && hasRestrictedEntries) {
          throw new IllegalArgumentException("Missing shortcut visibility");
        }
        return new HomepageContentStore.HomeShortcut(request.getParameter(prefix + ".label"),
            request.getParameter(prefix + ".url"), request.getParameter(prefix + ".iconUrl"),
            request.getParameter(prefix + ".target"), request.getParameter(prefix + ".description"),
            HomepageContentStore.parseVisibilityGroups(groups == null ? "" : groups));
      }).toList();
      var existingGroups = existingWidget.visibilityGroups();
      String submittedGroups = request.getParameter("visibilityGroups");
      var visibilityGroups = submittedGroups == null ? existingGroups
          : HomepageContentStore.parseVisibilityGroups(submittedGroups);
      var user = MainSessionController.getInstance(request.getSession(false)).getCurrentUserDetail();
      validateGroups(visibilityGroups, existingGroups, user);
      var knownGroups = existingWidget.shortcutsConfiguration().entries().stream()
          .flatMap(entry -> entry.visibilityGroups().stream()).distinct().toList();
      var entryGroups = entries.stream().flatMap(entry -> entry.visibilityGroups().stream()).distinct().toList();
      validateGroups(entryGroups, knownGroups, user);
      store.saveShortcutsWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))),
          new HomepageContentStore.ShortcutsConfiguration(entries,
              HomepageContentStore.ShortcutsConfiguration.presentation(
                  request.getParameter("presentation"), Boolean.parseBoolean(request.getParameter("tiles"))),
              visibilityGroups),
          request.getParameter("revision"));
      if (!preview) {
        shortcutsResponse(request, response, page, widget, language, "");
      }
    } else if ("saveSubscriptions".equals(action)) {
      store.saveSubscriptionsWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))),
          new HomepageContentStore.SubscriptionsConfiguration(Integer.parseInt(request.getParameter("size")),
              option(request, "showMore")), request.getParameter("revision"));
      if (!preview) {
        subscriptionsResponse(request, response, page, widget, language, "");
      }
    } else if ("saveFaq".equals(action) || "saveUsers".equals(action) || "saveSelectedUsers".equals(action)) {
      boolean faq = "saveFaq".equals(action);
      String type = faq ? "faq" : "saveSelectedUsers".equals(action) ? "selectedUsers" : "users";
      store.saveCommunityWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))), type,
          faq ? new HomepageContentStore.FaqConfiguration(request.getParameter("source"),
              Integer.parseInt(request.getParameter("size")), request.getParameter("selection")) : null,
          faq ? null : new HomepageContentStore.UsersConfiguration(
              "spaces".equals(page.kind()) && "users".equals(type) ? "" : request.getParameter("group"),
              Integer.parseInt(request.getParameter("size")),
              Boolean.parseBoolean(request.getParameter("avatar")), request.getParameter("fields"),
              "selectedUsers".equals(type) ? request.getParameter("userIds") : "",
              java.util.Objects.toString(request.getParameter("presentation"), "list")),
          request.getParameter("revision"));
      if (!preview) {
        communityResponse(request, response, page, widget, language, "", type);
      }
    } else if ("saveEvents".equals(action) || "saveRss".equals(action)) {
      boolean events = "saveEvents".equals(action);
      store.saveFeedWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))), events ? "events" : "rss",
          events ? new HomepageContentStore.EventsConfiguration(
              "spaces".equals(page.kind()) ? "" : request.getParameter("source"),
              Integer.parseInt(request.getParameter("maxDays")), option(request, "includeToday"),
              !"spaces".equals(page.kind()) && Boolean.parseBoolean(request.getParameter("personal")),
              Boolean.parseBoolean(request.getParameter("importantOnly")), option(request, "showMore")) : null,
          events ? null : new HomepageContentStore.RssConfiguration(request.getParameter("source"),
              request.getParameter("rendering")), request.getParameter("revision"));
      if (!preview) {
        feedResponse(request, response, page, widget, language, "", events ? "events" : "rss");
      }
    } else if ("saveEphemeris".equals(action)) {
      store.saveEphemerisWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))), request.getParameter("revision"));
      if (!preview) {
        ephemerisResponse(request, response, page, widget, language, "");
      }
    } else if ("saveMedias".equals(action)) {
      var configuration = new HomepageContentStore.MediaConfiguration(request.getParameter("sourceType"),
          request.getParameter("source"), Integer.parseInt(request.getParameter("size")),
          request.getParameter("display") == null ? "grid" : request.getParameter("display"),
          !"false".equals(request.getParameter("showMediaNames")));
      if (configuration.source().isEmpty()) {
        throw new IllegalArgumentException("Missing media source");
      }
      var organization = OrganizationController.get();
      String userId = MainSessionController.getInstance(request.getSession(false)).getCurrentUserDetail().getId();
      String[] available = "spaces".equals(configuration.sourceType())
          ? organization.getAllSpaceIds(userId) : organization.getComponentIdsForUser(userId, "gallery");
      if (!Arrays.asList(available).contains(configuration.source())) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
      }
      store.saveMediaWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))),
          configuration, request.getParameter("revision"));
      if (!preview) {
        mediaResponse(response, page, widget, language, "");
      }
    } else if ("savePublications".equals(action)) {
      store.savePublicationsWidget(page, widget, language, request.getParameter("title"),
          submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled"))),
          new HomepageContentStore.PublicationsConfiguration(
              "spaces".equals(page.kind()) ? page.owner() : request.getParameter("spaceId"),
              Integer.parseInt(request.getParameter("size")), option(request, "showMore")),
          request.getParameter("revision"));
      if (!preview) {
        publicationsResponse(request, response, page, widget, language, "");
      }
    } else if ("upload".equals(action)) {
      String name = UUID.randomUUID() + ".png";
      store.saveAsset(page, widget, name, image(request));
      String url = request.getContextPath() + "/AuroraHomepageContent?kind=" + page.kind()
          + "&owner=" + page.reference() + "&widget=" + widget + "&action=asset&name=" + name;
      json(response, JSONCodec.encodeObject(o -> o.put("url", url)));
    } else if ("save".equals(action)) {
      String html = request.getParameter("html");
      String title = request.getParameter("title");
      if (html == null || html.length() > 500000 || title == null || title.length() > 200) {
        throw new IllegalArgumentException("Content too large or missing");
      }
      String sanitized = HomepageContentSanitizer.sanitize(html);
      var previous = store.read(page, widget, language);
      var layout = request.getParameter("zone") == null ? previous.layout()
          : submittedLayout(request, Boolean.parseBoolean(request.getParameter("enabled")));
      store.saveConfigured(page, widget, language, title, sanitized,
          request.getParameter("revision"), layout);
      if (!preview) {
        contentResponse(response, page, store.read(page, widget, language), "");
      }
    } else {
      throw new IllegalArgumentException("Unknown action");
    }
  }

  private void read(HttpServletRequest request, HttpServletResponse response, HomepagePage page,
      String widget, String language, String action, String csrf, HomepageContentStore store)
      throws IOException, ServletException {
    if ("editor".equals(action) || action != null && action.endsWith("Editor")) {
      request.setAttribute("homepageEditorZones", store.readLayout(page).getOrderedZoneIds());
    }
    if ("selectableUsers".equals(action)) {
      var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
          request.getSession(false).getAttribute("Silverpeas_LookHelper");
      String ids = request.getParameter("ids");
      if (ids != null) {
        if (!ids.matches("[0-9]{1,20}( [0-9]{1,20}){0,99}")) {
          throw new IllegalArgumentException("Invalid user selection");
        }
        var configuration = new HomepageContentStore.UsersConfiguration("", 100, false, "", ids);
        var selected = helper.getConfiguredSelectedUsers("spaces".equals(page.kind()) ? page.owner() : "",
            configuration);
        json(response, JSONCodec.encodeObject(o -> o.putJSONArray("users", array -> {
          selected.getUsers().forEach(user -> array.addJSONObject(item ->
              item.put("id", user.getId()).put("label", user.getDisplayedName())));
          return array;
        })));
        return;
      }
      String query = java.util.Objects.toString(request.getParameter("q"), "").strip();
      if (query.length() < 2 || query.length() > 100) {
        json(response, "{\"users\":[]}");
        return;
      }
      String search = query.toLowerCase(java.util.Locale.ROOT);
      json(response, JSONCodec.encodeObject(o -> o.putJSONArray("users", array -> {
        helper.getSelectableUsers("spaces".equals(page.kind()) ? page.owner() : "").stream()
            .filter(user -> user.getDisplayedName().toLowerCase(java.util.Locale.ROOT).contains(search))
            .sorted(java.util.Comparator.comparing(org.silverpeas.core.admin.user.model.User::getDisplayedName))
            .limit(20).forEach(user -> array.addJSONObject(item ->
                item.put("id", user.getId()).put("label", user.getDisplayedName())));
        return array;
      })));
    } else if ("sources".equals(action)) {
      var organization = OrganizationController.get();
      String userId = MainSessionController.getInstance(request.getSession(false)).getCurrentUserDetail().getId();
      String type = request.getParameter("sourceType");
      if (!Arrays.asList("quickinfo", "rssAgregator", "spaces", "gallery").contains(type)) {
        throw new IllegalArgumentException("Unknown source type");
      }
      String[] ids = "spaces".equals(type) ? organization.getAllSpaceIds(userId)
          : organization.getComponentIdsForUser(userId, type);
      json(response, JSONCodec.encodeObject(o -> o.putJSONArray("sources", array -> {
        Arrays.stream(ids).forEach(id -> {
          if ("spaces".equals(type)) {
            var space = organization.getSpaceInstLightById(id);
            if (space != null) {
              array.addJSONObject(item -> item.put("id", id).put("label", space.getName()));
            }
          } else {
            var app = organization.getComponentInstLight(id);
            if (app != null && !app.isHidden()) {
              var space = organization.getSpaceInstLightById(app.getSpaceId());
              String label = app.getLabel() + (space == null ? "" : " — " + space.getName());
              array.addJSONObject(item -> item.put("id", id).put("label", label));
            }
          }
        });
        return array;
      })));
    } else if ("renderBookmarks".equals(action)) {
      var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
          request.getSession(false).getAttribute("Silverpeas_LookHelper");
      var model = HomepageWidgets.all(store, page, language, helper).stream()
          .filter(candidate -> candidate.id().equals(widget) && "bookmarks".equals(candidate.type()) &&
              candidate.isEnabled()).findFirst().orElse(null);
      if (model == null) {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        return;
      }
      var bookmarks = helper.getBookmarks();
      if (request.getParameter("personalLimit") != null) {
        int limit = PersonalWidgetLayout.parseLimit(request.getParameter("personalLimit"));
        bookmarks = bookmarks.stream().limit(limit).toList();
      }
      request.setAttribute("bookmarksWidget", model);
      request.setAttribute("bookmarks", bookmarks);
      request.setAttribute("bookmarksJson", JSONCodec.encode(bookmarks.stream()
          .map(link -> org.silverpeas.core.webapi.mylinks.MyLinkEntity.fromLinkDetail(link, null)).toList()));
      request.setAttribute("showBookmarks", !bookmarks.isEmpty() ||
          model.bookmarksConfiguration().showWhenEmpty() &&
              !MainSessionController.getInstance(request.getSession(false)).getCurrentUserDetail().isAnonymous());
      request.getRequestDispatcher("/WEB-INF/homepage/bookmarksWidget.jsp").forward(request, response);
    } else if ("renderSearch".equals(action)) {
      var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
          request.getSession(false).getAttribute("Silverpeas_LookHelper");
      var model = HomepageWidgets.all(store, page, language, helper).stream()
          .filter(candidate -> candidate.id().equals(widget) && "search".equals(candidate.type()) &&
              candidate.isEnabled()).findFirst().orElse(null);
      if (model == null) {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        return;
      }
      request.setAttribute("searchWidget", model);
      request.setAttribute("searchSpaceId", "spaces".equals(page.kind()) ? page.owner() : "");
      if ("advanced".equals(model.searchConfiguration().mode())) {
        request.setAttribute("searchForm", helper.getConfiguredSearchForm(model.searchConfiguration().template()));
      }
      request.getRequestDispatcher("/WEB-INF/homepage/searchWidget.jsp").forward(request, response);
    } else if ("renderFeed".equals(action)) {
      var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
          request.getSession(false).getAttribute("Silverpeas_LookHelper");
      var model = HomepageWidgets.all(store, page, language, helper).stream()
          .filter(candidate -> candidate.id().equals(widget)).findFirst().orElse(null);
      if (model == null || !model.isEnabled() ||
          !java.util.List.of("events", "rss").contains(model.type())) {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        return;
      }
      request.setAttribute("feedWidget", model);
      if ("events".equals(model.type())) {
        var events = HomepageWidgets.events(page, model.eventsConfiguration(), helper);
        if (events == null || events.getNextEventsDates().isEmpty()) {
          response.setStatus(HttpServletResponse.SC_NO_CONTENT);
          return;
        }
        if (request.getParameter("personalLimit") != null) {
          request.setAttribute("feedLimit", PersonalWidgetLayout.parseLimit(request.getParameter("personalLimit")));
        }
        request.setAttribute("feedEvents", events);
      } else {
        var feeds = helper.getConfiguredRSSFeeds(model.rssConfiguration());
        if (feeds == null || feeds.getAggregatedItems().isEmpty()) {
          response.setStatus(HttpServletResponse.SC_NO_CONTENT);
          return;
        }
        request.setAttribute("feedRss", feeds);
      }
      request.getRequestDispatcher("/WEB-INF/homepage/feedWidget.jsp").forward(request, response);
    } else if ("loadWeather".equals(action)) {
      weatherResponse(request, response, page, widget, language, csrf);
    } else if ("weatherEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/weatherEditor.jsp").forward(request, response);
    } else if ("loadBookmarks".equals(action)) {
      bookmarksResponse(request, response, page, widget, language, csrf);
    } else if ("bookmarksEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/bookmarksEditor.jsp").forward(request, response);
    } else if ("loadSpaceAdmins".equals(action)) {
      spaceAdminsResponse(response, page, widget, language, csrf);
    } else if ("spaceAdminsEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/spaceAdminsEditor.jsp").forward(request, response);
    } else if ("loadNavigation".equals(action)) {
      navigationResponse(response, page, widget, language, csrf);
    } else if ("loadImage".equals(action)) {
      imageResponse(response, page, widget, language, csrf);
    } else if ("imageEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/imageEditor.jsp").forward(request, response);
    } else if ("navigationEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/navigationEditor.jsp").forward(request, response);
    } else if ("loadSearch".equals(action)) {
      searchResponse(request, response, page, widget, language, csrf);
    } else if ("searchEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/searchEditor.jsp").forward(request, response);
    } else if ("loadShortcuts".equals(action)) {
      shortcutsResponse(request, response, page, widget, language, csrf);
    } else if ("shortcutsEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/shortcutsEditor.jsp").forward(request, response);
    } else if ("loadSubscriptions".equals(action)) {
      subscriptionsResponse(request, response, page, widget, language, csrf);
    } else if ("subscriptionsEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/subscriptionsEditor.jsp").forward(request, response);
    } else if ("loadFaq".equals(action) || "loadUsers".equals(action) || "loadSelectedUsers".equals(action)) {
      communityResponse(request, response, page, widget, language, csrf,
          "loadFaq".equals(action) ? "faq" : "loadSelectedUsers".equals(action) ? "selectedUsers" : "users");
    } else if ("faqEditor".equals(action) || "usersEditor".equals(action) || "selectedUsersEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/" + action + ".jsp").forward(request, response);
    } else if ("loadEvents".equals(action) || "loadRss".equals(action)) {
      feedResponse(request, response, page, widget, language, csrf,
          "loadEvents".equals(action) ? "events" : "rss");
    } else if ("eventsEditor".equals(action) || "rssEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/" +
          ("eventsEditor".equals(action) ? "eventsEditor.jsp" : "rssEditor.jsp")).forward(request, response);
    } else if ("loadEphemeris".equals(action)) {
      ephemerisResponse(request, response, page, widget, language, csrf);
    } else if ("ephemerisEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/ephemerisEditor.jsp").forward(request, response);
    } else if ("loadMedias".equals(action)) {
      mediaResponse(response, page, widget, language, csrf);
    } else if ("mediasEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/mediasEditor.jsp").forward(request, response);
    } else if ("loadPublications".equals(action)) {
      publicationsResponse(request, response, page, widget, language, csrf);
    } else if ("publicationsEditor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/publicationsEditor.jsp").forward(request, response);
    } else if ("loadNews".equals(action) || "newsEditor".equals(action)) {
      if (widget == null || widget.isBlank()) {
        throw new IllegalArgumentException("Missing news widget");
      }
      if ("loadNews".equals(action)) {
        newsWidgetResponse(request, response, page, widget, language, csrf);
      } else {
        request.getRequestDispatcher("/WEB-INF/homepage/newsEditor.jsp").forward(request, response);
      }
    } else if ("asset".equals(action)) {
      byte[] bytes = store.readAsset(page, widget, request.getParameter("name"));
      response.setContentType("image/png");
      response.setContentLength(bytes.length);
      response.getOutputStream().write(bytes);
    } else if ("view".equals(action)) {
      response.setContentType("text/html;charset=UTF-8");
      response.setHeader("Content-Security-Policy", "sandbox allow-same-origin; default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; frame-ancestors 'self'");
      response.getWriter().write(store.read(page, widget, language).html());
    } else if ("load".equals(action)) {
      contentResponse(response, page, store.read(page, widget, language), csrf);
    } else if ("manage".equals(action)) {
      request.setAttribute("homepageCsrf", csrf);
      var groups = store.groupVariants(page);
      request.setAttribute("homepageSelectedGroup", page.groupId());
      var organization = OrganizationController.get();
      var user = MainSessionController.getInstance(request.getSession(false)).getCurrentUserDetail();
      var criterion = new GroupsSearchCriteria();
      if (user.isDomainRestricted()) {
        criterion.onMixedDomainOrOnDomainId(user.getDomainId());
      }
      var availableGroups = organization.<Group>searchGroups(criterion, false).stream()
          .sorted(java.util.Comparator.comparing(
              Group::getName, String.CASE_INSENSITIVE_ORDER)
              .thenComparing(Group::getId))
          .toList();
      var availableLabels = new java.util.HashMap<String, String>();
      availableGroups.forEach(group -> availableLabels.put(group.getId(), group.getName()));
      var labels = new java.util.LinkedHashMap<String, String>();
      for (String id : groups) {
        labels.put(id, availableLabels.getOrDefault(id, "Groupe (" + id + ")"));
      }
      request.setAttribute("homepageGroups", labels);
      request.setAttribute("homepageAvailableGroups", availableGroups);
      synchronized (store) {
        var appearance = store.readAppearance(page);
        var appearanceChoices = store.appearanceChoices();
        request.setAttribute("appearances", appearanceChoices);
        if ("spaces".equals(page.kind())) {
          request.setAttribute("spaceNavigationVisibility", store.readSpaceNavigation(page));
          request.setAttribute("bannerNavigation", store.readBannerNavigation(page));
        }
        request.setAttribute("homepageContentWidth", store.readContentWidth(page));
        request.setAttribute("homepageContentMaxWidth", store.readContentMaxWidth(page));
        request.setAttribute("homepageCssRevision", appearance.revision());
        request.setAttribute("currentAppearance", appearance.css().isBlank() ? "default" :
            appearanceChoices.stream().filter(choice -> choice.css().equals(appearance.css()))
                .map(HomepageContentStore.AppearanceChoice::id).findFirst().orElse(""));
        request.setAttribute("homepageConfigured", !store.canApplyPageTemplate(page));
        request.setAttribute("pageTemplates", store.pageTemplates().stream()
            .filter(template -> page.kind().equals(template.kind())).toList());
        request.setAttribute("homepageLayoutRevision", store.layoutRevision(page));
        var layout = store.readLayout(page);
        request.setAttribute("homepageLayout", layout);
        var extensions = HomepageWidgetExtensions.forPage(request.getServletContext(), page);
        request.setAttribute("homepageWidgetExtensions", extensions);
        request.setAttribute("homepageExtensionCatalog", extensions.values().stream()
            .filter(definition -> !definition.availableZones(layout.getOrderedZoneIds()).isEmpty())
            .map(definition -> java.util.Map.of(
                "type", definition.type(), "category", definition.category(),
                "title", definition.title(language),
                "zones", String.join(" ", definition.zones()),
                "description", definition.label("description", language, ""),
                "widget", "addon-" + UUID.randomUUID()))
            .toList());
        var choices = store.layoutChoices();
        var active = store.activeLayoutChoice(page, layout, choices);
        if (active == null) {
          active = currentLayoutChoice(page);
          choices = new java.util.ArrayList<>(choices);
          choices.addFirst(active);
        }
        request.setAttribute("homepageActiveLayoutPreset", active.id());
        request.setAttribute("homepageLayoutPresets", choices);
        request.setAttribute("homepageWidgets", HomepageWidgets.all(store, page, language,
            (org.silverpeas.looks.aurora.LookAuroraHelper)
                request.getSession(false).getAttribute("Silverpeas_LookHelper")));
      }
      request.setAttribute("newWidgetId", "html-" + UUID.randomUUID());
      request.setAttribute("newNewsWidgetId", "news-" + UUID.randomUUID());
      request.setAttribute("newMediasWidgetId", "medias-" + UUID.randomUUID());
      request.setAttribute("newPublicationsWidgetId", "publications-" + UUID.randomUUID());
      request.setAttribute("newEventsWidgetId", "events-" + UUID.randomUUID());
      request.setAttribute("newWeatherWidgetId", "weather-" + UUID.randomUUID());
      request.setAttribute("newBookmarksWidgetId", "bookmarks-" + UUID.randomUUID());
      request.setAttribute("newSpaceAdminsWidgetId", "spaceAdmins-" + UUID.randomUUID());
      request.setAttribute("newNavigationWidgetId", "navigation-" + UUID.randomUUID());
      request.setAttribute("newSearchWidgetId", "search-" + UUID.randomUUID());
      request.setAttribute("newImageWidgetId", "image-" + UUID.randomUUID());
      request.setAttribute("newShortcutsWidgetId", "shortcuts-" + UUID.randomUUID());
      request.setAttribute("newSubscriptionsWidgetId", "subscriptions-" + UUID.randomUUID());
      request.setAttribute("newFaqWidgetId", "faq-" + UUID.randomUUID());
      request.setAttribute("newSelectedUsersWidgetId", "selectedUsers-" + UUID.randomUUID());
      request.setAttribute("newUsersWidgetId", "users-" + UUID.randomUUID());
      request.setAttribute("newRssWidgetId", "rss-" + UUID.randomUUID());
      request.setAttribute("newEphemerisWidgetId", "ephemeris-" + UUID.randomUUID());
      request.getRequestDispatcher("/WEB-INF/homepage/manage.jsp").forward(request, response);
    } else if ("editor".equals(action)) {
      request.getRequestDispatcher("/WEB-INF/homepage/contentEditor.jsp").forward(request, response);
    } else {
      throw new IllegalArgumentException("Unknown action");
    }
  }

  private void extensionEditor(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String id, String language, boolean write, String csrf,
      HomepageContentStore store, boolean preview) throws IOException, ServletException {
    HomepageWidgetExtensions.validateInstanceId(id);
    var widget = store.readWidget(page, id, language);
    boolean existing = !widget.getRevision().isEmpty();
    String type = existing ? widget.type() : request.getParameter("type");
    var definitions = HomepageWidgetExtensions.forPage(request.getServletContext(), page);
    var definition = type == null ? null : definitions.get(type);
    if (definition == null || store.deletedWidgets(page).contains(id)) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
      return;
    }
    if (write) {
      var values = new java.util.LinkedHashMap<String, String>();
      for (String field : definition.fields()) {
        String value = request.getParameter("setting." + field);
        if (value != null) {
          values.put(field, value);
        }
      }
      store.saveExtensionWidget(page, id, language, definition, request.getParameter("title"),
          request.getParameter("zone"), values, request.getParameter("revision"), submittedShowTitle(request));
      if (!preview) {
        response.sendRedirect(request.getContextPath() + "/AuroraHomepageContent?action=manage&kind="
            + page.kind() + "&owner=" + encode(page.reference()) + "&language=" + encode(language));
      }
      return;
    }
    var zones = new java.util.ArrayList<>(
        definition.availableZones(store.readLayout(page).getOrderedZoneIds()));
    if (existing && !zones.contains(widget.getZone())) {
      zones.add(widget.getZone());
    }
    if (zones.isEmpty()) {
      response.sendError(HttpServletResponse.SC_BAD_REQUEST);
      return;
    }
    String zone = existing ? widget.getZone() : request.getParameter("targetZone");
    if (zone == null || !zones.contains(zone)) {
      zone = zones.getFirst();
    }
    var fields = new java.util.LinkedHashMap<String, String>();
    definition.fields().forEach(field ->
        fields.put(field, definition.label("field." + field, language, field)));
    request.setAttribute("homepageCsrf", csrf);
    request.setAttribute("auroraWidgetId", id);
    request.setAttribute("auroraWidgetType", definition.type());
    request.setAttribute("auroraWidgetTitleVisible", widget.isTitleVisible());
    request.setAttribute("auroraWidgetRevision", widget.getRevision());
    request.setAttribute("auroraWidgetTitle", existing ? widget.getTitle() : definition.title(language));
    request.setAttribute("auroraWidgetSettings", widget.getExtensionSettings());
    request.setAttribute("auroraWidgetFields", fields);
    request.setAttribute("auroraWidgetZones", zones);
    request.setAttribute("auroraWidgetZone", zone);
    request.setAttribute("auroraWidgetEditorPage", definition.editorPage());
    request.getRequestDispatcher("/WEB-INF/homepage/extensionEditor.jsp").forward(request, response);
  }

  private void weatherResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.weatherWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)));
  }

  private void bookmarksResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.bookmarksWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)
        .put("showWhenEmpty", model.bookmarksConfiguration().showWhenEmpty())
        .put("emptyFragment", model.bookmarksConfiguration().emptyFragment())));
  }

  private void searchResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.searchWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var content = model.content();
    var configuration = model.searchConfiguration();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)
        .put("mode", configuration.mode()).put("template", configuration.template())
        .put("labelsInside", configuration.labelsInside()).put("period", configuration.period())
        .put("space", configuration.space())));
  }

  private static void validateGroups(java.util.List<String> groups,
      java.util.List<String> existing, org.silverpeas.core.admin.user.model.UserDetail user) {
    if (groups.isEmpty()) {
      return;
    }
    var organization = OrganizationController.get();
    for (String id : groups) {
      HomepagePage.validateGroupId(id);
      if (existing.contains(id)) {
        continue;
      }
      Group group = organization.getGroup(id);
      if (group == null || user.isDomainRestricted()
          && !Domain.MIXED_DOMAIN_ID.equals(group.getDomainId())
          && !user.getDomainId().equals(group.getDomainId())) {
        throw new IllegalArgumentException("Unknown homepage group");
      }
    }
  }

  private void shortcutsResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.shortcutsWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)
        .put("tiles", model.shortcutsConfiguration().tiles())
        .put("presentation", model.shortcutsConfiguration().presentation())
        .put("visibilityGroups", String.join(",", model.visibilityGroups()))
        .putJSONArray("entries", array -> {
          model.shortcutsConfiguration().entries().forEach(entry -> array.addJSONObject(link -> link
              .put("label", entry.label()).put("url", entry.url())
              .put("iconUrl", entry.iconUrl()).put("target", entry.target())
              .put("description", entry.description()).put("visibilityGroups", String.join(",", entry.visibilityGroups()))));
          return array;
        })));
  }

  private void imageResponse(HttpServletResponse response, HomepagePage page, String widget,
      String language, String csrf) throws IOException {
    var model = HomepageWidgets.imageWidget(store, page, widget, language);
    var content = model.content();
    var image = model.imageConfiguration();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)
        .put("image", image.fileName()).put("alt", image.alt())
        .put("url", image.url()).put("target", image.target())
        .put("width", image.width()).put("alignment", image.alignment())
        .put("ratio", image.ratio()).put("fit", image.fit())
        .put("cropX", image.cropX()).put("cropY", image.cropY()).put("cropZoom", image.cropZoom())
        .put("pixelWidth", image.pixelWidth()).put("pixelHeight", image.pixelHeight())));
  }

  private void spaceAdminsResponse(HttpServletResponse response, HomepagePage page, String widget,
      String language, String csrf) throws IOException {
    var content = HomepageWidgets.spaceAdminsWidget(store, page, widget, language).content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)));
  }

  private void navigationResponse(HttpServletResponse response, HomepagePage page, String widget,
      String language, String csrf) throws IOException {
    var model = HomepageWidgets.navigationWidget(store, page, widget, language);
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)
        .put("apps", model.navigationConfiguration().apps())
        .put("subspaces", model.navigationConfiguration().subspaces())
        .put("appsHeading", model.navigationConfiguration().appsHeading())
        .put("subspacesHeading", model.navigationConfiguration().subspacesHeading())));
  }

  private void subscriptionsResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.subscriptionsWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o
        .put("configured", !content.revision().isEmpty()).put("title", content.title())
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf)
        .put("size", model.subscriptionsConfiguration().size())
        .put("showMore", model.subscriptionsConfiguration().showMore())));
  }

  private void communityResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf, String type) throws IOException {
    var model = HomepageWidgets.communityWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"), type);
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> {
      o.put("configured", !content.revision().isEmpty()).put("title", content.title())
          .put("zone", displayedZone).put("order", content.layout().order())
          .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf);
      if ("faq".equals(type)) {
        var configuration = model.faqConfiguration();
        o.put("source", configuration.source()).put("size", configuration.size())
            .put("selection", configuration.selection());
      } else {
        var configuration = model.usersConfiguration();
        o.put("group", configuration.group()).put("size", configuration.size())
            .put("avatar", configuration.avatar()).put("fields", configuration.fields())
            .put("userIds", configuration.userIds()).put("presentation", configuration.presentation());
        if ("selectedUsers".equals(type) && !configuration.usesGroup()) {
          var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
              request.getSession(false).getAttribute("Silverpeas_LookHelper");
          var selected = helper.getConfiguredSelectedUsers("spaces".equals(page.kind()) ? page.owner() : "", configuration);
          o.putJSONArray("selectedUsers", array -> {
            selected.getUsers().forEach(user -> array.addJSONObject(item ->
                item.put("id", user.getId()).put("label", user.getDisplayedName())));
            return array;
          });
        }
      }
      return o;
    }));
  }

  private void feedResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf, String type) throws IOException {
    var model = HomepageWidgets.feedWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"), type);
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> {
      o.put("configured", !content.revision().isEmpty()).put("title", content.title())
          .put("zone", displayedZone).put("order", content.layout().order())
          .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled()).put("revision", content.revision()).put("csrf", csrf);
      if ("events".equals(type)) {
        var configuration = model.eventsConfiguration();
        o.put("source", configuration.source()).put("maxDays", configuration.maxDays())
            .put("includeToday", configuration.includeToday()).put("personal", configuration.personal())
            .put("importantOnly", configuration.importantOnly()).put("showMore", configuration.showMore());
      } else {
        o.put("source", model.rssConfiguration().source()).put("rendering", model.rssConfiguration().rendering());
      }
      return o;
    }));
  }

  private void ephemerisResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.ephemerisWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o.put("configured", !content.revision().isEmpty())
        .put("title", content.title()).put("zone", displayedZone)
        .put("order", content.layout().order()).put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled())
        .put("revision", content.revision()).put("csrf", csrf)));
  }

  private HomepageContentStore.Layout submittedLayout(HttpServletRequest request, boolean enabled) {
    return new HomepageContentStore.Layout(request.getParameter("zone"),
        Integer.parseInt(request.getParameter("order")), enabled, submittedShowTitle(request));
  }

  private Boolean submittedShowTitle(HttpServletRequest request) {
    String value = request.getParameter("showTitle");
    return value == null ? null : Boolean.valueOf(value);
  }

  private boolean option(HttpServletRequest request, String name) {
    return request.getParameter(name) == null || Boolean.parseBoolean(request.getParameter(name));
  }

  private void mediaResponse(HttpServletResponse response, HomepagePage page, String widget,
      String language, String csrf) throws IOException {
    var model = HomepageWidgets.mediaWidget(store, page, widget, language);
    var configuration = model.mediaConfiguration();
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o.put("configured", !content.revision().isEmpty())
        .put("title", content.title()).put("zone", displayedZone)
        .put("order", content.layout().order()).put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled())
        .put("display", configuration.display()).put("showMediaNames", configuration.showMediaNames())
        .put("sourceType", configuration.sourceType()).put("source", configuration.source())
        .put("size", configuration.size()).put("revision", content.revision()).put("csrf", csrf)));
  }

  private void publicationsResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var model = HomepageWidgets.publicationsWidget(store, page, widget, language,
        (org.silverpeas.looks.aurora.LookAuroraHelper)
            request.getSession(false).getAttribute("Silverpeas_LookHelper"));
    var configuration = model.publicationsConfiguration();
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o.put("configured", !content.revision().isEmpty())
        .put("title", content.title()).put("zone", displayedZone)
        .put("order", content.layout().order()).put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled())
        .put("spaceId", configuration.spaceId()).put("size", configuration.size())
        .put("showMore", configuration.showMore()).put("revision", content.revision()).put("csrf", csrf)));
  }

  private void newsWidgetResponse(HttpServletRequest request, HttpServletResponse response,
      HomepagePage page, String widget, String language, String csrf) throws IOException {
    var helper = (org.silverpeas.looks.aurora.LookAuroraHelper)
        request.getSession(false).getAttribute("Silverpeas_LookHelper");
    var model = HomepageWidgets.newsWidget(store, page, widget, language, helper);
    var news = model.newsConfiguration();
    var content = model.content();
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o.put("configured", !content.revision().isEmpty())
        .put("title", content.title()).put("zone", displayedZone)
        .put("order", content.layout().order()).put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled())
        .put("source", news.source()).put("size", news.size()).put("importantOnly", news.importantOnly())
        .put("showMoreNews", news.showMoreNews()).put("showAllNews", news.showAllNews())
        .put("includeSubspaces", news.includeSubspaces())
        .put("rendering", news.rendering()).put("revision", content.revision()).put("csrf", csrf)));
  }

  private byte[] image(HttpServletRequest request) throws IOException, ServletException {
    var part = request.getPart("image");
    if (part == null || part.getSize() == 0 || part.getSize() > 5242880) {
      throw new IllegalArgumentException("Missing image");
    }
    try (var stream = part.getInputStream();
        var input = ImageIO.createImageInputStream(stream)) {
      var readers = ImageIO.getImageReaders(input);
      if (!readers.hasNext()) {
        throw new IllegalArgumentException("Unsupported image");
      }
      var reader = readers.next();
      try {
        reader.setInput(input);
        if ((long) reader.getWidth(0) * reader.getHeight(0) > 16000000) {
          throw new IllegalArgumentException("Image dimensions too large");
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(reader.read(0), "png", output);
        return output.toByteArray();
      } finally {
        reader.dispose();
      }
    } finally {
      part.delete();
    }
  }

  private static String csrfToken(HttpSession session) {
    synchronized (session) {
      String token = (String) session.getAttribute(TOKEN);
      if (token == null) {
        token = UUID.randomUUID().toString();
        session.setAttribute(TOKEN, token);
      }
      return token;
    }
  }

  private boolean validToken(String expected, String actual) {
    return actual != null && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
        actual.getBytes(StandardCharsets.UTF_8));
  }

  private void contentResponse(HttpServletResponse response, HomepagePage page,
      HomepageContentStore.Content content, String csrf) throws IOException {
    String displayedZone = store.displayedZone(page, content.layout().zone());
    json(response, JSONCodec.encodeObject(o -> o.put("title", content.title())
        .put("html", content.html()).put("revision", content.revision()).put("csrf", csrf)
        .put("zone", displayedZone).put("order", content.layout().order())
        .put("showTitle", content.layout().isTitleVisible()).put("enabled", content.layout().enabled())));
  }

  private void json(HttpServletResponse response, String json) throws IOException {
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write(json);
  }
}
