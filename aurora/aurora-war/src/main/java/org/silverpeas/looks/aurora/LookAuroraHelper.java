package org.silverpeas.looks.aurora;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.silverpeas.looks.aurora.homepage.HomepageContentStore;
import org.silverpeas.looks.aurora.homepage.HomepagePage;
import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.silverpeas.components.almanach.AlmanachSettings;
import org.silverpeas.components.delegatednews.model.DelegatedNews;
import org.silverpeas.components.delegatednews.service.DelegatedNewsService;
import org.silverpeas.components.questionreply.QuestionReplyException;
import org.silverpeas.components.questionreply.model.Question;
import org.silverpeas.components.questionreply.service.QuestionManagerProvider;
import org.silverpeas.components.quickinfo.model.News;
import org.silverpeas.components.quickinfo.model.QuickInfoService;
import org.silverpeas.components.quickinfo.service.QuickInfoDateComparatorDesc;
import org.silverpeas.components.rssaggregator.model.RSSItem;
import org.silverpeas.components.rssaggregator.model.SPChannel;
import org.silverpeas.components.rssaggregator.service.RSSService;
import org.silverpeas.components.rssaggregator.service.RSSServiceProvider;
import org.silverpeas.core.admin.component.model.*;
import org.silverpeas.core.admin.domain.model.Domain;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.service.SpaceWithSubSpacesAndComponents;
import org.silverpeas.core.admin.space.SpaceInst;
import org.silverpeas.core.admin.space.SpaceInstLight;
import org.silverpeas.core.admin.user.model.*;
import org.silverpeas.core.calendar.Priority;
import org.silverpeas.core.contribution.content.form.Form;
import org.silverpeas.core.contribution.content.wysiwyg.service.WysiwygController;
import org.silverpeas.core.contribution.model.WysiwygContent;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.template.publication.PublicationTemplate;
import org.silverpeas.core.contribution.template.publication.PublicationTemplateImpl;
import org.silverpeas.core.contribution.template.publication.PublicationTemplateManager;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.index.search.model.SearchResult;
import org.silverpeas.core.mylinks.model.LinkDetail;
import org.silverpeas.core.search.SearchService;
import org.silverpeas.core.subscription.SubscriptionServiceProvider;
import org.silverpeas.core.subscription.service.ComponentSubscription;
import org.silverpeas.core.subscription.util.SubscriptionList;
import org.silverpeas.core.util.ArrayUtil;
import org.silverpeas.core.util.CollectionUtil;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.core.web.look.DefaultLayoutConfiguration;
import org.silverpeas.core.web.look.LookHelper;
import org.silverpeas.core.web.look.LookSilverpeasV5Helper;
import org.silverpeas.core.web.look.Shortcut;
import org.silverpeas.core.web.util.WebRedirection;
import org.silverpeas.core.webapi.calendar.CalendarResourceURIs;
import org.silverpeas.core.webapi.calendar.CalendarWebManager;
import org.silverpeas.core.webapi.mylinks.MyLinksWebManager;
import org.silverpeas.kernel.SilverpeasRuntimeException;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.util.StringUtil;
import org.silverpeas.looks.aurora.service.almanach.CalendarEventOccurrenceEntity;
import org.silverpeas.looks.aurora.service.weather.City;
import org.silverpeas.looks.aurora.service.weather.WeatherSettings;

import java.util.*;
import java.util.stream.Collectors;

import static java.util.Collections.emptySet;
import static java.util.Optional.ofNullable;
import static java.util.stream.Stream.of;
import static org.silverpeas.core.admin.space.SpaceInst.SPACE_KEY_PREFIX;
import static org.silverpeas.core.admin.user.constant.UserState.*;
import static org.silverpeas.kernel.util.StringUtil.EMPTY;
import static org.silverpeas.kernel.util.StringUtil.split;
import static org.silverpeas.looks.aurora.AuroraSpaceHomePage.TEMPLATE_NAME;

@SuppressWarnings("unused")
public class LookAuroraHelper extends LookSilverpeasV5Helper {
  /** Latest accessible media from a gallery or the galleries of a space and its descendants. */
  public List<org.silverpeas.components.gallery.model.Media> getConfiguredMedias(
      org.silverpeas.looks.aurora.homepage.HomepageContentStore.MediaConfiguration configuration) {
    return readConfiguredMedias(configuration, getUserDetail());
  }

