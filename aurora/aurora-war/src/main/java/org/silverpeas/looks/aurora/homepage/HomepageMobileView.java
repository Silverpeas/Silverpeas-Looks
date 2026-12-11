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

import com.fasterxml.jackson.annotation.JsonInclude;
import org.owasp.html.AttributePolicy;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.silverpeas.components.gallery.constant.MediaResolution;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.admin.user.model.UserDetailsSearchCriteria;
import org.silverpeas.looks.aurora.AuroraNews;
import org.silverpeas.looks.aurora.NewsList;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.contribution.publication.dao.PublicationCriteria;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.looks.aurora.LookAuroraHelper;
import org.silverpeas.looks.aurora.service.weather.City;

import java.io.IOException;
import java.text.DateFormat;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.silverpeas.core.admin.user.constant.UserState.BLOCKED;
import static org.silverpeas.core.admin.user.constant.UserState.DEACTIVATED;
import static org.silverpeas.core.admin.user.constant.UserState.REMOVED;

/** Read-only HTML fragments that can be displayed independently of Aurora's desktop scripts. */
public record HomepageMobileView(String kind, String owner, List<Row> rows) {

  private static final String INLINE_IMAGE = "data:image/png;base64,";
  private static final PolicyFactory FRAGMENT_POLICY = fragmentPolicy(
      (element, attribute, url) -> imageSource(url));

  private static PolicyFactory fragmentPolicy(AttributePolicy imageSource) {
    return Sanitizers.FORMATTING.and(Sanitizers.BLOCKS)
        .and(new HtmlPolicyBuilder()
            .allowUrlProtocols("http", "https", "mailto", "data")
            .allowElements("a", "img", "ul", "small", "table", "thead", "tbody", "tfoot", "tr", "th", "td")
            .allowAttributes("href").matching((element, attribute, url) -> imageSource(url))
            .onElements("a")
            .allowAttributes("src").matching(imageSource).onElements("img")
            .allowAttributes("alt").onElements("img")
            .allowAttributes("class")
            .matching(java.util.regex.Pattern.compile("homepage-shortcuts-(?:tiles|icons|buttons|cards|launcher|banners)|homepage-news-slider"))
            .onElements("ul")
            .allowAttributes("data-previous", "data-next").onElements("ul")
            .allowElements("div")
            .allowAttributes("class")
            .matching(java.util.regex.Pattern.compile(
                "homepage-image-frame image-width-(?:original|full|wide|half)"
                    + " image-align-(?:left|center|right)"
                    + " image-ratio-(?:original|landscape|square|portrait) image-fit-(?:contain|cover)"
                    + "(?: image-pixel-width)?(?: image-pixel-height)?"))
            .onElements("div")
            .allowAttributes("style")
            .matching(java.util.regex.Pattern.compile(
                "(?:--image-pixel-width:[1-9][0-9]{0,3};)?"
                    + "(?:--image-pixel-height:[1-9][0-9]{0,3};)?"
                    + "(?:--image-crop-x:(?:[0-9]{1,2}|100)%;--image-crop-y:(?:[0-9]{1,2}|100)%;"

                    + "--image-crop-zoom:(?:[12][0-9]{2}|300)%)?"))
            .onElements("div")
            .toFactory());
  }

  private static String imageSource(String url) {
    return url.regionMatches(true, 0, "data:", 0, 5) ? null : url;
  }

  static HomepageMobileView render(HomepagePage page, HomepageLayout layout,
      List<HomepageContentStore.Widget> widgets) {
    return render(layout, page, widgets, HomepageMobileView::staticFragment,
        widget -> FRAGMENT_POLICY, null);
  }

  static HomepageMobileView render(HomepagePage page, HomepageLayout layout,
      List<HomepageContentStore.Widget> widgets, User user, String language,
      HomepageContentStore store) {
    return render(page, layout, widgets, user, language, store, null);
  }

  static HomepageMobileView render(HomepagePage page, HomepageLayout layout,
      List<HomepageContentStore.Widget> widgets, User user, String language,
      HomepageContentStore store, Weather weather) {
    return render(page, layout, widgets, user, language, store, weather, widget -> "");
  }

