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

import groovy.sql.Sql

import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.sql.Driver
import java.sql.DriverManager

class AuroraHomepageMigration {
  static final String SETTINGS = 'org/silverpeas/util/viewGenerator/settings'
  static final String FORM = 'auroraspacehomepage.xml'

  static Map datasource(Path configuration) {
    if (!Files.isRegularFile(configuration)) {
      throw new IllegalArgumentException('WildFly configuration not found. Set JBOSS_HOME.')
    }
    def server = new XmlSlurper().parse(configuration.toFile())
    def source = server.profile.subsystem.datasources.datasource.find {
      it.@'jndi-name'.text() == 'java:/datasources/silverpeas'
    }
    String url = source.'connection-url'.text().trim()
    String driver = source.driver.text().trim()
    String user = source.security.@'user-name'.text() ?: source.security.'user-name'.text()
    String password = source.security.@password.text() ?: source.security.password.text()
    if (!url || !(driver ==~ /[\w.-]+\.jar/) || !user ||
        source.security.'credential-reference'.size() || [url, user, password].any { it.contains('\${') }) {
      throw new IllegalArgumentException('Unsupported Silverpeas datasource configuration. ' +
          'Set AURORA_MIGRATION_JDBC_URL, AURORA_MIGRATION_JDBC_USER and AURORA_MIGRATION_JDBC_PASSWORD.')
    }
    return [url: url, driver: driver, user: user, password: password]
  }

  static void withInstanceConnection(Path installation, Map environment, Closure action) {
    String url = environment.AURORA_MIGRATION_JDBC_URL
    String user = environment.AURORA_MIGRATION_JDBC_USER
    if (url || user) {
      if (!url || !user) {
        throw new IllegalArgumentException('Set both AURORA_MIGRATION_JDBC_URL and AURORA_MIGRATION_JDBC_USER')
      }
      def connection = DriverManager.getConnection(url, user, environment.AURORA_MIGRATION_JDBC_PASSWORD ?: '')
      try {
        action.call(connection)
      } finally {
        connection.close()
      }
      return
    }

    Path jboss = environment.JBOSS_HOME ? Paths.get(environment.JBOSS_HOME) : installation.resolveSibling('wildfly')
    Map source = datasource(jboss.resolve('standalone/configuration/standalone-full.xml'))
    Path jar = installation.resolve('bin/build/drivers').resolve(source.driver)
    if (!Files.isRegularFile(jar)) {
      throw new IllegalArgumentException("Silverpeas JDBC driver not found: ${jar}")
    }
    def loader = new GroovyClassLoader(AuroraHomepageMigration.class.classLoader)
    try {
      loader.addURL(jar.toUri().toURL())
      Driver driver = ServiceLoader.load(Driver, loader).find { it.acceptsURL(source.url) }
      if (driver == null) {
        throw new IllegalArgumentException("No compatible JDBC driver found in ${jar.fileName}")
      }
      Properties credentials = new Properties()
      credentials.setProperty('user', source.user)
      credentials.setProperty('password', source.password)
      def connection = driver.connect(source.url, credentials)
      try {
        action.call(connection)
      } finally {
        connection.close()
      }
    } finally {
      loader.close()
    }
  }

  static Properties readProperties(Path file) {
    Properties properties = new Properties()
    Files.newBufferedReader(file, StandardCharsets.UTF_8).withCloseable { properties.load(it) }
    return properties
  }

  static Map<String, Properties> skins(Path propertiesRoot, List<String> warnings) {
    Properties registry = readProperties(propertiesRoot.resolve(SETTINGS).resolve('lookSettings.properties'))
    Map<String, Properties> result = [:]
    registry.stringPropertyNames().sort().each { name ->
      String bundle = registry.getProperty(name).trim()
      if (!(bundle ==~ /[\w]+(\.[\w]+)+/)) {
        warnings << "SKIP skin entry ${name}: invalid settings bundle".toString()
        return
      }
      String skin = bundle.tokenize('.').last()
      Path file = propertiesRoot.resolve(bundle.replace('.', '/') + '.properties')
      if (!Files.isRegularFile(file)) {
        warnings << "SKIP skin ${skin}: missing settings bundle".toString()
      } else if (!result.containsKey(skin)) {
        result[skin] = readProperties(file)
      }
    }
    return result
  }

