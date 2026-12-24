package org.silverpeas.looks.aurora.homepage;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PersonalWidgetLayoutTest {
  @TempDir Path root;
  final List<String> catalog = List.of("news", "weather", "bookmarks");

  @Test void savesOrderAndColumnForOneUserOnly() throws Exception {
    var initial = new PersonalWidgetLayout(List.of("news", "bookmarks"), List.of("weather"));
    assertEquals(initial, PersonalWidgetLayout.load(root, "WA42", "17", "waves", catalog));
    var chosen = new PersonalWidgetLayout(List.of(), List.of("bookmarks", "news"));
    chosen.save(root, "WA42", "17", catalog);
    assertEquals(chosen, PersonalWidgetLayout.load(root, "WA42", "17", "waves", catalog));
    assertEquals(initial, PersonalWidgetLayout.load(root, "WA42", "23", "waves", catalog));
    assertEquals(new PersonalWidgetLayout(List.of(), List.of("news")),
        PersonalWidgetLayout.load(root, "WA42", "17", "waves", List.of("news")));
    assertThrows(IllegalArgumentException.class,
        () -> new PersonalWidgetLayout(List.of("news"), List.of("news")).save(root, "WA42", "17", catalog));
    assertThrows(IllegalArgumentException.class,
        () -> new PersonalWidgetLayout(List.of("unknown"), List.of()).save(root, "WA42", "17", catalog));
    assertEquals(chosen, PersonalWidgetLayout.load(root, "WA42", "17", "waves", catalog));
  }

  @Test void migratesExistingLayoutAndSharesItAcrossSkins() throws Exception {
    Path legacy = root.resolve("personal-widget-layouts/waves/17.txt");
    java.nio.file.Files.createDirectories(legacy.getParent());
    java.nio.file.Files.write(legacy, List.of("bookmarks", "", "weather", ""));
    var expected = new PersonalWidgetLayout(List.of("bookmarks"), List.of("weather"));
    assertEquals(expected, PersonalWidgetLayout.load(root, "WA42", "17", "waves", catalog));
    assertTrue(java.nio.file.Files.exists(root.resolve("homepages/personalspaces/WA42-17.properties")));
    assertEquals(expected, PersonalWidgetLayout.load(root, "WA42", "17", "other", catalog));
    assertNotEquals(expected, PersonalWidgetLayout.load(root, "WA23", "17", "other", catalog));
  }

  @Test void profileFormSelectsTheSavedHomepage() {
    assertTrue(ProfileStartPageFilter.renderRow(true, "Accueil", "Général", "Perso")
        .contains("value=\"personal\" selected"));
    assertTrue(ProfileStartPageFilter.renderRow(false, "Accueil", "Général", "Perso")
        .contains("value=\"general\" selected"));
  }

  @Test void startPageChoiceIsPersistentAndSpecificToOneUser() throws Exception {
    assertFalse(PersonalDashboard.startsOnPersonalPage(root, "17"));
    PersonalDashboard.saveStartPage(root, "17", "personal");
    PersonalDashboard.saveStartPage(root, "17", "personal");
    assertTrue(PersonalDashboard.startsOnPersonalPage(root, "17"));
    assertFalse(PersonalDashboard.startsOnPersonalPage(root, "23"));
    PersonalDashboard.saveStartPage(root, "17", "general");
    assertFalse(PersonalDashboard.startsOnPersonalPage(root, "17"));
  }

  @Test void intentionallyEmptyPageRemainsEmpty() throws Exception {
    var empty = new PersonalWidgetLayout(List.of(), List.of());
    empty.save(root, "WA42", "17", catalog);
    assertEquals(empty, PersonalWidgetLayout.load(root, "WA42", "17", "waves", catalog));
  }
}
