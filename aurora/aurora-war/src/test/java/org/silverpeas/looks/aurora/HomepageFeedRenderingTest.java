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
package org.silverpeas.looks.aurora;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.components.rssaggregator.service.RSSService;
import org.silverpeas.components.rssaggregator.service.RSSServiceProvider;
import org.silverpeas.looks.aurora.homepage.HomepageContentStore;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HomepageFeedRenderingTest {
  private LookAuroraHelper helper(OrganizationController organization) {
    return mock(LookAuroraHelper.class, invocation -> {
      switch (invocation.getMethod().getName()) {
        case "getConfiguredMedias", "getConfiguredNextEvents", "getConfiguredRSSFeeds", "getDefaultEventsConfiguration",
            "getDefaultRssConfiguration", "getRSSFeeds", "getConfiguredQuestions", "getConfiguredNewUsers", "getConfiguredSpaceNewUsers", "getSelectableSpaceUsers", "getSelectableUsers", "getConfiguredSelectedUsers",
            "getDefaultFaqConfiguration", "getDefaultUsersConfiguration", "getConfiguredSubscriptions",
            "getConfiguredSearchForm", "getDefaultSearchConfiguration", "getLastNewsSubscribed", "getDefaultSubscriptionsConfiguration" -> { return invocation.callRealMethod(); }
        case "getOrganisationController" -> { return organization; }
        case "getUserId" -> { return "42"; }
        case "getSettings" -> { return invocation.getArgument(1); }
        default -> { return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation); }
      }
    });
  }

  @Test
  void mediaSourcesRespectRightsVisibilityAndGlobalDateOrder() {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var user = mock(org.silverpeas.core.admin.user.model.UserDetail.class);
    when(helper.getUserDetail()).thenReturn(user);
    when(user.getId()).thenReturn("42");
    when(organization.getComponentIdsForUser("42", "gallery")).thenReturn(new String[]{"gallery1", "gallery2", "gallery4"});
    when(organization.getAllComponentIdsRecur("WA1")).thenReturn(new String[]{"gallery1", "gallery2", "gallery3", "gallery4", "quickinfo1"});
    for (String id : List.of("gallery1", "gallery2", "gallery4")) {
      var app = mock(org.silverpeas.core.admin.component.model.ComponentInstLight.class);
      when(app.getName()).thenReturn("gallery");
      when(app.isHidden()).thenReturn("gallery4".equals(id));
      when(organization.getComponentInstLight(id)).thenReturn(app);
    }
    var service = mock(org.silverpeas.components.gallery.service.GalleryService.class);
    var old = mock(org.silverpeas.components.gallery.model.Media.class);
    var recent = mock(org.silverpeas.components.gallery.model.Media.class);
    var forbidden = mock(org.silverpeas.components.gallery.model.Media.class);
    when(old.canBeAccessedBy(user)).thenReturn(true);
    when(recent.canBeAccessedBy(user)).thenReturn(true);
    when(old.getCreationDate()).thenReturn(new java.util.Date(1));
    when(recent.getCreationDate()).thenReturn(new java.util.Date(2));
    when(service.getLastRegisteredMedia("gallery1")).thenReturn(List.of(old, forbidden));
    when(service.getLastRegisteredMedia("gallery2")).thenReturn(List.of(recent));
    try (var organizationProvider = mockStatic(OrganizationController.class);
         var provider = mockStatic(org.silverpeas.components.gallery.service.MediaServiceProvider.class)) {
      organizationProvider.when(OrganizationController::get).thenReturn(organization);
      provider.when(org.silverpeas.components.gallery.service.MediaServiceProvider::getMediaService).thenReturn(service);
      assertEquals(List.of(recent, old), helper.getConfiguredMedias(
          new HomepageContentStore.MediaConfiguration("spaces", "WA1", 6)));
      assertEquals(List.of(recent), helper.getConfiguredMedias(
          new HomepageContentStore.MediaConfiguration("spaces", "WA1", 1)));
      assertEquals(List.of(old), helper.getConfiguredMedias(
          new HomepageContentStore.MediaConfiguration("gallery", "gallery1", 6)));
      clearInvocations(service);
      assertTrue(helper.getConfiguredMedias(new HomepageContentStore.MediaConfiguration("gallery", "gallery3", 6)).isEmpty());
      assertTrue(helper.getConfiguredMedias(new HomepageContentStore.MediaConfiguration("spaces", "", 6)).isEmpty());
      verifyNoInteractions(service);
    }
  }

  @Test
  void eventsFilterSourcesByReaderRightsAndPassConfiguredOptions() {
    var organization = mock(OrganizationController.class);
    when(organization.isComponentAvailableToUser("almanach12", "42")).thenReturn(true);
    var helper = helper(organization);
    helper.getConfiguredNextEvents(new HomepageContentStore.EventsConfiguration(
        "almanach12 almanach34", 5, false, false, true, true));
    verify(helper).getNextEvents(List.of("almanach12"), false, 5, true);
    verify(organization).isComponentAvailableToUser("almanach34", "42");
  }

  @Test
  void rssNeverFetchesAnUnavailableApplicationAndPreservesTheRequestedRendering() throws Exception {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var service = mock(RSSService.class);
    try (var provider = mockStatic(RSSServiceProvider.class)) {
      provider.when(RSSServiceProvider::getRSSService).thenReturn(service);
      assertNull(helper.getConfiguredRSSFeeds(new HomepageContentStore.RssConfiguration("rssAgregator34", "tabs")));
      provider.verifyNoInteractions();
      when(organization.isComponentAvailableToUser("rssAgregator12", "42")).thenReturn(true);
      when(service.getApplicationItems("rssAgregator12", true)).thenReturn(List.of());
      when(service.getAllChannels("rssAgregator12")).thenReturn(List.of());
      var feeds = helper.getConfiguredRSSFeeds(new HomepageContentStore.RssConfiguration("rssAgregator12", "tabs"));
      assertTrue(feeds.isTabs());
      verify(service).getApplicationItems("rssAgregator12", true);
      verify(service).getAllChannels("rssAgregator12");
      verifyNoMoreInteractions(service);
    }
  }
  @Test
  void faqRespectsReaderRightsAndSelectionSizeWithoutRepeatingQuestions() throws Exception {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var manager = mock(org.silverpeas.components.questionreply.service.QuestionManager.class);
    try (var provider = mockStatic(org.silverpeas.components.questionreply.service.QuestionManagerProvider.class)) {
      provider.when(org.silverpeas.components.questionreply.service.QuestionManagerProvider::getQuestionManager).thenReturn(manager);
      assertNull(helper.getConfiguredQuestions(new HomepageContentStore.FaqConfiguration("questionReply12", 2, "random")));
      provider.verifyNoInteractions();
      when(organization.isComponentAvailableToUser("questionReply12", "42")).thenReturn(true);
      when(organization.getUserProfiles("42", "questionReply12")).thenReturn(new String[]{"writer"});
      var q1 = mock(org.silverpeas.components.questionreply.model.Question.class);
      var q2 = mock(org.silverpeas.components.questionreply.model.Question.class);
      var q3 = mock(org.silverpeas.components.questionreply.model.Question.class);
      when(manager.getQuestions("questionReply12")).thenReturn(List.of(q1, q2, q3));
      var first = helper.getConfiguredQuestions(new HomepageContentStore.FaqConfiguration("questionReply12", 2, "first"));
      assertEquals(List.of(q1, q2), first.getList());
      assertTrue(first.isCanAskAQuestion());
      var random = helper.getConfiguredQuestions(new HomepageContentStore.FaqConfiguration("questionReply12", 2, "random"));
      assertEquals(2, random.getList().size());
      assertEquals(2, new java.util.HashSet<>(random.getList()).size());
      assertTrue(List.of(q1, q2, q3).containsAll(random.getList()));
      when(organization.getUserProfiles("42", "questionReply12")).thenReturn(new String[]{"reader"});
      var all = helper.getConfiguredQuestions(new HomepageContentStore.FaqConfiguration("questionReply12", 10, "first"));
      assertEquals(List.of(q1, q2, q3), all.getList());
      assertFalse(all.isCanAskAQuestion());
      when(manager.getQuestions("questionReply12")).thenReturn(List.of());
      assertNull(helper.getConfiguredQuestions(new HomepageContentStore.FaqConfiguration("questionReply12", 2, "random")));
    }
  }

  @Test
  void generalSelectedUsersQueryOnlySelectedActiveIdsInOrder() {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var first = new org.silverpeas.core.admin.user.model.UserDetail();
    first.setId("1");
    var second = new org.silverpeas.core.admin.user.model.UserDetail();
    second.setId("2");
    when(organization.searchUsers(any())).thenReturn(new org.silverpeas.core.util.SilverpeasArrayList<>(List.of(first, second)));
    var result = helper.getConfiguredSelectedUsers("",
        new HomepageContentStore.UsersConfiguration("", 100, true, "", "2 1 99"));
    assertEquals(List.of(second, first), result.getUsers());
    var criterion = org.mockito.ArgumentCaptor.forClass(org.silverpeas.core.admin.user.model.UserDetailsSearchCriteria.class);
    verify(organization).searchUsers(criterion.capture());
    assertArrayEquals(new String[]{"2", "1", "99"}, criterion.getValue().getCriterionOnUserIds());
    assertTrue(java.util.Arrays.asList(criterion.getValue().getCriterionOnUserStatesToExclude())
        .containsAll(List.of(org.silverpeas.core.admin.user.constant.UserState.BLOCKED,
            org.silverpeas.core.admin.user.constant.UserState.DEACTIVATED,
            org.silverpeas.core.admin.user.constant.UserState.REMOVED)));
    verify(organization, never()).getAllComponentIdsRecur(anyString());
  }

  @Test
  void selectedUsersKeepSelectionOrderAndExcludeUnavailableOrBlockedAccounts() {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var first = new org.silverpeas.core.admin.user.model.UserDetail();
    first.setId("1");
    var second = new org.silverpeas.core.admin.user.model.UserDetail();
    second.setId("2");
    var blocked = new org.silverpeas.core.admin.user.model.UserDetail();
    blocked.setId("3");
    blocked.setState(org.silverpeas.core.admin.user.constant.UserState.BLOCKED);
    assertTrue(helper.getConfiguredSelectedUsers("WA1",
        new HomepageContentStore.UsersConfiguration("", 100, true, "", "")).getUsers().isEmpty());
    verifyNoInteractions(organization);
    when(organization.getAllComponentIdsRecur("WA1")).thenReturn(new String[]{"kmelia1"});
    when(organization.getAllUsers("kmelia1")).thenReturn(
        new org.silverpeas.core.admin.user.model.UserDetail[]{first, second, blocked});
    var result = helper.getConfiguredSelectedUsers("WA1",
        new HomepageContentStore.UsersConfiguration("", 100, false, "phone title", "2 1 2 3 99"));
    assertEquals(List.of(second, first), result.getUsers());
    assertFalse(result.isAvatar());
    assertEquals(List.of("phone", "title"), result.getFields());
  }

  @Test
  void groupMembersAreSortedAndLimitedIndependentlyOfSpaceAccess() {
    var organization = mock(OrganizationController.class);
    var viewer = new org.silverpeas.core.admin.user.model.UserDetail();
    var first = new org.silverpeas.core.admin.user.model.UserDetail();
    first.setId("1");
    first.setLastName("Martin");
    var second = new org.silverpeas.core.admin.user.model.UserDetail();
    second.setId("2");
    second.setLastName("Bernard");
    var outside = new org.silverpeas.core.admin.user.model.UserDetail();
    outside.setId("3");
    outside.setLastName("Arnaud");
    when(organization.searchUsers(any())).thenReturn(
        new org.silverpeas.core.util.SilverpeasArrayList<>(List.of(first, outside, second)));
    var configuration = new HomepageContentStore.UsersConfiguration("42", 2, true, "", "", "tiles");
    assertEquals(List.of(outside, second), LookAuroraHelper.getHomepageGroupMembers(
        organization, viewer, configuration));
    var criteria = org.mockito.ArgumentCaptor.forClass(
        org.silverpeas.core.admin.user.model.UserDetailsSearchCriteria.class);
    verify(organization).searchUsers(criteria.capture());
    assertArrayEquals(new String[]{"42"}, criteria.getValue().getCriterionOnGroupIds());
  }

  @Test
  void spaceNewUsersAreDistinctSortedActiveAndBounded() {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var config = new HomepageContentStore.UsersConfiguration("", 5, false, "phone");
    assertNull(helper.getConfiguredSpaceNewUsers("WA1",
        new HomepageContentStore.UsersConfiguration("", 0, true, "")));
    verifyNoInteractions(organization);
    var older = new org.silverpeas.core.admin.user.model.UserDetail();
    older.setId("1");
    older.setCreationDate(new java.util.Date(1000));
    var newer = new org.silverpeas.core.admin.user.model.UserDetail();
    newer.setId("2");
    newer.setCreationDate(new java.util.Date(2000));
    var blocked = new org.silverpeas.core.admin.user.model.UserDetail();
    blocked.setId("3");
    blocked.setState(org.silverpeas.core.admin.user.constant.UserState.BLOCKED);
    when(organization.getAllComponentIdsRecur("WA1")).thenReturn(new String[]{"kmelia1", "quickinfo2"});
    when(organization.getAllUsers("kmelia1")).thenReturn(
        new org.silverpeas.core.admin.user.model.UserDetail[]{older, newer, blocked});
    when(organization.getAllUsers("quickinfo2")).thenReturn(
        new org.silverpeas.core.admin.user.model.UserDetail[]{newer});
    var result = helper.getConfiguredSpaceNewUsers("WA1", config);
    assertEquals(List.of(newer, older), result.getUsers());
    assertFalse(result.isAvatar());
    assertEquals(List.of("phone"), result.getFields());
    assertEquals(List.of(newer), helper.getConfiguredSpaceNewUsers("WA1",
        new HomepageContentStore.UsersConfiguration("", 1, true, "")).getUsers());
    when(organization.getAllComponentIdsRecur("WA1")).thenReturn(new String[0]);
    assertTrue(helper.getConfiguredSpaceNewUsers("WA1", config).getUsers().isEmpty());
  }

  @Test
  void newUsersSortByCreationAndHandleSmallEmptyAndDisabledLists() {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var disabled = new HomepageContentStore.UsersConfiguration("", 0, true, "");
    assertNull(helper.getConfiguredNewUsers(disabled));
    verifyNoInteractions(organization);
    var older = new org.silverpeas.core.admin.user.model.UserDetail();
    older.setId("1");
    older.setCreationDate(new java.util.Date(1000));
    var newer = new org.silverpeas.core.admin.user.model.UserDetail();
    newer.setId("2");
    newer.setCreationDate(new java.util.Date(2000));
    when(organization.searchUsers(any())).thenReturn(new org.silverpeas.core.util.SilverpeasArrayList<>(List.of(older, newer)));
    var config = new HomepageContentStore.UsersConfiguration("34", 5, false, "phone title");
    var users = helper.getConfiguredNewUsers(config);
    assertEquals(List.of(newer, older), users.getUsers());
    assertFalse(users.isAvatar());
    assertEquals(List.of("phone", "title"), users.getFields());
    var criterion = org.mockito.ArgumentCaptor.forClass(org.silverpeas.core.admin.user.model.UserDetailsSearchCriteria.class);
    verify(organization).searchUsers(criterion.capture());
    assertArrayEquals(new String[]{"34"}, criterion.getValue().getCriterionOnGroupIds());
    assertTrue(java.util.Arrays.asList(criterion.getValue().getCriterionOnUserStatesToExclude())
        .containsAll(List.of(org.silverpeas.core.admin.user.constant.UserState.BLOCKED,
            org.silverpeas.core.admin.user.constant.UserState.DEACTIVATED,
            org.silverpeas.core.admin.user.constant.UserState.REMOVED)));
    assertEquals(List.of(newer), helper.getConfiguredNewUsers(
        new HomepageContentStore.UsersConfiguration("", 1, true, "")).getUsers());
    when(organization.searchUsers(any())).thenReturn(new org.silverpeas.core.util.SilverpeasArrayList<>(List.of(older)));
    assertEquals(List.of(older), helper.getConfiguredNewUsers(config).getUsers());
    when(organization.searchUsers(any())).thenReturn(new org.silverpeas.core.util.SilverpeasArrayList<>(List.of()));
    assertTrue(helper.getConfiguredNewUsers(config).getUsers().isEmpty());
  }

  @Test
  void subscriptionsUseTheReaderAndSkipLostAccessThenSortAndLimitVisibleNews() {
    var organization = mock(OrganizationController.class);
    var helper = helper(organization);
    var quickinfo = mock(org.silverpeas.components.quickinfo.model.QuickInfoService.class);
    var service = mock(org.silverpeas.core.subscription.SubscriptionService.class);
    var subscriptions = new org.silverpeas.core.subscription.util.SubscriptionList();
    subscriptions.add(new org.silverpeas.core.subscription.service.ComponentSubscription("42", "quickinfo12"));
    subscriptions.add(new org.silverpeas.core.subscription.service.ComponentSubscription("42", "quickinfo34"));
    subscriptions.add(new org.silverpeas.core.subscription.service.ComponentSubscription("42", "quickinfo12"));
    subscriptions.add(new org.silverpeas.core.subscription.service.ComponentSubscription("42", "almanach12"));
    when(service.getByUserSubscriber("42")).thenReturn(subscriptions);
    when(organization.isComponentAvailableToUser("quickinfo12", "42")).thenReturn(true);
    var older = mock(org.silverpeas.components.quickinfo.model.News.class);
    var newer = mock(org.silverpeas.components.quickinfo.model.News.class);
    when(older.getPublishDate()).thenReturn(new java.util.Date(1000));
    when(newer.getPublishDate()).thenReturn(new java.util.Date(2000));
    when(quickinfo.getVisibleNews("quickinfo12")).thenReturn(List.of(older, newer));
    try (var organizationLookup = mockStatic(OrganizationController.class);
         var quickinfoLookup = mockStatic(org.silverpeas.components.quickinfo.model.QuickInfoService.class);
         var provider = mockStatic(org.silverpeas.core.subscription.SubscriptionServiceProvider.class)) {
      organizationLookup.when(OrganizationController::get).thenReturn(organization);
      quickinfoLookup.when(org.silverpeas.components.quickinfo.model.QuickInfoService::get)
          .thenReturn(quickinfo);
      provider.when(org.silverpeas.core.subscription.SubscriptionServiceProvider::getSubscribeService).thenReturn(service);
      var result = helper.getConfiguredSubscriptions(new HomepageContentStore.SubscriptionsConfiguration(1, false));
      assertEquals(List.of(newer), result.stream().map(AuroraNews::getNews).toList());
      verify(service).getByUserSubscriber("42");
      verify(quickinfo).getVisibleNews("quickinfo12");
      verify(quickinfo, never()).getVisibleNews("quickinfo34");
      verify(quickinfo, never()).getVisibleNews("almanach12");
      when(service.getByUserSubscriber("42")).thenReturn(new org.silverpeas.core.subscription.util.SubscriptionList());
      assertTrue(helper.getLastNewsSubscribed().isEmpty());
      verifyNoMoreInteractions(quickinfo);
    }
  }

  @Test
  void searchDefaultsPreferTheConfiguredTemplateAndLoadAnIndependentEmptyForm() throws Exception {
    var helper = helper(mock(OrganizationController.class));
    var settings = mock(LookSettings.class);
    when(helper.getLookSettings()).thenReturn(settings);
    when(settings.isExtraSearchFieldPeriodUsed()).thenReturn(true);
    assertEquals("taxonomy", helper.getDefaultSearchConfiguration().mode());
    doReturn("document.xml").when(helper).getSettings("home.search.template", "");
    assertEquals(new HomepageContentStore.SearchConfiguration("advanced", "document.xml", false, true, false),
        helper.getDefaultSearchConfiguration());
    var manager = mock(org.silverpeas.core.contribution.template.publication.PublicationTemplateManager.class);
    var template = mock(org.silverpeas.core.contribution.template.publication.PublicationTemplateImpl.class);
    var form = mock(org.silverpeas.core.contribution.content.form.Form.class);
    var recordTemplate = mock(org.silverpeas.core.contribution.content.form.RecordTemplate.class);
    var record = mock(org.silverpeas.core.contribution.content.form.DataRecord.class);
    when(manager.loadPublicationTemplate("document.xml")).thenReturn(template);
    when(template.getSearchForm()).thenReturn(form);
    when(template.getSearchTemplate()).thenReturn(recordTemplate);
    when(recordTemplate.getEmptyRecord()).thenReturn(record);
    try (var provider = mockStatic(org.silverpeas.core.contribution.template.publication.PublicationTemplateManager.class)) {
      provider.when(org.silverpeas.core.contribution.template.publication.PublicationTemplateManager::getInstance).thenReturn(manager);
      assertSame(form, helper.getConfiguredSearchForm("document.xml"));
      verify(form).setData(record);
      assertNull(helper.getConfiguredSearchForm("missing.xml"));
      when(template.getSearchForm()).thenReturn(null);
      assertNull(helper.getConfiguredSearchForm("document.xml"));
    }
  }

  @Test
  void managedWeatherReadsTheCurrentWeatherSettingsWithoutTheLegacyVisibilityFlag() throws Exception {
    var helper = mock(LookAuroraHelper.class);
    var settings = mock(org.silverpeas.looks.aurora.service.weather.WeatherSettings.class);
    var field = LookAuroraHelper.class.getDeclaredField("weatherSettings");
    field.setAccessible(true);
    field.set(helper, settings);
    when(helper.getConfiguredWeatherCities()).thenCallRealMethod();
    var paris = new org.silverpeas.looks.aurora.service.weather.City("2988507", "Paris");
    var lyon = new org.silverpeas.looks.aurora.service.weather.City("2996944", "Lyon");
    when(settings.getCities()).thenReturn(List.of(paris), List.of(lyon));
    assertEquals(List.of(paris), helper.getConfiguredWeatherCities());
    assertEquals(List.of(lyon), helper.getConfiguredWeatherCities());
    verify(helper, never()).getSettings(eq("home.weather"), anyBoolean());
  }
}