  static Properties page() {
    Properties result = new Properties()
    result.setProperty('layout.rows', 'main:70,right:30')
    result.setProperty('layout.choice', 'WIDE_LEFT')
    result.setProperty('widgets', '')
    return result
  }

  static void widget(Properties page, String id, String type, String zone, Map options = [:]) {
    List<String> widgets = page.getProperty('widgets').tokenize(',')
    String prefix = "widget.${id}."
    ([type: type, zone: zone, order: widgets.size(), enabled: true] + options).each { key, value ->
      page.setProperty(prefix + key, value.toString())
    }
    page.setProperty('widgets', (widgets + id).join(','))
  }

  static boolean enabled(Properties settings, String key, boolean fallback = false) {
    return settings.getProperty(key, fallback.toString()).trim().toLowerCase(Locale.ROOT) in ['true', 'yes', 'y', 'oui', '1']
  }

  static int count(Properties settings, String key, int fallback) {
    String value = settings.getProperty(key, '').trim()
    return value.isInteger() ? Math.max(0, value.toInteger()) : fallback
  }

  static Properties general(Properties settings, List<String> unsupported) {
    Properties result = page()
    ['home.news', 'home.news.secondary', 'home.news.third'].eachWithIndex { key, index ->
      String source = settings.getProperty(key, '').trim()
      String limit = settings.getProperty(key + '.size', '-1').trim()
      int size = limit.isInteger() ? limit.toInteger() : -1
      if (source && size != 0) {
        widget(result, "news-${index + 1}".toString(), 'news', 'main', [
            source: source, size: size, importantOnly: enabled(settings, key + '.importantOnly'),
            rendering: settings.getProperty(key + '.displayer', 'carousel').equalsIgnoreCase('list') ?
                'LIST' : 'CAROUSEL'])
      }
    }
    if (enabled(settings, 'home.subscription.news')) {
      widget(result, 'subscriptions', 'subscriptions', 'main',
          [size: count(settings, 'home.subscription.news.max', 4)])
    }
    int publications = count(settings, 'home.publications.nb', 3)
    if (publications > 0) {
      widget(result, 'publications', 'publications', 'main',
          [size: publications, spaceId: settings.getProperty('home.publications.spaceid', '')])
    }
    String rss = settings.getProperty('home.rss.appId', '').trim()
    if (rss) {
      widget(result, 'rss', 'rss', 'main',
          [source: rss, rendering: settings.getProperty('home.rss.displayer', 'aggregate')])
    }
    int users = count(settings, 'home.users.nb', 0)
    if (users > 0) {
      widget(result, 'users', 'users', 'main', [size: users, group: settings.getProperty('home.users.group', ''),
          avatar: enabled(settings, 'home.users.avatar', true), fields: settings.getProperty('home.users.fields', '')])
    }
    String events = settings.getProperty('home.events.appId', '').trim()
    boolean personal = enabled(settings, 'home.events.personal.include')
    if (events || personal) {
      widget(result, 'events', 'events', 'right', [source: events, personal: personal,
          includeToday: enabled(settings, 'home.events.today.include', true),
          importantOnly: enabled(settings, 'home.events.importantOnly', true),
          maxDays: count(settings, 'home.events.maxDays', 2)])
    }
    String faq = settings.getProperty('home.faq.appId', '').trim()
    if (faq) {
      widget(result, 'faq', 'faq', 'right', [source: faq, size: count(settings, 'home.faq.nb', 1),
          selection: settings.getProperty('home.faq.display', '').trim() == 'first' ? 'first' : 'random'])
    }
    ['ephemeris', 'weather', 'search'].each { type ->
      if (enabled(settings, 'home.' + type)) {
        widget(result, type, type, 'right')
      }
    }
    widget(result, 'bookmarks', 'bookmarks', 'right',
        [showWhenEmpty: enabled(settings, 'home.bookmarks.empty.show')])
    ['home.search.template',
        'home.publications.components.excluded', 'home.publications.spaces.excluded'].each { key ->
      if (settings.getProperty(key, '').trim()) {
        unsupported << "${key} has no automatic conversion".toString()
      }
    }
    return result
  }

