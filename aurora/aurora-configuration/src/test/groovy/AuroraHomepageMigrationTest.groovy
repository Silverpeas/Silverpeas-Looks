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
import java.nio.file.Files

def migration = new GroovyClassLoader(getClass().classLoader)
    .parseClass(new File(args[0])).classLoader.loadClass('AuroraHomepageMigration')

File work = Files.createTempDirectory('aurora-migration-test').toFile()
try {
  File jboss = new File(work, 'wildfly')
  File configuration = new File(jboss, 'standalone/configuration/standalone-full.xml')
  assert configuration.parentFile.mkdirs()
  configuration.text = """
    <server xmlns="urn:jboss:domain:20.0">
      <profile><subsystem xmlns="urn:jboss:domain:datasources:7.2"><datasources>
        <datasource jndi-name="java:/OtherDS"/>
        <datasource jndi-name="java:/datasources/silverpeas">
          <connection-url>jdbc:h2:mem:auroraMigration</connection-url>
          <driver>h2.jar</driver>
          <security user-name="sa" password=""/>
        </datasource>
      </datasources></subsystem></profile>
    </server>
  """
  File drivers = new File(work, 'bin/build/drivers')
  assert drivers.mkdirs()
  Files.copy(new File(args[1]).toPath(), new File(drivers, 'h2.jar').toPath())
  migration.withInstanceConnection(work.toPath(), [JBOSS_HOME: jboss.path]) { connection ->
    assert connection.metaData.URL == 'jdbc:h2:mem:auroraMigration'
    assert connection.metaData.userName == 'SA'
  }

  File properties = new File(work, 'properties')
  File settings = new File(properties, migration.SETTINGS)
  assert settings.mkdirs()
  String waves = 'org.silverpeas.util.viewGenerator.settings.waves'
  new File(settings, 'lookSettings.properties').text =
      "Initial = ${waves}\nAlias = ${waves}\nInvalid = ${waves.replace('waves', 'invalid')}\n" +
      "FreeZone = ${waves.replace('waves', 'freezone')}\n"
  new File(settings, 'freezone.properties').text = 'home.freezone.appId = webPages4\n'
  new File(settings, 'waves.properties').text = '''
space.homepage.management.customtemplate.WAXX = example.xml
space.homepage.management.customtemplate.WA3 = custom.jsp
home.freezone.appId = webPages12
home.freezone.thin.appId = webPages13
home.news = *
home.news.size = 7
home.news.secondary = quickinfo8
home.news.secondary.size = -1
home.news.third = quickinfo9
'''
  new File(settings, 'invalid.properties').text = '''
home.events.appId = almanach1
home.events.maxDays = 120
'''
  File data = new File(work, 'data')
  assert data.mkdir()
  Sql sql = Sql.newInstance('jdbc:h2:mem:auroraMigration', 'sa', '', 'org.h2.Driver')
  try {
    sql.execute('CREATE TABLE ST_Space (id INT, spaceStatus CHAR, firstPageType INT, domainFatherId INT)')
    sql.execute('INSERT INTO ST_Space VALUES (1, NULL, 0, NULL), (2, NULL, 0, NULL), (3, NULL, 1, NULL), (5, NULL, 0, 3), (4, \'R\', 0, NULL)')
    sql.execute('CREATE TABLE ST_ComponentInstance (id INT, spaceId INT, componentName VARCHAR, componentStatus CHAR, name VARCHAR)')
    sql.execute("INSERT INTO ST_ComponentInstance VALUES (4, 2, 'webPages', NULL, 'Form'), (12, 1, 'webPages', NULL, 'Main zone'), (13, 1, 'webPages', NULL, 'Thin zone')")
    sql.execute('CREATE TABLE ST_Instance_Data (componentId INT, name VARCHAR, val VARCHAR)')
    sql.execute("INSERT INTO ST_Instance_Data VALUES (4, 'xmlTemplate', 'auroraspacehomepage.xml')")
    sql.execute('CREATE TABLE SB_FormTemplate_Template (templateId INT, externalId VARCHAR)')
    sql.execute('CREATE TABLE SB_FormTemplate_Record (recordId INT, templateId INT, externalId VARCHAR)')
    sql.execute('CREATE TABLE SB_FormTemplate_TextField (recordId INT, fieldName VARCHAR, fieldValue VARCHAR, fieldValueIndex INT)')
    sql.execute("INSERT INTO SB_FormTemplate_Template VALUES (10, 'webPages4:auroraspacehomepage')")
    sql.execute("INSERT INTO SB_FormTemplate_Record VALUES (11, 10, '0')")
    ['displayApps': 'true', 'displayMedias': 'true', 'displayNews': 'true', 'newsZone': 'main', 'newsLimit': '20', 'newsOfSubSpaces': 'true',
     'mainFreeContentTitle': 'Bienvenue', 'latestPublications': '2', 'picture': 'file_123',
     'users': '12, 13', 'shortcutURL1': '/silverpeas/Publication/1'].each { name, value ->
      sql.execute('INSERT INTO SB_FormTemplate_TextField VALUES (11, ?, ?, 0)', [name, value])
    }
    File wysiwyg = new File(data, 'workspaces/webPages4/xmlWysiwyg')
    assert wysiwyg.mkdirs()
    new File(wysiwyg, '0_mainFreeContentValue').setText('<p>Bienvenue <strong>à tous</strong></p>', 'UTF-8')
    new File(wysiwyg, '0_en_mainFreeContentValue').text = '<p>Welcome</p>'
    [12, 13].each { id ->
      File folder = new File(data, "workspaces/webPages${id}/simpledoc_${id}/0_0/fr")
      assert folder.mkdirs()
      new File(folder, "webPages${id}wysiwyg_fr.txt").setText("<p>Zone ${id}</p>", 'UTF-8')
    }
    def log = new ByteArrayOutputStream()
    PrintStream originalOut = System.out
    try {
      System.setOut(new PrintStream(log, true, 'UTF-8'))
      migration.run(properties.toPath(), data.toPath(), sql, false)
    } finally {
      System.setOut(originalOut)
    }
    assert log.toString('UTF-8').readLines().any {
      it.startsWith('REVIEW ') && it.contains('/skins/invalid/page.properties') &&
          it.contains('events.maxDays=120')
    }
    String preview = log.toString('UTF-8')
    assert preview.contains('WIDGET home.news.secondary -> news-2 (type=news, zone=main, source=quickinfo8, size=-1')
    assert preview.contains('WIDGET space.homepage.apps / space.homepage.subspaces -> navigation')
    assert preview.contains('WIDGET displayNews -> news (type=news, zone=main')
    assert preview.contains('includeSubspaces=true')
    assert preview.contains('WIDGET mainFreeContentValue -> main-free-content (type=html, zone=main, languages=en,fr)')
    assert preview.contains('CHECK home.freezone.appId (webPages4) has no readable WYSIWYG content')
    File homepages = new File(data, 'homepages')
    assert !homepages.exists()
    File navigation = new File(homepages, 'space-navigation/WA1.properties')
    assert navigation.parentFile.mkdirs()
    navigation.text = 'visibility=show\n'
    migration.run(properties.toPath(), data.toPath(), sql, true)
    assert navigation.text == 'visibility=show\n'
    assert !new File(homepages, 'space-navigation/WA2.properties').exists()
    File general = new File(homepages, 'skins/waves/page.properties')
    File space = new File(homepages, 'spaces/WA1.properties')
    Properties generalPage = migration.readProperties(general.toPath())
    assert generalPage.getProperty('widget.main-free-content.title') == 'Main zone'
    assert generalPage.getProperty('widget.main-free-content.zone') == 'main'
    assert generalPage.getProperty('content.main-free-content.content-fr.html') == '<p>Zone 12</p>'
    assert generalPage.getProperty('widget.right-free-content.title') == 'Thin zone'
    assert generalPage.getProperty('widget.right-free-content.zone') == 'right'
    assert generalPage.getProperty('content.right-free-content.content-fr.html') == '<p>Zone 13</p>'
    assert preview.contains('spaces/WA5.properties (legacy space defaults): custom space homepage override must be checked')
    assert !new File(homepages, 'spaces/WA5.properties').exists()
    assert generalPage.getProperty('widget.news-1.size') == '7'
    assert generalPage.getProperty('widget.news-2.size') == '-1'
    assert generalPage.getProperty('widget.news-3.size') == '-1'
    assert !new File(homepages, 'skins/invalid/page.properties').exists()
    assert !new File(homepages, 'skins/freezone/page.properties').exists()
    assert migration.readProperties(space.toPath()).getProperty('widget.navigation.apps') == 'true'
    assert migration.readProperties(space.toPath()).getProperty('widget.medias.source') == 'WA1'
    File configured = new File(homepages, 'spaces/WA2.properties')
    Properties migrated = migration.readProperties(configured.toPath())
    assert migrated.getProperty('widgets') == 'picture,main-free-content,selected-users,news,navigation,shortcuts,publications,medias'
    assert migrated.getProperty('widget.medias.source') == 'WA2'
    assert migrated.getProperty('widget.selected-users.userIds') == '12 13'
    assert migrated.getProperty('widget.news.zone') == 'main'
    assert migrated.getProperty('widget.news.size') == '10'
    assert migrated.getProperty('widget.news.includeSubspaces') == 'true'
    assert migrated.getProperty('widget.navigation.subspaces') == 'false'
    assert migrated.getProperty('widget.main-free-content.title') == 'Bienvenue'
    assert migrated.getProperty('content.main-free-content.content-fr.html') == '<p>Bienvenue <strong>à tous</strong></p>'
    assert migrated.getProperty('content.main-free-content.content-en.html') == '<p>Welcome</p>'
    assert migrated.getProperty('content.picture.content-fr.html').contains('/attachmentId/123/')
    assert migrated.getProperty('widget.shortcuts.entry.0.url') == '/silverpeas/Publication/1'
    assert migrated.getProperty('widget.publications.size') == '2'
    assert !new File(homepages, 'spaces/WA3.properties').exists()
    assert !new File(homepages, 'spaces/WA4.properties').exists()
    space.text = 'widgets=custom\n'
    log.reset()
    try {
      System.setOut(new PrintStream(log, true, 'UTF-8'))
      migration.run(properties.toPath(), data.toPath(), sql, false)
    } finally {
      System.setOut(originalOut)
    }
    assert log.toString('UTF-8').contains(
        "SKIP ${space} (existing page)\n  PREVIEW from legacy settings\n  WIDGET space.homepage.apps")
    assert space.text == 'widgets=custom\n'
    assert migration.readProperties(general.toPath()) == generalPage
    assert migration.readProperties(configured.toPath()) == migrated
    migration.run(properties.toPath(), data.toPath(), sql, true)
    assert space.text == 'widgets=custom\n'
    assert navigation.text == 'visibility=show\n'
  } finally {
    sql.close()
  }
} finally {
  work.deleteDir()
}
