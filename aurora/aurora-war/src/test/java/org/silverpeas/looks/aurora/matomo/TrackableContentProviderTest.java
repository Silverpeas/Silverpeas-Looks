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
import org.silverpeas.core.contribution.model.ContributionIdentifier;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the tracking of the contents viewed: the news viewed in a QuickInfo instance are
 * looked for in the instance targeted by the request, and the publications and the blog posts
 * viewed are tracked only when the request identifies them in the instance it targets.
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class TrackableContentProviderTest {

  private static final String QUICKINFO_ID = "quickinfo12";
  private static final String NEWS_ID = "news_1";
  private static final String KMELIA_ID = "kmelia1327";
  private static final String PUBLICATION_ID = "128";
  private static final String BLOG_ID = "blog42";
  private static final String POST_ID = "256";

  @TestManagedMock
  private BlogService blogService;
  @TestManagedMock
  private QuickInfoService quickInfoService;
  @TestManagedMock
  private PublicationService publicationService;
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

  private PostDetail aPostIn(String blogId) {
    PostDetail post = mock(PostDetail.class);
    when(post.getComponentInstanceId()).thenReturn(blogId);
    when(blogService.getContributionById(
        ContributionIdentifier.from(BLOG_ID, POST_ID, PostDetail.getResourceType())))
        .thenReturn(Optional.of(post));
    return post;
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