  static void addSkinFreeZone(Properties page, Properties settings, String prefix, String zone,
      Path dataRoot, Sql sql, List<String> reasons) {
    String key = prefix + '.appId'
    String app = settings.getProperty(key, '').trim()
    if (!app) {
      return
    }
    if (!(app ==~ /webPages[0-9]+/) || !app.substring(8).isInteger()) {
      reasons << "${key} has an unsupported application reference".toString()
      return
    }
    def component = sql.firstRow("""
        SELECT name FROM ST_ComponentInstance
        WHERE id = ? AND LOWER(componentName) = 'webpages'
          AND COALESCE(componentStatus, ' ') <> 'R'
        """, [app.substring(8).toInteger()])
    if (component == null) {
      reasons << "${key} (${app}) refers to a missing Web Pages application".toString()
      return
    }
    Path workspace = dataRoot.resolve("workspaces/${app}".toString())
    Map<String, String> contents = [:]
    if (Files.isDirectory(workspace)) {
      def files = Files.walk(workspace, 4)
      try {
        files.filter { Files.isRegularFile(it) }.each { file ->
          Path relative = workspace.relativize(file)
          String language = relative.nameCount == 4 ? relative.getName(2).toString() : ''
          if (language ==~ /[a-z]{2,3}/ &&
              relative.getName(0).toString() ==~ /simpledoc_[0-9]+/ &&
              relative.getName(1).toString() == '0_0' &&
              file.fileName.toString() == "${app}wysiwyg_${language}.txt") {
            if (contents.containsKey(language)) {
              reasons << "${key} (${app}) has multiple WYSIWYG files for ${language}".toString()
            } else {
              contents[language] = Files.readString(file, StandardCharsets.UTF_8)
            }
          }
        }
      } finally {
        files.close()
      }
    }
    contents = contents.findAll { language, html -> html.trim() }
    if (!contents) {
      reasons << "${key} (${app}) has no readable WYSIWYG content".toString()
      return
    }
    String id = zone + '-free-content'
    String title = enabled(settings, prefix + '.app.useLabel', true) ? component.name : ''
    widget(page, id, 'html', zone, [title: title])
    contents.each { language, html ->
      page.setProperty("content.${id}.content-${language}.html".toString(), html)
    }
  }

  static Properties defaultSpace(Properties settings) {
    Properties result = page()
    boolean apps = enabled(settings, 'space.homepage.apps', true)
    boolean subspaces = enabled(settings, 'space.homepage.subspaces', true)
    if (apps || subspaces) {
      widget(result, 'navigation', 'navigation', 'main', [apps: apps, subspaces: subspaces])
    }
    int publications = count(settings, 'space.homepage.latestpublications.nb', 5)
    if (publications > 0 && enabled(settings, 'space.homepage.latestpublications', true)) {
      widget(result, 'publications', 'publications', 'main', [size: publications])
    }
    int news = count(settings, 'space.homepage.news.nb.default', 5)
    if (news > 0 && enabled(settings, 'space.homepage.news', true)) {
      widget(result, 'news', 'news', 'right', [size: news, source: ''])
    }
    if (enabled(settings, 'space.homepage.admins', true)) {
      widget(result, 'admins', 'spaceAdmins', 'right')
    }
    if (enabled(settings, 'space.homepage.events', true)) {
      widget(result, 'events', 'events', 'right', [maxDays: 5, importantOnly: false])
    }
    if (enabled(settings, 'space.homepage.medias', true)) {
      widget(result, 'medias', 'medias', 'right')
    }
    return result
  }

