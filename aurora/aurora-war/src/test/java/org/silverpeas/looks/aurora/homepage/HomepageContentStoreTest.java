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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HomepageContentStoreTest {
  @TempDir
  Path root;

  @Test
  void bannerAndSidebarShareSpaceSettingsWithoutOverwritingEachOther() throws Exception {
    var store = new HomepageContentStore(root);
    var space = new HomepagePage("spaces", "1");
    var variant = new HomepagePage("spaces", "WA1~34");
    assertEquals("inherit", store.readBannerNavigation(space));
    assertTrue(store.saveSpaceNavigation(variant, "collapsed", "direct"));
    assertEquals("direct", store.readBannerNavigation(space));
    assertEquals("collapsed", store.readSpaceNavigation(space));
    assertEquals("inherit", store.readBannerNavigation(new HomepagePage("spaces", "2")));
    assertFalse(store.saveSpaceNavigation(space, "inherit", null));
    assertEquals("direct", store.readBannerNavigation(variant));
    assertFalse(store.saveSpaceNavigation(space, "show", "direct"));
    assertThrows(IllegalArgumentException.class,
        () -> store.saveSpaceNavigation(space, "hide", "invalid"));
    assertEquals("show", store.readSpaceNavigation(space));
    assertTrue(store.saveSpaceNavigation(space, "show", "dynamic"));
    assertEquals("dynamic", new HomepageContentStore(root).readBannerNavigation(variant));
    assertTrue(store.saveSpaceNavigation(space, "inherit", "inherit"));
    assertFalse(Files.exists(root.resolve("space-navigation/WA1.properties")));
  }

  @Test
  void storesNavigationBySpaceIndependentlyOfHomepageFilesAndGroups() throws Exception {
    var store = new HomepageContentStore(root);
    var space = new HomepagePage("spaces", "1");
    var variant = new HomepagePage("spaces", "WA1~34");
    var otherSpace = new HomepagePage("spaces", "2");
    assertEquals("inherit", store.readSpaceNavigation(space));

    store.saveSpaceNavigation(variant, "show", null);
    assertFalse(Files.exists(root.resolve("spaces/WA1.properties")));
    var reopened = new HomepageContentStore(root);
    assertEquals("show", reopened.readSpaceNavigation(space));
    assertEquals("inherit", reopened.readSpaceNavigation(otherSpace));

    reopened.saveSpaceNavigation(space, "collapsed", null);
    assertEquals("collapsed", store.readSpaceNavigation(variant));
    assertEquals("inherit", store.readSpaceNavigation(otherSpace));

    reopened.saveSpaceNavigation(space, "hide", null);
    assertThrows(IllegalArgumentException.class, () -> reopened.saveSpaceNavigation(space, "invalid", null));
    assertEquals("hide", store.readSpaceNavigation(variant));
    reopened.saveSpaceNavigation(space, "inherit", null);
    assertEquals("inherit", store.readSpaceNavigation(variant));
  }

  @Test
  void selectsTheFirstMatchingGroupIndependentlyForEachHomepage() throws Exception {
    var store = new HomepageContentStore(root);
    var general = new HomepagePage("skins", "Aurora");
    var space = new HomepagePage("spaces", "1");
    store.saveGroupVariants(general, List.of("12", "34"));
    store.saveGroupVariants(space, List.of("34", "12"));

    var memberships = Set.of("12", "34");
    var reopened = new HomepageContentStore(root);
    assertEquals("Aurora~12", reopened.selectPage(general, memberships).reference());
    assertEquals("WA1~34", reopened.selectPage(space, memberships).reference());
    assertEquals("WA1~12", reopened.pageForPreview(space, "WA1~12").reference());
    assertThrows(IllegalArgumentException.class, () -> reopened.pageForPreview(space, "WA1~56"));
    assertThrows(IllegalArgumentException.class, () -> reopened.pageForPreview(space, "WA2~12"));
    assertEquals(general, reopened.selectPage(general, Set.of("56")));
    assertEquals(space, reopened.selectPage(space, Set.of()));
    assertEquals(new HomepagePage("spaces", "2"),
        reopened.selectPage(new HomepagePage("spaces", "2"), memberships));

    reopened.saveGroupVariants(general, List.of());
    assertEquals(general, reopened.selectPage(general, memberships));
  }

  @Test
  void reordersVisibleWidgetsAroundHiddenOnesWithoutChangingTheLayout() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA1~34");
    store.applyLayout(page, HomepageLayout.Preset.EQUAL, null, null, store.layoutRevision(page));
    int order = 0;
    for (String widget : List.of("first", "second", "hidden", "last")) {
      store.saveConfigured(page, widget, "fr", widget, "<p>Content</p>", "",
          new HomepageContentStore.Layout("first".equals(widget) ? "main" : "right",
              order++, !"hidden".equals(widget)));
    }
    var layout = store.readLayout(page);
    var revision = store.layoutRevision(page);
    var move = new HomepageContentStore.WidgetMove("first", "right", "last");
    var invalid = new HomepageContentStore.WidgetMove("hidden", "main", "");
    assertThrows(IllegalArgumentException.class,
        () -> store.reorderWidgets(page, "fr", null, List.of(move, invalid), java.util.Map.of(), revision));
    assertEquals(revision, store.layoutRevision(page));

    store.reorderWidgets(page, "fr", null, List.of(move), java.util.Map.of(), revision);
    assertEquals(List.of("second", "hidden", "first", "last"),
        store.widgets(page, "fr").stream().map(HomepageContentStore.Widget::id).toList());
    assertEquals(layout, store.readLayout(page));
    assertFalse(store.read(page, "hidden", "fr").layout().enabled());
  }

  @Test
  void storesGroupVariantSettingsAndAppearanceSeparatelyFromDefaultPage() throws Exception {
    var store = new HomepageContentStore(root);
    var fallback = new HomepagePage("spaces", "WA1");
    var variant = new HomepagePage("spaces", "1~34");
    assertEquals(fallback.owner(), variant.owner());
    store.saveContentWidth(fallback, "full");
    store.saveContentWidth(variant, "centered");
    store.saveAppearance(variant, "body { color: red; }", store.readAppearance(variant).revision());

    assertEquals("full", store.readContentWidth(fallback));
    assertEquals("centered", store.readContentWidth(variant));
    assertEquals("", store.readAppearance(fallback).css());
    assertEquals("body { color: red; }", store.readAppearance(variant).css());
    assertThrows(IllegalArgumentException.class, () -> new HomepagePage("spaces", "1~../34"));
    assertThrows(IllegalArgumentException.class,
        () -> store.saveGroupVariants(fallback, List.of("34", "34")));
  }

  @Test
  void usesConfiguredHomepageLimits() throws Exception {
    var store = new HomepageContentStore(root, 1440, 10, 5);
    var page = new HomepagePage("spaces", "WA1");
    assertEquals(1440, store.readContentMaxWidth(page));
    assertEquals(10, store.cssLimit());
    assertEquals(5, store.templateNameLimit());
    assertThrows(IllegalArgumentException.class, () -> store.savePageTemplate(page, "long name"));
  }

  @Test
  void persistsContentWidthPerSpaceAndCanRestoreAppearanceDefault() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA1");
    var other = new HomepagePage("spaces", "WA2");
    assertEquals("appearance", store.readContentWidth(page));

    assertEquals(1312, store.readContentMaxWidth(page));
    store.saveContentWidth(page, "centered");
    assertEquals(1312, store.readContentMaxWidth(page));
    store.saveContentWidth(page, "centered", "1600");
    assertThrows(IllegalArgumentException.class, () -> store.saveContentWidth(page, "centered", "0"));
    assertThrows(IllegalArgumentException.class, () -> store.saveContentWidth(page, "centered", "2.5"));
    assertEquals(1600, new HomepageContentStore(root).readContentMaxWidth(page));
    assertEquals("centered", new HomepageContentStore(root).readContentWidth(page));
    assertTrue(store.canApplyPageTemplate(page));
    assertEquals("appearance", store.readContentWidth(other));
    assertEquals(1312, store.readContentMaxWidth(other));

    store.saveContentWidth(page, "full");
    assertThrows(IllegalArgumentException.class, () -> store.saveContentWidth(page, "invalid"));
    assertEquals("full", store.readContentWidth(page));

    store.saveContentWidth(page, "appearance");
    assertEquals("appearance", new HomepageContentStore(root).readContentWidth(page));
  }

  @Test
  void managesLibraryCopiesWithoutChangingSpaceCssOrBuiltInAppearances() throws Exception {
    var store = new HomepageContentStore(root);
    assertEquals(List.of("Claire", "Sombre"),
        store.appearanceChoices().stream().map(HomepageContentStore.AppearanceChoice::name).toList());
    var preset = store.readAppearanceChoice("aurora-dark");
    assertTrue(preset.isBuiltIn());
    assertTrue(preset.css().contains(".homepage-space-columns"));
    assertThrows(java.nio.file.NoSuchFileException.class,
        () -> store.deleteAppearanceChoice(preset.id(), preset.revision()));

    String id = store.saveAppearanceChoice("", "Sombre RH", preset.css(), "").id();
    var copy = new HomepageContentStore(root).readAppearanceChoice(id);
    assertFalse(copy.isBuiltIn());
    var page = new HomepagePage("spaces", "WA12");
    store.saveAppearance(page, copy.css(), store.readAppearance(page).revision());
    store.saveAppearanceChoice(id, "RH", ".spaceHome { color: teal; }", copy.revision());
    assertThrows(ConcurrentModificationException.class,
        () -> store.deleteAppearanceChoice(id, copy.revision()));
    store.deleteAppearanceChoice(id, store.readAppearanceChoice(id).revision());
    assertEquals(preset.css(), store.readAppearance(page).css());
    assertEquals(preset, store.readAppearanceChoice(preset.id()));
    assertEquals(2, store.appearanceChoices().size());
  }

  @Test
  void propagatesLibraryChangesToLinkedPagesAndUnambiguousOlderCopies() throws Exception {
    var store = new HomepageContentStore(root);
    var original = store.saveAppearanceChoice(null, "RH", "body { color: red; }", null);
    var variant = new HomepagePage("spaces", "WA12~42");
    var skin = new HomepagePage("skins", "waves");
    var local = new HomepagePage("spaces", "WA15");
    store.saveAppearance(variant, original.css(), store.readAppearance(variant).revision(),
        original.id());
    var oldCopy = root.resolve("appearances/skins/waves.css");
    Files.createDirectories(oldCopy.getParent());
    Files.writeString(oldCopy, original.css());
    store.saveAppearance(local, original.css(), store.readAppearance(local).revision());

    var intermediate = store.saveAppearanceChoice(original.id(), "RH", "body { color: teal; }",
        original.revision(), false);
    assertEquals(original.css(), store.readAppearance(variant).css());
    assertEquals(original.css(), store.readAppearance(skin).css());

    var updated = store.saveAppearanceChoice(intermediate.id(), "RH", "body { color: blue; }",
        intermediate.revision(), true);
    assertEquals(updated.css(), store.readAppearance(variant).css());
    assertEquals(updated.css(), store.readAppearance(skin).css());
    assertEquals(original.css(), store.readAppearance(local).css());
  }

  @Test
  void preservesOlderCopiesWhenSeveralLibraryAppearancesHaveTheSameCss() throws Exception {
    var store = new HomepageContentStore(root);
    var original = store.saveAppearanceChoice(null, "RH", "body { color: red; }", null);
    var other = store.saveAppearanceChoice(null, "Communication", "body{color:red}", null);
    store.saveAppearanceChoice(other.id(), other.name(), original.css(), other.revision());
    var skin = new HomepagePage("skins", "waves");
    var oldCopy = root.resolve("appearances/skins/waves.css");
    Files.createDirectories(oldCopy.getParent());
    Files.writeString(oldCopy, original.css());

    store.saveAppearanceChoice(original.id(), "RH", "body { color: blue; }",
        original.revision(), true);

    assertEquals(original.css(), store.readAppearance(skin).css());
  }

  @Test
  void preventsDuplicateAppearanceNamesAndUpdatesTheExistingEntry() throws Exception {
    var store = new HomepageContentStore(root);
    var css = "body { color: red; }";
    var original = store.saveAppearanceChoice(null, "RH", css, null);
    assertThrows(HomepageContentStore.DuplicateAppearanceNameException.class,
        () -> store.saveAppearanceChoice(null, "  rh  ", css, null));
    assertThrows(HomepageContentStore.DuplicateAppearanceNameException.class,
        () -> store.saveAppearanceChoice(null, "Claire", css, null));
    var updated = store.saveAppearanceChoice(original.id(), original.name(),
        "body { color: blue; }", original.revision());
    assertEquals(original.id(), updated.id());
    assertEquals(updated, store.readAppearanceChoice(original.id()));
    assertEquals(3, store.appearanceChoices().size());
    assertThrows(ConcurrentModificationException.class,
        () -> store.saveAppearanceChoice(original.id(), original.name(), css, original.revision()));
  }

  @Test
  void savesAndResetsAppearanceWithRevisionProtection() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    var original = store.readAppearance(page);
    assertEquals("", original.css());
    var css = ".spaceHome { color: #145155; }\n/* Été */";
    var saved = store.saveAppearance(page, css, original.revision());
    assertEquals(css, new HomepageContentStore(root).readAppearance(page).css());
    assertThrows(ConcurrentModificationException.class,
        () -> store.saveAppearance(page, "", original.revision()));
    assertThrows(IllegalArgumentException.class,
        () -> store.saveAppearance(page, " ".repeat(24_001), saved.revision()));
    assertEquals(original, store.saveAppearance(page, "", saved.revision()));
    assertTrue(store.canApplyPageTemplate(page));
  }

  @Test
  void migratesExistingCssToSeparateFilesAndPreservesOtherSettings() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    var css = ".spaceHome { color: teal; } /* Été */";
    var spaceSettings = root.resolve("spaces/WA12.properties");
    Files.createDirectories(spaceSettings.getParent());
    Files.writeString(spaceSettings, "layout.rows=main:100\nappearance.css=" + css + "\n");
    var index = root.resolve("appearance-library.properties");
    var id = "62148195-9e4d-4b89-a99b-52181403b317";
    Files.writeString(index, id + ".name=Exemple\n" + id + ".css=" + css + "\n");

    var spaceCss = root.resolve("appearances/spaces/WA12.css");
    var library = root.resolve("appearances/library");
    var libraryCss = library.resolve(id + ".css");
    var appearance = store.readAppearance(page);
    assertEquals(css, appearance.css());
    assertEquals(css, Files.readString(spaceCss));
    assertFalse(Files.readString(spaceSettings).contains("appearance.css"));
    assertEquals("main:100", store.readLayout(page).definition());

    assertEquals(List.of("Claire", "Exemple", "Sombre"),
        store.appearanceChoices().stream().map(HomepageContentStore.AppearanceChoice::name).toList());
    var copy = store.readAppearanceChoice(id);
    assertEquals(css, copy.css());
    assertEquals(css, Files.readString(libraryCss));
    assertFalse(Files.readString(index).contains(id + ".css"));
    assertTrue(Files.exists(library.resolve("aurora-light.css")));
    assertTrue(Files.exists(library.resolve("aurora-dark.css")));

    store.saveAppearance(page, "", appearance.revision());
    store.deleteAppearanceChoice(id, copy.revision());
    assertFalse(Files.exists(spaceCss));
    assertFalse(Files.exists(libraryCss));
    assertEquals("", new HomepageContentStore(root).readAppearance(page).css());
  }

  @Test
  void usesTheSelectedSpaceTemplateOnlyWhenInitializingNewSpaceHomepages() throws Exception {
    var store = new HomepageContentStore(root);
    var source = new HomepagePage("spaces", "WA1");
    var existing = new HomepagePage("spaces", "WA2");
    var created = new HomepagePage("spaces", "WA3");
    var layout = new HomepageContentStore.Layout("main", 20, true);
    store.saveConfigured(source, "intro", "fr", "Bienvenue", "<p>Bienvenue</p>", "", layout);
    store.saveConfigured(existing, "intro", "fr", "Existant", "", "", layout);
    store.savePageTemplate(source, "Accueil des espaces");
    var template = store.pageTemplates().getFirst().id();

    store.initializeSpaceHomepage("WA4");
    assertFalse(Files.exists(root.resolve("spaces/WA4.properties")));
    store.setDefaultSpaceTemplate(template);
    var reopened = new HomepageContentStore(root);
    assertEquals(template, reopened.defaultSpaceTemplate());
    var space = new org.silverpeas.core.admin.space.SpaceInst();
    space.setLocalId(3);
    var listener = new HomepageSpaceCreationListener();
    try (var installation = org.mockito.Mockito.mockStatic(HomepageContentStore.class)) {
      installation.when(HomepageContentStore::forInstallation).thenReturn(reopened);
      listener.onSpaceEvent(new org.silverpeas.core.admin.space.notification.SpaceEvent(
          org.silverpeas.core.notification.system.ResourceEvent.Type.CREATION, space));
    }
    assertEquals("<p>Bienvenue</p>", reopened.read(created, "intro", "fr").html());
    reopened.initializeSpaceHomepage("WA2");
    assertEquals("Existant", reopened.readWidget(existing, "intro", "fr").getTitle());
    assertFalse(Files.exists(root.resolve("spaces/WA4.properties")));

    reopened.setDefaultSpaceTemplate("");
    assertNull(reopened.defaultSpaceTemplate());
    reopened.setDefaultSpaceTemplate(template);
    reopened.deletePageTemplate(template);
    assertNull(reopened.defaultSpaceTemplate());
    assertEquals("<p>Bienvenue</p>", reopened.read(created, "intro", "fr").html());
  }

  @Test
  void initializesOnlyTheUnconfiguredHomepageOfTheSelectedSkin() throws Exception {
    var store = new HomepageContentStore(root);
    var source = new HomepagePage("skins", "source");
    var waves = new HomepagePage("skins", "waves");
    var daylight = new HomepagePage("skins", "daylight");
    var space = new HomepagePage("spaces", "WA9");
    var layout = new HomepageContentStore.Layout("main", 4, true);
    store.saveConfigured(source, "intro", "fr", "Intro", "<p>Bienvenue</p>", "", layout);
    store.saveConfigured(space, "intro", "fr", "Intro", "<p>Espace</p>", "", layout);
    store.savePageTemplate(source, "General homepage");
    store.savePageTemplate(space, "Space homepage");
    String skinTemplate = store.pageTemplates().stream()
        .filter(template -> "skins".equals(template.kind())).findFirst().orElseThrow().id();
    String spaceTemplate = store.pageTemplates().stream()
        .filter(template -> "spaces".equals(template.kind())).findFirst().orElseThrow().id();
    assertThrows(IllegalArgumentException.class,
        () -> store.setDefaultSkinTemplate("waves", spaceTemplate));

    store.setDefaultSkinTemplate("waves", skinTemplate);
    store.setDefaultSkinTemplate("daylight", skinTemplate);
    store.setDefaultSpaceTemplate(spaceTemplate);
    store.setDefaultSkinTemplate("daylight", "");
    assertEquals(spaceTemplate, store.defaultSpaceTemplate());
    assertEquals(skinTemplate, store.defaultSkinTemplate("waves"));
    assertNull(store.defaultSkinTemplate("daylight"));

    store.initializeSkinHomepage("waves");
    store.initializeSkinHomepage("daylight");
    assertEquals("<p>Bienvenue</p>", store.read(waves, "intro", "fr").html());
    assertTrue(store.canApplyPageTemplate(daylight));
    store.save(waves, "intro", "fr", "Intro", "<p>Personnalisé</p>",
        store.read(waves, "intro", "fr").revision());
    store.initializeSkinHomepage("waves");
    assertEquals("<p>Personnalisé</p>", store.read(waves, "intro", "fr").html());
  }

  @Test
  void generalHomepageTemplatesOnlyApplyToGeneralHomepages() throws Exception {
    var store = new HomepageContentStore(root);
    var source = new HomepagePage("skins", "waves");
    var target = new HomepagePage("skins", "prima");
    var space = new HomepagePage("spaces", "1");
    store.saveConfigured(source, "intro", "fr", "Introduction", "", "",
        new HomepageContentStore.Layout("main", 20, true));
    store.savePageTemplate(source, "Accueil partagé");

    var template = store.pageTemplates().getFirst();
    assertEquals("skins", template.kind());
    assertThrows(IllegalArgumentException.class, () -> store.setDefaultSpaceTemplate(template.id()));
    assertThrows(IllegalArgumentException.class, () -> store.applyPageTemplate(space, template.id()));
    store.applyPageTemplate(target, template.id());
    assertEquals("Introduction", store.readWidget(target, "intro", "fr").getTitle());
  }

  @Test
  void generalHomepageAppearanceIsStoredSeparatelyFromSpaceAppearance() throws Exception {
    var store = new HomepageContentStore(root);
    var general = new HomepagePage("skins", "waves");
    var space = new HomepagePage("spaces", "1");
    String css = "body.main-home-page { color: green; }";
    store.saveAppearance(general, css, store.readAppearance(general).revision());
    assertTrue(Files.isRegularFile(root.resolve("appearances/skins/waves.css")));
    assertEquals(css, store.readAppearance(general).css());
    assertEquals("", store.readAppearance(space).css());
  }

  @Test
  void previewsTheSavedLayoutAndWidgetOrderWithoutApplyingTheTemplate() throws Exception {
    var store = new HomepageContentStore(root);
    var source = new HomepagePage("spaces", "1");
    var target = new HomepagePage("spaces", "2");
    store.saveConfigured(source, "intro", "fr", "Introduction", "", "",
        new HomepageContentStore.Layout("main", 20, true));
    store.saveShortcutsWidget(source, "links", "fr", "Démarches",
        new HomepageContentStore.Layout("main", 10, false),
        new HomepageContentStore.ShortcutsConfiguration(List.of(), true), "");
    store.applyLayout(source, HomepageLayout.Preset.WIDE_LEFT, null, null,
        store.layoutRevision(source));
    store.savePageTemplate(source, "RH");

    var template = store.pageTemplates().getFirst();
    var preview = store.pageTemplatePreview(template.id());
    assertEquals("RH", preview.name());
    assertEquals(store.readLayout(source), preview.layout());
    assertEquals("minmax(0,70fr) minmax(0,30fr)", preview.layout().getRows().getFirst().getTracks());
    assertTrue(preview.zones().getOrDefault("right", List.of()).isEmpty());
    var widgets = preview.zones().get("main");
    assertEquals(List.of("Démarches", "Introduction"),
        widgets.stream().map(HomepageContentStore.TemplateWidget::getTitle).toList());
    assertEquals("shortcuts", widgets.getFirst().type());
    assertFalse(widgets.getFirst().isEnabled());
    assertTrue(store.canApplyPageTemplate(target));
  }

  @Test
  void appliesAnIndependentTemplateOnlyToAnUnconfiguredSpace() throws Exception {
    var store = new HomepageContentStore(root);
    var source = new HomepagePage("spaces", "1");
    var target = new HomepagePage("spaces", "2");
    var layout = new HomepageContentStore.Layout("main", 4, true);
    store.saveConfigured(source, "intro", "fr", "Introduction", "<p>Bienvenue</p>", "", layout);
    store.saveConfigured(source, "intro", "en", "Introduction", "<p>Welcome</p>",
        store.read(source, "intro", "en").revision(), layout);
    String filename = "10000000-0000-0000-0000-000000000002.png";
    byte[] icon = {1, 2, 3};
    store.saveAsset(source, "links", filename, icon);
    String iconUrl = "/silverpeas/AuroraHomepageContent?kind=spaces&owner=WA1&widget=links"
        + "&action=asset&name=" + filename;
    var entries = List.of(
        new HomepageContentStore.HomeShortcut("Formation", "/training", iconUrl, ""));
    store.saveShortcutsWidget(source, "links", "fr", "Démarches", layout,
        new HomepageContentStore.ShortcutsConfiguration(entries, true), "");

    var sourceCss = ".spaceHome { color: teal; }";
    var targetCss = ".spaceHome { color: purple; }";
    store.saveAppearance(source, sourceCss, store.readAppearance(source).revision());
    store.saveAppearance(target, targetCss, store.readAppearance(target).revision());
    store.saveContentWidth(source, "centered", "1600");
    store.saveContentWidth(target, "centered", "1400");
    store.savePageTemplate(source, "  RH  ");
    var template = new HomepageContentStore(root).pageTemplates().getFirst();
    assertEquals("RH", template.name());
    store.applyPageTemplate(target, template.id());
    assertEquals(store.readLayout(source).definition(), store.readLayout(target).definition());
    assertEquals(targetCss, store.readAppearance(target).css());
    assertEquals("centered", store.readContentWidth(target));
    assertEquals(1400, store.readContentMaxWidth(target));
    var other = new HomepagePage("spaces", "3");
    store.applyPageTemplate(other, template.id());
    assertEquals("", store.readAppearance(other).css());
    assertEquals("appearance", store.readContentWidth(other));
    assertEquals(1312, store.readContentMaxWidth(other));
    assertEquals("<p>Bienvenue</p>", store.read(target, "intro", "fr").html());
    assertEquals("<p>Welcome</p>", store.read(target, "intro", "en").html());
    var shortcuts = store.readWidget(target, "links", "fr").shortcutsConfiguration();
    assertTrue(shortcuts.tiles());
    assertEquals(iconUrl.replace("owner=WA1", "owner=WA2"), shortcuts.entries().getFirst().iconUrl());
    org.junit.jupiter.api.Assertions.assertArrayEquals(icon, store.readAsset(target, "links", filename));
    assertThrows(ConcurrentModificationException.class, () -> store.applyPageTemplate(target, template.id()));

    var intro = store.read(target, "intro", "fr");
    store.saveConfigured(target, "intro", "fr", intro.title(), "<p>Autre espace</p>",
        intro.revision(), intro.layout());
    assertThrows(ConcurrentModificationException.class,
        () -> store.applyPageTemplate(target, template.id(), "stale"));
    assertEquals("<p>Autre espace</p>", store.read(target, "intro", "fr").html());
    store.saveAsset(target, "intro", "10000000-0000-0000-0000-000000000001.png", new byte[]{1});
    store.applyPageTemplate(target, template.id(), store.layoutRevision(target));
    org.junit.jupiter.api.Assertions.assertArrayEquals(icon, store.readAsset(target, "links", filename));
    assertEquals("<p>Bienvenue</p>", store.read(target, "intro", "fr").html());
    assertEquals("<p>Welcome</p>", store.read(target, "intro", "en").html());
    assertEquals(targetCss, store.readAppearance(target).css());
    assertEquals(1400, store.readContentMaxWidth(target));
    assertThrows(java.nio.file.NoSuchFileException.class,
        () -> store.readAsset(target, "intro", "10000000-0000-0000-0000-000000000001.png"));
    intro = store.read(target, "intro", "fr");
    store.saveConfigured(target, "intro", "fr", intro.title(), "<p>Autre espace</p>",
        intro.revision(), intro.layout());
    store.deletePageTemplate(template.id());
    assertTrue(store.pageTemplates().isEmpty());
    assertEquals("<p>Autre espace</p>", store.read(target, "intro", "fr").html());
    assertEquals("<p>Bienvenue</p>", store.read(source, "intro", "fr").html());
  }

  @Test
  void preservesShortcutDescriptionsWhenChangingPresentation() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    var layout = new HomepageContentStore.Layout("main", 0, true);
    var entries = List.of(new HomepageContentStore.HomeShortcut(
        "Formation", "/training", "/training.jpg", "_blank", "Catalogue des formations"));
    String revision = "";
    for (String presentation : List.of("cards", "buttons", "icons", "links", "launcher", "banners")) {
      var configuration = new HomepageContentStore.ShortcutsConfiguration(
          entries, presentation, List.of("12"));
      store.saveShortcutsWidget(page, "links", "fr", "Raccourcis", layout, configuration, revision);
      var saved = new HomepageContentStore(root).readWidget(page, "links", "fr");
      assertEquals(configuration, saved.shortcutsConfiguration());
      revision = saved.content().revision();
    }
  }

  @Test
  void savesShortcutTilesPerWidgetAndDefaultsExistingWidgetsToLinks() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    Files.createDirectories(root.resolve("spaces"));
    Files.writeString(root.resolve("spaces/WA12.properties"), "widget.links.type=shortcuts");

    var original = store.readWidget(page, "links", "fr");
    assertFalse(original.shortcutsConfiguration().tiles());
    var entries = List.of(new HomepageContentStore.HomeShortcut("Formation", "/training", "", ""));
    var layout = new HomepageContentStore.Layout("main", 0, true);
    store.saveShortcutsWidget(page, "links", "fr", "Raccourcis", layout,
        new HomepageContentStore.ShortcutsConfiguration(entries, true), original.content().revision());

    var saved = new HomepageContentStore(root).readWidget(page, "links", "fr");
    assertTrue(saved.shortcutsConfiguration().tiles());
    assertEquals(entries, saved.shortcutsConfiguration().entries());

    store.saveShortcutsWidget(page, "links", "fr", "Raccourcis", layout,
        new HomepageContentStore.ShortcutsConfiguration(entries, false), saved.content().revision());
    assertFalse(store.readWidget(page, "links", "fr").shortcutsConfiguration().tiles());
  }

  @Test
  void filtersShortcutWidgetsByAnySelectedGroup() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    var layout = new HomepageContentStore.Layout("main", 0, true);
    var entries = List.of(new HomepageContentStore.HomeShortcut("Formation", "/training", "", ""));
    store.saveShortcutsWidget(page, "links", "fr", "Raccourcis", layout,
        new HomepageContentStore.ShortcutsConfiguration(entries), "");
    var original = store.readWidget(page, "links", "fr");
    store.saveShortcutsWidget(page, "links", "fr", "Raccourcis", layout,
        new HomepageContentStore.ShortcutsConfiguration(entries, false, List.of("12", "34")),
        original.content().revision());

    var restricted = new HomepageContentStore(root).readWidget(page, "links", "fr");
    var widgets = List.of(original, restricted);
    assertEquals(List.of("12", "34"), restricted.visibilityGroups());
    assertNotEquals(original.content().revision(), restricted.content().revision());
    assertEquals(List.of(original), HomepageWidgets.visibleTo(widgets, null));
    var organization = org.mockito.Mockito.mock(
        org.silverpeas.core.admin.service.OrganizationController.class);
    try (var services = org.mockito.Mockito.mockStatic(
        org.silverpeas.core.admin.service.OrganizationController.class)) {
      services.when(org.silverpeas.core.admin.service.OrganizationController::get)
          .thenReturn(organization);
      org.mockito.Mockito.when(organization.getAllGroupIdsOfUser("member"))
          .thenReturn(new String[]{"34"});
      org.mockito.Mockito.when(organization.getAllGroupIdsOfUser("other"))
          .thenReturn(new String[]{"56"});
      assertEquals(widgets, HomepageWidgets.visibleTo(widgets, "member"));
      assertEquals(List.of(original), HomepageWidgets.visibleTo(widgets, "other"));
    }

    store.saveShortcutsWidget(page, "links", "fr", "Raccourcis", layout,
        new HomepageContentStore.ShortcutsConfiguration(entries), restricted.content().revision());
    assertTrue(store.readWidget(page, "links", "fr").visibilityGroups().isEmpty());
  }

  @Test
  void filtersIndividualShortcutGroupsAfterReload() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    var shared = new HomepageContentStore.HomeShortcut("Support", "/support", "", "");
    var restricted = new HomepageContentStore.HomeShortcut("RH", "/rh", "", "", "", List.of("12", "34"));
    store.saveShortcutsWidget(page, "links", "fr", "Services",
        new HomepageContentStore.Layout("main", 0, true),
        new HomepageContentStore.ShortcutsConfiguration(List.of(shared, restricted)), "");
    var widget = new HomepageContentStore(root).readWidget(page, "links", "fr");
    assertEquals(List.of(shared), HomepageWidgets.visibleTo(List.of(widget), null)
        .getFirst().shortcutsConfiguration().entries());
    assertEquals(List.of(shared, restricted), widget.visibleShortcuts(java.util.Set.of("34"))
        .shortcutsConfiguration().entries());
  }

  @Test
  void readsDefaultAndExplicitLayoutPerPage() throws Exception {
    var store = new HomepageContentStore(root);
    var space = new HomepagePage("spaces", "WA12");
    assertEquals(List.of(new HomepageLayout.Zone("main", 100)),
        store.readLayout(space).rows().getFirst().zones());

    Files.createDirectories(root.resolve("spaces"));
    var settings = root.resolve("spaces/WA12.properties");
    Files.writeString(settings, "layout.rows=banner:100;content:70,sidebar:30");
    var rows = store.readLayout(space).rows();
    assertEquals(List.of(new HomepageLayout.Zone("banner", 100)), rows.getFirst().zones());
    assertEquals(List.of(new HomepageLayout.Zone("content", 70),
        new HomepageLayout.Zone("sidebar", 30)), rows.getLast().zones());
    assertEquals(HomepageLayout.DEFAULT, store.readLayout(new HomepagePage("spaces", "WA13")));

    Files.writeString(settings, "layout.rows=content:100;content:100");
    assertThrows(IllegalArgumentException.class, () -> store.readLayout(space));
    Files.writeString(settings, "layout.rows=content:70,sidebar:20");
    assertThrows(IllegalArgumentException.class, () -> store.readLayout(space));
  }

  @Test
  void appliesAndReducesLayoutsWithoutLosingContentsOrderOrVisibility() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA12");
    var initialRevision = store.layoutRevision(page);
    store.applyLayout(page, HomepageLayout.Preset.EQUAL, null, null, initialRevision);
    store.saveConfigured(page, "first", "fr", "Premier", "Bonjour", "",
        new HomepageContentStore.Layout("main", 1, true));
    store.saveConfigured(page, "second", "fr", "Deuxième", "Salut", "",
        new HomepageContentStore.Layout("right", 2, false));
    assertThrows(ConcurrentModificationException.class,
        () -> store.applyLayout(page, HomepageLayout.Preset.SINGLE, null, null, initialRevision));
    store.applyLayout(page, HomepageLayout.Preset.BANNER_TWO, null, null,
        store.layoutRevision(page));
    assertThrows(IllegalArgumentException.class,
        () -> store.applyLayout(page, null, "second", "missing", store.layoutRevision(page)));
    store.applyLayout(page, null, "second", "banner", store.layoutRevision(page));
    assertEquals("banner", store.read(page, "second", "fr").layout().zone());
    store.applyLayout(page, HomepageLayout.Preset.SINGLE, null, null, store.layoutRevision(page));

    var reopened = new HomepageContentStore(root);
    assertEquals(HomepageLayout.DEFAULT, reopened.readLayout(page));
    var widgets = reopened.widgets(page, "fr");
    assertEquals(List.of("first", "second"), widgets.stream().map(w -> w.getId()).toList());
    assertTrue(widgets.stream().allMatch(w -> "main".equals(w.getZone())));
    assertEquals("Salut", widgets.getLast().getHtml());
    assertFalse(widgets.getLast().isEnabled());
  }

  @Test
  void deletionIsPersistentIsolatedAndRejectsStaleEditors() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "waves");
    store.save(page, "welcome", "fr", "Bienvenue", "Bonjour", "");
    var revision = store.read(page, "welcome", "fr").revision();
    assertThrows(ConcurrentModificationException.class,
        () -> store.deleteWidget(page, "welcome", "fr", ""));
    assertTrue(store.deletedWidgets(page).isEmpty());
    store.deleteWidget(page, "welcome", "fr", revision);
    assertTrue(new HomepageContentStore(root).deletedWidgets(page).contains("welcome"));
    assertTrue(store.deletedWidgets(new HomepagePage("skins", "Aurora")).isEmpty());
    assertThrows(ConcurrentModificationException.class,
        () -> store.save(page, "welcome", "fr", "Replaced", "Other", revision));
    assertEquals("Bonjour", store.read(page, "welcome", "fr").html());
    store.deleteWidget(page, "weather-legacy", "fr", "");
    assertTrue(store.deletedWidgets(page).contains("weather-legacy"));
  }

  @Test
  void newsConfigurationIsPersistentAndIsolatedByOwnerAndWidget() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "waves");
    var layout = new HomepageContentStore.Layout("main", 1, true);
    var configuration = new HomepageContentStore.NewsConfiguration("quickinfo12 quickinfo34",
        5, true, "CARDS", true, "");
    store.saveNewsWidget(page, "news", "fr", "Actualités", layout, configuration, 0);
    var reopened = new HomepageContentStore(root);
    var saved = reopened.readWidget(page, "news", "fr");
    assertEquals("quickinfo12 quickinfo34", saved.newsConfiguration().source());
    assertEquals(5, saved.newsConfiguration().size());
    assertTrue(saved.newsConfiguration().importantOnly());
    assertEquals("CARDS", saved.newsConfiguration().rendering());
    assertFalse(saved.content().revision().isBlank());
    assertTrue(reopened.widgets(new HomepagePage("skins", "Aurora"), "fr").isEmpty());
    assertEquals(1, reopened.widgets(page, "fr").size());
    assertThrows(ConcurrentModificationException.class, () ->
        store.saveNewsWidget(page, "news", "fr", "Actualités", layout, configuration, 0));
  }

  @Test
  void invalidNewsConfigurationIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> new HomepageContentStore.NewsConfiguration(
        "../quickinfo", 10, false, "LIST", true, ""));
    for (int size : new int[]{-2, 0, 101}) {
      assertThrows(IllegalArgumentException.class, () -> new HomepageContentStore.NewsConfiguration(
          "*", size, false, "LIST", true, ""));
    }
    assertThrows(IllegalArgumentException.class, () -> new HomepageContentStore.NewsConfiguration(
        "*", 10, false, "invalid", true, ""));
  }

  @Test
  void contentSurvivesReopeningAndIsIsolatedByOwnerWidgetAndLanguage() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "waves");
    store.save(page, "welcome", "fr", "Bienvenue", "<p>Bonjour</p>", "");
    var reopened = new HomepageContentStore(root);
    assertEquals("<p>Bonjour</p>", reopened.read(page, "welcome", "fr").html());
    assertEquals("Bienvenue", reopened.read(page, "welcome", "fr").title());
    assertEquals("", reopened.read(page, "welcome", "en").html());
    assertEquals("", reopened.read(page, "other", "fr").html());
    assertEquals("", reopened.read(new HomepagePage("spaces", "WA123"), "welcome", "fr").html());
    assertTrue(Files.exists(root.resolve("skins/waves/page.properties")));
  }

  @Test
  void savingAnotherWidgetPreservesExistingPageProperties() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("spaces", "WA123");
    store.save(page, "first", "fr", "Premier", "un", "");
    store.save(page, "second", "fr", "Second", "deux", "");
    assertEquals("Premier", store.read(page, "first", "fr").title());
    assertEquals("Second", store.read(page, "second", "fr").title());
  }

  @Test
  void staleEditorCannotOverwriteAnotherSave() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "waves");
    store.save(page, "welcome", "fr", "Titre", "initial", "");
    var old = store.read(page, "welcome", "fr");
    store.save(page, "welcome", "fr", "Titre", "new", old.revision());
    assertThrows(ConcurrentModificationException.class,
        () -> store.save(page, "welcome", "fr", "Titre", "stale", old.revision()));
    assertEquals("new", store.read(page, "welcome", "fr").html());
  }

  @Test
  void rejectsTraversalAndSymbolicLinks() throws Exception {
    var store = new HomepageContentStore(root);
    assertThrows(IllegalArgumentException.class, () -> new HomepagePage("skins", "../private"));
    assertThrows(IllegalArgumentException.class, () -> new HomepagePage("other", "waves"));
    var page = new HomepagePage("skins", "waves");
    assertThrows(IllegalArgumentException.class, () -> store.read(page, "../escape", "fr"));
    Files.createDirectories(root.resolve("skins"));
    Path outside = Files.createTempDirectory(root, "outside");
    Files.createSymbolicLink(root.resolve("skins/waves"), outside);
    assertThrows(java.io.IOException.class, () -> store.read(page, "welcome", "fr"));
  }
  @Test
  void placementSortingAndConflictsSurviveReopening() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "Aurora");
    store.saveConfigured(page, "last", "fr", "Dernier", "trois", "",
        new HomepageContentStore.Layout("right", 30, false));
    store.saveConfigured(page, "second", "fr", "Second", "deux", "",
        new HomepageContentStore.Layout("main", 10, true));
    store.saveConfigured(page, "first", "fr", "Premier", "un", "",
        new HomepageContentStore.Layout("right", 10, true));
    var widgets = new HomepageContentStore(root).widgets(page, "fr");
    assertEquals(java.util.List.of("first", "second", "last"),
        widgets.stream().map(HomepageContentStore.Widget::getId).toList());
    assertFalse(widgets.get(2).isEnabled());
    assertEquals("right", widgets.get(0).getZone());
    assertEquals("un", widgets.get(0).getHtml());
    var old = store.read(page, "first", "fr");
    var layout = new HomepageContentStore.Layout("main", 42, false);
    store.saveConfigured(page, "first", "fr", old.title(), old.html(), old.revision(), layout);
    assertThrows(ConcurrentModificationException.class,
        () -> store.save(page, "first", "fr", "ancien", "ancien", old.revision()));
    var current = store.read(page, "first", "fr");
    store.save(page, "first", "fr", "nouveau", "nouveau", current.revision());
    assertEquals(layout, store.read(page, "first", "fr").layout());
    assertEquals("deux", store.read(page, "second", "fr").html());
  }

  @Test
  void emptyWidgetsAlsoHaveARevisionAndCannotBeCreatedTwice() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "Aurora");
    store.save(page, "empty", "fr", "", "", "");
    assertFalse(store.read(page, "empty", "fr").revision().isEmpty());
    assertThrows(ConcurrentModificationException.class,
        () -> store.save(page, "empty", "fr", "", "", ""));
  }

  @Test
  void rejectsInvalidPlacement() {
    assertThrows(IllegalArgumentException.class,
        () -> new HomepageContentStore.Layout("../third", 10, true));
    assertThrows(IllegalArgumentException.class,
        () -> new HomepageContentStore.Layout("main", -1, true));
    assertThrows(IllegalArgumentException.class,
        () -> new HomepageContentStore.Layout("main", 10001, true));
  }


  @Test
  void propagatesLayoutToLinkedHomepagesIncludingOlderCopiesAndGroupVariants() throws Exception {
    var store = new HomepageContentStore(root);
    var skin = new HomepagePage("skins", "waves");
    var space = new HomepagePage("spaces", "WA12");
    var variant = new HomepagePage("spaces", "WA12~42");
    var unrelated = new HomepagePage("skins", "daylight");
    String original = "main:55,extra:45";
    store.saveLayoutChoice("", "Partagée", "", original, "");
    store.saveLayoutChoice("", "Indépendante", "", original, "");
    var choice = store.layoutChoices().stream()
        .filter(item -> item.label().equals("Partagée")).findFirst().orElseThrow();
    var other = store.layoutChoices().stream()
        .filter(item -> item.label().equals("Indépendante")).findFirst().orElseThrow();
    for (var page : java.util.List.of(skin, space, variant, unrelated)) {
      store.saveConfigured(page, "first", "fr", "Premier", "Bonjour", "",
          new HomepageContentStore.Layout("main", 3, true));
      var widget = store.read(page, "first", "fr");
      var updates = java.util.List.of(new HomepageContentStore.LayoutUpdate(
          "first", widget.revision(), 3, false, "extra"));
      store.updateLayoutChoice(page, "fr", updates, page.equals(unrelated) ? other : choice,
          store.layoutRevision(page));
    }

    var revision = store.layoutChoiceRevision(choice);
    store.saveLayoutChoice(choice.id(), choice.label(), "", "main:60,extra:40", revision);
    var stalePageRevision = store.layoutRevision(skin);
    assertThrows(java.util.ConcurrentModificationException.class, () ->
        store.saveLayoutChoice(choice.id(), choice.label(), "", "main:100", revision, true));
    assertEquals(original, store.readLayout(skin).definition());

    store.saveLayoutChoice(choice.id(), choice.label(), "", "main:100",
        store.layoutChoiceRevision(store.layoutChoice(choice.id())), true);
    for (var page : java.util.List.of(skin, space, variant)) {
      assertEquals("main:100", store.readLayout(page).definition());
      var widget = store.read(page, "first", "fr");
      assertEquals("Bonjour", widget.html());
      assertEquals(new HomepageContentStore.Layout("extra", 3, false), widget.layout());
      assertEquals("main", store.displayedZone(page, widget.layout().zone()));
    }
    assertNotEquals(stalePageRevision, store.layoutRevision(skin));
    assertEquals(original, store.readLayout(unrelated).definition());
  }

  @Test
  void keepsAppliedCustomLayoutAndWidgetPlacementsAfterLibraryChanges() throws Exception {
    var store = new HomepageContentStore(root);
    var page = new HomepagePage("skins", "waves");
    store.saveConfigured(page, "first", "fr", "Premier", "Bonjour", "",
        new HomepageContentStore.Layout("main", 1, true));
    assertEquals("main:100", HomepageLayout.Preset.SINGLE.getLayout().definition());
    assertEquals("DEFAULT", HomepageLayout.Preset.SINGLE.getLayout().getRowGap());
    var definition = "main:55,extra:45|WIDE|TIGHT";
    store.saveLayoutChoice("", "Dispositif", "Description", definition, "");
    var choice = new HomepageContentStore(root).layoutChoices().stream()
        .filter(HomepageContentStore.LayoutChoice::isCustom).findFirst().orElseThrow();
    assertEquals(definition, choice.getDefinition());
    assertEquals("WIDE", choice.layout().getRowGap());
    assertEquals("TIGHT", choice.layout().getColumnGap());
    var widget = store.read(page, "first", "fr");
    var updates = java.util.List.of(new HomepageContentStore.LayoutUpdate(
        "first", widget.revision(), 1, true, "extra"));
    var pageRevision = store.layoutRevision(page);
    assertThrows(java.util.ConcurrentModificationException.class, () ->
        store.applyLayoutChoice(page, "fr", updates, choice.id(), "main:100", pageRevision));
    store.applyLayoutChoice(page, "fr", updates, choice.id(), choice.getDefinition(), pageRevision);
    assertEquals(choice, store.activeLayoutChoice(page, store.readLayout(page), store.layoutChoices()));
    assertEquals("extra", store.read(page, "first", "fr").layout().zone());

    var revision = store.layoutChoiceRevision(choice);
    store.saveLayoutChoice(choice.id(), "Modifiée", "", "main:100", revision);
    assertThrows(java.util.ConcurrentModificationException.class,
        () -> store.deleteLayoutChoice(choice.id(), revision));
    assertNull(store.activeLayoutChoice(page, store.readLayout(page), store.layoutChoices()));
    store.deleteLayoutChoice(choice.id(), store.layoutChoiceRevision(store.layoutChoice(choice.id())));
    assertEquals(choice.layout(), store.readLayout(page));
    assertEquals("extra", store.read(page, "first", "fr").layout().zone());
    var currentWidget = store.read(page, "first", "fr");
    var currentUpdates = java.util.List.of(new HomepageContentStore.LayoutUpdate(
        "first", currentWidget.revision(), 1, false, "extra"));
    store.applyLayoutChoice(page, "fr", currentUpdates, "CURRENT", choice.getDefinition(),
        store.layoutRevision(page));
    assertFalse(store.read(page, "first", "fr").layout().enabled());
    assertThrows(IllegalArgumentException.class,
        () -> store.saveLayoutChoice("", "Invalide", "", "main:45,extra:45", ""));
    assertThrows(IllegalArgumentException.class,
        () -> store.saveLayoutChoice("", "Invalide", "", "main:100|unknown|TIGHT", ""));
    assertThrows(IllegalArgumentException.class,
        () -> store.deleteLayoutChoice("SINGLE", ""));
  }
}
