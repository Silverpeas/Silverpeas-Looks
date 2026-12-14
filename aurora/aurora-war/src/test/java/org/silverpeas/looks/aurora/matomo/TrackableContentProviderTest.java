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
 * FLOSS exception. You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "http://www.silverpeas.org/docs/core/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.silverpeas.looks.aurora.matomo;

import org.junit.jupiter.api.Test;
import org.silverpeas.components.blog.model.PostDetail;
import org.silverpeas.components.blog.service.BlogService;
import org.silverpeas.components.quickinfo.model.News;
import org.silverpeas.components.quickinfo.model.QuickInfoService;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.calendar.Calendar;
import org.silverpeas.core.calendar.CalendarEvent;
import org.silverpeas.core.calendar.CalendarEventOccurrence;
import org.silverpeas.core.calendar.CalendarTimeWindow;
import org.silverpeas.core.calendar.repository.CalendarEventOccurrenceRepository;
import org.silverpeas.core.calendar.repository.CalendarEventRepository;
import org.silverpeas.core.contribution.model.ContributionIdentifier;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.util.StringUtil;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the tracking of the contents viewed: the news viewed in a QuickInfo instance are
 * looked for in the instance targeted by the request, the publications and the blog posts
 * viewed are tracked only when the request identifies them in the instance it targets, and the
 * calendar events are tracked only when the view page of one of their occurrences is requested.
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class TrackableContentProviderTest {

  private static final String QUICKINFO_ID = "quickinfo12";
  private static final String NEWS_ID = "news_1";
  private static final String KMELIA_ID = "kmelia1327";
  private static final String PUBLICATION_ID = "128";
  private static final String BLOG_ID = "blog42";
  private static final String POST_ID = "256";
  private static final String ALMANACH_ID = "almanach1291";
  private static final String EVENT_ID = "724f76c1-180f-4261-b1b6-f10ce2de50a1";
  private static final String OCCURRENCE_DATE = "2026-12-14T09:00Z";
  private static final String OCCURRENCE_ID = EVENT_ID + "@" + OCCURRENCE_DATE;

  @TestManagedMock
  private BlogService blogService;
  @TestManagedMock
  private QuickInfoService quickInfoService;
  @TestManagedMock
  private PublicationService publicationService;
  @TestManagedMock
  private CalendarEventOccurrenceRepository occurrenceRepository;
  @TestManagedMock
  private CalendarEventRepository eventRepository;
  @TestedBean
  private TrackableContentProvider provider;

  @Test
  void aNewsViewedInItsInstanceIsTracked() {
    News news = mock(News.class);
    when(news.getTitle()).thenReturn("The news");
    when(news.getPermalink()).thenReturn("/silverpeas/Publication/128");
    when(quickInfoService.getNews(new ResourceReference(NEWS_ID, QUICKINFO_ID))).thenReturn(news);

    TrackableContent content = provider.get(aViewRequestOf(NEWS_ID, "/View"));

    assertThat(content.isContent(), is(true));
    assertThat(content.getContentType(), is("News"));
    assertThat(content.getContentId(), is(NEWS_ID));
    assertThat(content.getContentName(), is("The news"));
    assertThat(content.getPermalink(), is("/silverpeas/Publication/128"));
  }

  @Test
  void aNewsNotInTheViewedInstanceIsNotTracked() {
    TrackableContent content = provider.get(aViewRequestOf("news_2", "/View"));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void aNewsViewedFromItsPublicationIsNotTrackedAsANews() {
    TrackableContent content = provider.get(aViewRequestOf("128", "/ViewOnly"));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void aPublicationViewedByItsIdentifierIsTracked() {
    PublicationDetail publication = mock(PublicationDetail.class);
    when(publication.getTitle()).thenReturn("The publication");
    when(publication.getPermalink()).thenReturn("/silverpeas/Publication/" + PUBLICATION_ID);
    when(publicationService.getDetail(new PublicationPK(PUBLICATION_ID))).thenReturn(publication);

    TrackableContent content = provider.get(aPublicationViewRequestOf(PUBLICATION_ID));

    assertThat(content.isContent(), is(true));
    assertThat(content.getContentType(), is("Publication"));
    assertThat(content.getContentId(), is(PUBLICATION_ID));
    assertThat(content.getContentName(), is("The publication"));
    assertThat(content.getPermalink(), is("/silverpeas/Publication/" + PUBLICATION_ID));
  }

  @Test
  void aPublicationViewedWithoutItsIdentifierIsNotTracked() {
    TrackableContent content = provider.get(aPublicationViewRequestOf(null));

    assertThat(content.isContent(), is(false));
    verify(publicationService, never()).getDetail(any());
  }

  @Test
  void aPublicationNotFoundIsNotTracked() {
    TrackableContent content = provider.get(aPublicationViewRequestOf("404"));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void aPostViewedByItsIdentifierIsTracked() {
    PostDetail post = aPostIn(BLOG_ID);
    when(post.getTitle()).thenReturn("The post");
    when(post.getPermalink()).thenReturn("/silverpeas/Post/" + POST_ID);

    TrackableContent content = provider.get(aPostViewRequestOf(POST_ID));

    assertThat(content.isContent(), is(true));
    assertThat(content.getContentType(), is("Post"));
    assertThat(content.getContentId(), is(POST_ID));
    assertThat(content.getContentName(), is("The post"));
    assertThat(content.getPermalink(), is("/silverpeas/Post/" + POST_ID));
  }

  @Test
  void aPostViewedWithoutItsIdentifierIsNotTracked() {
    TrackableContent content = provider.get(aPostViewRequestOf(null));

    assertThat(content.isContent(), is(false));
    verify(blogService, never()).getContributionById(any());
  }

  @Test
  void aPostNotFoundIsNotTracked() {
    TrackableContent content = provider.get(aPostViewRequestOf("404"));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void aPostNotInTheViewedBlogIsNotTracked() {
    aPostIn("blog7");

    TrackableContent content = provider.get(aPostViewRequestOf(POST_ID));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void anEventOccurrenceViewedByItsIdentifierIsTracked() {
    CalendarEvent event = mock(CalendarEvent.class);
    when(event.getId()).thenReturn(EVENT_ID);
    when(event.getPermalink()).thenReturn("/silverpeas/Contribution/" + EVENT_ID);
    CalendarEventOccurrence occurrence = mock(CalendarEventOccurrence.class);
    when(occurrence.getCalendarEvent()).thenReturn(event);
    when(occurrence.getTitle()).thenReturn("The event");
    when(occurrenceRepository.getById(OCCURRENCE_ID)).thenReturn(occurrence);

    TrackableContent content = provider.get(anOccurrenceRequestOf(OCCURRENCE_ID, ""));

    assertThat(content.isContent(), is(true));
    assertThat(content.getContentType(), is("Event"));
    assertThat(content.getContentId(), is(EVENT_ID));
    assertThat(content.getContentName(), is("The event"));
    assertThat(content.getPermalink(), is("/silverpeas/Contribution/" + EVENT_ID));
  }

  @Test
  void anOccurrenceViewedOfARecurrentEventIsTracked() {
    CalendarEvent event = aDailyEventWithOccurrencesAround(OCCURRENCE_DATE);
    when(event.getPermalink()).thenReturn("/silverpeas/Contribution/" + EVENT_ID);

    TrackableContent content = provider.get(anOccurrenceRequestOf(OCCURRENCE_ID, ""));

    assertThat(content.isContent(), is(true));
    assertThat(content.getContentType(), is("Event"));
    assertThat(content.getContentId(), is(EVENT_ID));
    assertThat(content.getContentName(), is("The event on " + OCCURRENCE_DATE));
    assertThat(content.getPermalink(), is("/silverpeas/Contribution/" + EVENT_ID));
  }

  @Test
  void anOccurrenceNotOccurringOfARecurrentEventIsNotTracked() {
    aDailyEventWithOccurrencesAround(OCCURRENCE_DATE);

    TrackableContent content =
        provider.get(anOccurrenceRequestOf(EVENT_ID + "@2026-12-14T10:30Z", ""));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void anEventOccurrenceNotFoundIsNotTracked() {
    TrackableContent content = provider.get(anOccurrenceRequestOf(OCCURRENCE_ID, ""));

    assertThat(content.isContent(), is(false));
  }

  @Test
  void anEventOccurrenceEditedIsNotTracked() {
    TrackableContent content = provider.get(anOccurrenceRequestOf(OCCURRENCE_ID, "/edit"));

    assertThat(content.isContent(), is(false));
    verify(occurrenceRepository, never()).getById(anyString());
  }

  @Test
  void theRemindersOfAnEventBeingCreatedAreNotTracked() {
    TrackableContent content = provider.get(aReminderRequestOf("volatile-" + EVENT_ID));

    assertThat(content.isContent(), is(false));
    verify(eventRepository, never()).getById(anyString());
  }

  @Test
  void theRemindersOfAnExistingEventAreNotTracked() {
    TrackableContent content = provider.get(aReminderRequestOf(EVENT_ID));

    assertThat(content.isContent(), is(false));
    verify(eventRepository, never()).getById(anyString());
  }

  /**
   * Sets up a daily event whose occurrences aren't persisted: its occurrences on the day before,
   * on the day and on the day after the specified date are computed from its recurrence rule
   * within the calendar to which it belongs. Each occurrence is titled with its start date.
   * @param occurrenceDate the start date and time of the occurrence in the middle.
   * @return the recurrent event.
   */
  private CalendarEvent aDailyEventWithOccurrencesAround(String occurrenceDate) {
    OffsetDateTime startDate = OffsetDateTime.parse(occurrenceDate);
    CalendarEvent event = mock(CalendarEvent.class);
    when(event.getId()).thenReturn(EVENT_ID);
    when(event.isRecurrent()).thenReturn(true);
    List<CalendarEventOccurrence> occurrences = new ArrayList<>();
    for (int day = -1; day <= 1; day++) {
      occurrences.add(anOccurrenceOf(event, startDate.plusDays(day)));
    }
    CalendarTimeWindow timeWindow = mock(CalendarTimeWindow.class);
    when(timeWindow.getEventOccurrences()).thenReturn(occurrences);
    Calendar calendar = mock(Calendar.class);
    LocalDate day = startDate.toLocalDate();
    when(calendar.between(day.minusDays(1), day.plusDays(1))).thenReturn(timeWindow);
    when(event.getCalendar()).thenReturn(calendar);
    when(eventRepository.getById(EVENT_ID)).thenReturn(event);
    return event;
  }

  private static CalendarEventOccurrence anOccurrenceOf(CalendarEvent event,
      OffsetDateTime startDate) {
    CalendarEventOccurrence occurrence = mock(CalendarEventOccurrence.class);
    when(occurrence.getCalendarEvent()).thenReturn(event);
    when(occurrence.getStartDate()).thenReturn(startDate);
    when(occurrence.getTitle()).thenReturn("The event on " + startDate);
    return occurrence;
  }

  private PostDetail aPostIn(String blogId) {
    PostDetail post = mock(PostDetail.class);
    when(post.getComponentInstanceId()).thenReturn(blogId);
    when(blogService.getContributionById(
        ContributionIdentifier.from(BLOG_ID, POST_ID, PostDetail.getResourceType())))
        .thenReturn(Optional.of(post));
    return post;
  }

  private static HttpServletRequest anOccurrenceRequestOf(String occurrenceId, String function) {
    String encodedId = StringUtil.asBase64(occurrenceId.getBytes(StandardCharsets.UTF_8));
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn("/silverpeas/Ralmanach/" + ALMANACH_ID +
        "/calendars/occurrences/" + encodedId + function);
    return request;
  }

  private static HttpServletRequest aReminderRequestOf(String eventId) {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn("/silverpeas/services/reminder/" + ALMANACH_ID +
        "/CalendarEvent/" + eventId);
    return request;
  }

  private static HttpServletRequest aPostViewRequestOf(String postId) {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn("/silverpeas/Rblog/" + BLOG_ID + "/ViewPost");
    when(request.getParameter("PostId")).thenReturn(postId);
    return request;
  }

  private static HttpServletRequest aPublicationViewRequestOf(String publicationId) {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn("/silverpeas/Rkmelia/" + KMELIA_ID +
        "/ViewPublication");
    when(request.getParameter("PubId")).thenReturn(publicationId);
    return request;
  }

  private static HttpServletRequest aViewRequestOf(String newsId, String function) {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn("/silverpeas/Rquickinfo/" + QUICKINFO_ID + function);
    when(request.getParameter("Id")).thenReturn(newsId);
    return request;
  }
}