  static Properties formSpace(Sql sql, Path data, String app, Properties settings, List<String> reasons) {
    Properties fields = new Properties()
    def rows = sql.rows("""
        SELECT r.recordId AS record_id, f.fieldName AS field_name, f.fieldValue AS field_value
        FROM SB_FormTemplate_Template t
        JOIN SB_FormTemplate_Record r ON r.templateId = t.templateId
        LEFT JOIN SB_FormTemplate_TextField f ON f.recordId = r.recordId
        WHERE t.externalId = ? AND r.externalId = '0'
        ORDER BY r.recordId, f.fieldName, f.fieldValueIndex
        """, [app + ':auroraspacehomepage'])
    if (rows.collect { it.record_id }.unique().size() != 1) {
      reasons << 'expected one legacy form record'
      return page()
    }
    rows.each { row ->
      if (row.field_name && row.field_value != null) {
        if (fields.containsKey(row.field_name) && fields.getProperty(row.field_name) != row.field_value) {
          reasons << "multiple values for ${row.field_name}".toString()
        }
        fields.setProperty(row.field_name, row.field_value)
      }
    }

    Properties result = page()
    Path wysiwyg = data.resolve("workspaces/${app}/xmlWysiwyg".toString())
    addFormHtml(result, wysiwyg, 'intro', 'intro', 'main')
    addFormPicture(result, fields, app, 'picture', 'main', reasons)
    addFormHtml(result, wysiwyg, 'mainFreeContentValue', 'main-free-content', 'main',
        fields.getProperty('mainFreeContentTitle', ''))
    addFormHtml(result, wysiwyg, 'rightFreeContentValue', 'right-free-content', 'right',
        fields.getProperty('rightFreeContentTitle', ''))
    addFormPicture(result, fields, app, 'secondPicture', 'right', reasons)

    if (enabled(fields, 'displayAdmins')) {
      widget(result, 'admins', 'spaceAdmins', 'right')
    }
    List<String> users = fields.getProperty('users', '').tokenize(',').collect { it.trim() }
    if (users.size() > 100 || users.join(' ').length() > 2000 || users.any { !(it ==~ /[0-9]+/) }) {
      reasons << 'invalid selected user identifiers'
    } else if (users) {
      widget(result, 'selected-users', 'selectedUsers', 'right',
          [userIds: users.join(' '), size: users.size(), title: fields.getProperty('usersLabel', '')])
    }
    int news = Math.min(count(fields, 'newsLimit', count(settings, 'space.homepage.news.nb.default', 5)),
        count(settings, 'space.homepage.news.nb.max', 10))
    if (news > 0 && enabled(fields, 'displayNews')) {
      widget(result, 'news', 'news', fields.getProperty('newsZone') == 'main' ? 'main' : 'right',
          [source: '', size: news, importantOnly: enabled(fields, 'newsImportantOnly'),
           rendering: fields.getProperty('newsRenderingType') == 'list' ? 'LIST' : 'CAROUSEL',
           includeSubspaces: enabled(fields, 'newsOfSubSpaces'), showMoreNews: false])
    }
    boolean apps = enabled(fields, 'displayApps')
    boolean subspaces = enabled(fields, 'displaySubspaces')
    if (apps || subspaces) {
      widget(result, 'navigation', 'navigation', 'main', [apps: apps, subspaces: subspaces])
    }
    if (enabled(fields, 'newUsers')) {
      widget(result, 'users', 'users', 'main')
    }

    Map shortcuts = [:]
    int entries = 0
    (1..10).each { index ->
      String url = fields.getProperty('shortcutURL' + index, '').trim()
      if (url) {
        String prefix = "entry.${entries}."
        shortcuts[prefix + 'url'] = url
        shortcuts[prefix + 'label'] = fields.getProperty('shortcutLabel' + index, '')
        shortcuts[prefix + 'target'] = fields.getProperty('shortcutTarget' + index, '')
        shortcuts[prefix + 'iconUrl'] = attachmentUrl(fields.getProperty('shortcutIcon' + index, ''),
            app, reasons)
        entries++
      }
    }
    if (entries) {
      widget(result, 'shortcuts', 'shortcuts', 'main', shortcuts + [count: entries])
    }
    int publications = count(fields, 'latestPublications', 0)
    if (publications > 100) {
      reasons << 'publication count exceeds the widget limit'
    } else if (publications > 0) {
      widget(result, 'publications', 'publications', 'main', [size: publications])
    }
    if (enabled(fields, 'displayEvents')) {
      widget(result, 'events', 'events', 'right', [maxDays: 5, importantOnly: false])
    }
    String taxonomy = fields.getProperty('displayTaxonomy', '').trim()
    if (taxonomy in ['1', '2']) {
      widget(result, 'search', 'search', 'right', [space: taxonomy == '1', labelsInside: true])
    }
    if (enabled(fields, 'displayMedias')) {
      widget(result, 'medias', 'medias', 'right')
    }
    return result
  }

