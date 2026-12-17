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

import org.silverpeas.kernel.bundle.ResourceLocator;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.ConcurrentModificationException;
import java.util.HexFormat;
import java.util.Properties;
import java.util.stream.Collectors;

/** File storage outside the deployed application. One instance serializes writes in one JVM. */
public class HomepageContentStore {
  private static final String SETTINGS = "org.silverpeas.looks.aurora.settings.homepage";
  private static final int DEFAULT_CSS_LIMIT = 24_000;
  private static final int DEFAULT_TEMPLATE_NAME_LIMIT = 100;
  private static final int DEFAULT_CONTENT_MAX_WIDTH = 1312;
  private static final String APPEARANCES = "appearances";
  private static final String APPEARANCE_CSS = "appearance.css";
  private static final String APPEARANCE_SOURCE = "/* aurora-library:";
  private static final java.util.regex.Pattern APPEARANCE_SOURCE_HEADER =
      java.util.regex.Pattern.compile("^/\\* aurora-library:([0-9a-f-]{36}|local) \\*/\\n");
  private static HomepageContentStore installationStore;
  private final Path root;
  private final java.util.Map<Path, byte[]> previewFiles;
  private final int contentMaxWidth;
  private final int cssLimit;
  private final int templateNameLimit;

  public static synchronized HomepageContentStore forInstallation() {
    if (installationStore == null) {
      String dataHome = System.getProperty("SILVERPEAS_DATA_HOME");
      if (dataHome == null || dataHome.isBlank()) {
        throw new IllegalStateException("SILVERPEAS_DATA_HOME must be configured");
      }
      var settings = ResourceLocator.getSettingBundle(SETTINGS);
      installationStore = new HomepageContentStore(Path.of(dataHome, "homepages"),
          settings.getInteger("content.maxWidth.default", DEFAULT_CONTENT_MAX_WIDTH),
          settings.getInteger("appearance.css.maxLength", DEFAULT_CSS_LIMIT),
          settings.getInteger("template.name.maxLength", DEFAULT_TEMPLATE_NAME_LIMIT));
    }
    return installationStore;
  }

  public HomepageContentStore(Path root) {
    this(root, DEFAULT_CONTENT_MAX_WIDTH, DEFAULT_CSS_LIMIT, DEFAULT_TEMPLATE_NAME_LIMIT);
  }

  HomepageContentStore(Path root, int contentMaxWidth, int cssLimit, int templateNameLimit) {
    this(root, contentMaxWidth, cssLimit, templateNameLimit, null);
  }

  private HomepageContentStore(Path root, int contentMaxWidth, int cssLimit, int templateNameLimit,
      java.util.Map<Path, byte[]> previewFiles) {
    this.root = root.toAbsolutePath().normalize();
    this.previewFiles = previewFiles;
    this.contentMaxWidth = positiveOrDefault(contentMaxWidth, DEFAULT_CONTENT_MAX_WIDTH);
    this.cssLimit = positiveOrDefault(cssLimit, DEFAULT_CSS_LIMIT);
    this.templateNameLimit = positiveOrDefault(templateNameLimit, DEFAULT_TEMPLATE_NAME_LIMIT);
  }

  HomepageContentStore forWidgetPreview() {
    return new HomepageContentStore(root, contentMaxWidth, cssLimit, templateNameLimit,
        new java.util.HashMap<>());
  }

  private static int positiveOrDefault(int value, int fallback) {
    return value > 0 ? value : fallback;
  }

  int cssLimit() {
    return cssLimit;
  }

  int templateNameLimit() {
    return templateNameLimit;
  }

  public record Layout(String zone, int order, boolean enabled, Boolean showTitle) {
    public Layout(String zone, int order, boolean enabled) {
      this(zone, order, enabled, null);
    }

    public boolean isTitleVisible() {
      return !Boolean.FALSE.equals(showTitle);
    }

    public Layout {
      HomepagePage.validateIdentifier(zone);
      if (order < 0 || order > 10000) {
        throw new IllegalArgumentException("Invalid widget placement");
      }
    }
  }

  record Appearance(String css, String revision) { }

  synchronized Appearance readAppearance(HomepagePage page) throws IOException {
    Path file = pageAppearancePath(page);
    var settings = properties(page);
    var legacyCss = settings.getProperty(APPEARANCE_CSS);
    if (legacyCss != null) {
      if (Files.notExists(file) && !legacyCss.isBlank()) {
        writeCss(file, legacyCss);
      }
      settings.remove(APPEARANCE_CSS);
      saveProperties(page, settings);
    }
    return appearance(Files.notExists(file) ? "" : appearanceCss(Files.readString(file)));
  }

  private Path pageAppearancePath(HomepagePage page) throws IOException {
    return path(APPEARANCES, page.kind(), page.reference() + ".css");
  }

  private Appearance appearance(String css) {
    return new Appearance(css, revision(APPEARANCE_CSS, css));
  }

  private String appearanceCss(String storedCss) {
    return APPEARANCE_SOURCE_HEADER.matcher(storedCss).replaceFirst("");
  }

  private String linkedAppearanceCss(String id, String css) {
    return APPEARANCE_SOURCE + id + " */\n" + css;
  }

  synchronized Appearance saveAppearance(HomepagePage page, String css, String expectedRevision)
      throws IOException {
    return saveAppearance(page, css, expectedRevision, null);
  }

  synchronized Appearance saveAppearance(HomepagePage page, String css, String expectedRevision,
      String sourceId) throws IOException {
    validateCss(css);
    if (!readAppearance(page).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Homepage appearance has changed");
    }
    Path file = pageAppearancePath(page);
    if (css.isBlank()) {
      Files.deleteIfExists(file);
      return appearance("");
    }
    if (sourceId != null) {
      var source = readAppearanceChoice(sourceId);
      if (!source.isBuiltIn() && source.css().equals(css)) {
        writeCss(file, linkedAppearanceCss(sourceId, css));
        return appearance(css);
      }
    }
    writeCss(file, linkedAppearanceCss("local", css));
    return appearance(css);
  }

  private void writeCss(Path file, String css) throws IOException {
    atomicWrite(file, css.getBytes(StandardCharsets.UTF_8));
  }

  private void validateCss(String css) {
    if (css == null || css.length() > cssLimit || css.indexOf(0) >= 0) {
      throw new IllegalArgumentException("Invalid homepage CSS");
    }
  }

  public record AppearanceChoice(String id, String name, String css, String revision) {
    public boolean isBuiltIn() { return revision.isEmpty(); }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getCss() { return css; }
    public String getRevision() { return revision; }
  }

  private static final java.util.Map<String, String> BUILT_IN_APPEARANCES =
      java.util.Map.of("aurora-light", "Claire", "aurora-dark", "Sombre");

  private AppearanceChoice builtInAppearance(String id) throws IOException {
    Path file = libraryAppearancePath(id);
    if (Files.notExists(file)) {
      try (var css = HomepageContentStore.class.getResourceAsStream("appearances/" + id + ".css")) {
        if (css == null) {
          throw new IOException("Missing Aurora appearance: " + id);
        }
        atomicWrite(file, css.readAllBytes());
      }
    }
    return new AppearanceChoice(id, BUILT_IN_APPEARANCES.get(id), Files.readString(file), "");
  }

  synchronized java.util.List<AppearanceChoice> appearanceChoices() throws IOException {
    var entries = appearanceLibraryEntries();
    var choices = new java.util.ArrayList<AppearanceChoice>();
    for (String id : BUILT_IN_APPEARANCES.keySet()) {
      choices.add(builtInAppearance(id));
    }
    for (String key : entries.stringPropertyNames()) {
      if (key.endsWith(".name")) {
        choices.add(requireAppearanceChoice(entries, key.substring(0, key.length() - 5)));
      }
    }
    return choices.stream()
        .sorted(java.util.Comparator.comparing(AppearanceChoice::name, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(AppearanceChoice::id))
        .toList();
  }

  synchronized AppearanceChoice readAppearanceChoice(String id) throws IOException {
    if (id != null && BUILT_IN_APPEARANCES.containsKey(id)) {
      return builtInAppearance(id);
    }
    return requireAppearanceChoice(appearanceLibraryEntries(), id);
  }

  synchronized AppearanceChoice saveAppearanceChoice(String id, String name, String css,
      String expectedRevision) throws IOException {
    return saveAppearanceChoice(id, name, css, expectedRevision, false);
  }

  synchronized AppearanceChoice saveAppearanceChoice(String id, String name, String css,
      String expectedRevision, boolean propagate) throws IOException {
    validateCss(css);
    if (name == null || name.isBlank() || name.strip().length() > 100 || css.isBlank()) {
      throw new IllegalArgumentException("An appearance requires a name and CSS");
    }
    var entries = appearanceLibraryEntries();
    AppearanceChoice previous = null;
    if (id == null || id.isEmpty()) {
      id = java.util.UUID.randomUUID().toString();
    } else {
      previous = requireAppearanceChoice(entries, id);
      checkAppearanceRevision(previous, expectedRevision);
    }
    String normalizedName = name.strip();
    if (previous == null || !previous.name().equalsIgnoreCase(normalizedName)) {
      for (String key : entries.stringPropertyNames()) {
        if (key.endsWith(".name") && !key.equals(id + ".name") &&
            entries.getProperty(key).equalsIgnoreCase(normalizedName)) {
          throw new DuplicateAppearanceNameException();
        }
      }
      if (BUILT_IN_APPEARANCES.values().stream().anyMatch(normalizedName::equalsIgnoreCase)) {
        throw new DuplicateAppearanceNameException();
      }
    }
    Path file = libraryAppearancePath(id);
    var copies = previous != null && (propagate || !previous.css().equals(css))
        ? appearanceCopies(previous, propagate) : java.util.Map.<Path, String>of();
    var updated = new java.util.ArrayList<Path>();
    try {
      for (var copy : copies.entrySet()) {
        writeCss(copy.getKey(), linkedAppearanceCss(id, propagate ? css : previous.css()));
        updated.add(copy.getKey());
      }
      writeCss(file, css);
      if (!normalizedName.equals(entries.setProperty(id + ".name", normalizedName))) {
        saveAppearanceName(entries, file, previous);
      }
    } catch (IOException failure) {
      for (var copy : updated) {
        try {
          writeCss(copy, copies.get(copy));
        } catch (IOException rollbackFailure) {
          failure.addSuppressed(rollbackFailure);
        }
      }
      throw failure;
    }
    return new AppearanceChoice(id, normalizedName, css, revision(normalizedName, css));
  }

  private java.util.Map<Path, String> appearanceCopies(AppearanceChoice source, boolean propagate)
      throws IOException {
    // Older pages have no library identifier. Only infer it when the old CSS is unambiguous.
    boolean matchUnlinked = appearanceChoices().stream()
        .noneMatch(choice -> !choice.id().equals(source.id()) && choice.css().equals(source.css()));
    var copies = new java.util.LinkedHashMap<Path, String>();
    for (String folder : java.util.List.of("spaces", "skins")) {
      Path directory = path(APPEARANCES, folder);
      if (Files.notExists(directory)) {
        continue;
      }
      try (var files = Files.newDirectoryStream(directory, "*.css")) {
        for (Path file : files) {
          if (!Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            continue;
          }
          String storedCss = Files.readString(file);
          var header = APPEARANCE_SOURCE_HEADER.matcher(storedCss);
          if (header.find() ? propagate && source.id().equals(header.group(1))
              : matchUnlinked && source.css().equals(storedCss)) {
            copies.put(file, storedCss);
          }
        }
      }
    }
    return copies;
  }

  static final class DuplicateAppearanceNameException extends IllegalArgumentException {
    DuplicateAppearanceNameException() {
      super("Une apparence porte déjà ce nom.");
    }
  }

  private void saveAppearanceName(Properties entries, Path file, AppearanceChoice previous)
      throws IOException {
    try {
      saveProperties(appearanceLibraryPath(), entries);
    } catch (IOException failure) {
      try {
        if (previous == null) {
          Files.deleteIfExists(file);
        } else {
          writeCss(file, previous.css());
        }
      } catch (IOException rollbackFailure) {
        failure.addSuppressed(rollbackFailure);
      }
      throw failure;
    }
  }

  synchronized void deleteAppearanceChoice(String id, String expectedRevision) throws IOException {
    var entries = appearanceLibraryEntries();
    checkAppearanceRevision(requireAppearanceChoice(entries, id), expectedRevision);
    entries.remove(id + ".name");
    saveProperties(appearanceLibraryPath(), entries);
    Files.deleteIfExists(libraryAppearancePath(id));
  }

  private Path appearanceLibraryPath() throws IOException {
    return path("appearance-library.properties");
  }

  private Path libraryAppearancePath(String id) throws IOException {
    if (!BUILT_IN_APPEARANCES.containsKey(id) &&
        !id.matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}")) {
      throw new IllegalArgumentException("Invalid appearance identifier");
    }
    return path(APPEARANCES, "library", id + ".css");
  }