  public static List<org.silverpeas.components.gallery.model.Media> readConfiguredMedias(
      HomepageContentStore.MediaConfiguration configuration, User user) {
    if (configuration.source().isEmpty()) { return List.of(); }
    var organization = org.silverpeas.core.admin.service.OrganizationController.get();
    var allowed = new java.util.HashSet<>(java.util.Arrays.asList(
        organization.getComponentIdsForUser(user.getId(), "gallery")));
    java.util.stream.Stream<String> sources = "gallery".equals(configuration.sourceType())
        ? java.util.stream.Stream.of(configuration.source())
        : java.util.Arrays.stream(organization.getAllComponentIdsRecur(configuration.source()));
    var galleries = sources.filter(allowed::contains).distinct().filter(id -> {
      var app = organization.getComponentInstLight(id);
      return app != null && !app.isHidden() && "gallery".equals(app.getName());
    }).toList();
    if (galleries.isEmpty()) { return List.of(); }
    var service = org.silverpeas.components.gallery.service.MediaServiceProvider.getMediaService();
    return galleries.stream().flatMap(id -> service.getLastRegisteredMedia(id).stream())
        .filter(media -> media.canBeAccessedBy(user))
        .sorted(java.util.Comparator.comparing(org.silverpeas.components.gallery.model.Media::getCreationDate,
            java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
            .thenComparing(org.silverpeas.components.gallery.model.Media::getId))
        .limit(configuration.size()).toList();
  }


  private static final String DEFAULT_VALUE = "toBeDefined";
  private static final String BANNER_ALL_SPACES = "*";
  private static final String PROPERTY_NEWS_MAIN = "home.news";
  private static final String PROPERTY_NEWS_SECONDARY = "home.news.secondary";
  private static final String PROPERTY_NEWS_THIRD = "home.news.third";
  private static final String PROPERTY_SPACEHOMEPAGE_CUSTOMTEMPLATE = "space.homepage.management" +
      ".customtemplate.";
  private static final String QUICKINFO = "quickinfo";
  private final DelegatedNewsService delegatedNewsService;
  private final Administration admin;
  private final QuickInfoService quickInfoService;
  private final WeatherSettings weatherSettings;
  private final LocalizationBundle messages;
  private LookSettings settings;
  private List<Domain> directoryDomains = null;
  private List<Group> directoryGroups = null;

  // Main search form session objects
  private PublicationTemplate mainSearchTemplate = null;
  private boolean mainSearchTemplateLoaded = false;

  public static LookHelper newLookHelper(HttpSession session) {
    LookHelper lookHelper = new LookAuroraHelper(session);
    session.setAttribute(LookHelper.SESSION_ATT, lookHelper);
    return lookHelper;
  }

  private LookAuroraHelper(HttpSession session) {
    super(session);
    delegatedNewsService = DelegatedNewsService.get();
    admin = Administration.get();
    quickInfoService = QuickInfoService.get();
    String language = getMainSessionController().getFavoriteLanguage();
    messages =
        ResourceLocator.getLocalizationBundle("org.silverpeas.looks.aurora.multilang.lookBundle",
            language);

    weatherSettings = WeatherSettings.get();
    weatherSettings.setSettingsFile(getSettings("home.weather.settings",
        WeatherSettings.DEFAULT_SETTINGS));
  }

  @Override
  public void initLayoutConfiguration() {
    super.initLayoutConfiguration();
    DefaultLayoutConfiguration layout = (DefaultLayoutConfiguration) super.getLayoutConfiguration();
    layout.setHeaderURL("/look/jsp/TopBar.jsp");
    layout.setBodyURL("/look/jsp/bodyPartAurora.jsp");
    layout.setBodyNavigationURL("/look/jsp/DomainsBar.jsp");

    settings = new LookSettings(getSettingsBundle());
  }

  public List<BannerMainItem> getBannerMainItems() {
    String param = getSettings("banner.spaces", "*");
    if (StringUtil.isDefined(param)) {
      List<String> definedSpaceIds = new ArrayList<>();
      if (param.contains("*")) {
        definedSpaceIds = getExplicitlyDefinedSpaceIds();
      }
      String[] spaceIds = StringUtils.split(param);
      return getBannerMainItemOfSpaces(spaceIds, definedSpaceIds);
    }
    return new ArrayList<>();
  }

  private List<BannerMainItem> getBannerMainItemOfSpaces(final String[] spaceIds,
      final List<String> definedSpaceIds) {
    List<BannerMainItem> items = new ArrayList<>();
    OrganizationController oc = getOrganisationController();
    for (String spaceId : spaceIds) {
      if (BANNER_ALL_SPACES.equals(spaceId)) {
        List<String> allRootSpaceIds =
            new ArrayList<>(Arrays.asList(oc.getAllRootSpaceIds(getUserId())));
        allRootSpaceIds.removeAll(definedSpaceIds);
        for (String rootSpaceId : allRootSpaceIds) {
          items.add(getBannerMainItem(rootSpaceId));
        }
      } else {
        if (oc.isSpaceAvailable(spaceId, getUserId())) {
          items.add(getBannerMainItem(spaceId));
        }
      }
    }
    return items;
  }

  private BannerMainItem getBannerMainItem(String spaceId) {
    OrganizationController oc = getOrganisationController();
    String mode = "inherit";
    try {
      mode = HomepageContentStore.forInstallation()
          .readBannerNavigation(new HomepagePage("spaces", spaceId));
    } catch (IOException e) {
      SilverLogger.getLogger(this).error(e);
    }
    return new BannerMainItem(oc.getSpaceInstLightById(spaceId), mode,
        settings.isDisplayMenuSubElements(), settings.isDisplayMegaMenu());
  }

  private List<String> getExplicitlyDefinedSpaceIds() {
    List<String> spaceIds = new ArrayList<>();
    spaceIds.add(getProjectsSpaceId());
    spaceIds.add(getSettings("applications.spaceId", ""));
    String bannerSpaceIds = getSettings("banner.spaces", "*");
    for (String bannerSpaceId : StringUtils.split(bannerSpaceIds)) {
      if (!BANNER_ALL_SPACES.equals(bannerSpaceId)) {
        spaceIds.add(bannerSpaceId);
      }
    }
    return spaceIds;
  }

  public String getProjectsSpaceId() {
    return getSettings("projects.spaceId", "0");
  }

  public List<Project> getProjects() {
    return getProjects(false);
  }

  public List<Project> getProjects(boolean includeApps) {
    List<Project> projects = new ArrayList<>();
    OrganizationController controller = getOrganisationController();
    String[] spaceIds = controller.getAllowedSubSpaceIds(getUserId(), getProjectsSpaceId());
    for (String spaceId : spaceIds) {
      SpaceInstLight space = controller.getSpaceInstLightById(spaceId);
      if (space != null) {
        Project project = new Project(space);
        if (includeApps) {
          project.setComponents(getComponents(space.getId()));
        }
        projects.add(project);
      }
    }
    return projects;
  }

  private List<SilverpeasComponentInstance> getComponents(String spaceId) {
    List<SilverpeasComponentInstance> components = new ArrayList<>();
    OrganizationController controller = getOrganisationController();
    String[] componentIds = controller.getAvailCompoIdsAtRoot(spaceId, getUserId());
    for (String componentId : componentIds) {
      SilverpeasComponentInstance component = controller.getComponentInstLight(componentId);
      if (component != null && !component.isHidden()) {
        components.add(component);
      }
    }
    return components;
  }

  public String getLoginHomePage() {
    return getSettings("loginHomepage", URLUtil.getApplicationURL() + "/look/jsp/Main.jsp");
  }

  public List<Shortcut> getToolsShortcuts() {
    return getShortcuts("tool");
  }

  public List<Shortcut> getShortcuts(String id) {
    List<Shortcut> shortcuts = new ArrayList<>();
    boolean end = false;
    int i = 1;
    while (!end) {
      String prefix = "Shortcut." + id + "." + i;
      String url = getSettings(prefix + ".Url", null);
      if (StringUtil.isDefined(url)) {
        String target = getSettings(prefix + ".Target", DEFAULT_VALUE);
        String altText = getSettings(prefix + ".AltText", DEFAULT_VALUE);
        String iconUrl = getSettings(prefix + ".IconUrl", null);
        Shortcut shortcut = new Shortcut(iconUrl, target, url, altText);
        shortcuts.add(shortcut);
        i++;
      } else {
        end = true;
      }
    }
    return shortcuts;
  }

  public List<City> getConfiguredWeatherCities() {
    return weatherSettings.getCities();
  }

  public List<City> getWeatherCities() {
    if (!getSettings("home.weather", false)) {
      return Collections.emptyList();
    }

    return weatherSettings.getCities();
  }

  public org.silverpeas.looks.aurora.homepage.HomepageContentStore.PublicationsConfiguration
      getDefaultPublicationsConfiguration() {
    return new org.silverpeas.looks.aurora.homepage.HomepageContentStore.PublicationsConfiguration(
        getSettings("home.publications.spaceid", "").trim(),
        Integer.parseInt(getSettings("home.publications.nb", "3")), true);
  }

  public List<PublicationDetail> getLatestPublications() {
    String spaceId = getSettings("home.publications.spaceid", "").trim();
    int pubCount = Integer.parseInt(getSettings("home.publications.nb", "3"));
    if (StringUtil.isNotDefined(spaceId)) {
      spaceId = null;
    }
    return getLatestPublications(spaceId, pubCount);
  }

  public List<PublicationDetail> getMoreLatestPublications() {
    return getLatestPublications(null,
            Integer.parseInt(getSettings("home.publications.more.nb", "30")));
  }

  public List<ComponentInst> getApplications() {
    List<ComponentInst> hyperLinks = new ArrayList<>();
    String[] asAvailCompoForCurUser = getOrganisationController().getAvailCompoIds(
        getSettings("applications.spaceId", DEFAULT_VALUE), getMainSessionController().getUserId());
    for (String componentId : asAvailCompoForCurUser) {
      ComponentInst componentInst = getOrganisationController().getComponentInst(componentId);
      if ("hyperlink".equals(componentInst.getName()) && !componentInst.isHidden()) {
        hyperLinks.add(componentInst);
      }
    }

    return hyperLinks;
  }

  @Override
  public List<PublicationDetail> getLatestPublications(String spaceId, int nbPublis) {
    String[] excludedComponentIds =
        StringUtils.split(getSettings("home.publications.components.excluded", ""));
    String[] excludedSpaceIds =
        StringUtils.split(getSettings("home.publications.spaces.excluded", ""));
    for (String excludedSpaceId : excludedSpaceIds) {
      try {
        String[] excludedAppId = admin.getAllComponentIdsRecur(excludedSpaceId);
        excludedComponentIds = ArrayUtils.addAll(excludedComponentIds, excludedAppId);
      } catch (AdminException e) {
        SilverLogger.getLogger(this).error(e);
      }
    }

    try {
      SpaceInst personalSpace = admin.getPersonalSpace(getUserId());
      if (personalSpace != null) {
        String[] excludedPersonalAppId = admin.getAllComponentIds(personalSpace.getId());
        excludedComponentIds = ArrayUtils.addAll(excludedComponentIds, excludedPersonalAppId);
      }
    } catch(Exception e) {
      SilverLogger.getLogger(this).error(e);
    }

    List<PublicationDetail> publications =
        super.getLatestPublications(spaceId, Arrays.asList(excludedComponentIds), nbPublis * 2);
    List<PublicationDetail> result = new ArrayList<>();
    for (PublicationDetail publication : publications) {
      String componentId = publication.getPK().getInstanceId();
      boolean excluded = ArrayUtil.contains(excludedComponentIds, componentId);
      if (!isComponentForNews(componentId) && !excluded) {
        result.add(publication);
      }
      if (result.size() == nbPublis) {
        return result;
      }
    }
    return result;
  }

  private boolean isComponentForNews(String componentId) {
    return componentId.startsWith(QUICKINFO);
  }

  public NewsList getNews() {
    return getNewsList(1);
  }

  public NewsList getSecondaryNews() {
    return getNewsList(2);
  }

  public NewsList getThirdNews() {
    return getNewsList(3);
  }

  public List<AuroraNews> getNews(int index, int max) {
    List<AuroraNews> appNews = new ArrayList<>();
    List<String> ids = getComponentIdsForNews(index);
    String key = PROPERTY_NEWS_MAIN;
    if (index == 2) {
      key = PROPERTY_NEWS_SECONDARY;
    } else if (index == 3) {
      key = PROPERTY_NEWS_THIRD;
    }
    boolean importantOnly = getSettings(key + ".importantOnly", false);
    List<News> news = getNewsByComponentIds(ids, importantOnly);
    int i = 1;
    for (News n : news) {
      if (i >= max) break;
      News aNews = quickInfoService.getNewsByForeignId(n.getPublicationId());
      AuroraNews an = new AuroraNews(aNews);
      an.setAppShortcut(getAppShortcut(aNews.getComponentInstanceId()));
      appNews.add(an);
      i++;
    }
    return appNews;
  }

  public List<AuroraNews> getAllDelegatedNews() {
    List<AuroraNews> delegatedNews = new ArrayList<>();
    List<News> news = getDelegatedNews();
    for (News n : news) {
      News aNews = quickInfoService.getNewsByForeignId(n.getPublicationId());
      AuroraNews an = new AuroraNews(aNews);
      an.setAppShortcut(getAppShortcut(aNews.getComponentInstanceId()));
      delegatedNews.add(an);
    }

    return delegatedNews;
  }
  private List<News> getDelegatedNews() {
    return getDelegatedNews(delegatedNewsService, getOrganisationController(), getUserId());
  }

  private static List<News> getDelegatedNews(DelegatedNewsService service,
      OrganizationController organization, String userId) {
    List<News> news = new ArrayList<>();
    List<DelegatedNews> delegatedNews = service.getAllValidDelegatedNews();
    for (DelegatedNews delegated : delegatedNews) {
      if (delegated != null && organization.isComponentAvailableToUser(delegated.getInstanceId(), userId)
          && delegated.getPublicationDetail() != null) {
        News aNews = new News(delegated.getPublicationDetail());
        aNews.setPublicationId(delegated.getPublicationDetail().getId());
        aNews.setComponentInstanceId(delegated.getPublicationDetail().getInstanceId());
        news.add(aNews);
      }
    }
    return news;
  }

  private Shortcut getAppShortcut(String appId) {
    Shortcut shortcut = null;
    try {
      ComponentInst app = admin.getComponentInst(appId);
      shortcut = new Shortcut("", "", app.getPermalink(), app.getLabel());
    } catch (AdminException e) {
      SilverLogger.getLogger(this).error(e);
    }
    return shortcut;
  }

  private static List<News> getNewsByComponentIds(List<String> allowedComponentIds,
      boolean importantOnly) {
    if (CollectionUtil.isEmpty(allowedComponentIds)) {
      return Collections.emptyList();
    }

    // getting news from allowed components
    List<News> allNews = new ArrayList<>();
    for (String appId : allowedComponentIds) {
      allNews.addAll(getNewsByComponentId(appId, importantOnly));
    }

    // sorting news
    allNews.sort(QuickInfoDateComparatorDesc.comparator);

    return allNews;
  }

  private static List<News> getNewsByComponentId(String allowedComponentId, boolean importantOnly) {
    // getting news from allowed component
    List<News> allNews = QuickInfoService.get().getVisibleNews(allowedComponentId);
    if (!importantOnly) {
      return allNews;
    }
    return allNews.stream()
        .filter(News::isImportant)
        .toList();
  }

  public NewsList getAllNewsByTaxonomyPosition(String taxonomyPosition) {
    List<News> allNews = getNewsByTaxonomyPosition(getAllowedComponents(QUICKINFO, "*"), false,
        taxonomyPosition);
    final NewsList newsList = new NewsList(allNews, null);
    newsList.setRenderingType(NewsList.RenderingType.LIST);
    return newsList;
  }

  private List<News> getNewsByTaxonomyPosition(List<String> allowedComponentIds,
      boolean importantOnly, String taxonomyPosition) {
    List<News> someNews = new ArrayList<>();
    QueryDescription query = new QueryDescription();
    query.setSearchingUser(getUserId());
    query.setTaxonomyPosition(taxonomyPosition);
    for (String componentId : allowedComponentIds) {
      query.addComponent(componentId);
    }

    try {
      List<SearchResult> results = SearchService.get().search(query);
      for (SearchResult result : results) {
        News news = quickInfoService.getNewsByForeignId(result.getId());
        if (!importantOnly || news.isImportant()) {
          someNews.add(news);
        }
      }
    } catch (Exception e) {
      SilverLogger.getLogger(this).error(e);
    }

    // sorting news
    someNews.sort(QuickInfoDateComparatorDesc.comparator);

    return someNews;
  }

  public HomepageContentStore.EventsConfiguration getDefaultEventsConfiguration() {
    return new HomepageContentStore.EventsConfiguration(getSettings("home.events.appId", "").trim()
        .replaceAll("\\s+", " "), getSettings("home.events.maxDays", 2),
        getSettings("home.events.today.include", true),
        getSettings("home.events.personal.include", false),
        getSettings("home.events.importantOnly", true), true);
  }

  public NextEvents getNextEvents() {
    return getConfiguredNextEvents(getDefaultEventsConfiguration());
  }

  public NextEvents getConfiguredNextEvents(HomepageContentStore.EventsConfiguration configuration) {
    final List<String> allowedComponentIds = new ArrayList<>(
        getAllowedComponents("almanach", split(configuration.source(), ' ')));
    if (configuration.personal()) {
      PersonalComponent.getByName("userCalendar").ifPresent(c -> allowedComponentIds
          .add(PersonalComponentInstance.from(User.getCurrentRequester(), c).getId()));
    }
    return getNextEvents(allowedComponentIds, configuration.includeToday(),
        configuration.maxDays(), configuration.importantOnly());
  }

  protected NextEvents getNextEvents(List<String> allowedComponentIds, boolean includeToday,
      int nbDays, boolean onlyImportant) {
    NextEvents nextEvents = readNextEvents(allowedComponentIds, includeToday, nbDays, onlyImportant);
    if (allowedComponentIds.size() == 1) {
      nextEvents.setApp(getAppById(allowedComponentIds.getFirst()));
    }
    return nextEvents;
  }

  public static NextEvents readNextEvents(List<String> allowedComponentIds, boolean includeToday,
      int nbDays, boolean onlyImportant) {
    List<NextEventsDate> result = new ArrayList<>();
    if (!allowedComponentIds.isEmpty()) {
      final CalendarResourceURIs uri = CalendarResourceURIs.get();
      List<CalendarEventOccurrenceEntity> events =
          CalendarWebManager.get(allowedComponentIds.getFirst())
              .getNextEventOccurrences(allowedComponentIds, emptySet(), emptySet(), emptySet(),
                  AlmanachSettings.getZoneId(),
                  AlmanachSettings.getNbOccurrenceLimitOfShortNextEventView())
              .map(o -> {
                final CalendarEventOccurrenceEntity entity = new CalendarEventOccurrenceEntity(o);
                entity.withOccurrencePermalinkUrl(uri.ofOccurrencePermalink(o));
                return entity;
              })
              .toList();

      result = filterNextEvents(events, nbDays, includeToday, onlyImportant);
    }
    return new NextEvents(result);
  }

  private static List<NextEventsDate> filterNextEvents(final List<CalendarEventOccurrenceEntity> events,
      final int nbDays, final boolean includeToday, final boolean onlyImportant) {
    Date date = null;
    Date today = new Date();
    NextEventsDate nextEventsDate = null;
    List<NextEventsDate> filteredEventDates = new ArrayList<>();
    for (CalendarEventOccurrenceEntity event : events) {
      Date eventDate = event.getStartDateAsDate();
      if ((!onlyImportant || Priority.HIGH == event.getPriority() || event.getInstanceId().startsWith("userCalendar")) &&
          (includeToday || DateUtil.compareTo(today, eventDate, true) != 0)) {
        if (date == null || DateUtil.compareTo(date, eventDate, true) != 0) {
          nextEventsDate = new NextEventsDate(eventDate);
          if (filteredEventDates.size() == nbDays) {
            break;
          }
          filteredEventDates.add(nextEventsDate);
          date = eventDate;
        }
        nextEventsDate.addEvent(event);
      }
    }
    return filteredEventDates;
  }

  private List<String> getAllowedComponents(String componentName, String... componentIds) {
    if (ArrayUtil.contains(componentIds, "*")) {
      return CollectionUtil
          .asList(getOrganisationController().getComponentIdsForUser(getUserId(), componentName));
    }
    return Arrays.stream(componentIds)
        .filter(this::isComponentAvailable)
        .toList();
  }

  public List<PublicationDetail> getLastUpdatedPublicationsSince(String spaceId, int sinceNbDays,
      int nbPublis) {
    try {
      return getPublicationHelper().getUpdatedPublications(spaceId, sinceNbDays, nbPublis);
    } catch (ClassNotFoundException | InstantiationException | IllegalAccessException e) {
      SilverLogger.getLogger(this).error(e);
    }
    return Collections.emptyList();
  }

  public List<PublicationDetail> getLastUpdatedPublications(String spaceId) {
    return getLastUpdatedPublicationsSince(spaceId, Integer.parseInt(getSettings(
        "publications.page.since.days", "30")), 10000);
  }

  public List<LinkDetail> getBookmarks() {
    return MyLinksWebManager.get()
        .getAllLinksOfCurrentUser()
        .stream()
        .filter(LinkDetail::isVisible)
        .toList();
  }

  public Questions getQuestions() {
    return getConfiguredQuestions(getDefaultFaqConfiguration());
  }

  public HomepageContentStore.FaqConfiguration getDefaultFaqConfiguration() {
    return new HomepageContentStore.FaqConfiguration(getSettings("home.faq.appId", "").trim(),
        getSettings("home.faq.nb", 1),
        "random".equalsIgnoreCase(getSettings("home.faq.display", "random")) ? "random" : "first");
  }

  public Questions getConfiguredQuestions(HomepageContentStore.FaqConfiguration configuration) {
    return readConfiguredQuestions(configuration, getUserId(), getOrganisationController());
  }

  public static Questions readConfiguredQuestions(HomepageContentStore.FaqConfiguration configuration,
      String userId) {
    return readConfiguredQuestions(configuration, userId, OrganizationController.get());
  }

  private static Questions readConfiguredQuestions(HomepageContentStore.FaqConfiguration configuration,
      String userId, OrganizationController organization) {
    Questions faqs = new Questions();
    String appId = configuration.source();
    if (StringUtil.isDefined(appId) && organization.isComponentAvailableToUser(appId, userId)) {
      faqs.setAppId(appId);
      try {
        String[] profiles = organization.getUserProfiles(userId, appId);
        SilverpeasRole role = SilverpeasRole.getHighestFrom(SilverpeasRole.fromStrings(profiles));
        if (role != null) {
          faqs.setCanAskAQuestion(role.isGreaterThanOrEquals(SilverpeasRole.WRITER));
        }
        List<Question> questions = QuestionManagerProvider.getQuestionManager().getQuestions(appId);
        if (CollectionUtil.isNotEmpty(questions)) {
          return filterFAQsMatchingQuestions(faqs, questions, configuration);
        }
      } catch (QuestionReplyException e) {
        SilverLogger.getLogger(LookAuroraHelper.class).error(e);
      }
    }
    return null;
  }

  private static Questions filterFAQsMatchingQuestions(final Questions faqs,
      final List<Question> questions, HomepageContentStore.FaqConfiguration configuration) {
    var selected = new ArrayList<>(questions);
    if ("random".equals(configuration.selection())) {
      java.util.Collections.shuffle(selected);
    }
    selected.stream().limit(configuration.size()).forEach(faqs::add);
    return faqs;
  }

  @Override
  public LocalizationBundle getLocalizedBundle() {
    return messages;
  }

  public LookSettings getLookSettings() {
    return settings;
  }

  private boolean isComponentAvailable(String componentId) {
    return getOrganisationController().isComponentAvailableToUser(componentId, getUserId());
  }

  public BodyPartSettings getBodyPartSettings(HttpServletRequest request) {
    BodyPartSettings bodyPartSettings = new BodyPartSettings();

    HttpSession session = request.getSession();
    String strGoToNew = (String) session.getAttribute(WebRedirection.REDIRECT_URL);
    String spaceId = request.getParameter("SpaceId");
    String subSpaceId = request.getParameter("SubSpaceId");
    String fromTopBar = request.getParameter("FromTopBar");
    String componentId = request.getParameter("ComponentId");
    String login = request.getParameter("Login");
    String fromMySpace = request.getParameter("FromMySpace");

    if (StringUtil.isDefined(strGoToNew) || StringUtil.isDefined(spaceId) ||
        StringUtil.isDefined(subSpaceId) || StringUtil.isDefined(componentId)) {
      // ignore login page when try to access a direct resource
      login = null;
    }

    if ("1".equals(login) && !isAccessGuest() &&
        org.silverpeas.looks.aurora.homepage.PersonalDashboard.startsOnPersonalPage(
            java.nio.file.Path.of(System.getProperty("SILVERPEAS_DATA_HOME")), getUserId())) {
      fromMySpace = "1";
      login = null;
    }

    //Allow to force a page only on login and when user clicks on logo
    boolean displayLoginHomepage = false;
    String loginHomepage = getSettings("loginHomepage", "");
    if (StringUtil.isDefined(loginHomepage) && StringUtil.isDefined(login) &&
        !StringUtil.isDefined(spaceId) && !StringUtil.isDefined(subSpaceId) &&
        !StringUtil.isDefined(componentId) && !StringUtil.isDefined(strGoToNew)) {
      displayLoginHomepage = true;

      if (!isUserCanDisplayMainHomePage()) {
        spaceId = getBannerMainItems().getFirst().getSpace().getId();
        displayLoginHomepage = false;
        login = null;
      }
    }

    boolean personalSpaceRequested = StringUtil.getBooleanValue(fromMySpace);
    if (displayLoginHomepage || personalSpaceRequested) {
      setSpaceId(null);
      setSubSpaceId(null);
    }

    String paramsForDomainsBar = buildDomainsBar(spaceId, subSpaceId, fromTopBar, componentId, fromMySpace);

    String frameURL;
    if (personalSpaceRequested && !StringUtil.isDefined(componentId)) {
      String homepage = getLookSettings().getPersonalHomepageURL();
      String separator = homepage.contains("?") ? "&" : "?";
      frameURL = URLUtil.getApplicationURL() + homepage + separator + "SpaceId=-10";
    } else {
      frameURL = getFrameURL(bodyPartSettings, strGoToNew, spaceId, componentId,
          displayLoginHomepage, loginHomepage);
    }

    session.removeAttribute("goto");
    session.removeAttribute(WebRedirection.REDIRECT_URL);
    session.removeAttribute(WebRedirection.REDIRECT_TO_COMPONENT);
    session.removeAttribute(WebRedirection.REDIRECT_TO_SPACE);

    boolean hideMenu = "1".equals(fromTopBar) || "1".equals(login);
    if (hideMenu) {
      bodyPartSettings.setHideMenu(true);
    }

    bodyPartSettings.setDomainsBarParams(paramsForDomainsBar);
    bodyPartSettings.setMainPartURL(frameURL);
    return bodyPartSettings;
  }

  private String getFrameURL(final BodyPartSettings bodyPartSettings,
      final String strGoToNew, final String spaceId, final String componentId,
      final boolean displayLoginHomepage, final String loginHomepage) {
    String webContext = URLUtil.getApplicationURL();
    String frameURL;
    if (displayLoginHomepage) {
      frameURL = loginHomepage;
      bodyPartSettings.setHideMenu(true);
    } else if (strGoToNew == null) {
      if (StringUtil.isDefined(componentId)) {
        frameURL = webContext + URLUtil.getURL(null, componentId) + "Main";
      } else {
        String homePage = getSettings("defaultHomepage", "/dt");
        String param = "";
        if (StringUtil.isDefined(spaceId)) {
          param = "?SpaceId=" + spaceId;
        }
        frameURL = webContext + homePage + param;
      }
    } else {
      frameURL = webContext + strGoToNew;
      if (strGoToNew.startsWith(webContext)) {
        frameURL = strGoToNew;
      }
    }
    return frameURL;
  }

  private String buildDomainsBar(final String spaceId, final String subSpaceId,
      final String fromTopBar, final String componentId, final String fromMySpace) {
    var params = JsonNodeFactory.instance.objectNode();
    if ("1".equals(fromTopBar)) {
      if (spaceId != null) {
        params.put("privateDomain", spaceId);
        params.put("privateSubDomain", Objects.toString(subSpaceId, ""));
        params.put("FromTopBar", "1");
      }
    } else if (componentId != null) {
      params.put("privateDomain", "");
      params.put("component_id", componentId);
    } else {
      params.put("privateDomain", Objects.toString(spaceId, ""));
    }
    if ("1".equals(fromMySpace)) {
      params.put("FromMySpace", "1");
    }
    return params.toString();
  }

  public boolean isUserCanDisplayMainHomePage() {
    return true;
  }

  public List<Domain> getDirectoryDomains() {
    if (directoryDomains == null) {
      directoryDomains = Arrays.stream(getSettings("directory.domains", "").split(","))
          .filter(StringUtil::isDefined)
          .map(i -> getOrganisationController().getDomain(i.trim()))
          .filter(Objects::nonNull)
          .distinct()
          .toList();
    }
    return directoryDomains;
  }

  public List<Group> getDirectoryGroups() {
    if (directoryGroups == null) {
      directoryGroups = Arrays.stream(getSettings("directory.groups", "").split(","))
          .filter(StringUtil::isDefined)
          .map(groupId -> Group.getById(groupId.trim()))
          .filter(Objects::nonNull)
          .distinct()
          .toList();
    }
    return directoryGroups;
  }

  @Override
  public boolean isDirectoryDisplayEnabled() {
    return getSettings("directory.enabled", true) &&
        ((isAnonymousUser() && settings.isDisplayDirectoryForAnonymous()) ||
            (!isAnonymousUser() && isAccessGuest() && settings.isDisplayDirectoryForGuest()) ||
            super.isDirectoryDisplayEnabled());
  }

  public boolean isBookmarkDisplayEnabled() {
    return getSettings("banner.bookmark.enable");
  }

  public String getDirectoryURL() {
    if (!isDirectoryDisplayEnabled()) {
      return null;
    }
    String url = "/Rdirectory/jsp/Main";
    url += "?DomainIds=" + getDirectoryDomainIds();
    url += "&GroupIds=" + getDirectoryGroups().stream().map(Group::getId).collect(Collectors.joining(","));
    url += "&Sort=" + getSettings("directory.sort", "ALPHA");
    return url;
  }

  public String getDirectoryDomainIds() {
    return getDirectoryDomains().stream().map(Domain::getId).collect(Collectors.joining(","));
  }

  public HomepageContentStore.RssConfiguration getDefaultRssConfiguration() {
    return new HomepageContentStore.RssConfiguration(getSettings("home.rss.appId", "").trim(),
        getSettings("home.rss.displayer", "aggregate"));
  }

  public RSSFeeds getRSSFeeds() {
    return getConfiguredRSSFeeds(getDefaultRssConfiguration());
  }

  public RSSFeeds getConfiguredRSSFeeds(HomepageContentStore.RssConfiguration configuration) {
    return readConfiguredRSSFeeds(configuration, getUserId(), getOrganisationController());
  }

  public static RSSFeeds readConfiguredRSSFeeds(HomepageContentStore.RssConfiguration configuration,
      String userId) {
    return readConfiguredRSSFeeds(configuration, userId, OrganizationController.get());
  }

  private static RSSFeeds readConfiguredRSSFeeds(HomepageContentStore.RssConfiguration configuration,
      String userId, OrganizationController organization) {
    String componentId = configuration.source();
    if (StringUtil.isDefined(componentId) && organization.isComponentAvailableToUser(componentId, userId)) {
      RSSService rssService = RSSServiceProvider.getRSSService();
      try {
        List<RSSItem> allItems = rssService.getApplicationItems(componentId, true);
        List<SPChannel> channels = rssService.getAllChannels(componentId);
        RSSFeeds rssFeeds = new RSSFeeds(channels, allItems);
        rssFeeds.setDisplayer(configuration.rendering());
        return rssFeeds;
      } catch (Exception e) {
        SilverLogger.getLogger(LookAuroraHelper.class).error(e);
      }
    }
    return null;
  }

  public FreeZone getFreeZone() {
    String componentId = getSettings("home.freezone.appId", "");
    boolean useLabel = getSettings("home.freezone.app.useLabel", true);
    String defaultLabel = getString("look.home.freezone");
    return getAFreeZone(componentId, useLabel, defaultLabel);
  }

  public FreeZone getThinFreeZone() {
    String componentId = getSettings("home.freezone.thin.appId", "");
    boolean useLabel = getSettings("home.freezone.thin.app.useLabel", true);
    String defaultLabel = getString("look.home.freezone.thin");
    return getAFreeZone(componentId, useLabel, defaultLabel);
  }

  private FreeZone getAFreeZone(String componentId, boolean useComponentLabel,
      String defaultLabel) {
    if (StringUtil.isDefined(componentId)) {
      WysiwygContent content = WysiwygController.get(componentId, componentId, getLanguage());
      if (content != null) {
        FreeZone freeZone = new FreeZone(content.getData());
        if (useComponentLabel) {
          Optional<SilverpeasComponentInstance> component =
              getOrganisationController().getComponentInstance(componentId);
          component.ifPresent(silverpeasComponentInstance ->
              freeZone.setTitle(silverpeasComponentInstance.getLabel(getLanguage())));
        } else {
          freeZone.setTitle(defaultLabel);
        }
        return freeZone;
      }
    }
    return null;
  }

  public AuroraSpaceHomePage getHomePage(String spaceId) {
    setSpaceIdAndSubSpaceId(spaceId);
    String currentSpaceId = getSubSpaceId();

    // get main information of space
    SpaceInstLight space = getOrganisationController().getSpaceInstLightById(currentSpaceId);
    return new AuroraSpaceHomePage(this, space);
  }

  public ComponentInstLight getConfigurationApp(String spaceId) {
    OrganizationController oc = getOrganisationController();
    List<ComponentInstLight> apps = getAppsByName(spaceId, "webPages");
    for (ComponentInstLight app : apps) {
      String xmlFormName = oc.getComponentParameterValue(app.getId(), "xmlTemplate");
      if (StringUtil.isDefined(xmlFormName) && xmlFormName.equals(TEMPLATE_NAME)) {
        return app;
      }
    }
    return null;
  }

  @SuppressWarnings("SameParameterValue")
  private List<ComponentInstLight> getAppsByName(String spaceId, String name) {
    List<ComponentInstLight> apps = new ArrayList<>();
    OrganizationController oc = getOrganisationController();
    String[] appsIds = oc.getAvailCompoIdsAtRoot(spaceId, getUserId());
    for (String appId : appsIds) {
      ComponentInstLight app = oc.getComponentInstLight(appId);
      if (app.getName().equals(name)) {
        apps.add(app);
      }
    }
    return apps;
  }

  public boolean isSpaceAdmin(String spaceId) {
    if (getUserDetail().isAccessAdmin()) {
      return true;
    }
    return getSpaceAdmins(spaceId).contains(getUserDetail());
  }

  public org.silverpeas.looks.aurora.homepage.HomepageContentStore.SearchConfiguration
      getDefaultSearchConfiguration() {
    String template = getSettings("home.search.template", "").trim();
    return new org.silverpeas.looks.aurora.homepage.HomepageContentStore.SearchConfiguration(
        template.isEmpty() ? "taxonomy" : "advanced", template,
        getLookSettings().isLabelsInsideSelectOnTaxonomy(),
        getLookSettings().isExtraSearchFieldPeriodUsed(), getLookSettings().isExtraSearchFieldSpaceUsed());
  }

  public Form getConfiguredSearchForm(String templateFilename) {
    try {
      var template = (PublicationTemplateImpl) PublicationTemplateManager.getInstance()
          .loadPublicationTemplate(templateFilename);
      if (template == null) {
        return null;
      }
      var form = template.getSearchForm();
      if (form != null) {
        form.setData(template.getSearchTemplate().getEmptyRecord());
      }
      return form;
    } catch (Exception e) {
      SilverLogger.getLogger(this).error(e);
      return null;
    }
  }

  public Form getMainSearchForm() {
    PublicationTemplateImpl template = (PublicationTemplateImpl) getMainSearchTemplate();
    if (template != null) {
      try {
        Form form = template.getSearchForm();
        if (form == null) {
          SilverLogger.getLogger(this).warn("The template " + template.getName() +
              " has no form defined for the search! No main search form to render");
        } else {
          form.setData(template.getSearchTemplate().getEmptyRecord());
          return form;
        }
      } catch (Exception e) {
        SilverLogger.getLogger(this).error(e);
      }
    }
    return null;
  }

  private PublicationTemplate getMainSearchTemplate() {
    if (mainSearchTemplate == null && !mainSearchTemplateLoaded) {
      String templateFilename = getSettings("home.search.template", "");
      if (StringUtil.isDefined(templateFilename)) {
        PublicationTemplateManager templateManager = PublicationTemplateManager.getInstance();
        try {
          mainSearchTemplate = templateManager.loadPublicationTemplate(templateFilename);
        } catch (Exception e) {
          SilverLogger.getLogger(this).error(e);
        }
      }
      mainSearchTemplateLoaded = true;
    }
    return mainSearchTemplate;
  }

  public org.silverpeas.looks.aurora.homepage.HomepageContentStore.NewsConfiguration
      getDefaultNewsConfiguration(int index) {
    if (index < 1 || index > 3) {
      throw new IllegalArgumentException("Invalid news block");
    }
    String key = index == 1 ? PROPERTY_NEWS_MAIN
        : index == 2 ? PROPERTY_NEWS_SECONDARY : PROPERTY_NEWS_THIRD;
    String rendering = getSettings(key + ".displayer", "");
    return new org.silverpeas.looks.aurora.homepage.HomepageContentStore.NewsConfiguration(
        getSettings(key, ""), getSettings(key + ".size", -1),
        getSettings(key + ".importantOnly", false),
        StringUtil.isDefined(rendering) ? rendering.toUpperCase(java.util.Locale.ROOT) : "CAROUSEL",
        StringUtil.isDefined(getSettings(key, "")), "");
  }

  public NewsList getConfiguredNews(int index,
      org.silverpeas.looks.aurora.homepage.HomepageContentStore.NewsConfiguration configuration) {
    if (configuration == null) {
      return getNewsList(index);
    }
    List<News> news = new ArrayList<>();
    String source = configuration.source();
    String uniqueAppId = "";
    if (configuration.enabled() && StringUtil.isDefined(source)) {
      if ("delegated".equals(source)) {
        news = getDelegatedNews();
      } else if ("taxonomy".equals(source)) {
        String key = index == 1 ? PROPERTY_NEWS_MAIN
            : index == 2 ? PROPERTY_NEWS_SECONDARY : PROPERTY_NEWS_THIRD;
        news = getNewsByTaxonomyPosition(getAllowedComponents(QUICKINFO, "*"),
            configuration.importantOnly(), getSettings(key + ".taxonomy.position", ""));
      } else {
        List<String> allowedIds = getAllowedComponents(QUICKINFO, split(source, ' '));
        if (allowedIds.size() == 1) {
          uniqueAppId = allowedIds.getFirst();
        }
        news = getNewsByComponentIds(allowedIds, configuration.importantOnly());
      }
    }
    NewsList result = new NewsList(news, getAppById(uniqueAppId));
    if (configuration.size() != -1 && news.size() > configuration.size()) {
      result.limitNews(configuration.size());
    }
    String key = index == 1 ? PROPERTY_NEWS_MAIN
        : index == 2 ? PROPERTY_NEWS_SECONDARY : PROPERTY_NEWS_THIRD;
    if (getSettings(key + ".taxonomy.display", false)) {
      result.withTaxonomyButtons();
    }
    setupMainHomePageNewsListDisplay(key, result);
    result.setRenderingType(NewsList.RenderingType.valueOf(configuration.rendering()));
    return result;
  }

  private NewsList getNewsList(int index) {
    String key = PROPERTY_NEWS_MAIN;
    if (index == 2) {
      key = PROPERTY_NEWS_SECONDARY;
    } else if (index == 3) {
      key = PROPERTY_NEWS_THIRD;
    }

    List<News> news = new ArrayList<>();
    String newsType = getSettings(key, "");
    if (!StringUtil.isDefined(newsType)) {
      return setupMainHomePageNewsListDisplay(key, new NewsList(news, null));
    }

    boolean importantOnly = getSettings(key + ".importantOnly", false);
    boolean taxonomyType = "taxonomy".equalsIgnoreCase(newsType);
    String uniqueAppId = "";
    if ("delegated".equalsIgnoreCase(newsType)) {
      news = getDelegatedNews();
    } else if (taxonomyType) {
      String position = getSettings(key + ".taxonomy.position", "");
      news = getNewsByTaxonomyPosition(getAllowedComponents(QUICKINFO, "*"), importantOnly,
          position);
    } else {
      List<String> allowedComponentIds = getComponentIdsForNews(index);
      if (allowedComponentIds.size() == 1) {
        uniqueAppId = allowedComponentIds.getFirst();
      }
      news = getNewsByComponentIds(allowedComponentIds, importantOnly);
    }

    NewsList newsList = new NewsList(news, getAppById(uniqueAppId));
    int nbNews = getSettings(key + ".size", -1);
    if (nbNews != -1 && news.size() > nbNews) {
      newsList.limitNews(nbNews);
    }
    if (getSettings(key + ".taxonomy.display", false)) {
      newsList.withTaxonomyButtons();
    }
    return setupMainHomePageNewsListDisplay(key, newsList);
  }

  private NewsList setupMainHomePageNewsListDisplay(final String key, final NewsList newsList) {
    switch (key) {
      case PROPERTY_NEWS_MAIN:
        newsList.setZone(AuroraSpaceHomePageZone.MAIN);
        break;
      case PROPERTY_NEWS_THIRD:
        newsList.setZone(AuroraSpaceHomePageZone.THIRD);
        break;
      default:
        newsList.setZone(AuroraSpaceHomePageZone.RIGHT);
    }
    newsList.setRenderingType(ofNullable(getSettings(key + ".displayer", null))
        .filter(StringUtil::isDefined)
        .map(String::toUpperCase)
        .map(NewsList.RenderingType::valueOf)
        .orElse(NewsList.RenderingType.CAROUSEL));
    newsList.setImageSize(getSettings(key + ".width", "800"), getSettings(key + ".height", ""));
    return newsList;
  }

  private List<String> getComponentIdsForNews(int index) {
    String mainNewsProp = getSettings(PROPERTY_NEWS_MAIN, "");
    String secondaryNewsProp = getSettings(PROPERTY_NEWS_SECONDARY, "");
    boolean excludeSecondaryNews = "*".equals(mainNewsProp);
    boolean excludeMainNews = "*".equals(secondaryNewsProp);

    String[] mainNewsComponentIds = split(mainNewsProp, ' ');
    String[] secondaryNewsComponentIds = split(secondaryNewsProp, ' ');
    List<String> allowedMainNewsComponentIds =
        getAllowedComponents(QUICKINFO, mainNewsComponentIds);
    List<String> allowedSecondaryNewsComponentIds =
        getAllowedComponents(QUICKINFO, secondaryNewsComponentIds);
    if (index == 2) {
      if (excludeMainNews) {
        // exclude main news components from secondary ones
        allowedSecondaryNewsComponentIds.removeAll(allowedMainNewsComponentIds);
      }
      return allowedSecondaryNewsComponentIds;
    } else {
      if (excludeSecondaryNews) {
        // exclude secondary news components from main ones
        allowedMainNewsComponentIds.removeAll(allowedSecondaryNewsComponentIds);
      }
      return allowedMainNewsComponentIds;
    }
  }

  public String getSpaceHomePageCustomTemplate(String spaceId) {
    List<SpaceInstLight> spaces = getOrganisationController().getPathToSpace(spaceId);
    // get closest space definition so we start from space itself
    List<SpaceInstLight> pathToRoot = CollectionUtil.reverse(spaces);
    for (SpaceInstLight space : pathToRoot) {
      String customTemplate =
          getSettings(PROPERTY_SPACEHOMEPAGE_CUSTOMTEMPLATE + space.getId(), "");
      if (StringUtil.isDefined(customTemplate)) {
        return customTemplate;
      }
    }
    return null;
  }

  public static NewsList readNewsFromSources(HomepageContentStore.NewsConfiguration configuration,
      String userId) {
    if (!configuration.enabled()) {
      return new NewsList(List.of(), null);
    }
    var organization = OrganizationController.get();
    List<News> news;
    if (configuration.isDelegated()) {
      news = getDelegatedNews(DelegatedNewsService.get(), organization, userId);
    } else {
      var sources = List.of(configuration.source().split("\\s+"));
      var allowed = Arrays.asList(organization.getComponentIdsForUser(userId, QUICKINFO));
      var ids = sources.contains("*") ? allowed :
          sources.stream().filter(allowed::contains).distinct().toList();
      news = getNewsByComponentIds(ids, configuration.importantOnly());
    }
    return new NewsList(configuration.size() >= 0 && news.size() > configuration.size()
        ? news.subList(0, configuration.size()) : news, null);
  }

  public NewsList getNewsOfSpace(final String spaceId, final boolean includeSubSpaces,
      final boolean importantOnly, final int limit) {
    return getNewsOfSpace(spaceId, getUserId(), includeSubSpaces, importantOnly, limit);
  }

  public static NewsList getNewsOfSpace(String spaceId, String userId, boolean includeSubSpaces,
      boolean importantOnly, int limit) {
    final String localSpaceId = spaceId.replace(SPACE_KEY_PREFIX, EMPTY);
    final List<String> appIds;
    try {
      final SpaceWithSubSpacesAndComponents.ComponentInstanceSelector componentInstanceSelector =
          org.silverpeas.core.admin.service.OrganizationController.get()
              .getFullTreeviewOnComponentName(userId, QUICKINFO)
              .componentInstanceSelector();
      appIds = componentInstanceSelector.fromSpaces(Set.of(localSpaceId))
          .select()
          .stream()
          .filter(i -> includeSubSpaces || i.getSpaceId().equals(localSpaceId))
          .map(SilverpeasComponentInstance::getId)
          .toList();
    } catch (AdminException e) {
      throw new SilverpeasRuntimeException(e);
    }
    final List<News> someNews = getNewsByComponentIds(appIds, importantOnly);
    if (limit >= 0 && someNews.size() > limit) {
      return new NewsList(someNews.subList(0, limit), null);
    }
    return new NewsList(someNews, null);
  }

  public NewUsersList getNewUsersList() {
    return getConfiguredNewUsers(getDefaultUsersConfiguration());
  }

  public HomepageContentStore.UsersConfiguration getDefaultUsersConfiguration() {
    return new HomepageContentStore.UsersConfiguration(getSettings("home.users.group", "-1").trim(),
        getSettings("home.users.nb", 0), getSettings("home.users.avatar", true),
        getSettings("home.users.fields", "").trim().replaceAll("\\s+", " "));
  }

  public NewUsersList getConfiguredNewUsers(HomepageContentStore.UsersConfiguration configuration) {
    if (configuration.size() == 0) {
      return null;
    }
    UserDetailsSearchCriteria criteria = new UserDetailsSearchCriteria().onUserStatesToExclude(
        BLOCKED, DEACTIVATED, REMOVED);
    if (!configuration.group().isEmpty() && !"-1".equals(configuration.group())) {
      criteria.onGroupIds(configuration.group());
    }
    final List<User> users = new ArrayList<>(getOrganisationController().searchUsers(criteria));
    users.sort(new UserDetail.OnCreationDate().reversed());
    NewUsersList result = new NewUsersList(users.subList(0, Math.min(configuration.size(), users.size())));
    result.setAvatar(configuration.avatar());
    result.setFields(configuration.fields().isEmpty() ? List.of() : List.of(configuration.fields().split(" ")));
    return result;
  }

  public NewUsersList getConfiguredSpaceNewUsers(String spaceId,
      HomepageContentStore.UsersConfiguration configuration) {
    if (configuration.size() == 0) {
      return null;
    }
    List<User> users = getSelectableSpaceUsers(spaceId).stream()
        .sorted(new UserDetail.OnCreationDate().reversed())
        .limit(configuration.size())
        .toList();
    NewUsersList result = new NewUsersList(users);
    result.setAvatar(configuration.avatar());
    result.setFields(configuration.fields().isEmpty() ? List.of() : List.of(configuration.fields().split(" ")));
    return result;
  }

  public List<User> getSelectableSpaceUsers(String spaceId) {
    final OrganizationController organization = getOrganisationController();
    return of(organization.getAllComponentIdsRecur(spaceId))
        .flatMap(id -> of(organization.getAllUsers(id)).map(User.class::cast))
        .filter(user -> !List.of(BLOCKED, DEACTIVATED, REMOVED).contains(user.getState()))
        .distinct().toList();
  }

  public List<User> getSelectableUsers(String spaceId) {
    if (!spaceId.isEmpty()) {
      return getSelectableSpaceUsers(spaceId);
    }
    return new ArrayList<>(getOrganisationController().searchUsers(
        new UserDetailsSearchCriteria().onUserStatesToExclude(BLOCKED, DEACTIVATED, REMOVED)));
  }

  public NewUsersList getConfiguredSelectedUsers(String spaceId,
      HomepageContentStore.UsersConfiguration configuration) {
    List<String> ids = configuration.userIds().isEmpty() ? List.of()
        : List.of(configuration.userIds().split(" "));
    List<User> available = ids.isEmpty() ? List.of() : spaceId.isEmpty()
        ? new ArrayList<>(getOrganisationController().searchUsers(new UserDetailsSearchCriteria()
            .onUserStatesToExclude(BLOCKED, DEACTIVATED, REMOVED).onUserIds(ids.toArray(String[]::new))))
        : getSelectableSpaceUsers(spaceId);
    List<User> users = configuration.usesGroup()
        ? getHomepageGroupMembers(getOrganisationController(), getUserDetail(), configuration)
        : ids.stream().distinct()
        .flatMap(id -> available.stream().filter(user -> id.equals(user.getId())).findFirst().stream())
        .toList();
    NewUsersList result = new NewUsersList(users);
    result.setAvatar(configuration.avatar());
    result.setFields(configuration.fields().isEmpty() ? List.of() : List.of(configuration.fields().split(" ")));
    return result;
  }

  public static List<User> getHomepageGroupMembers(OrganizationController organization, User viewer,
      HomepageContentStore.UsersConfiguration configuration) {
    var criteria = new UserDetailsSearchCriteria().onGroupIds(configuration.group())
        .onUserStatesToExclude(BLOCKED, DEACTIVATED, REMOVED);
    if (viewer.isDomainRestricted()) {
      criteria.onDomainIds(viewer.getDomainId());
    }
    return organization.searchUsers(criteria).stream()
        .distinct()
        .sorted(java.util.Comparator.comparing(User::getDisplayedName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(User::getId))
        .limit(configuration.size())
        .toList();
  }

  private NewUsersList getNewUsersList(boolean spaceScope, List<User> users) {
    String paramPrefix = spaceScope ? "space.homepage." : "home.";
    int nbUsersDisplayed = getSettings(paramPrefix + "users.nb", 0);
    if (users.size() < nbUsersDisplayed) {
      nbUsersDisplayed = users.size() - 1;
    }
    NewUsersList newUsersList = new NewUsersList(users.subList(0, nbUsersDisplayed));
    newUsersList.setAvatar(getSettings(paramPrefix + "users.avatar", true));
    List<String> fields = of(split(getSettings(paramPrefix + "users.fields", ""), " "))
        .toList();
    newUsersList.setFields(fields);
    return newUsersList;
  }

  public NewUsersList getSpaceNewUsersList(String spaceId) {
    int nbUsersDisplayed = getSettings("space.homepage.users.nb", 0);
    if (nbUsersDisplayed > 0) {
      final OrganizationController organizationController = getOrganisationController();
      final List<User> newUsers = of(organizationController.getAllComponentIdsRecur(spaceId))
          .flatMap(i -> of(organizationController.getAllUsers(i)).map(User.class::cast))
          .distinct()
          .sorted(new UserDetail.OnCreationDate().reversed())
          .toList();
      return getNewUsersList(true, newUsers);
    }
    return null;
  }

  public List<NewsList> getAllNewsBySubscription() {
    List<NewsList> news = new ArrayList<>();
    List<String> newsComponentsIds = getAppNewsIdSubscribed(getUserId());
    for (String componentId : newsComponentsIds) {
      int maxHistory = getSettings("subscription.news.maxbycompoments", 10);
      List<News> l = quickInfoService.getVisibleNews(componentId);
      if (l.size() > maxHistory) {
        l = l.subList(0,maxHistory);
      }
      NewsList n = new NewsList(l ,getAppById(componentId));
      news.add(n);
    }

    return news;
  }

  private static List<String> getAppNewsIdSubscribed(String userId) {
    List<String> newsComponentsIds;
    SubscriptionList subscriptions =
        SubscriptionServiceProvider.getSubscribeService().getByUserSubscriber(userId);
    newsComponentsIds = subscriptions.stream()
        .filter(s -> s instanceof ComponentSubscription cs &&
            cs.getResource().getInstanceId().startsWith(QUICKINFO))
        .map(s -> (ComponentSubscription) s)
        .map(s -> s.getResource().getInstanceId())
        .distinct()
        .toList();
    return newsComponentsIds;
  }

  public HomepageContentStore.SubscriptionsConfiguration getDefaultSubscriptionsConfiguration() {
    return new HomepageContentStore.SubscriptionsConfiguration(getSettings("home.subscription.news.max", 4), true);
  }

  public List<AuroraNews> getLastNewsSubscribed() {
    return getConfiguredSubscriptions(getDefaultSubscriptionsConfiguration());
  }

  public List<AuroraNews> getConfiguredSubscriptions(HomepageContentStore.SubscriptionsConfiguration configuration) {
    return readConfiguredSubscriptions(configuration, getUserId());
  }

  public static List<AuroraNews> readConfiguredSubscriptions(
      HomepageContentStore.SubscriptionsConfiguration configuration, String userId) {
    var organization = OrganizationController.get();
    return getAppNewsIdSubscribed(userId).stream()
        .filter(componentId -> organization.isComponentAvailableToUser(componentId, userId))
        .flatMap(componentId -> getNewsByComponentId(componentId, false).stream())
        .sorted((first, second) -> second.getPublishDate().compareTo(first.getPublishDate()))
        .limit(configuration.size())
        .map(AuroraNews::new)
        .toList();
  }

  private ComponentInst getAppById(String appId) {
    ComponentInst app = null;
    if (StringUtil.isDefined(appId)) {
      try {
        app = admin.getComponentInst(appId);
      } catch (AdminException e) {
        SilverLogger.getLogger(this).error(e);
      }
    }
    return app;
  }
}