  static void addFormHtml(Properties result, Path directory, String field, String id, String zone,
      String title = '') {
    Map<String, String> contents = [:]
    if (Files.isDirectory(directory)) {
      Files.newDirectoryStream(directory).withCloseable { files ->
        files.each { file ->
          def name = file.fileName.toString() =~ /^0_(?:([a-z]{2,3})_)?([A-Za-z]+)$/
          if (name.matches() && name.group(2) == field && Files.isRegularFile(file)) {
            String html = Files.readString(file, StandardCharsets.UTF_8)
            if (html.trim()) {
              contents[name.group(1) ?: 'fr'] = html
            }
          }
        }
      }
    }
    if (contents) {
      widget(result, id, 'html', zone, [title: title])
      contents.each { language, html -> result.setProperty("content.${id}.content-${language}.html".toString(), html) }
    }
  }

  static String attachmentUrl(String value, String app, List<String> reasons) {
    if (!value.trim()) {
      return ''
    }
    String id = value.startsWith('/') ? value : value.substring(value.indexOf('_') + 1)
    if (id.startsWith('/') && !id.startsWith('//') && !id.contains('\\')) {
      return id
    }
    if (id ==~ /[A-Za-z0-9-]+/) {
      return "/silverpeas/attached_file/componentId/${app}/attachmentId/${id}/lang/fr/name/image"
    }
    reasons << 'unrecognized image reference'
    return ''
  }

  static void addFormPicture(Properties result, Properties fields, String app, String field,
      String zone, List<String> reasons) {
    String image = attachmentUrl(fields.getProperty(field, ''), app, reasons)
    if (image) {
      String html = '<img src="' + groovy.xml.XmlUtil.escapeXml(image) + '" alt="">'
      String link = fields.getProperty(field + 'Link', '').trim()
      if (link ==~ /(?i)(https?:\/\/[^\s]+|\/(?![\/\\])[^\s]*)/) {
        html = '<a href="' + groovy.xml.XmlUtil.escapeXml(link) + '">' + html + '</a>'
      } else if (link) {
        reasons << "unsupported link for ${field}".toString()
      }
      widget(result, field, 'html', zone)
      result.setProperty("content.${field}.content-fr.html".toString(), html)
    }
  }

  static List<String> invalidWidgetLimits(Properties page) {
    Map<String, String> limitKeys = [
        news: 'size', subscriptions: 'size', publications: 'size', faq: 'size',
        users: 'size', selectedUsers: 'size', events: 'maxDays']
    List<String> reasons = []
    page.getProperty('widgets').tokenize(',').each { id ->
      String prefix = "widget.${id}."
      String type = page.getProperty(prefix + 'type')
      String key = limitKeys[type]
      String value = key ? page.getProperty(prefix + key) : null
      if (value != null) {
        int minimum = type in ['users', 'selectedUsers'] ? 0 : 1
        int limit = value.toInteger()
        if (!(limit in minimum..100) && !(type == 'news' && limit == -1)) {
          reasons << "${id}.${key}=${value} exceeds the supported widget range".toString()
        }
      }
    }
    return reasons
  }