  private Properties appearanceLibraryEntries() throws IOException {
    Path index = appearanceLibraryPath();
    var entries = readProperties(index);
    boolean migrated = false;
    for (String key : entries.stringPropertyNames()) {
      if (key.endsWith(".name")) {
        String id = key.substring(0, key.length() - 5);
        String legacyCss = entries.getProperty(id + ".css");
        if (legacyCss != null) {
          Path file = libraryAppearancePath(id);
          if (Files.notExists(file)) {
            writeCss(file, legacyCss);
          }
          entries.remove(id + ".css");
          migrated = true;
        }
      }
    }
    if (migrated) {
      saveProperties(index, entries);
    }
    return entries;
  }

  private AppearanceChoice requireAppearanceChoice(Properties entries, String id)
      throws IOException {
    if (id == null || BUILT_IN_APPEARANCES.containsKey(id) || !entries.containsKey(id + ".name")) {
      throw new NoSuchFileException("Apparence introuvable");
    }
    String name = entries.getProperty(id + ".name");
    String css = Files.readString(libraryAppearancePath(id));
    return new AppearanceChoice(id, name, css, revision(name, css));
  }

  private void checkAppearanceRevision(AppearanceChoice choice, String expectedRevision) {
    if (!choice.revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Library appearance has changed");
    }
  }

  public synchronized HomepageLayout readLayout(HomepagePage page) throws IOException {
    String definition = properties(page).getProperty("layout.rows");
    if (definition == null) {
      return HomepageLayout.DEFAULT;
    }
    return HomepageLayout.parse(definition);
  }

  public record PageTemplate(String id, String name, String kind) {
    public String getKind() { return kind; }
    public String getId() { return id; }
    public String getName() { return name; }
  }

