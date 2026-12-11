package org.silverpeas.looks.aurora.homepage;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PersonalDashboardTest {
  @TempDir Path root;

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(strings = {"bookmarks", "notifications", "subscriptions"})
  void postThenNewSessionRestoresSelection(String type) throws Exception {
    String previous = System.getProperty("SILVERPEAS_DATA_HOME");
    System.setProperty("SILVERPEAS_DATA_HOME", root.toString());
    try {
      var news = widget("news");
      var bookmarks = widget("bookmarks");
      when(bookmarks.type()).thenReturn(type);
      var catalog = List.of(news, bookmarks);
      var request = request("POST");
      var response = mock(HttpServletResponse.class);
      when(request.getParameterValues("right")).thenReturn(new String[]{"bookmarks"});
      PersonalDashboard.prepare(request, response, "11", "WA42", "waves", catalog);
      verify(response).sendError(403);
      when(request.getParameter("personalToken")).thenReturn("session-token");
      when(request.getParameter("limit.bookmarks")).thenReturn("3");
      PersonalDashboard.prepare(request, response, "11", "WA42", "waves", catalog);
      verify(response).sendRedirect("/silverpeas/look/jsp/PersonalHomepage.jsp");
      var next = request("GET");
      assertEquals(List.of(bookmarks), PersonalDashboard.prepare(next, response, "11", "WA42", "waves", catalog));
      verify(next).setAttribute("personalLimits", java.util.Map.of("bookmarks", 3));
      verify(next).setAttribute("personalColumns", List.of(List.of(), List.of("bookmarks")));
      verify(next).setAttribute("personalAvailable", List.of("news"));
      assertEquals(catalog, PersonalDashboard.prepare(request("GET"), response, "12", "WA42", "waves", catalog));
    } finally {
      if (previous == null) System.clearProperty("SILVERPEAS_DATA_HOME");
      else System.setProperty("SILVERPEAS_DATA_HOME", previous);
    }
  }

  private static HomepageContentStore.Widget widget(String id) {
    var widget = mock(HomepageContentStore.Widget.class);
    when(widget.id()).thenReturn(id);
    when(widget.isEnabled()).thenReturn(true);
    return widget;
  }

  private static HttpServletRequest request(String method) {
    var request = mock(HttpServletRequest.class);
    var session = mock(HttpSession.class);
    when(request.getSession()).thenReturn(session);
    when(session.getAttribute("Aurora.personalLayoutToken")).thenReturn("session-token");
    when(request.getContextPath()).thenReturn("/silverpeas");
    when(request.getMethod()).thenReturn(method);
    return request;
  }
}