  static HomepageMobileView render(HomepagePage page, HomepageLayout layout,
      List<HomepageContentStore.Widget> widgets, User user, String language,
      HomepageContentStore store, Weather weather,
      Function<HomepageContentStore.Widget, String> extensionFragment) {
    return render(layout, page, widgets, widget -> {
      if ("medias".equals(widget.type())) {
        return medias(widget, user);
      }
      boolean space = "spaces".equals(page.kind());
      String spaceId = space ? page.owner() : "";
      return switch (widget.type()) {
        case "news" -> news(widget, spaceId, user.getId(), language);
        case "subscriptions" -> space ? "" : newsList(LookAuroraHelper.readConfiguredSubscriptions(
            widget.subscriptionsConfiguration(), user.getId()));
        case "events" -> space ? events(widget, spaceId, user.getId(), language) : "";
        case "publications" -> publications(widget, spaceId, user.getId());
        case "users", "selectedUsers" -> users(widget, spaceId, user, language);
        case "spaceAdmins" -> spaceAdmins(page, widget, language);
        case "navigation" -> space ? navigation(widget, spaceId, user.getId(), language) : "";
        case "image" -> image(store, page, widget);
        case "faq" -> faq(widget, user.getId());
        case "rss" -> rss(widget, user.getId());
        case "ephemeris" -> ephemeris(language);
        default -> widget.isExtension() ? extensionFragment.apply(widget) : staticFragment(widget);
      };
    }, widget -> fragmentPolicy((element, attribute, url) -> localImage(store, page, widget, url)),
        weather);
  }

  private static String localImage(HomepageContentStore store, HomepagePage page,
      HomepageContentStore.Widget widget, String url) {
    if ("image".equals(widget.type()) && url.startsWith(INLINE_IMAGE)) {
      return url;
    }
    String query = "?kind=" + page.kind() + "&owner=" + page.reference() + "&widget="
        + widget.id() + "&action=asset&name=";
    var asset = Pattern.compile("(?:/[^/?#]+)*/AuroraHomepageContent" + Pattern.quote(query)
        + "([a-f0-9-]{36}\\.png)").matcher(url);
    if (!asset.matches() || url.startsWith("//")) {
      return imageSource(url);
    }
    try {
      return embeddedImage(store, page, widget, asset.group(1));
    } catch (IOException e) {
      return imageSource(url);
    }
  }

  private static String image(HomepageContentStore store, HomepagePage page,
      HomepageContentStore.Widget widget) {
    var config = widget.imageConfiguration();
    if (config.fileName().isEmpty()) {
      return "";
    }
    String src;
    try {
      src = embeddedImage(store, page, widget, config.fileName());
    } catch (IOException e) {
      return "";
    }
    String alt = config.alt();
    boolean linked = !config.url().isEmpty();
    String image = "<img src=\"" + src + "\" alt=\""
        + escape(linked && alt.isEmpty() ? widget.getTitle() : alt) + "\">";
    String content = linked ? "<a href=\"" + escape(config.url()) + "\">" + image + "</a>" : image;
    String cropStyle = config.getDisplayStyle();
    String style = cropStyle.isEmpty() ? "" : " style=\"" + cropStyle + "\"";
    return config.hasCustomDisplay()
        ? "<div class=\"" + config.getDisplayClass() + "\"" + style + ">" + content + "</div>" : content;
  }

  private static String embeddedImage(HomepageContentStore store, HomepagePage page,
      HomepageContentStore.Widget widget, String filename) throws IOException {
    return INLINE_IMAGE + Base64.getEncoder().encodeToString(
        store.readAsset(page, widget.id(), filename));
  }

  private static HomepageMobileView render(HomepageLayout layout, HomepagePage page,
      List<HomepageContentStore.Widget> widgets,
      Function<HomepageContentStore.Widget, String> fragments,
      Function<HomepageContentStore.Widget, PolicyFactory> policies, Weather weather) {
    var byZone = new LinkedHashMap<String, List<Widget>>();
    layout.getOrderedZoneIds().forEach(zone -> byZone.put(zone, new ArrayList<>()));
    var firstZone = byZone.firstEntry().getValue();
    for (var widget : widgets) {
      if (!widget.isEnabled()) {
        continue;
      }
      String html = policies.apply(widget).sanitize(fragments.apply(widget));
      Weather widgetWeather = "weather".equals(widget.type()) ? weather : null;
      boolean search = "search".equals(widget.type());
      Boolean taxonomy = search
          ? widget.searchConfiguration() == null || "taxonomy".equals(widget.searchConfiguration().mode())
          : null;
      if (!html.isBlank() || search || widgetWeather != null) {
        byZone.getOrDefault(widget.getZone(), firstZone)
            .add(new Widget(widget.id(), widget.type(), widget.isTitleVisible() ? widget.getTitle() : "", html, widgetWeather, taxonomy));
      }
    }
    var rows = layout.rows().stream().map(row -> new Row(row.zones().stream()
        .map(zone -> new Zone(zone.id(), zone.width(), List.copyOf(byZone.get(zone.id()))))
        .toList())).toList();
    return new HomepageMobileView(page.kind(), page.owner(), rows);
  }