  static void reportWidgets(Properties page, String source) {
    Map<String, String> origins = [
        'skin properties': [
            'news-1': 'home.news', 'news-2': 'home.news.secondary', 'news-3': 'home.news.third',
            subscriptions: 'home.subscription.news', publications: 'home.publications.nb',
            rss: 'home.rss.appId', users: 'home.users.nb', events: 'home.events.appId / home.events.personal.include',
            faq: 'home.faq.appId', ephemeris: 'home.ephemeris', weather: 'home.weather',
            search: 'home.search', bookmarks: 'home.bookmarks.*',
            'main-free-content': 'home.freezone.appId', 'right-free-content': 'home.freezone.thin.appId'],
        'legacy space defaults': [
            navigation: 'space.homepage.apps / space.homepage.subspaces',
            publications: 'space.homepage.latestpublications', news: 'space.homepage.news',
            admins: 'space.homepage.admins', events: 'space.homepage.events', medias: 'space.homepage.medias'],
        'legacy form': [
            intro: 'intro', picture: 'picture', 'main-free-content': 'mainFreeContentValue',
            'right-free-content': 'rightFreeContentValue', secondPicture: 'secondPicture',
            admins: 'displayAdmins', 'selected-users': 'users', news: 'displayNews',
            navigation: 'displayApps / displaySubspaces', users: 'newUsers', shortcuts: 'shortcutURL1…10',
            publications: 'latestPublications', events: 'displayEvents', search: 'displayTaxonomy',
            medias: 'displayMedias']
    ][source]
    List<String> optionKeys = ['source', 'size', 'rendering', 'includeSubspaces', 'importantOnly',
        'showMoreNews', 'spaceId', 'maxDays', 'includeToday', 'personal', 'selection', 'group',
        'avatar', 'fields', 'apps', 'subspaces', 'space', 'labelsInside', 'count', 'showWhenEmpty']
    page.getProperty('widgets').tokenize(',').each { id ->
      String prefix = "widget.${id}."
      List<String> options = optionKeys.findAll { page.containsKey(prefix + it) }.collect { key ->
        String value = page.getProperty(prefix + key).replaceAll(/\p{Cntrl}/, ' ')
        "${key}=${value ?: '(empty)'}".toString()
      }
      String htmlPrefix = "content.${id}.content-"
      List<String> languages = page.stringPropertyNames().findAll { it.startsWith(htmlPrefix) }
          .collect { it.substring(htmlPrefix.length(), it.length() - '.html'.length()) }.sort()
      if (languages) {
        options << "languages=${languages.join(',')}".toString()
      }
      println "  WIDGET ${origins[id] ?: id} -> ${id} (type=${page.getProperty(prefix + 'type')}, " +
          "zone=${page.getProperty(prefix + 'zone')}" + (options ? ", ${options.join(', ')}" : '') + ')'
    }
  }

  static void plan(Path target, Properties page, String source, List<String> reasons, boolean apply) {
    reasons = reasons + invalidWidgetLimits(page)
    if (Files.exists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      println "SKIP ${target} (existing page)"
      if (!apply) {
        println '  PREVIEW from legacy settings'
        reasons.each { println "  CHECK ${it}" }
        if (!reasons.contains('no legacy homepage properties found')) {
          reportWidgets(page, source)
        }
      }
    } else if (reasons) {
      println "REVIEW ${target} (${source}): ${reasons.join(', ')}"
      if (!apply && !reasons.contains('no legacy homepage properties found')) {
        reasons.each { println "  CHECK ${it}" }
        reportWidgets(page, source)
      }
    } else if (!apply) {
      println "CREATE ${target} (${source}): ${page.getProperty('widgets')}"
      reportWidgets(page, source)
    } else {
      Files.createDirectories(target.parent)
      Path temporary = Files.createTempFile(target.parent, '.aurora-migration-', '.tmp')
      try {
        Files.newBufferedWriter(temporary, StandardCharsets.UTF_8).withCloseable {
          page.store(it, 'Aurora homepage migration')
        }
        Files.createLink(target, temporary)
        println "CREATED ${target} (${source})"
      } catch (FileAlreadyExistsException ignored) {
        println "SKIP ${target} (existing page)"
      } finally {
        Files.deleteIfExists(temporary)
      }
    }
  }

