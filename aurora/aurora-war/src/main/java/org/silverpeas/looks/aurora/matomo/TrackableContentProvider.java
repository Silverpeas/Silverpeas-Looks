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
package org.silverpeas.looks.aurora.matomo;

import org.silverpeas.components.blog.model.PostDetail;
import org.silverpeas.components.blog.service.BlogService;
import org.silverpeas.components.quickinfo.model.News;
import org.silverpeas.components.quickinfo.model.QuickInfoService;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.annotation.Provider;
import org.silverpeas.core.calendar.CalendarEvent;
import org.silverpeas.core.calendar.CalendarEventOccurrence;
import org.silverpeas.core.contribution.model.ContributionIdentifier;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.contribution.publication.service.PublicationService;
import org.silverpeas.kernel.util.StringUtil;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Provider
class TrackableContentProvider {

  private static final Pattern QUICKINFO_INSTANCE_PATTERN =
      Pattern.compile("/Rquickinfo/([^/]+)/");
  private static final Pattern BLOG_INSTANCE_PATTERN = Pattern.compile("Rblog/([^/]+)");
  private static final Pattern EVENT_OCCURRENCE_VIEW_PATTERN =
      Pattern.compile("/R[^/]+/[^/]+/calendars/occurrences/([^/]+)$");

  @Inject
  private BlogService blogService;
  @Inject
  private QuickInfoService quickInfoService;
  @Inject
  private PublicationService publicationService;

  private TrackableContentProvider() {
  }

  public TrackableContent get(HttpServletRequest httpReq) {
    String path = httpReq.getRequestURI();
    TrackableContent content = new TrackableContent();
    content.setContent(false);
    if (path.contains("ViewPublication")) {
      setContentFromPublication(httpReq, content);
    } else if (path.contains("/Rquickinfo/") && path.contains("/View")) {
      setContentFromNews(httpReq, path, content);
    } else if (path.contains("/calendars/occurrences/")) {
      setContentFromEventOccurrence(content, path);
    } else if (path.contains("Rdirectory")) {
      setContentFromResourcePath(content, path, "Directory", "Users directory");
    } else if (path.contains("RjobManagerPeas/jsp/Main")) {
      setContentFromResourcePath(content, path, "Administration", "Admin console");
    } else if (path.contains("ViewPost")) {
      setContentFromPost(httpReq, path, content);
    }
    return content;
  }

  private void setContentFromPost(HttpServletRequest httpReq, String path, TrackableContent content) {
    String postId = httpReq.getParameter("PostId");
    Matcher matcher = BLOG_INSTANCE_PATTERN.matcher(path);
    if (!StringUtil.isDefined(postId) || !matcher.find()) {
      return;
    }
    String blogId = matcher.group(1);
    blogService.getContributionById(
            ContributionIdentifier.from(blogId, postId, PostDetail.getResourceType()))
        .filter(post -> blogId.equals(post.getComponentInstanceId()))
        .ifPresent(post -> {
          content.setContentType("Post");
          content.setContent(true);
          content.setContentId(postId);
          content.setContentName(post.getTitle());
          content.setPermalink(post.getPermalink());
        });
  }

  private void setContentFromResourcePath(TrackableContent content, String path,
      String contentType, String contentName) {
    content.setContentType(contentType);
    content.setContent(true);
    content.setPermalink(path);
    content.setContentName(contentName);
    content.setContentId("");
  }

  /**
   * Tracks the calendar event whose occurrence is viewed. Only the view page of an occurrence is
   * taken into account, in any calendar application (almanach, personal calendar): neither the
   * edition page of an event nor the web services about events (reminders, for example) are views
   * of it.
   * @param content the content to set with the event viewed.
   * @param path the path of the requested resource.
   */
  private void setContentFromEventOccurrence(TrackableContent content, String path) {
    Matcher matcher = EVENT_OCCURRENCE_VIEW_PATTERN.matcher(path);
    if (!matcher.find()) {
      return;
    }
    String occurrenceId =
        new String(StringUtil.fromBase64(matcher.group(1)), StandardCharsets.UTF_8);
    CalendarEventOccurrence.getById(occurrenceId).ifPresent(occurrence -> {
      CalendarEvent event = occurrence.getCalendarEvent();
      content.setContentType("Event");
      content.setContent(true);
      content.setContentId(event.getId());
      content.setContentName(occurrence.getTitle());
      content.setPermalink(event.getPermalink());
    });
  }

  private void setContentFromNews(HttpServletRequest httpReq, String path,
      TrackableContent content) {
    Matcher matcher = QUICKINFO_INSTANCE_PATTERN.matcher(path);
    if (!matcher.find()) {
      return;
    }
    String newsId = httpReq.getParameter("Id");
    News news = quickInfoService.getNews(new ResourceReference(newsId, matcher.group(1)));
    if (news != null) {
      content.setContentType("News");
      content.setContent(true);
      content.setContentId(newsId);
      content.setContentName(news.getTitle());
      content.setPermalink(news.getPermalink());
    }
  }

  private void setContentFromPublication(HttpServletRequest httpReq,
      TrackableContent content) {
    // the publication isn't identified when the page is reloaded (for example after a change in
    // its attachments): Kmelia then displays the publication in session.
    String publicationId = httpReq.getParameter("PubId");
    if (!StringUtil.isDefined(publicationId)) {
      return;
    }
    PublicationDetail pub = publicationService.getDetail(new PublicationPK(publicationId));
    if (pub != null) {
      content.setContentType("Publication");
      content.setContent(true);
      content.setContentId(publicationId);
      content.setContentName(pub.getTitle());
      content.setPermalink(pub.getPermalink());
    }
  }
}