  private static String staticFragment(HomepageContentStore.Widget widget) {
    return switch (widget.type()) {
      case "html" -> widget.getHtml();
      case "shortcuts" -> shortcuts(widget.shortcutsConfiguration());
      default -> "";
    };
  }

  private static String shortcuts(HomepageContentStore.ShortcutsConfiguration configuration) {
    String presentation = configuration.presentation();
    boolean showDescription = "cards".equals(presentation) || "banners".equals(presentation);
    String list = "links".equals(presentation) ? "<ul>"
        : "<ul class=\"homepage-shortcuts-" + presentation + "\">";
    return configuration.entries().stream().map(link -> {
      String label = escape(link.label().isEmpty() ? link.url() : link.label());
      String image = "buttons".equals(presentation) ? "" : illustration(link.iconUrl());
      String content = showDescription ? "<strong>" + label + "</strong>" : label;
      if (showDescription && !link.description().isEmpty()) {
        content += "<small>" + escape(link.description()) + "</small>";
      }
      return "<li><a href=\"" + escape(link.url()) + "\">" + image + content + "</a></li>";
    }).collect(Collectors.joining("", list, "</ul>"));
  }

  private static String news(HomepageContentStore.Widget widget, String spaceId, String userId,
      String language) {
    var config = widget.newsConfiguration();
    NewsList news = spaceId.isEmpty() ? LookAuroraHelper.readNewsFromSources(config, userId)
        : LookAuroraHelper.getNewsOfSpace(spaceId, userId, config.includeSubspaces(), config.importantOnly(),
            config.size());
    var items = news.getNews();
    if (!"SLIDER".equals(config.rendering()) || items.isEmpty()) {
      return newsList(items);
    }
    String previous = HomepageWidgets.label("look.home.news.slider.previous", language);
    String next = HomepageWidgets.label("look.home.news.slider.next", language);
    String slider = "<ul class=\"homepage-news-slider\" data-previous=\"" + escape(previous)
        + "\" data-next=\"" + escape(next) + "\">";
    return items.stream()
        .map(item -> "<li><a href=\"" + escape(item.getPermalink()) + "\">"
            + illustration(item.getThumbnailURL()) + escape(item.getTitle()) + "</a>"
            + ((item.getDescription() != null && !item.getDescription().isBlank())
                ? "<p>" + escape(item.getDescription()) + "</p>" : "")
            + "</li>")
        .collect(Collectors.joining("", slider, "</ul>"));
  }

  private static String newsList(List<AuroraNews> items) {
    if (items.isEmpty()) {
      return "";
    }
    return items.stream()
        .map(item -> "<li><a href=\"" + escape(item.getPermalink()) + "\">"
            + illustration(item.getThumbnailURL()) + escape(item.getTitle()) + "</a></li>")
        .collect(Collectors.joining("", "<ul>", "</ul>"));
  }