  public synchronized java.util.List<PageTemplate> pageTemplates() throws IOException {
    Path directory = path("templates");
    if (Files.notExists(directory)) {
      return java.util.List.of();
    }
    try (var files = Files.list(directory)) {
      var templates = new java.util.ArrayList<PageTemplate>();
      for (String file : files.map(entry -> entry.getFileName().toString())
          .filter(name -> name.matches("[a-f0-9-]{36}\\.properties")).toList()) {
        String id = file.substring(0, 36);
        var snapshot = readProperties(templatePath(id));
        templates.add(new PageTemplate(id, snapshot.getProperty("name"),
            snapshot.getProperty("page.kind", "spaces")));
      }
      templates.sort(java.util.Comparator.comparing(PageTemplate::name, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(PageTemplate::id));
      return java.util.List.copyOf(templates);
    }
  }

  public record TemplateWidget(String id, String title, String type, Layout placement) {
    public String getTitle() { return title.isBlank() ? id : title; }
    public String getType() { return type; }
    public boolean isEnabled() { return placement.enabled(); }
  }

  public record TemplatePreview(String name, HomepageLayout layout,
                                java.util.Map<String, java.util.List<TemplateWidget>> zones) {
    public String getName() { return name; }
    public HomepageLayout getLayout() { return layout; }
    public java.util.Map<String, java.util.List<TemplateWidget>> getZones() { return zones; }
  }

  public synchronized TemplatePreview pageTemplatePreview(String id) throws IOException {
    Path file = templatePath(id);
    if (!Files.isRegularFile(file)) {
      throw new NoSuchFileException("Gabarit introuvable");
    }
    var snapshot = readProperties(file);
    String definition = snapshot.getProperty("layout.rows");
    var layout = definition == null ? HomepageLayout.DEFAULT : HomepageLayout.parse(definition);
    var zoneIds = layout.getOrderedZoneIds();
    var widgets = Arrays.stream(snapshot.getProperty("widgets", "").split(","))
        .filter(widget -> !widget.isBlank()).distinct()
        .filter(widget -> !Boolean.parseBoolean(snapshot.getProperty("widget." + widget + ".deleted")))
        .map(widget -> {
          String prefix = "widget." + widget;
          return new TemplateWidget(widget, snapshot.getProperty(prefix + ".title", ""),
              snapshot.getProperty(prefix + ".type", "html"), widgetLayout(snapshot, prefix));
        })
        .sorted(java.util.Comparator.comparingInt((TemplateWidget widget) -> widget.placement().order())
            .thenComparing(TemplateWidget::id))
        .collect(Collectors.groupingBy(widget -> zoneIds.contains(widget.placement().zone())
            ? widget.placement().zone() : zoneIds.getFirst(), Collectors.toUnmodifiableList()));
    return new TemplatePreview(snapshot.getProperty("name"), layout, java.util.Map.copyOf(widgets));
  }

  private static final String CONTENT_WIDTH = "appearance.contentWidth";

  private static final String CONTENT_MAX_WIDTH = "appearance.contentMaxWidth";

  public synchronized int readContentMaxWidth(HomepagePage page) throws IOException {
    try {
      return parseContentMaxWidth(properties(page).getProperty(CONTENT_MAX_WIDTH));
    } catch (IllegalArgumentException e) {
      return contentMaxWidth;
    }
  }

  private static int parseContentMaxWidth(String value) {
    int width = Integer.parseInt(value);
    if (width <= 0) {
      throw new IllegalArgumentException("Invalid homepage maximum width");
    }
    return width;
  }

  public synchronized String readContentWidth(HomepagePage page) throws IOException {
    String width = properties(page).getProperty(CONTENT_WIDTH);
    return switch (width) {
      case "centered", "full" -> width;
      case null, default -> "appearance";
    };
  }

  synchronized void saveContentWidth(HomepagePage page, String width) throws IOException {
    saveContentWidth(page, width, null);
  }

  synchronized void saveContentWidth(HomepagePage page, String width, String maxWidth)
      throws IOException {
    var settings = properties(page);
    if ("centered".equals(width) && maxWidth != null) {
      settings.setProperty(CONTENT_MAX_WIDTH, Integer.toString(parseContentMaxWidth(maxWidth)));
    }
    switch (width) {
      case "centered", "full" -> settings.setProperty(CONTENT_WIDTH, width);
      case "appearance" -> settings.remove(CONTENT_WIDTH);
      case null, default -> throw new IllegalArgumentException("Invalid homepage content width");
    }
    saveProperties(page, settings);
  }

  public synchronized boolean canApplyPageTemplate(HomepagePage page) throws IOException {
    return properties(page).keySet().stream().allMatch(key -> APPEARANCE_CSS.equals(key) || CONTENT_WIDTH.equals(key) || CONTENT_MAX_WIDTH.equals(key));
  }

  public synchronized void savePageTemplate(HomepagePage source, String name) throws IOException {
    var snapshot = properties(source);
    snapshot.remove("widgets.storage");
    snapshot.remove(APPEARANCE_CSS);
    snapshot.remove(CONTENT_WIDTH);
    snapshot.remove(CONTENT_MAX_WIDTH);
    if (snapshot.isEmpty()) {
      throw new IllegalArgumentException("Empty source homepage");
    }
    snapshot.setProperty("name", validatedTemplateName(name));
    snapshot.setProperty("page.kind", source.kind());
    snapshot.setProperty("layout.rows", readLayout(source).definition());
    var widgets = Arrays.stream(snapshot.getProperty("widgets", "").split(","))
        .filter(id -> !id.isBlank()).distinct()
        .filter(id -> !Boolean.parseBoolean(snapshot.getProperty("widget." + id + ".deleted")))
        .toList();
    snapshot.setProperty("widgets", String.join(",", widgets));
    snapshot.keySet().removeIf(key -> {
      String[] parts = key.toString().split("\\.", 3);
      return parts.length == 3 && ("widget".equals(parts[0]) || "content".equals(parts[0]))
          && !widgets.contains(parts[1]);
    });
    for (String id : widgets) {
      Path directory = contentPath(source, id, "fr").getParent();
      if (Files.isDirectory(directory)) {
        try (var files = Files.list(directory)) {
          for (String file : files.map(entry -> entry.getFileName().toString())
              .filter(value -> value.matches("content-[a-z]{2,3}(-[A-Za-z]{2,8})?\\.html")).toList()) {
            snapshot.setProperty(templateContentKey(id, file),
                Files.readString(directory.resolve(file)));
          }
        }
      }
      if ("shortcuts".equals(snapshot.getProperty("widget." + id + ".type"))) {
        saveTemplateShortcutImages(source, id, snapshot);
      }
      // The standalone image widget keeps its existing template behavior.
      snapshot.remove("widget." + id + ".image");
    }
    saveProperties(templatePath(java.util.UUID.randomUUID().toString()), snapshot);
  }

  private void saveTemplateShortcutImages(HomepagePage source, String widget, Properties snapshot)
      throws IOException {
    String suffix = "&action=asset&name=";
    String owner = "&owner=" + source.reference() + "&widget=" + widget;
    String prefix = "widget." + widget + ".entry.";
    for (String key : snapshot.stringPropertyNames()) {
      if (!key.startsWith(prefix) || !key.endsWith(".iconUrl")) {
        continue;
      }
      String url = snapshot.getProperty(key);
      var image = java.util.regex.Pattern.compile("(?:/[^/?#]+)*/AuroraHomepageContent"
          + java.util.regex.Pattern.quote("?kind=" + source.kind() + owner + suffix)
          + "([a-f0-9-]{36}\\.png)").matcher(url);
      if (!url.startsWith("//") && image.matches()) {
        try {
          snapshot.setProperty("asset." + key, Base64.getEncoder().encodeToString(
              readAsset(source, widget, image.group(1))));
        } catch (NoSuchFileException e) {
          snapshot.setProperty(key, "");
        }
      }
    }
  }

  private void restoreTemplateShortcutImages(HomepagePage target, Properties snapshot)
      throws IOException {
    for (String key : snapshot.stringPropertyNames()) {
      if (!key.startsWith("asset.widget.") || !key.endsWith(".iconUrl")) {
        continue;
      }
      String property = key.substring("asset.".length());
      String widget = property.split("\\.", 4)[1];
      HomepagePage.validateIdentifier(widget);
      String url = snapshot.getProperty(property, "");
      String name = url.substring(url.lastIndexOf('=') + 1);
      validateAssetName(name);
      Path file = widgetDirectory(target, widget, snapshot.getProperty("widgets.storage"))
          .resolve("assets").resolve(name);
      atomicWrite(file, Base64.getDecoder().decode(snapshot.getProperty(key)));
      snapshot.setProperty(property, url.replaceFirst("([?&]owner=)[^&]+",
          "$1" + target.reference()));
      snapshot.remove(key);
    }
  }

  public synchronized void applyPageTemplate(HomepagePage target, String id) throws IOException {
    applyPageTemplate(target, id, null);
  }

  synchronized void applyPageTemplate(HomepagePage target, String id, String replacementRevision)
      throws IOException {
    if (replacementRevision == null ? !canApplyPageTemplate(target)
        : !layoutRevision(target).equals(replacementRevision)) {
      throw new ConcurrentModificationException("Homepage is already configured");
    }
    Path file = templatePath(id);
    if (!Files.isRegularFile(file)) {
      throw new NoSuchFileException("Gabarit introuvable");
    }
    var snapshot = readProperties(file);
    if (!target.kind().equals(snapshot.getProperty("page.kind", "spaces"))) {
      throw new IllegalArgumentException("Template is for another homepage type");
    }
    snapshot.remove("name");
    snapshot.remove("page.kind");
    readAppearance(target);
    snapshot.remove(APPEARANCE_CSS);
    snapshot.remove(CONTENT_WIDTH);
    snapshot.remove(CONTENT_MAX_WIDTH);
    var targetMaxWidth = properties(target).getProperty(CONTENT_MAX_WIDTH);
    if (targetMaxWidth != null) {
      snapshot.setProperty(CONTENT_MAX_WIDTH, targetMaxWidth);
    }
    var width = readContentWidth(target);
    if (!"appearance".equals(width)) {
      snapshot.setProperty(CONTENT_WIDTH, width);
    }
    snapshot.remove("widgets.storage");
    if (replacementRevision != null) {
      // A replacement must not pick up files from an earlier widget with the same ID.
      snapshot.setProperty("widgets.storage", java.util.UUID.randomUUID().toString());
    }
    restoreTemplateShortcutImages(target, snapshot);
    snapshot.setProperty("page.configuration.version", "1");
    saveProperties(target, snapshot);
  }

  private String validatedTemplateName(String name) {
    if (name == null || name.isBlank() || name.strip().length() > templateNameLimit) {
      throw new IllegalArgumentException("Invalid homepage template name");
    }
    return name.strip();
  }

  synchronized String defaultSpaceTemplate() throws IOException {
    return defaultTemplate("spaces.default");
  }

  synchronized void setDefaultSpaceTemplate(String id) throws IOException {
    setDefaultTemplate("spaces.default", "spaces", id);
  }

  synchronized String defaultSkinTemplate(String skin) throws IOException {
    HomepagePage.validateIdentifier(skin);
    return defaultTemplate("skins." + skin + ".default");
  }

  synchronized void setDefaultSkinTemplate(String skin, String id) throws IOException {
    HomepagePage.validateIdentifier(skin);
    setDefaultTemplate("skins." + skin + ".default", "skins", id);
  }

  private String defaultTemplate(String key) throws IOException {
    String id = readProperties(path("template-library.properties")).getProperty(key);
    return id != null && Files.isRegularFile(templatePath(id)) ? id : null;
  }

  private void setDefaultTemplate(String key, String kind, String id) throws IOException {
    Path settings = path("template-library.properties");
    var defaults = readProperties(settings);
    if (id.isEmpty()) {
      defaults.remove(key);
    } else {
      Path file = templatePath(id);
      if (!Files.isRegularFile(file)) {
        throw new NoSuchFileException("Gabarit introuvable");
      }
      if (!kind.equals(readProperties(file).getProperty("page.kind", "spaces"))) {
        throw new IllegalArgumentException("Template is for another homepage type");
      }
      defaults.setProperty(key, id);
    }
    if (defaults.isEmpty()) {
      Files.deleteIfExists(settings);
    } else {
      saveProperties(settings, defaults);
    }
  }

  synchronized void initializeSpaceHomepage(String spaceId) throws IOException {
    applyDefaultTemplate(new HomepagePage("spaces", spaceId, null), defaultSpaceTemplate());
  }

  public synchronized void initializeSkinHomepage(String skin) throws IOException {
    applyDefaultTemplate(new HomepagePage("skins", skin, null), defaultSkinTemplate(skin));
  }

  private void applyDefaultTemplate(HomepagePage page, String id) throws IOException {
    if (id != null && canApplyPageTemplate(page)) {
      applyPageTemplate(page, id);
    }
  }

  public synchronized void deletePageTemplate(String id) throws IOException {
    Files.delete(templatePath(id));
  }

  private Path templatePath(String id) throws IOException {
    if (id == null || !id.matches("[a-f0-9-]{36}")) {
      throw new IllegalArgumentException("Invalid homepage template identifier");
    }
    return path("templates", id + ".properties");
  }

  private String templateContentKey(String widget, String file) {
    return "content." + widget + "." + file;
  }

  public record LayoutChoice(String id, String label, String description, HomepageLayout layout) {
    public String getId() { return id; }
    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public HomepageLayout getLayout() { return layout; }
    public String getDefinition() { return layout.definition(); }
    public boolean isCustom() { return id.startsWith("custom-"); }
  }

  public synchronized java.util.List<LayoutChoice> layoutChoices() throws IOException {
    var entries = readProperties(path("layout-library.properties"));
    var choices = new java.util.ArrayList<LayoutChoice>();
    for (var preset : HomepageLayout.Preset.values()) {
      choices.add(new LayoutChoice(preset.getId(), preset.getLabel(), "", preset.getLayout()));
    }
    entries.stringPropertyNames().stream().filter(key -> key.endsWith(".rows"))
        .map(key -> key.substring(0, key.length() - 5))
        .map(id -> new LayoutChoice(id, entries.getProperty(id + ".name"),
            entries.getProperty(id + ".description", ""),
            HomepageLayout.parse(entries.getProperty(id + ".rows"))))
        .sorted(java.util.Comparator.comparing(LayoutChoice::label, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(LayoutChoice::id)).forEach(choices::add);
    return java.util.List.copyOf(choices);
  }

  synchronized LayoutChoice layoutChoice(String id) throws IOException {
    return layoutChoices().stream().filter(choice -> choice.id().equals(id)).findFirst()
        .orElseThrow(() -> new NoSuchFileException("Disposition introuvable"));
  }

  String layoutChoiceRevision(LayoutChoice choice) {
    return revision(choice.getDefinition(),
        choice.label().length() + ":" + choice.label() + choice.description());
  }

  synchronized LayoutChoice activeLayoutChoice(HomepagePage page, HomepageLayout layout,
      java.util.List<LayoutChoice> choices) throws IOException {
    String id = properties(page).getProperty("layout.choice");
    return choices.stream().filter(choice -> choice.layout().equals(layout)
        && (id == null ? !choice.isCustom() : choice.id().equals(id))).findFirst().orElse(null);
  }

  synchronized void saveLayoutChoice(String id, String name, String description,
      String definition, String expectedRevision) throws IOException {
    saveLayoutChoice(id, name, description, definition, expectedRevision, false);
  }

  synchronized void saveLayoutChoice(String id, String name, String description,
      String definition, String expectedRevision, boolean propagate) throws IOException {
    if (name == null || name.isBlank() || name.length() > 120 || description == null
        || description.length() > 1000 || definition == null || definition.length() > 4096) {
      throw new IllegalArgumentException("Disposition invalide");
    }
    var layout = HomepageLayout.parse(definition);
    if (layout.rows().size() > 12 || layout.rows().stream().anyMatch(row -> row.zones().size() > 4)) {
      throw new IllegalArgumentException("La disposition accepte jusqu’à 12 lignes de 4 colonnes");
    }
    boolean existing = !id.isEmpty();
    if (!existing) {
      id = "custom-" + java.util.UUID.randomUUID();
    } else {
      checkLayoutChoiceRevision(id, expectedRevision);
    }
    var file = path("layout-library.properties");
    var entries = readProperties(file);
    entries.setProperty(id + ".name", name.strip());
    entries.setProperty(id + ".description", description.strip());
    entries.setProperty(id + ".rows", layout.definition());
    var originals = new java.util.LinkedHashMap<Path, byte[]>();
    try {
      if (existing && propagate) {
        for (Path pageFile : layoutPageFiles()) {
          var settings = readProperties(pageFile);
          if (id.equals(settings.getProperty("layout.choice"))
              && !layout.definition().equals(settings.getProperty("layout.rows"))) {
            byte[] original = Files.readAllBytes(pageFile);
            settings.setProperty("layout.rows", layout.definition());
            saveProperties(pageFile, settings);
            originals.put(pageFile, original);
          }
        }
      }
      saveProperties(file, entries);
    } catch (IOException failure) {
      for (var original : originals.entrySet()) {
        try {
          atomicWrite(original.getKey(), original.getValue());
        } catch (IOException rollbackFailure) {
          failure.addSuppressed(rollbackFailure);
        }
      }
      throw failure;
    }
  }

  private java.util.List<Path> layoutPageFiles() throws IOException {
    var pages = new java.util.ArrayList<Path>();
    Path spaces = path("spaces");
    if (Files.isDirectory(spaces)) {
      try (var files = Files.newDirectoryStream(spaces, "*.properties")) {
        for (Path file : files) {
          if (Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            pages.add(file);
          }
        }
      }
    }
    Path skins = path("skins");
    if (Files.isDirectory(skins)) {
      try (var folders = Files.newDirectoryStream(skins)) {
        for (Path folder : folders) {
          Path file = folder.resolve("page.properties");
          if (Files.isDirectory(folder, java.nio.file.LinkOption.NOFOLLOW_LINKS)
              && Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            pages.add(file);
          }
        }
      }
    }
    return pages;
  }

  synchronized void deleteLayoutChoice(String id, String expectedRevision) throws IOException {
    checkLayoutChoiceRevision(id, expectedRevision);
    var file = path("layout-library.properties");
    var entries = readProperties(file);
    entries.remove(id + ".name");
    entries.remove(id + ".description");
    entries.remove(id + ".rows");
    saveProperties(file, entries);
  }

  private void checkLayoutChoiceRevision(String id, String expectedRevision) throws IOException {
    var choice = layoutChoice(id);
    if (!choice.isCustom()) {
      throw new IllegalArgumentException("Disposition prédéfinie");
    }
    if (!layoutChoiceRevision(choice).equals(expectedRevision)) {
      throw new ConcurrentModificationException("Disposition modifiée");
    }
  }

  public synchronized String displayedZone(HomepagePage page, String savedZone)
      throws IOException {
    var zones = readLayout(page).getOrderedZoneIds();
    return zones.contains(savedZone) ? savedZone : zones.getFirst();
  }

  public synchronized void validatePlacementZone(HomepagePage page, String zone)
      throws IOException {
    String definition = properties(page).getProperty("layout.rows");
    boolean valid = definition == null ? "main".equals(zone) || "right".equals(zone)
        : HomepageLayout.parse(definition).getZoneIds().contains(zone);
    if (!valid) {
      throw new IllegalArgumentException("Unknown homepage zone");
    }
  }

  public synchronized String layoutRevision(HomepagePage page) throws IOException {
    return layoutRevision(properties(page));
  }

  private String layoutRevision(Properties settings) {
    var ordered = new java.util.TreeMap<String, String>();
    settings.stringPropertyNames().forEach(key -> ordered.put(key, settings.getProperty(key)));
    var fingerprint = new StringBuilder();
    ordered.forEach((key, value) ->
        fingerprint.append(key.length()).append(':').append(key)
            .append(value.length()).append(':').append(value));
    return revision("homepage-layout", fingerprint.toString());
  }

  public synchronized void applyLayout(HomepagePage page, HomepageLayout.Preset preset,
      String widget, String zone, String expectedRevision) throws IOException {
    var settings = properties(page);
    if (!layoutRevision(settings).equals(expectedRevision)) {
      throw new ConcurrentModificationException("Homepage changed");
    }
    String definition = preset == null ? settings.getProperty("layout.rows") : preset.definition();
    var layout = definition == null ? HomepageLayout.DEFAULT : HomepageLayout.parse(definition);
    var zones = layout.getOrderedZoneIds();
    var widgets = Arrays.stream(settings.getProperty("widgets", "").split(","))
        .filter(id -> !id.isBlank())
        .filter(id -> !Boolean.parseBoolean(settings.getProperty("widget." + id + ".deleted")))
        .toList();
    if (preset == null && (widget == null || zone == null || !widgets.contains(widget) || !zones.contains(zone))) {
      throw new IllegalArgumentException("Invalid widget zone");
    }
    for (String id : widgets) {
      String key = "widget." + id + ".zone";
      if (id.equals(widget)) {
        settings.setProperty(key, zone);
      } else if (!zones.contains(settings.getProperty(key, "main"))) {
        settings.setProperty(key, zones.getLast());
      }
    }
    if (definition != null) {
      settings.setProperty("layout.rows", definition);
    }
    if (preset != null) {
      settings.setProperty("layout.choice", preset.getId());
    }
    saveProperties(page, settings);
  }

  public record Content(String title, String html, String revision, Layout layout) { }

  public record Widget(String id, Content content, String type,
      NewsConfiguration newsConfiguration, int legacyIndex,
      PublicationsConfiguration publicationsConfiguration,
      EventsConfiguration eventsConfiguration, RssConfiguration rssConfiguration,
      FaqConfiguration faqConfiguration, UsersConfiguration usersConfiguration,
      SubscriptionsConfiguration subscriptionsConfiguration, ShortcutsConfiguration shortcutsConfiguration, SearchConfiguration searchConfiguration, BookmarksConfiguration bookmarksConfiguration, NavigationConfiguration navigationConfiguration, ImageConfiguration imageConfiguration, MediaConfiguration mediaConfiguration,
      java.util.Map<String, String> extensionSettings) {
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions,
        ShortcutsConfiguration shortcuts, SearchConfiguration search, BookmarksConfiguration bookmarks,
        NavigationConfiguration navigation, ImageConfiguration image, MediaConfiguration media) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users,
          subscriptions, shortcuts, search, bookmarks, navigation, image, media, java.util.Map.of());
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions,
        ShortcutsConfiguration shortcuts, SearchConfiguration search, BookmarksConfiguration bookmarks,
        NavigationConfiguration navigation, ImageConfiguration image) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users,
          subscriptions, shortcuts, search, bookmarks, navigation, image, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions,
        ShortcutsConfiguration shortcuts, SearchConfiguration search, BookmarksConfiguration bookmarks,
        NavigationConfiguration navigation) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users,
          subscriptions, shortcuts, search, bookmarks, navigation, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions,
        ShortcutsConfiguration shortcuts, SearchConfiguration search, BookmarksConfiguration bookmarks) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users, subscriptions, shortcuts, search, bookmarks, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions,
        ShortcutsConfiguration shortcuts, SearchConfiguration search) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users, subscriptions, shortcuts, search, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions,
        ShortcutsConfiguration shortcuts) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users, subscriptions, shortcuts, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users, SubscriptionsConfiguration subscriptions) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users, subscriptions, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss,
        FaqConfiguration faq, UsersConfiguration users) {
      this(id, content, type, news, legacyIndex, publications, events, rss, faq, users, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications, EventsConfiguration events, RssConfiguration rss) {
      this(id, content, type, news, legacyIndex, publications, events, rss, null, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex,
        PublicationsConfiguration publications) {
      this(id, content, type, news, legacyIndex, publications, null, null);
    }
    public Widget(String id, Content content, String type, NewsConfiguration news, int legacyIndex) {
      this(id, content, type, news, legacyIndex, null);
    }
    public Widget(String id, Content content) {
      this(id, content, "html", null, 0);
    }
    public NewsConfiguration getNewsConfiguration() { return newsConfiguration; }
    public PublicationsConfiguration getPublicationsConfiguration() { return publicationsConfiguration; }
    public EventsConfiguration getEventsConfiguration() { return eventsConfiguration; }
    public RssConfiguration getRssConfiguration() { return rssConfiguration; }
    public FaqConfiguration getFaqConfiguration() { return faqConfiguration; }
    public UsersConfiguration getUsersConfiguration() { return usersConfiguration; }
    public SubscriptionsConfiguration getSubscriptionsConfiguration() { return subscriptionsConfiguration; }
    public java.util.List<String> visibilityGroups() {
      return shortcutsConfiguration == null ? java.util.List.of()
          : shortcutsConfiguration.visibilityGroups();
    }

    Widget visibleShortcuts(java.util.Set<String> groups) {
      if (shortcutsConfiguration == null) return this;
      var entries = shortcutsConfiguration.entries().stream().filter(entry ->
          entry.visibilityGroups().isEmpty() || entry.visibilityGroups().stream().anyMatch(groups::contains)).toList();
      if (entries.size() == shortcutsConfiguration.entries().size()) return this;
      var filtered = new ShortcutsConfiguration(entries, shortcutsConfiguration.presentation(), visibilityGroups());
      return new Widget(id, content, type, newsConfiguration, legacyIndex, publicationsConfiguration,
          eventsConfiguration, rssConfiguration, faqConfiguration, usersConfiguration,
          subscriptionsConfiguration, filtered, searchConfiguration, bookmarksConfiguration,
          navigationConfiguration, imageConfiguration, mediaConfiguration, extensionSettings);
    }

    public ShortcutsConfiguration getShortcutsConfiguration() { return shortcutsConfiguration; }
    public BookmarksConfiguration getBookmarksConfiguration() { return bookmarksConfiguration; }
    public SearchConfiguration getSearchConfiguration() { return searchConfiguration; }
    public NavigationConfiguration getNavigationConfiguration() { return navigationConfiguration; }
    public MediaConfiguration getMediaConfiguration() { return mediaConfiguration; }
    public ImageConfiguration getImageConfiguration() { return imageConfiguration; }
    public String getType() { return type; }
    public boolean isExtension() { return HomepageWidgetExtensions.isExtension(type); }

    public String getEditorAction() {
      if (isExtension()) {
        return "extensionEditor";
      }
      return switch (type) {
        case "medias", "selectedUsers", "spaceAdmins", "image", "navigation", "weather",
            "bookmarks", "search", "news", "publications", "ephemeris", "events", "rss", "faq",
            "users", "subscriptions", "shortcuts" -> type + "Editor";
        default -> "editor";
      };
    }

    public java.util.Map<String, String> getExtensionSettings() { return extensionSettings; }
    public String getId() { return id; }
    public String getTitle() { return content.title(); }
    public boolean isTitleVisible() { return content.layout().isTitleVisible(); }
    public boolean isImageTitleVisible() { return Boolean.TRUE.equals(content.layout().showTitle()); }
    public String getRevision() { return content.revision(); }
    public String getHtml() { return content.html(); }
    public String getZone() { return content.layout().zone(); }
    public int getOrder() { return content.layout().order(); }
    public boolean isEnabled() { return content.layout().enabled(); }
  }

  public synchronized java.util.List<Widget> widgets(HomepagePage page, String language)
      throws IOException {
    var ids = Arrays.stream(properties(page).getProperty("widgets", "").split(","))
        .filter(id -> !id.isBlank()).distinct().toList();
    var result = new java.util.ArrayList<Widget>();
    for (String id : ids) {
      result.add(readWidget(page, id, language));
    }
    result.sort(java.util.Comparator.comparingInt(Widget::getOrder).thenComparing(Widget::getId));
    return java.util.List.copyOf(result);
  }

  public synchronized Widget readWidget(HomepagePage page, String widget, String language)
      throws IOException {
    var settings = properties(page);
    String prefix = "widget." + widget;
    String type = settings.getProperty(prefix + ".type", "html");
    var content = read(page, widget, language);
    NewsConfiguration news = "news".equals(type)
        ? new NewsConfiguration(settings.getProperty(prefix + ".source", "*"),
            Integer.parseInt(settings.getProperty(prefix + ".size", "10")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".importantOnly", "false")),
            settings.getProperty(prefix + ".rendering", "CAROUSEL"), content.layout().enabled(),
            content.revision(), Boolean.parseBoolean(settings.getProperty(prefix + ".showMoreNews", "true")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".showAllNews", "true")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".includeSubspaces", "false"))) : null;
    return new Widget(widget, content, type, news,
        Integer.parseInt(settings.getProperty(prefix + ".legacyIndex", "0")),
        "publications".equals(type) ? new PublicationsConfiguration(
            settings.getProperty(prefix + ".spaceId", ""),
            Integer.parseInt(settings.getProperty(prefix + ".size", "3")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".showMore", "true"))) : null,
        "events".equals(type) ? new EventsConfiguration(settings.getProperty(prefix + ".source", ""),
            Integer.parseInt(settings.getProperty(prefix + ".maxDays", "2")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".includeToday", "true")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".personal", "false")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".importantOnly", "true")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".showMore", "true"))) : null,
        "rss".equals(type) ? new RssConfiguration(settings.getProperty(prefix + ".source", ""),
            settings.getProperty(prefix + ".rendering", "aggregate")) : null,
        "faq".equals(type) ? new FaqConfiguration(settings.getProperty(prefix + ".source", ""),
            Integer.parseInt(settings.getProperty(prefix + ".size", "1")),
            settings.getProperty(prefix + ".selection", "random")) : null,
        java.util.List.of("users", "selectedUsers").contains(type) ? new UsersConfiguration(settings.getProperty(prefix + ".group", ""),
            Integer.parseInt(settings.getProperty(prefix + ".size", "5")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".avatar", "true")),
            settings.getProperty(prefix + ".fields", ""),
            settings.getProperty(prefix + ".userIds", ""),
            settings.getProperty(prefix + ".usersPresentation", "list")) : null,
        "subscriptions".equals(type) ? new SubscriptionsConfiguration(
            Integer.parseInt(settings.getProperty(prefix + ".size", "4")),
            Boolean.parseBoolean(settings.getProperty(prefix + ".showMore", "true"))) : null,
        "shortcuts".equals(type) ? readShortcuts(settings, prefix) : null,
        "search".equals(type) ? readSearch(settings, prefix) : null,
        "bookmarks".equals(type) ? readBookmarks(settings, prefix) : null,
        "navigation".equals(type) ? readNavigation(settings, prefix) : null,
        "image".equals(type) ? readImage(settings, prefix) : null,
        "medias".equals(type) ? new MediaConfiguration(settings.getProperty(prefix + ".sourceType", "spaces"),
            settings.getProperty(prefix + ".source", ""),
            Integer.parseInt(settings.getProperty(prefix + ".size", "6")),
            settings.getProperty(prefix + ".display", "grid"),
            Boolean.parseBoolean(settings.getProperty(prefix + ".showMediaNames", "true"))) : null,
        HomepageWidgetExtensions.isExtension(type) ? extensionSettings(settings, prefix) : java.util.Map.of());
  }

  private static Layout widgetLayout(Properties properties, String prefix) {
    return new Layout(properties.getProperty(prefix + ".zone", "main"),
        Integer.parseInt(properties.getProperty(prefix + ".order", "10")),
        Boolean.parseBoolean(properties.getProperty(prefix + ".enabled", "true")),
        properties.containsKey(prefix + ".showTitle") ? Boolean.valueOf(properties.getProperty(prefix + ".showTitle")) : null);
  }

  public synchronized Content read(HomepagePage page, String widget, String language)
      throws IOException {
    Path file = contentPath(page, widget, language);
    Properties properties = properties(page);
    String title = properties.getProperty("widget." + widget + ".title", "");
    byte[] draft = previewFiles == null ? null : previewFiles.get(file);
    String html = draft != null ? new String(draft, StandardCharsets.UTF_8)
        : Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8)
        : properties.getProperty(templateContentKey(widget, file.getFileName().toString()), "");
    String prefix = "widget." + widget;
    var layout = widgetLayout(properties, prefix);
    String configurationVersion = java.util.List.of("source", "size", "importantOnly", "rendering", "legacyIndex")
        .stream().map(key -> properties.getProperty(prefix + "." + key, ""))
        .collect(Collectors.joining("\u0000"));
    // Preserve revisions of news widgets saved before button settings were introduced.
    if (properties.containsKey(prefix + ".showMoreNews")) {
      configurationVersion += "\u0000" + properties.getProperty(prefix + ".showMoreNews")
          + "\u0000" + properties.getProperty(prefix + ".showAllNews", "true");
    }
    if (Boolean.parseBoolean(properties.getProperty(prefix + ".includeSubspaces", "false"))) {
      configurationVersion += "\u0000includeSubspaces";
    }
    if ("medias".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion += "\u0000" + properties.getProperty(prefix + ".sourceType", "spaces")
          + "\u0000" + properties.getProperty(prefix + ".display", "grid")
          + "\u0000" + properties.getProperty(prefix + ".showMediaNames", "true");
    }
    if ("publications".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion = java.util.List.of("spaceId", "size", "showMore").stream()
          .map(key -> properties.getProperty(prefix + "." + key, ""))
          .collect(Collectors.joining("\u0000"));
    }
    if (java.util.List.of("events", "rss").contains(properties.getProperty(prefix + ".type", ""))) {
      configurationVersion = java.util.List.of("source", "maxDays", "includeToday", "personal",
          "importantOnly", "showMore", "rendering").stream()
          .map(key -> properties.getProperty(prefix + "." + key, ""))
          .collect(Collectors.joining("\u0000"));
    }
    if (java.util.List.of("faq", "users", "selectedUsers").contains(properties.getProperty(prefix + ".type", ""))) {
      configurationVersion = java.util.List.of("source", "size", "selection", "group", "avatar", "fields",
          "userIds", "usersPresentation")
          .stream().map(key -> properties.getProperty(prefix + "." + key, ""))
          .collect(Collectors.joining("\u0000"));
    }
    if ("subscriptions".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion = properties.getProperty(prefix + ".size", "4") + "\u0000"
          + properties.getProperty(prefix + ".showMore", "true");
    }
    if ("shortcuts".equals(properties.getProperty(prefix + ".type"))) {
      var shortcuts = readShortcuts(properties, prefix);
      configurationVersion = shortcuts.presentation() + "\u0000"
          + String.join(",", shortcuts.visibilityGroups()) + "\u0000"
          + shortcuts.entries().stream()
          .map(entry -> String.join("\u0000", entry.label(), entry.url(), entry.iconUrl(), entry.target(), entry.description(), String.join(",", entry.visibilityGroups())))
          .collect(Collectors.joining("\u0000"));
    }
    if ("search".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion = readSearch(properties, prefix).toString();
    }
    if ("bookmarks".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion = readBookmarks(properties, prefix).toString();
    }
    if ("navigation".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion = readNavigation(properties, prefix).toString();
    }
    if ("image".equals(properties.getProperty(prefix + ".type"))) {
      configurationVersion = readImage(properties, prefix).toString();
    }
    String type = properties.getProperty(prefix + ".type", "");
    if (HomepageWidgetExtensions.isExtension(type)) {
      configurationVersion = type + extensionSettings(properties, prefix).entrySet().stream()
          .map(entry -> entry.getKey() + "=" + entry.getValue().length() + ":" + entry.getValue())
          .collect(Collectors.joining());
    }
    String layoutVersion = "Layout[zone=" + layout.zone() + ", order=" + layout.order() + ", enabled=" + layout.enabled() + "]";
    if (layout.showTitle() != null) {
      layoutVersion += ",showTitle=" + layout.showTitle();
    }
    String version = properties.containsKey(prefix + ".type")
        ? revision(!"html".equals(properties.getProperty(prefix + ".type"))
            ? title + layoutVersion + configurationVersion : title + layoutVersion, html) : "";
    return new Content(title, html, version, layout);
  }

  private static java.util.Map<String, String> extensionSettings(Properties properties, String widget) {
    String prefix = widget + ".extension.";
    var settings = new java.util.TreeMap<String, String>();
    properties.stringPropertyNames().stream().filter(key -> key.startsWith(prefix))
        .forEach(key -> settings.put(key.substring(prefix.length()), properties.getProperty(key)));
    return java.util.Collections.unmodifiableMap(settings);
  }

  synchronized void saveExtensionWidget(HomepagePage page, String widget, String language,
      HomepageWidgetExtensions.Definition definition, String title, String zone,
      java.util.Map<String, String> values, String expectedRevision) throws IOException {
    saveExtensionWidget(page, widget, language, definition, title, zone, values, expectedRevision, null);
  }

  synchronized void saveExtensionWidget(HomepagePage page, String widget, String language,
      HomepageWidgetExtensions.Definition definition, String title, String zone,
      java.util.Map<String, String> values, String expectedRevision, Boolean showTitle) throws IOException {
    HomepageWidgetExtensions.validateInstanceId(widget);
    var settings = properties(page);
    String prefix = "widget." + widget;
    var previous = read(page, widget, language);
    if (!previous.revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    String previousType = settings.getProperty(prefix + ".type", definition.type());
    if (!definition.type().equals(previousType) || !definition.kinds().contains(page.kind()) ||
        !definition.fields().containsAll(values.keySet()) ||
        values.values().stream().anyMatch(value -> value.length() > 2000)) {
      throw new IllegalArgumentException("Invalid extension widget configuration");
    }
    boolean existing = settings.containsKey(prefix + ".type");
    if ((!existing || !previous.layout().zone().equals(zone)) &&
        (zone == null || !definition.availableZones(readLayout(page).getOrderedZoneIds()).contains(zone))) {
      throw new IllegalArgumentException("Unsupported extension widget zone");
    }
    registerWidget(settings, widget);
    configureLayout(settings, prefix, title, new Layout(zone, previous.layout().order(),
        previous.layout().enabled(), showTitle));
    settings.setProperty(prefix + ".type", definition.type());
    values.forEach((key, value) -> settings.setProperty(prefix + ".extension." + key, value));
    saveProperties(page, settings);
  }

  public synchronized void save(HomepagePage page, String widget, String language,
      String title, String html, String expectedRevision) throws IOException {
    saveConfigured(page, widget, language, title, html, expectedRevision,
        read(page, widget, language).layout());
  }

  public synchronized void saveConfigured(HomepagePage page, String widget, String language,
      String title, String html, String expectedRevision, Layout layout) throws IOException {
    if ("weather-legacy".equals(widget) || "bookmarks-legacy".equals(widget) || "search-legacy".equals(widget) || "shortcuts-legacy".equals(widget) || "subscriptions-legacy".equals(widget) || "faq-legacy".equals(widget) || "users-legacy".equals(widget) || "events-legacy".equals(widget) || "rss-legacy".equals(widget) || "ephemeris-legacy".equals(widget) || "publications-legacy".equals(widget) || HomepageWidgets.legacyIndex(widget) != 0 || !"html".equals(properties(page).getProperty("widget." + widget + ".type", "html"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    Content previous = read(page, widget, language);
    if (!previous.revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Content changed since it was loaded");
    }
    Properties properties = properties(page);
    String prefix = "widget." + widget;
    registerWidget(properties, widget);
    properties.setProperty(prefix + ".type", "html");
    configureLayout(properties, prefix, title, layout);
    Path file = contentPath(page, widget, language);
    atomicWrite(file, html.getBytes(StandardCharsets.UTF_8));
    properties.remove(templateContentKey(widget, file.getFileName().toString()));
    saveProperties(page, properties);
  }

  public record LayoutUpdate(String widget, String revision, int order, boolean enabled,
      String zone) {
    public LayoutUpdate(String widget, String revision, int order, boolean enabled) {
      this(widget, revision, order, enabled, null);
    }
  }

  record WidgetMove(String widget, String zone, String before) { }

  synchronized void reorderWidgets(HomepagePage page, String language, String userId,
      java.util.List<WidgetMove> moves, java.util.Map<String, HomepageWidgetExtensions.Definition>
      extensions, String expectedRevision) throws IOException {
    var settings = properties(page);
    if (!layoutRevision(settings).equals(expectedRevision)) {
      throw new ConcurrentModificationException("Homepage changed");
    }
    var zones = readLayout(page).getOrderedZoneIds();
    var widgets = HomepageWidgets.all(this, page, language);
    var movable = HomepageWidgets.visibleTo(widgets, userId).stream().filter(Widget::isEnabled)
        .collect(Collectors.toMap(Widget::id, widget -> widget));
    var byZone = new java.util.LinkedHashMap<String, java.util.List<String>>();
    var currentZone = new java.util.HashMap<String, String>();
    zones.forEach(zone -> byZone.put(zone, new java.util.ArrayList<>()));
    for (var widget : widgets) {
      String zone = zones.contains(widget.getZone()) ? widget.getZone() : zones.getFirst();
      byZone.get(zone).add(widget.id());
      currentZone.put(widget.id(), zone);
    }
    for (var move : moves) {
      var widget = movable.get(move.widget());
      var target = byZone.get(move.zone());
      if (widget == null || target == null || move.widget().equals(move.before())) {
        throw new IllegalArgumentException("Invalid widget move");
      }
      var from = byZone.get(currentZone.get(move.widget()));
      var extension = extensions.get(widget.type());
      if (from != target && widget.isExtension()
          && (extension == null || !extension.availableZones(zones).contains(move.zone()))) {
        throw new IllegalArgumentException("Invalid extension widget zone");
      }
      from.remove(move.widget());
      int index = move.before().isEmpty() ? target.size() : target.indexOf(move.before());
      if (index < 0 || !move.before().isEmpty() && !movable.containsKey(move.before())) {
        throw new IllegalArgumentException("Invalid widget move anchor");
      }
      target.add(index, move.widget());
      currentZone.put(move.widget(), move.zone());
      settings.setProperty("widget." + move.widget() + ".zone", move.zone());
    }
    int order = 0;
    for (var occupants : byZone.values()) {
      for (String widget : occupants) {
        settings.setProperty("widget." + widget + ".order", Integer.toString(order++));
      }
    }
    saveProperties(page, settings);
  }

  public synchronized void updateLayouts(HomepagePage page, String language,
      java.util.List<LayoutUpdate> updates) throws IOException {
    updateLayoutChoice(page, language, updates, null, null);
  }

  public synchronized void updateLayouts(HomepagePage page, String language,
      java.util.List<LayoutUpdate> updates, HomepageLayout.Preset preset, String expectedRevision)
      throws IOException {
    updateLayoutChoice(page, language, updates, preset == null ? null
        : new LayoutChoice(preset.getId(), preset.getLabel(), "", preset.getLayout()), expectedRevision);
  }

  synchronized void applyLayoutChoice(HomepagePage page, String language,
      java.util.List<LayoutUpdate> updates, String id, String definition, String expectedRevision)
      throws IOException {
    var choice = "CURRENT".equals(id)
        ? new LayoutChoice(id, "Disposition actuelle", "", readLayout(page))
        : id == null ? null : layoutChoice(id);
    if (choice != null && (choice.isCustom() || definition != null)
        && !choice.getDefinition().equals(definition)) {
      throw new ConcurrentModificationException("Layout changed");
    }
    updateLayoutChoice(page, language, updates, choice, expectedRevision);
  }

  synchronized void updateLayoutChoice(HomepagePage page, String language,
      java.util.List<LayoutUpdate> updates, LayoutChoice choice, String expectedRevision)
      throws IOException {
    var settings = properties(page);
    if (choice != null && !layoutRevision(settings).equals(expectedRevision)) {
      throw new ConcurrentModificationException("Homepage changed");
    }
    var zones = choice == null ? java.util.Set.<String>of() : choice.layout().getZoneIds();
    var deleted = deletedWidgets(page);
    var current = widgets(page, language).stream()
        .filter(widget -> !deleted.contains(widget.getId())).toList();
    var ids = updates.stream().map(LayoutUpdate::widget).collect(Collectors.toSet());
    if (ids.size() != updates.size() || !ids.equals(current.stream()
        .map(Widget::getId).collect(Collectors.toSet()))) {
      throw new ConcurrentModificationException("Widget list changed");
    }
    if (choice != null) {
      settings.setProperty("layout.rows", choice.getDefinition());
      if (!"CURRENT".equals(choice.id())) {
        settings.setProperty("layout.choice", choice.id());
      }
    }
    for (var update : updates) {
      var content = read(page, update.widget(), language);
      if (!content.revision().equals(update.revision())) {
        throw new ConcurrentModificationException("Widget changed");
      }
      if (choice != null && (update.zone() == null || !zones.contains(update.zone()))) {
        throw new IllegalArgumentException("Invalid widget zone");
      }
      var layout = new Layout(choice == null ? content.layout().zone() : update.zone(),
          update.order(), update.enabled());
      configureLayout(settings, "widget." + update.widget(), content.title(), layout);
    }
    saveProperties(page, settings);
  }

  public synchronized void deleteWidget(HomepagePage page, String widget, String language,
      String expectedRevision) throws IOException {
    HomepagePage.validateIdentifier(widget);
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed");
    }
    var settings = properties(page);
    settings.setProperty("widget." + widget + ".deleted", "true");
    settings.keySet().removeIf(key -> key.toString().startsWith("content." + widget + "."));
    saveProperties(page, settings);
  }

  public synchronized java.util.Set<String> deletedWidgets(HomepagePage page) throws IOException {
    var settings = properties(page);
    return settings.stringPropertyNames().stream()
        .filter(key -> key.startsWith("widget.") && key.endsWith(".deleted"))
        .filter(key -> Boolean.parseBoolean(settings.getProperty(key)))
        .map(key -> key.substring(7, key.length() - 8)).collect(Collectors.toSet());
  }

  private void registerWidget(Properties properties, String widget) {
    if (Boolean.parseBoolean(properties.getProperty("widget." + widget + ".deleted"))) {
      throw new ConcurrentModificationException("Widget deleted");
    }
    properties.setProperty("page.configuration.version", "1");
    String widgets = properties.getProperty("widgets", "");
    var ids = Arrays.stream(widgets.split(",")).filter(s -> !s.isBlank())
        .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    ids.add(widget);
    properties.setProperty("widgets", String.join(",", ids));
  }

  private void configureLayout(Properties properties, String prefix, String title, Layout layout) {
    if (title == null || title.length() > 200) {
      throw new IllegalArgumentException("Invalid title");
    }
    properties.setProperty(prefix + ".title", title);
    String definition = properties.getProperty("layout.rows");
    var zones = (definition == null ? HomepageLayout.DEFAULT : HomepageLayout.parse(definition))
        .getOrderedZoneIds();
    String zone = definition == null || zones.contains(layout.zone())
        ? layout.zone() : zones.getFirst();
    properties.setProperty(prefix + ".zone", zone);
    if (layout.showTitle() != null) {
      properties.setProperty(prefix + ".showTitle", layout.showTitle().toString());
    }
    properties.setProperty(prefix + ".enabled", String.valueOf(layout.enabled()));
    properties.setProperty(prefix + ".order", String.valueOf(layout.order()));
  }

  private void saveProperties(HomepagePage page, Properties properties) throws IOException {
    saveProperties(propertiesPath(page), properties);
  }

  private void saveProperties(Path file, Properties properties) throws IOException {
    StringWriter writer = new StringWriter();
    properties.store(writer, "Aurora homepage");
    atomicWrite(file,
        writer.toString().getBytes(StandardCharsets.UTF_8));
  }

  public synchronized void saveNewsWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, NewsConfiguration news, int legacyIndex) throws IOException {
    if ("weather-legacy".equals(widget) || "bookmarks-legacy".equals(widget) || "search-legacy".equals(widget) || "shortcuts-legacy".equals(widget) || "subscriptions-legacy".equals(widget) || "faq-legacy".equals(widget) || "users-legacy".equals(widget) || "events-legacy".equals(widget) || "rss-legacy".equals(widget) || "ephemeris-legacy".equals(widget) || "publications-legacy".equals(widget) || legacyIndex < 0 || legacyIndex > 3) {
      throw new IllegalArgumentException("Invalid legacy news reference");
    }
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (!"news".equals(properties.getProperty(prefix + ".type", "news"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(news.revision())) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "news");
    properties.setProperty(prefix + ".source", news.source());
    properties.setProperty(prefix + ".size", String.valueOf(news.size()));
    properties.setProperty(prefix + ".importantOnly", String.valueOf(news.importantOnly()));
    properties.setProperty(prefix + ".rendering", news.rendering());
    properties.setProperty(prefix + ".legacyIndex", String.valueOf(legacyIndex));
    properties.setProperty(prefix + ".showMoreNews", String.valueOf(news.showMoreNews()));
    properties.setProperty(prefix + ".showAllNews", String.valueOf(news.showAllNews()));
    properties.setProperty(prefix + ".includeSubspaces", String.valueOf(news.includeSubspaces()));
    saveProperties(page, properties);
  }

  public record NewsConfiguration(String source, int size, boolean importantOnly,
      String rendering, boolean enabled, String revision, boolean showMoreNews, boolean showAllNews,
      boolean includeSubspaces) {
    public NewsConfiguration(String source, int size, boolean importantOnly, String rendering,
        boolean enabled, String revision, boolean showMoreNews, boolean showAllNews) {
      this(source, size, importantOnly, rendering, enabled, revision, showMoreNews, showAllNews,
          false);
    }
    public NewsConfiguration(String source, int size, boolean importantOnly, String rendering,
        boolean enabled, String revision) {
      this(source, size, importantOnly, rendering, enabled, revision, true, true);
    }
    public boolean isDelegated() { return "delegated".equals(source); }
    public boolean isShowMoreNews() { return showMoreNews; }
    public boolean isShowAllNews() { return showAllNews; }
    public boolean isIncludeSubspaces() { return includeSubspaces; }
    public NewsConfiguration {
      if (source == null || !source.matches("(?:|\\*|delegated|taxonomy|quickinfo[0-9]+(?: quickinfo[0-9]+)*)")
          || (size != -1 && (size < 1 || size > 100)) || !("LIST".equals(rendering) || "CAROUSEL".equals(rendering)
          || "SLIDER".equals(rendering) || "CARDS".equals(rendering))) {
        throw new IllegalArgumentException("Invalid news configuration");
      }
    }
  }

  public synchronized void saveEphemerisWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, String expectedRevision) throws IOException {
    var properties = properties(page);
    String prefix = "widget." + widget;
    if ("weather-legacy".equals(widget) || "bookmarks-legacy".equals(widget) || "search-legacy".equals(widget) || "shortcuts-legacy".equals(widget) || "subscriptions-legacy".equals(widget) || "faq-legacy".equals(widget) || "users-legacy".equals(widget) || "events-legacy".equals(widget) || "rss-legacy".equals(widget) || "publications-legacy".equals(widget) || HomepageWidgets.legacyIndex(widget) != 0 ||
        !"ephemeris".equals(properties.getProperty(prefix + ".type", "ephemeris"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "ephemeris");
    saveProperties(page, properties);
  }

  /** An ordered home shortcut, separate from the toolbar shortcuts. */
  public record HomeShortcut(String label, String url, String iconUrl, String target,
      String description, java.util.List<String> visibilityGroups) {
    public HomeShortcut(String label, String url, String iconUrl, String target, String description) {
      this(label, url, iconUrl, target, description, java.util.List.of());
    }

    public HomeShortcut(String label, String url, String iconUrl, String target) {
      this(label, url, iconUrl, target, "");
    }
    public HomeShortcut {
      visibilityGroups.forEach(HomepagePage::validateGroupId);
      visibilityGroups = visibilityGroups.stream().distinct().toList();
      label = label == null ? "" : label.trim();
      url = url == null ? "" : url.trim();
      iconUrl = iconUrl == null ? "" : iconUrl.trim();
      target = target == null ? "" : target.trim();
      description = description == null ? "" : description.trim();
      if (description.length() > 300 || description.chars().anyMatch(Character::isISOControl) ||
          label.length() > 200 || label.indexOf('\u0000') >= 0 || url.isEmpty() ||
          !safeShortcutUrl(url, false) || !safeShortcutUrl(iconUrl, true) ||
          !target.matches("(?:|_self|_blank|_parent|_top|[A-Za-z][A-Za-z0-9_-]{0,63})")) {
        throw new IllegalArgumentException("Invalid home shortcut");
      }
    }
    public String getAltText() { return label; }
    public String getUrl() { return url; }
    public String getIconURL() { return iconUrl; }
    public String getTarget() { return target; }
    public String getDescription() { return description; }
  }

  private static boolean safeShortcutUrl(String url, boolean image) {
    if (url.length() > 2048 || url.chars().anyMatch(c -> Character.isISOControl(c) || c == '\\')) {
      return false;
    }
    // Relative links and anchors are valid; executable and data schemes are not.
    int colon = url.indexOf(':');
    int boundary = java.util.stream.IntStream.of(url.indexOf('/'), url.indexOf('?'), url.indexOf('#'))
        .filter(i -> i >= 0).min().orElse(Integer.MAX_VALUE);
    return colon < 0 || colon > boundary ||
        url.matches(image ? "(?i)https?://.+" : "(?i)(?:https?://.+|mailto:.+)");
  }

  public record ShortcutsConfiguration(java.util.List<HomeShortcut> entries, String presentation,
      java.util.List<String> visibilityGroups) {
    private static final java.util.Set<String> PRESENTATIONS =
        java.util.Set.of("links", "tiles", "icons", "buttons", "cards", "launcher", "banners");

    public ShortcutsConfiguration(java.util.List<HomeShortcut> entries, boolean tiles,
        java.util.List<String> visibilityGroups) {
      this(entries, presentation(null, tiles), visibilityGroups);
    }

    static String presentation(String value, boolean tiles) {
      return value == null ? (tiles ? "tiles" : "links") : value;
    }

    public ShortcutsConfiguration(java.util.List<HomeShortcut> entries, boolean tiles) {
      this(entries, tiles, java.util.List.of());
    }
    public ShortcutsConfiguration(java.util.List<HomeShortcut> entries) {
      this(entries, false);
    }

    public boolean tiles() { return "tiles".equals(presentation); }
    public boolean isTiles() { return tiles(); }
    public String getPresentation() { return presentation; }

    public ShortcutsConfiguration {
      if (presentation == null || !PRESENTATIONS.contains(presentation)) {
        throw new IllegalArgumentException("Invalid home shortcuts presentation");
      }
      if (entries == null || entries.size() > 100 || entries.stream().anyMatch(java.util.Objects::isNull)) {
        throw new IllegalArgumentException("Invalid home shortcuts configuration");
      }
      entries = java.util.List.copyOf(entries);
      visibilityGroups.forEach(HomepagePage::validateGroupId);
      visibilityGroups = visibilityGroups.stream().distinct().toList();
      if (String.join(",", visibilityGroups).length() > 4096) {
        throw new IllegalArgumentException("Invalid widget visibility groups");
      }
    }
    public java.util.List<HomeShortcut> getEntries() { return entries; }
  }

  static java.util.List<String> parseVisibilityGroups(String value) {
    if (value.length() > 4096) {
      throw new IllegalArgumentException("Invalid widget visibility groups");
    }
    return value.isEmpty() ? java.util.List.of() : java.util.List.of(value.split(",", -1));
  }

  private ShortcutsConfiguration readShortcuts(Properties properties, String prefix) {
    int count = Integer.parseInt(properties.getProperty(prefix + ".count", "0"));
    if (count < 0 || count > 100) {
      throw new IllegalArgumentException("Invalid home shortcut count");
    }
    return new ShortcutsConfiguration(java.util.stream.IntStream.range(0, count).mapToObj(index -> {
      String key = prefix + ".entry." + index;
      return new HomeShortcut(properties.getProperty(key + ".label", ""),
          properties.getProperty(key + ".url", ""), properties.getProperty(key + ".iconUrl", ""),
          properties.getProperty(key + ".target", ""), properties.getProperty(key + ".description"),
          parseVisibilityGroups(properties.getProperty(key + ".visibilityGroups", "")));
    }).toList(), ShortcutsConfiguration.presentation(properties.getProperty(prefix + ".presentation"),
        Boolean.parseBoolean(properties.getProperty(prefix + ".tiles"))),
        parseVisibilityGroups(properties.getProperty(prefix + ".visibilityGroups", "")));
  }

  public synchronized void saveShortcutsWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, ShortcutsConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (configuration == null || java.util.List.of("weather-legacy", "bookmarks-legacy", "search-legacy", "subscriptions-legacy", "faq-legacy", "users-legacy",
        "events-legacy", "rss-legacy", "ephemeris-legacy", "publications-legacy").contains(widget) ||
        HomepageWidgets.legacyIndex(widget) != 0 ||
        !"shortcuts".equals(properties.getProperty(prefix + ".type", "shortcuts"))) {
      throw new IllegalArgumentException("Invalid home shortcuts widget");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "shortcuts");
    properties.setProperty(prefix + ".presentation", configuration.presentation());
    properties.setProperty(prefix + ".tiles", String.valueOf(configuration.tiles()));
    if (configuration.visibilityGroups().isEmpty()) {
      properties.remove(prefix + ".visibilityGroups");
    } else {
      properties.setProperty(prefix + ".visibilityGroups",
          String.join(",", configuration.visibilityGroups()));
    }
    properties.keySet().removeIf(key -> key.toString().startsWith(prefix + ".entry."));
    properties.setProperty(prefix + ".count", String.valueOf(configuration.entries().size()));
    for (int index = 0; index < configuration.entries().size(); index++) {
      var entry = configuration.entries().get(index);
      String key = prefix + ".entry." + index;
      properties.setProperty(key + ".label", entry.label());
      properties.setProperty(key + ".url", entry.url());
      properties.setProperty(key + ".iconUrl", entry.iconUrl());
      properties.setProperty(key + ".target", entry.target());
      if (!entry.visibilityGroups().isEmpty()) {
        properties.setProperty(key + ".visibilityGroups", String.join(",", entry.visibilityGroups()));
      }
      if (!entry.description().isEmpty()) {
        properties.setProperty(key + ".description", entry.description());
      }
    }
    saveProperties(page, properties);
  }

  public record SearchConfiguration(String mode, String template, boolean labelsInside,
      boolean period, boolean space) {
    public SearchConfiguration {
      if (!java.util.List.of("taxonomy", "advanced").contains(mode == null ? "" : mode) ||
          template == null || template.length() > 200 ||
          !template.matches("(?:|[A-Za-z0-9_-][A-Za-z0-9_.-]*\\.xml)") ||
          template.contains("..") || "advanced".equals(mode) && template.isEmpty()) {
        throw new IllegalArgumentException("Invalid search configuration");
      }
    }
    public String getMode() { return mode; }
    public String getTemplate() { return template; }
    public boolean isLabelsInside() { return labelsInside; }
    public boolean isPeriod() { return period; }
    public boolean isSpace() { return space; }
  }

  private SearchConfiguration readSearch(Properties properties, String prefix) {
    return new SearchConfiguration(properties.getProperty(prefix + ".mode", "taxonomy"),
        properties.getProperty(prefix + ".template", ""),
        Boolean.parseBoolean(properties.getProperty(prefix + ".labelsInside", "false")),
        Boolean.parseBoolean(properties.getProperty(prefix + ".period", "false")),
        Boolean.parseBoolean(properties.getProperty(prefix + ".space", "false")));
  }

  public synchronized void saveSearchWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, SearchConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (configuration == null || java.util.List.of("weather-legacy", "bookmarks-legacy", "shortcuts-legacy", "subscriptions-legacy",
        "faq-legacy", "users-legacy", "events-legacy", "rss-legacy", "ephemeris-legacy",
        "publications-legacy").contains(widget) || HomepageWidgets.legacyIndex(widget) != 0 ||
        !"search".equals(properties.getProperty(prefix + ".type", "search"))) {
      throw new IllegalArgumentException("Invalid search widget");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "search");
    properties.setProperty(prefix + ".mode", configuration.mode());
    properties.setProperty(prefix + ".template", configuration.template());
    properties.setProperty(prefix + ".labelsInside", String.valueOf(configuration.labelsInside()));
    properties.setProperty(prefix + ".period", String.valueOf(configuration.period()));
    properties.setProperty(prefix + ".space", String.valueOf(configuration.space()));
    saveProperties(page, properties);
  }

  public synchronized void saveWeatherWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    if ((widget.endsWith("-legacy") && !"weather-legacy".equals(widget)) ||
        HomepageWidgets.legacyIndex(widget) != 0 ||
        !"weather".equals(properties.getProperty(prefix + ".type", "weather"))) {
      throw new IllegalArgumentException("Invalid weather widget");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "weather");
    properties.remove(prefix + ".cities");
    saveProperties(page, properties);
  }

  public record BookmarksConfiguration(boolean showWhenEmpty, String emptyFragment) {
    public BookmarksConfiguration {
      if (emptyFragment == null || !safeShortcutUrl(emptyFragment, true)) {
        throw new IllegalArgumentException("Invalid bookmarks fragment URL");
      }
    }
    public boolean isShowWhenEmpty() { return showWhenEmpty; }
    public String getEmptyFragment() { return emptyFragment; }
  }

  private BookmarksConfiguration readBookmarks(Properties properties, String prefix) {
    return new BookmarksConfiguration(
        Boolean.parseBoolean(properties.getProperty(prefix + ".showWhenEmpty", "true")),
        properties.getProperty(prefix + ".emptyFragment", ""));
  }

  public synchronized void saveBookmarksWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, BookmarksConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (configuration == null || (widget.endsWith("-legacy") && !"bookmarks-legacy".equals(widget)) ||
        HomepageWidgets.legacyIndex(widget) != 0 ||
        !"bookmarks".equals(properties.getProperty(prefix + ".type", "bookmarks"))) {
      throw new IllegalArgumentException("Invalid bookmarks widget");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "bookmarks");
    properties.setProperty(prefix + ".showWhenEmpty", String.valueOf(configuration.showWhenEmpty()));
    properties.setProperty(prefix + ".emptyFragment", configuration.emptyFragment());
    saveProperties(page, properties);
  }

  public record NavigationConfiguration(boolean apps, boolean subspaces,
      boolean appsHeading, boolean subspacesHeading) {
    public NavigationConfiguration(boolean apps, boolean subspaces) {
      this(apps, subspaces, true, true);
    }

    public boolean isAppsHeading() { return appsHeading; }
    public boolean isSubspacesHeading() { return subspacesHeading; }
    public boolean isApps() { return apps; }
    public boolean isSubspaces() { return subspaces; }
  }

  /** An uploaded picture with an optional destination link. */
  public record ImageConfiguration(String fileName, String alt, String url, String target,
      String width, String alignment, String ratio, String fit,
      String cropX, String cropY, String cropZoom, String pixelWidth, String pixelHeight) {
    public ImageConfiguration(String fileName, String alt, String url, String target,
        String width, String alignment, String ratio, String fit,
        String cropX, String cropY, String cropZoom) {
      this(fileName, alt, url, target, width, alignment, ratio, fit, cropX, cropY, cropZoom, "", "");
    }

    public ImageConfiguration(String fileName, String alt, String url, String target,
        String width, String alignment, String ratio, String fit) {
      this(fileName, alt, url, target, width, alignment, ratio, fit, null, null, null);
    }

    public ImageConfiguration(String fileName, String alt, String url, String target) {
      this(fileName, alt, url, target, null, null, null, null);
    }

    public ImageConfiguration {
      width = displayOption(width, "original", "full", "wide", "half");
      alignment = displayOption(alignment, "left", "center", "right");
      ratio = displayOption(ratio, "original", "landscape", "square", "portrait");
      fit = displayOption(fit, "contain", "cover");
      cropX = cropValue(cropX, 50, 0, 100);
      cropY = cropValue(cropY, 50, 0, 100);
      cropZoom = cropValue(cropZoom, 100, 100, 300);
      pixelWidth = imageDimension(pixelWidth);
      pixelHeight = imageDimension(pixelHeight);
      fileName = fileName == null ? "" : fileName.trim();
      alt = alt == null ? "" : alt.trim();
      url = url == null ? "" : url.trim();
      target = target == null ? "" : target.trim();
      if (!fileName.matches("(?:|[a-f0-9-]{36}\\.png)") || alt.length() > 200 ||
          alt.indexOf('\u0000') >= 0 || !safeShortcutUrl(url, false) ||
          !java.util.List.of("", "_self", "_blank", "_parent", "_top").contains(target)) {
        throw new IllegalArgumentException("Invalid image configuration");
      }
    }
    private static String displayOption(String value, String defaultValue, String... options) {
      if (value == null || value.isEmpty() || defaultValue.equals(value)) {
        return defaultValue;
      }
      if (!java.util.List.of(options).contains(value)) {
        throw new IllegalArgumentException("Invalid image display option");
      }
      return value;
    }

    private static String cropValue(String value, int fallback, int min, int max) {
      int number = value == null || value.isEmpty() ? fallback : Integer.parseInt(value);
      if (number < min || number > max) {
        throw new IllegalArgumentException("Invalid image crop");
      }
      return Integer.toString(number);
    }

    private static String imageDimension(String value) {
      if (value == null || value.isEmpty()) {
        return "";
      }
      if (!value.matches("[1-9][0-9]{0,3}")) {
        throw new IllegalArgumentException("Invalid image dimension");
      }
      return value;
    }

    private boolean hasPixelFrame() {
      return !pixelWidth.isEmpty() && !pixelHeight.isEmpty();
    }

    public String getDisplayStyle() {
      var style = new StringBuilder();
      if (!pixelWidth.isEmpty()) {
        style.append("--image-pixel-width:").append(pixelWidth).append(';');
      }
      if (!pixelHeight.isEmpty()) {
        style.append("--image-pixel-height:").append(pixelHeight).append(';');
      }
      return style.append(cropStyle()).toString();
    }

    private String cropStyle() {
      if (("original".equals(ratio) && !hasPixelFrame()) || !"cover".equals(fit)
          || ("50".equals(cropX) && "50".equals(cropY) && "100".equals(cropZoom))) {
        return "";
      }
      return "--image-crop-x:" + cropX + "%;--image-crop-y:" + cropY
          + "%;--image-crop-zoom:" + cropZoom + "%";
    }

    boolean hasCustomDisplay() {
      return !"original".equals(width) || !"left".equals(alignment) || !"original".equals(ratio)
          || !pixelWidth.isEmpty() || !pixelHeight.isEmpty();
    }

    public String getDisplayClass() {
      return "homepage-image-frame image-width-" + width + " image-align-" + alignment
          + " image-ratio-" + ratio + " image-fit-" + fit
          + (pixelWidth.isEmpty() ? "" : " image-pixel-width")
          + (pixelHeight.isEmpty() ? "" : " image-pixel-height");
    }

    public String getFileName() { return fileName; }
    public String getAlt() { return alt; }
    public String getUrl() { return url; }
    public String getTarget() { return target; }
  }

  private ImageConfiguration readImage(Properties properties, String prefix) {
    return new ImageConfiguration(properties.getProperty(prefix + ".image", ""),
        properties.getProperty(prefix + ".alt", ""), properties.getProperty(prefix + ".url", ""),
        properties.getProperty(prefix + ".target", ""),
        properties.getProperty(prefix + ".imageWidth"),
        properties.getProperty(prefix + ".imageAlignment"),
        properties.getProperty(prefix + ".imageRatio"),
        properties.getProperty(prefix + ".imageFit"),
        properties.getProperty(prefix + ".imageCropX"),
        properties.getProperty(prefix + ".imageCropY"),
        properties.getProperty(prefix + ".imageCropZoom"),
        properties.getProperty(prefix + ".imagePixelWidth"),
        properties.getProperty(prefix + ".imagePixelHeight"));
  }

  public synchronized void saveImageWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, ImageConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (configuration == null || configuration.fileName().isEmpty() || widget.contains("legacy") ||
        !"image".equals(properties.getProperty(prefix + ".type", "image")) ||
        !Files.isRegularFile(widgetDirectory(page, widget).resolve("assets").resolve(configuration.fileName()))) {
      throw new IllegalArgumentException("Upload an image for this widget first");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "image");
    properties.setProperty(prefix + ".image", configuration.fileName());
    properties.setProperty(prefix + ".alt", configuration.alt());
    properties.setProperty(prefix + ".url", configuration.url());
    properties.setProperty(prefix + ".target", configuration.target());
    properties.setProperty(prefix + ".imageWidth", configuration.width());
    properties.setProperty(prefix + ".imageAlignment", configuration.alignment());
    properties.setProperty(prefix + ".imageRatio", configuration.ratio());
    properties.setProperty(prefix + ".imageFit", configuration.fit());
    properties.setProperty(prefix + ".imageCropX", configuration.cropX());
    properties.setProperty(prefix + ".imageCropY", configuration.cropY());
    properties.setProperty(prefix + ".imageCropZoom", configuration.cropZoom());
    properties.setProperty(prefix + ".imagePixelWidth", configuration.pixelWidth());
    properties.setProperty(prefix + ".imagePixelHeight", configuration.pixelHeight());
    saveProperties(page, properties);
  }

  private NavigationConfiguration readNavigation(Properties properties, String prefix) {
    return new NavigationConfiguration(
        Boolean.parseBoolean(properties.getProperty(prefix + ".apps", "true")),
        Boolean.parseBoolean(properties.getProperty(prefix + ".subspaces", "true")),
        Boolean.parseBoolean(properties.getProperty(prefix + ".appsHeading", "true")),
        Boolean.parseBoolean(properties.getProperty(prefix + ".subspacesHeading", "true")));
  }

  public synchronized void saveSpaceAdminsWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, String revision) throws IOException {
    HomepageWidgets.spaceAdminsWidget(this, page, widget, language);
    var properties = properties(page);
    if (!read(page, widget, language).revision().equals(revision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    String prefix = "widget." + widget;
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "spaceAdmins");
    saveProperties(page, properties);
  }

  public synchronized void saveNavigationWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, NavigationConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    if (!"spaces".equals(page.kind()) || configuration == null || widget.contains("legacy")) {
      throw new IllegalArgumentException("Navigation is only available for spaces");
    }
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (!"navigation".equals(properties.getProperty(prefix + ".type", "navigation"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "navigation");
    properties.setProperty(prefix + ".apps", String.valueOf(configuration.apps()));
    properties.setProperty(prefix + ".subspaces", String.valueOf(configuration.subspaces()));
    properties.setProperty(prefix + ".appsHeading", String.valueOf(configuration.appsHeading()));
    properties.setProperty(prefix + ".subspacesHeading", String.valueOf(configuration.subspacesHeading()));
    saveProperties(page, properties);
  }

  public record SubscriptionsConfiguration(int size, boolean showMore) {
    public SubscriptionsConfiguration {
      if (size < 1 || size > 100) {
        throw new IllegalArgumentException("Invalid subscriptions configuration");
      }
    }
    public boolean isShowMore() { return showMore; }
  }

  public synchronized void saveSubscriptionsWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, SubscriptionsConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    if (configuration == null || "weather-legacy".equals(widget) || "bookmarks-legacy".equals(widget) || "search-legacy".equals(widget) || "shortcuts-legacy".equals(widget) || "faq-legacy".equals(widget) || "users-legacy".equals(widget) ||
        "events-legacy".equals(widget) || "rss-legacy".equals(widget) ||
        "ephemeris-legacy".equals(widget) || "publications-legacy".equals(widget) ||
        HomepageWidgets.legacyIndex(widget) != 0) {
      throw new IllegalArgumentException("Invalid subscriptions widget");
    }
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (!"subscriptions".equals(properties.getProperty(prefix + ".type", "subscriptions"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "subscriptions");
    properties.setProperty(prefix + ".size", String.valueOf(configuration.size()));
    properties.setProperty(prefix + ".showMore", String.valueOf(configuration.showMore()));
    saveProperties(page, properties);
  }

  public record FaqConfiguration(String source, int size, String selection) {
    public FaqConfiguration {
      if (source == null || !source.matches("(?:|questionReply[0-9]+)") || size < 1 || size > 100 || selection == null ||
          !java.util.List.of("random", "first").contains(selection)) {
        throw new IllegalArgumentException("Invalid FAQ configuration");
      }
    }
  }

  public record UsersConfiguration(String group, int size, boolean avatar, String fields,
                                   String userIds, String presentation) {
    public UsersConfiguration(String group, int size, boolean avatar, String fields, String userIds) {
      this(group, size, avatar, fields, userIds, "list");
    }

    public boolean usesGroup() {
      return !group.isEmpty() && !"-1".equals(group);
    }

    public String getPresentation() {
      return presentation;
    }

    public UsersConfiguration(String group, int size, boolean avatar, String fields) {
      this(group, size, avatar, fields, "");
    }
    public UsersConfiguration {
      if (presentation == null || !java.util.Set.of("list", "cards", "tiles").contains(presentation) ||
          userIds == null || !userIds.matches("(?:|[0-9]+(?: [0-9]+)*)") || userIds.length() > 2000 ||
          userIds.split(" ").length > 100 || group == null || !group.matches("(?:|-1|[0-9]+)") || size < 0 || size > 100 || fields == null ||
          !fields.matches("(?:|[A-Za-z][A-Za-z0-9_-]*(?: [A-Za-z][A-Za-z0-9_-]*)*)") || fields.length() > 500) {
        throw new IllegalArgumentException("Invalid new users configuration");
      }
    }
  }

  public synchronized void saveCommunityWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, String type, FaqConfiguration faq, UsersConfiguration users,
      String expectedRevision) throws IOException {
    if (!java.util.List.of("faq", "users", "selectedUsers").contains(type) ||
        ("faq".equals(type) ? faq == null : users == null)) {
      throw new IllegalArgumentException("Invalid community widget");
    }
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    String reservedType = switch (widget) {
      case "weather-legacy" -> "weather";
      case "bookmarks-legacy" -> "bookmarks";
      case "search-legacy" -> "search";
      case "shortcuts-legacy" -> "shortcuts";
      case "subscriptions-legacy" -> "subscriptions";
      case "faq-legacy" -> "faq";
      case "users-legacy" -> "users";
      case "events-legacy" -> "events";
      case "rss-legacy" -> "rss";
      case "ephemeris-legacy" -> "ephemeris";
      case "publications-legacy" -> "publications";
      default -> HomepageWidgets.legacyIndex(widget) != 0 ? "news" : type;
    };
    if (!type.equals(reservedType) || !type.equals(properties.getProperty(prefix + ".type", type))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", type);
    if ("faq".equals(type)) {
      properties.setProperty(prefix + ".source", faq.source());
      properties.setProperty(prefix + ".size", String.valueOf(faq.size()));
      properties.setProperty(prefix + ".selection", faq.selection());
    } else {
      properties.setProperty(prefix + ".group", users.group());
      if ("selectedUsers".equals(type)) {
        properties.setProperty(prefix + ".userIds", users.usesGroup() ? "" : users.userIds());
        properties.setProperty(prefix + ".usersPresentation", users.presentation());
      }
      properties.setProperty(prefix + ".size", String.valueOf(users.size()));
      properties.setProperty(prefix + ".avatar", String.valueOf(users.avatar()));
      properties.setProperty(prefix + ".fields", users.fields());
    }
    saveProperties(page, properties);
  }

  public record EventsConfiguration(String source, int maxDays, boolean includeToday,
      boolean personal, boolean importantOnly, boolean showMore) {
    public EventsConfiguration {
      if (source == null || !source.matches("(?:|\\*|almanach[0-9]+(?: almanach[0-9]+)*)") ||
          maxDays < 1 || maxDays > 100) {
        throw new IllegalArgumentException("Invalid events configuration");
      }
    }
    public boolean isShowMore() { return showMore; }
  }

  public record RssConfiguration(String source, String rendering) {
    public RssConfiguration {
      if (source == null || !source.matches("(?:|rssAgregator[0-9]+)") ||
          !java.util.List.of("aggregate", "tabs", "carrousel").contains(rendering)) {
        throw new IllegalArgumentException("Invalid RSS configuration");
      }
    }
  }

  public synchronized void saveFeedWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, String type, EventsConfiguration events,
      RssConfiguration rss, String expectedRevision) throws IOException {
    if (!java.util.List.of("events", "rss").contains(type) ||
        ("events".equals(type) ? events == null : rss == null)) {
      throw new IllegalArgumentException("Invalid feed widget");
    }
    var properties = properties(page);
    String prefix = "widget." + widget;
    HomepagePage.validateIdentifier(widget);
    String reservedType = switch (widget) {
      case "weather-legacy" -> "weather";
      case "bookmarks-legacy" -> "bookmarks";
      case "search-legacy" -> "search";
      case "shortcuts-legacy" -> "shortcuts";
      case "subscriptions-legacy" -> "subscriptions";
      case "faq-legacy" -> "faq";
      case "users-legacy" -> "users";
      case "events-legacy" -> "events";
      case "rss-legacy" -> "rss";
      case "ephemeris-legacy" -> "ephemeris";
      case "publications-legacy" -> "publications";
      default -> HomepageWidgets.legacyIndex(widget) != 0 ? "news" : type;
    };
    if (!type.equals(reservedType) || !type.equals(properties.getProperty(prefix + ".type", type))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", type);
    if ("events".equals(type)) {
      properties.setProperty(prefix + ".source", events.source());
      properties.setProperty(prefix + ".maxDays", String.valueOf(events.maxDays()));
      properties.setProperty(prefix + ".includeToday", String.valueOf(events.includeToday()));
      properties.setProperty(prefix + ".personal", String.valueOf(events.personal()));
      properties.setProperty(prefix + ".importantOnly", String.valueOf(events.importantOnly()));
      properties.setProperty(prefix + ".showMore", String.valueOf(events.showMore()));
    } else {
      properties.setProperty(prefix + ".source", rss.source());
      properties.setProperty(prefix + ".rendering", rss.rendering());
    }
    saveProperties(page, properties);
  }

  public record MediaConfiguration(String sourceType, String source, int size, String display,
                                   boolean showMediaNames) {
    public MediaConfiguration(String sourceType, String source, int size) {
      this(sourceType, source, size, "grid");
    }

    public MediaConfiguration(String sourceType, String source, int size, String display) {
      this(sourceType, source, size, display, true);
    }

    public String getDisplay() { return display; }
    public boolean isShowMediaNames() { return showMediaNames; }
    public MediaConfiguration {
      if (!java.util.Set.of("grid", "carousel", "featured", "mosaic").contains(display == null ? "" : display) ||
          sourceType == null || source == null || size < 1 || size > 100 ||
          !("spaces".equals(sourceType) ? source.matches("(?:|(?:WA)?[0-9]+)")
              : "gallery".equals(sourceType) && source.matches("(?:|gallery[0-9]+)"))) {
        throw new IllegalArgumentException("Invalid media source");
      }
    }
  }

  public synchronized void saveMediaWidget(HomepagePage page, String widget, String language,
      String title, Layout layout, MediaConfiguration configuration, String expectedRevision)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    var properties = properties(page);
    String prefix = "widget." + widget;
    if (!"medias".equals(properties.getProperty(prefix + ".type", "medias"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "medias");
    properties.setProperty(prefix + ".display", configuration.display());
    properties.setProperty(prefix + ".showMediaNames", Boolean.toString(configuration.showMediaNames()));
    properties.setProperty(prefix + ".sourceType", configuration.sourceType());
    properties.setProperty(prefix + ".source", configuration.source());
    properties.setProperty(prefix + ".size", String.valueOf(configuration.size()));
    saveProperties(page, properties);
  }

  public record PublicationsConfiguration(String spaceId, int size, boolean showMore) {
    public PublicationsConfiguration {
      if (spaceId == null || !spaceId.matches("(?:|(?:WA)?[0-9]+)") || size < 1 || size > 100) {
        throw new IllegalArgumentException("Invalid publications configuration");
      }
    }
    public boolean isShowMore() { return showMore; }
  }

  public synchronized void savePublicationsWidget(HomepagePage page, String widget,
      String language, String title, Layout layout, PublicationsConfiguration configuration,
      String expectedRevision) throws IOException {
    var properties = properties(page);
    String prefix = "widget." + widget;
    if ("weather-legacy".equals(widget) || "bookmarks-legacy".equals(widget) || "search-legacy".equals(widget) || "shortcuts-legacy".equals(widget) || "subscriptions-legacy".equals(widget) || "faq-legacy".equals(widget) || "users-legacy".equals(widget) || "events-legacy".equals(widget) || "rss-legacy".equals(widget) || "ephemeris-legacy".equals(widget) || HomepageWidgets.legacyIndex(widget) != 0 ||
        !"publications".equals(properties.getProperty(prefix + ".type", "publications"))) {
      throw new IllegalArgumentException("Widget type cannot be changed");
    }
    if (!read(page, widget, language).revision().equals(expectedRevision)) {
      throw new ConcurrentModificationException("Widget changed since it was loaded");
    }
    registerWidget(properties, widget);
    configureLayout(properties, prefix, title, layout);
    properties.setProperty(prefix + ".type", "publications");
    properties.setProperty(prefix + ".spaceId", configuration.spaceId());
    properties.setProperty(prefix + ".size", String.valueOf(configuration.size()));
    properties.setProperty(prefix + ".showMore", String.valueOf(configuration.showMore()));
    saveProperties(page, properties);
  }

  public synchronized void saveAsset(HomepagePage page, String widget, String name, byte[] bytes)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    validateAssetName(name);
    atomicWrite(widgetDirectory(page, widget).resolve("assets").resolve(name), bytes);
  }

  public synchronized byte[] readAsset(HomepagePage page, String widget, String name)
      throws IOException {
    HomepagePage.validateIdentifier(widget);
    validateAssetName(name);
    return Files.readAllBytes(widgetDirectory(page, widget).resolve("assets").resolve(name));
  }

  private void validateAssetName(String name) {
    if (name == null || !name.matches("[a-f0-9-]{36}\\.png")) {
      throw new IllegalArgumentException("Invalid image identifier");
    }
  }

  private Path groupVariantsPath(HomepagePage page) throws IOException {
    return "spaces".equals(page.kind()) ? path("spaces", page.owner() + "-groups.properties")
        : path("skins", page.owner(), "groups.properties");
  }

  synchronized java.util.List<String> groupVariants(HomepagePage page) throws IOException {
    String configured = readProperties(groupVariantsPath(page)).getProperty("groups", "");
    return configured.isEmpty() ? java.util.List.of() : java.util.List.of(configured.split(","));
  }

  synchronized void saveGroupVariants(HomepagePage page, java.util.List<String> groups)
      throws IOException {
    groups.forEach(HomepagePage::validateGroupId);
    if (groups.stream().distinct().count() != groups.size()) {
      throw new IllegalArgumentException("Duplicate homepage group");
    }
    var variants = new Properties();
    variants.setProperty("groups", String.join(",", groups));
    saveProperties(groupVariantsPath(page), variants);
  }

  synchronized HomepagePage selectPage(HomepagePage page, java.util.Set<String> memberGroups)
      throws IOException {
    HomepagePage fallback = page.defaultPage();
    if (memberGroups.isEmpty()) {
      return fallback;
    }
    return groupVariants(fallback).stream().filter(memberGroups::contains).findFirst()
        .map(group -> new HomepagePage(fallback.kind(), fallback.owner(), group)).orElse(fallback);
  }

  public HomepagePage pageForPreview(HomepagePage page, String reference) throws IOException {
    var preview = new HomepagePage(page.kind(), reference);
    if (!page.owner().equals(preview.owner()) ||
        preview.groupId() != null && !groupVariants(page).contains(preview.groupId())) {
      throw new IllegalArgumentException("Unknown homepage preview");
    }
    return preview;
  }

  public HomepagePage pageForUser(HomepagePage page, String userId)
      throws IOException {
    if (userId == null || groupVariants(page).isEmpty()) {
      return page.defaultPage();
    }
    var groups = org.silverpeas.core.admin.service.OrganizationController.get()
        .getAllGroupIdsOfUser(userId);
    return selectPage(page, new java.util.HashSet<>(java.util.Arrays.asList(groups)));
  }

  String readSpaceNavigation(HomepagePage page) throws IOException {
    return switch (readProperties(spaceNavigationPath(page)).getProperty("visibility", "")) {
      case "show" -> "show";
      case "collapsed" -> "collapsed";
      case "hide" -> "hide";
      default -> "inherit";
    };
  }

  public String readBannerNavigation(HomepagePage page) throws IOException {
    return readProperties(spaceNavigationPath(page)).getProperty("banner", "inherit");
  }

  synchronized boolean saveSpaceNavigation(HomepagePage page, String visibility, String banner)
      throws IOException {
    if (visibility == null ||
        !java.util.Set.of("inherit", "show", "collapsed", "hide").contains(visibility)) {
      throw new IllegalArgumentException("Invalid space navigation visibility");
    }
    if (banner != null && !java.util.Set.of("inherit", "dynamic", "direct").contains(banner)) {
      throw new IllegalArgumentException("Invalid banner navigation");
    }
    Path file = spaceNavigationPath(page);
    var settings = readProperties(file);
    String previous = settings.getProperty("banner", "inherit");
    updateNavigationSetting(settings, "visibility", visibility);
    // Forms opened before the upgrade only submit the sidebar setting.
    if (banner != null) {
      updateNavigationSetting(settings, "banner", banner);
    }
    if (settings.isEmpty()) {
      Files.deleteIfExists(file);
    } else {
      saveProperties(file, settings);
    }
    return banner != null && !previous.equals(banner);
  }

  private static void updateNavigationSetting(Properties settings, String key, String value) {
    if ("inherit".equals(value)) {
      settings.remove(key);
    } else {
      settings.setProperty(key, value);
    }
  }

  private Path spaceNavigationPath(HomepagePage page) throws IOException {
    if (!"spaces".equals(page.kind())) {
      throw new IllegalArgumentException("Navigation visibility requires a space");
    }
    return path("space-navigation", page.owner() + ".properties");
  }

  private Path propertiesPath(HomepagePage page) throws IOException {
    return "spaces".equals(page.kind()) ? path("spaces", page.reference() + ".properties")
        : path(page.kind(), page.reference(), "page.properties");
  }

  private Properties properties(HomepagePage page) throws IOException {
    return readProperties(propertiesPath(page));
  }

  private Properties readProperties(Path file) throws IOException {
    Properties properties = new Properties();
    byte[] draft = previewFiles == null ? null : previewFiles.get(file);
    if (draft != null) {
      properties.load(new java.io.StringReader(new String(draft, StandardCharsets.UTF_8)));
    } else if (Files.exists(file)) {
      try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
        properties.load(reader);
      }
    }
    return properties;
  }

  private Path contentPath(HomepagePage page, String widget, String language) throws IOException {
    HomepagePage.validateIdentifier(widget);
    if (language == null || !language.matches("[a-z]{2,3}(-[A-Za-z]{2,8})?")) {
      throw new IllegalArgumentException("Invalid language");
    }
    return widgetDirectory(page, widget).resolve("content-" + language + ".html");
  }

  private Path widgetDirectory(HomepagePage page, String widget) throws IOException {
    return widgetDirectory(page, widget, properties(page).getProperty("widgets.storage"));
  }

  private Path widgetDirectory(HomepagePage page, String widget, String storage) throws IOException {
    if (storage == null) {
      return path(page.kind(), page.reference(), "widgets", widget);
    }
    return path(page.kind(), page.reference(), "widgets-" + java.util.UUID.fromString(storage),
        widget);
  }

  private Path path(String... segments) throws IOException {
    Path file = root.resolve(Path.of("", segments)).normalize();
    if (!file.startsWith(root)) {
      throw new IOException("Path outside homepage storage");
    }
    // Reject links in the entire path, including parents of the configured root.
    Path checked = file.getRoot();
    for (Path segment : file) {
      checked = checked.resolve(segment);
      if (Files.isSymbolicLink(checked)) {
        throw new IOException("Symbolic links are not supported in homepage storage");
      }
    }
    return file;
  }

  private void atomicWrite(Path target, byte[] bytes) throws IOException {
    if (previewFiles != null) {
      previewFiles.put(target, bytes);
      return;
    }
    Files.createDirectories(target.getParent());
    Path temporary = Files.createTempFile(target.getParent(), ".homepage-", ".tmp");
    try {
      Files.write(temporary, bytes);
      Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  private String revision(String title, String html) {
    if (title.isEmpty() && html.isEmpty()) {
      return "";
    }
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest((title + "\u0000" + html).getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