  static void run(Path propertiesRoot, Path dataRoot, Sql sql, boolean apply) {
    List<String> warnings = []
    Map<String, Properties> bySkin = skins(propertiesRoot, warnings)
    warnings.each { println it }
    if (bySkin.isEmpty()) {
      throw new IllegalStateException('No skin settings found')
    }
    Properties registry = readProperties(propertiesRoot.resolve(SETTINGS).resolve('lookSettings.properties'))
    String initial = registry.getProperty('Initial', '').tokenize('.').last()
    Properties defaultSettings = bySkin.get(initial)
    if (defaultSettings == null) {
      throw new IllegalStateException('The Initial skin settings are missing')
    }
    def allSpaces = sql.rows('SELECT id, domainFatherId, spaceStatus, firstPageType FROM ST_Space ORDER BY id')
    def spaceParents = allSpaces.collectEntries { [(it.id): it.domainFatherId] }
    def spaces = allSpaces.findAll { it.spaceStatus != 'R' && it.firstPageType == 0 }
    def formSpaces = sql.rows('''
        SELECT DISTINCT c.spaceId AS space_id, c.id AS app_id
        FROM ST_ComponentInstance c JOIN ST_Instance_Data d ON d.componentId = c.id
        WHERE LOWER(c.componentName) = 'webpages'
          AND COALESCE(c.componentStatus, ' ') <> 'R'
          AND d.name = 'xmlTemplate' AND d.val = ?
        ''', [FORM]).groupBy { it.space_id }
    Path root = dataRoot.resolve('homepages')
    bySkin.each { skin, settings ->
      List<String> reasons = []
      Properties page = general(settings, reasons)
      addSkinFreeZone(page, settings, 'home.freezone', 'main', dataRoot, sql, reasons)
      addSkinFreeZone(page, settings, 'home.freezone.thin', 'right', dataRoot, sql, reasons)
      if (!settings.stringPropertyNames().any {
        it in ['home.news', 'home.news.secondary', 'home.news.third', 'home.ephemeris',
            'home.events.appId', 'home.events.personal.include', 'home.publications.nb', 'home.search',
            'home.bookmarks.empty.show', 'home.subscription.news', 'home.rss.appId', 'home.users.nb',
            'home.faq.appId', 'home.weather', 'home.freezone.appId', 'home.freezone.thin.appId']
      }) {
        reasons << 'no legacy homepage properties found'
      }
      plan(root.resolve("skins/${skin}/page.properties".toString()), page, 'skin properties', reasons, apply)
    }
    List<String> spaceDifferences = bySkin.findAll { key, settings -> defaultSpace(settings) != defaultSpace(defaultSettings) }
        .keySet().toList()
    spaces.each { row ->
      String id = "WA${row.id}"
      List<String> reasons = []
      def formApps = formSpaces[row.id]
      Properties page = defaultSpace(defaultSettings)
      if (formApps?.size() > 1) {
        reasons << 'multiple legacy homepage forms'
      } else if (formApps) {
        def appId = formApps.first().app_id
        if (sql.firstRow("SELECT componentId FROM ST_Instance_Data WHERE componentId = ? AND name = 'xmlTemplate2' AND TRIM(val) <> ''", [appId])) {
          reasons << 'additional custom form requires review'
        }
        page = formSpace(sql, dataRoot, "webPages${appId}".toString(), defaultSettings, reasons)
      } else {
        if (spaceDifferences) {
          reasons << "different default space settings in ${spaceDifferences.join(', ')}".toString()
        }
      }
      Set spacePath = []
      def ancestor = row.id
      while (ancestor != null && spacePath.add(ancestor)) {
        ancestor = spaceParents[ancestor]
      }
      if (bySkin.values().any { settings ->
        spacePath.any { settings.getProperty("space.homepage.management.customtemplate.WA${it}".toString(), '').trim() }
      }) {
        reasons << 'custom space homepage override must be checked'
      }
      if (page.getProperty('widget.medias.type') == 'medias') {
        page.setProperty('widget.medias.source', id)
      }
      plan(root.resolve("spaces/${id}.properties".toString()), page,
          formApps ? 'legacy form' : 'legacy space defaults', reasons, apply)
    }
  }
}

if (args.length == 0 || args.toList() == ['--mode=off']) {
  println 'Migration disabled. Use --mode=preview or --mode=apply.'
  return
}
def mode = args.find { it.startsWith('--mode=') }
def home = args.find { it.startsWith('--silverpeas-home=') }
if (args.length != (home ? 2 : 1) || !(mode in ['--mode=preview', '--mode=apply'])) {
  throw new IllegalArgumentException('Usage: --mode=preview|apply [--silverpeas-home=/path]')
}
String installationPath = home ? home.substring('--silverpeas-home='.length()) : System.getenv('SILVERPEAS_HOME')
if (!installationPath?.trim()) {
  throw new IllegalArgumentException('Set SILVERPEAS_HOME or pass --silverpeas-home=/path.')
}
Path installation = Paths.get(installationPath).toRealPath()
AuroraHomepageMigration.withInstanceConnection(installation, System.getenv()) { connection ->
  connection.readOnly = true
  AuroraHomepageMigration.run(installation.resolve('properties'), installation.resolve('data'),
      new Sql(connection), mode == '--mode=apply')
}