  private static String events(HomepageContentStore.Widget widget, String spaceId, String userId,
      String language) {
    var config = widget.eventsConfiguration();
    var events = LookAuroraHelper.readNextEvents(HomepageWidgets.spaceCalendars(spaceId, userId),
        config.includeToday(), config.maxDays(), config.importantOnly());
    var format = DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag(language));
    return events.getNextEventsDates().stream().map(day -> day.getEvents().stream()
        .map(event -> listItem(event.getDetail().getOccurrencePermalinkUrl().toString(),
            event.getDetail().getTitle()))
        .collect(Collectors.joining("", "<p>" + escape(format.format(day.getDate())) + "</p><ul>",
            "</ul>")))
        .collect(Collectors.joining());
  }

  private static String publications(HomepageContentStore.Widget widget, String spaceId,
      String userId) {
    var organization = OrganizationController.get();
    String scope = spaceId.isEmpty() ? widget.publicationsConfiguration().spaceId() : spaceId;
    var components = scope.isBlank() || "-1".equals(scope)
        ? Stream.of("kmelia", "toolbox", "kmax")
            .flatMap(type -> Arrays.stream(organization.getComponentIdsForUser(userId, type)))
            .distinct().toList()
        : Arrays.stream(organization.getAvailCompoIds(scope, userId))
            .filter(id -> id.startsWith("kmelia") || id.startsWith("toolbox") || id.startsWith("kmax"))
            .toList();
    int size = widget.publicationsConfiguration().size();
    if (components.isEmpty() || size <= 0) {
      return "";
    }
    var criteria = PublicationCriteria.excludingTrashNodeOnComponentInstanceIds(components)
        .ofStatus(PublicationDetail.VALID_STATUS)
        .visibleAt(OffsetDateTime.now())
        .takingAliasesIntoAccount()
        .orderByDescendingBeginDate()
        .limitTo(size);
    return list(PublicationService.get().getAuthorizedPublicationsForUserByCriteria(userId, criteria)
        .stream().map(publication -> listItem(publication.getPermalink(), publication.getName())));
  }

  private static String users(HomepageContentStore.Widget widget, String spaceId, User viewer,
      String language) {
    var configuration = widget.usersConfiguration();
    var fields = configuration.fields().isBlank() ? List.<String>of() :
        List.of(configuration.fields().trim().split("\\s+"));
    var organization = OrganizationController.get();
    boolean selected = "selectedUsers".equals(widget.type());
    String[] selectedIds = configuration.userIds().split(" ");
    boolean groupSelection = selected && configuration.usesGroup();
    if (selected && !groupSelection && configuration.userIds().isEmpty()) {
      return "";
    }
    var criteria = new UserDetailsSearchCriteria().onUserStatesToExclude(BLOCKED, DEACTIVATED, REMOVED);
    if (selected && !groupSelection) {
      criteria.onUserIds(selectedIds);
    } else if (!configuration.group().isBlank() && !"-1".equals(configuration.group())) {
      criteria.onGroupIds(configuration.group());
    }
    Stream<User> members = groupSelection
        ? org.silverpeas.looks.aurora.LookAuroraHelper
            .getHomepageGroupMembers(organization, viewer, configuration).stream()
        : spaceId.isEmpty() ? organization.searchUsers(criteria).stream()
        : Arrays.stream(organization.getAvailCompoIds(spaceId, viewer.getId()))
            .flatMap(id -> Arrays.stream(organization.getAllUsers(id))).map(User.class::cast);
    members = members
        .filter(member -> (!selected && !spaceId.isEmpty()) || !viewer.isDomainRestricted()
            || member.isAccessAdmin() || viewer.getDomainId().equals(member.getDomainId()))
        .filter(member -> !List.of(BLOCKED, DEACTIVATED, REMOVED).contains(member.getState()));
    if (selected && !groupSelection) {
      var byId = members.collect(Collectors.toMap(User::getId, Function.identity(),
          (first, duplicate) -> first));
      members = Arrays.stream(selectedIds).distinct().filter(byId::containsKey).map(byId::get);
    } else if (!groupSelection) {
      members = members.distinct().sorted(new UserDetail.OnCreationDate().reversed())
          .limit(configuration.size());
    }
    return list(members
        .map(member -> {
          String avatar = configuration.avatar() ? member.getSmallAvatar() : "";
          String image = avatar == null || avatar.isBlank() ? "" :
              illustration(URLUtil.getApplicationURL() + avatar);
          String details = userDetails(organization, viewer, member, fields, language);
          return "<li>" + image + escape(member.getDisplayedName()) + details + "</li>";
        }));
  }

  private static String spaceAdmins(HomepagePage page, HomepageContentStore.Widget widget,
      String language) {
    if (!"spaces".equals(page.kind())) {
      return "";
    }
    String html = list(HomepageWidgets.spaceAdmins(page, List.of(widget)).stream()
        .map(admin -> "<li>" + illustration(URLUtil.getApplicationURL() + admin.getSmallAvatar())
            + escape(admin.getDisplayedName()) + "</li>"));
    return html.isEmpty()
        ? "<p>" + escape(HomepageWidgets.label("look.home.widget.spaceAdmins.empty", language)) + "</p>"
        : html;
  }

  private static String userDetails(OrganizationController organization, User viewer, User member,
      List<String> fields, String language) {
    if (fields.isEmpty() || viewer.isAccessGuest() ||
        (viewer.isDomainRestricted() && !member.isAccessAdmin() &&
            !viewer.getDomainId().equals(member.getDomainId()))) {
      return "";
    }
    var profile = organization.getUserFull(member.getId());
    if (profile == null) {
      return "";
    }
    var values = new LinkedHashMap<String, String>();
    values.put("emailAddress", profile.getEmailAddress());
    Arrays.stream(profile.getPropertiesNames())
        .forEach(field -> values.put(field, profile.getValue(field)));
    values.putAll(profile.getDefinedExtraFormValues(language));
    return fields.stream()
        .map(values::get)
        .filter(value -> value != null && !value.isBlank())
        .map(value -> "<br>" + escape(value))
        .collect(Collectors.joining());
  }

  private static String medias(HomepageContentStore.Widget widget, User user) {
    var configuration = widget.mediaConfiguration();
    return list(LookAuroraHelper.readConfiguredMedias(configuration, user).stream()
        .map(media -> {
          String title = escape(media.getTitle());
          String label = configuration.showMediaNames() ? "" : " aria-label=\"" + title + "\"";
          return "<li><a href=\"" + escape(media.getPermalink()) + "\"" + label + ">"
              + illustration(media.getApplicationThumbnailUrl(MediaResolution.PREVIEW))
              + (configuration.showMediaNames() ? title : "") + "</a></li>";
        }));
  }

  private static String faq(HomepageContentStore.Widget widget, String userId) {
    var questions = LookAuroraHelper.readConfiguredQuestions(widget.faqConfiguration(), userId);
    return questions == null ? "" : list(questions.getList().stream()
        .map(question -> listItem(URLUtil.getApplicationURL() + "/RquestionReply/"
            + question.getInstanceId() + "/" + question.getURL(),
            question.getTitle())));
  }

  private static String rss(HomepageContentStore.Widget widget, String userId) {
    var feeds = LookAuroraHelper.readConfiguredRSSFeeds(widget.rssConfiguration(), userId);
    return feeds == null ? "" : list(feeds.getAggregatedItems().stream()
        .map(item -> listItem(item.getItemLink(), item.getItemTitle())));
  }

  private static String ephemeris(String language) {
    var date = LocalDate.now();
    var format = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
        .withLocale(Locale.forLanguageTag(language));
    return "<p>" + escape(date.format(format)) + "</p><p>Nous fêtons les "
        + escape(HomepageEphemeris.nameOn(date)) + "</p>";
  }

  private static String navigation(HomepageContentStore.Widget widget, String spaceId,
      String userId, String language) {
    var items = HomepageWidgets.navigationItems(spaceId, widget.navigationConfiguration(), userId,
        language);
    return list(items.stream().map(item -> listItem(URLUtil.getApplicationURL()
        + (item.space() ? "/Space/" : "/Component/") + item.id(), item.label())));
  }

  private static String list(Stream<String> items) {
    String content = items.collect(Collectors.joining());
    return content.isEmpty() ? "" : "<ul>" + content + "</ul>";
  }

  private static String illustration(String url) {
    return url == null || url.isBlank() ? "" : "<img src=\"" + escape(url) + "\" alt=\"\"><br>";
  }

  private static String listItem(String url, String title) {
    return "<li><a href=\"" + escape(url) + "\">" + escape(title) + "</a></li>";
  }

  private static String escape(String text) {
    return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;");
  }

  public record Row(List<Zone> zones) {
  }

  public record Zone(String id, int width, List<Widget> widgets) {
  }

  public record Weather(List<City> cities, String today, String tomorrow, String unavailable) {
  }

  public record Widget(String id, String type, String title, String html,
                       @JsonInclude(JsonInclude.Include.NON_NULL)
                       Weather weather,
                       @JsonInclude(JsonInclude.Include.NON_NULL)
                       Boolean taxonomy) {
    public Widget(String id, String type, String title, String html, Weather weather) {
      this(id, type, title, html, weather, null);
    }

    public Widget(String id, String type, String title, String html) {
      this(id, type, title, html, null);
    }
  }
}
