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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the isolation of the Matomo tracking from the processing of the requests: an
 * error in the tracking is logged and the request is served without tracking, whereas an error in
 * the processing of the request is propagated as is.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class MatomoTrackingIsolationTest {

  private static final String PAGE = "<html><body><p>The publication</p></body></html>";
  private static final String MATOMO_SCRIPT = "<script>/* matomo */</script>";

  @TestManagedMock
  private TrackableContentProvider contentProvider;
  @TestedBean
  private MatomoInjectionFilter filter;

  private final SilverLogger logger = mock(SilverLogger.class);
  private MockedStatic<SilverLogger> loggerProvider;
  private final HttpServletRequest request = mock(HttpServletRequest.class);
  private final HttpServletResponse response = mock(HttpServletResponse.class);
  private final ByteArrayOutputStream output = new ByteArrayOutputStream();
  private final StringWriter writerOutput = new StringWriter();
  private final FilterChain chain = mock(FilterChain.class);

  @BeforeEach
  void setUpAPublicationViewRequest() throws IOException, ServletException {
    loggerProvider = mockStatic(SilverLogger.class);
    loggerProvider.when(() -> SilverLogger.getLogger(any(Object.class))).thenReturn(logger);
    when(request.getRequestURI()).thenReturn("/silverpeas/Rkmelia/kmelia91/ViewPublication");
    when(response.getCharacterEncoding()).thenReturn(StandardCharsets.UTF_8.name());
    when(response.getOutputStream()).thenReturn(outputStreamTo(output));
    when(response.getWriter()).thenReturn(new PrintWriter(writerOutput));
    doAnswer(invocation -> {
      HttpServletResponse servedResponse = invocation.getArgument(1);
      servedResponse.getWriter().write(PAGE);
      servedResponse.getWriter().flush();
      return null;
    }).when(chain).doFilter(any(), any());
  }

  @AfterEach
  void releaseTheLoggerProvider() {
    loggerProvider.close();
  }

  @Test
  void aTrackedPageIsServedWithTheTrackingScript() throws IOException, ServletException {
    when(contentProvider.get(request)).thenReturn(aTrackedContent());
    filter.init(mock(FilterConfig.class));

    try (MockedStatic<MatomoScriptBuilder> builder = mockStatic(MatomoScriptBuilder.class)) {
      builder.when(() -> MatomoScriptBuilder.build(any(), any(), any(), any(), any()))
          .thenReturn(MATOMO_SCRIPT);
      filter.doFilter(request, response, chain);
    }

    assertThat(servedPage(), is(PAGE.replace("</body>", MATOMO_SCRIPT + "</body>")));
  }

  @Test
  void aRequestWhoseContentCannotBeDeterminedIsServedWithoutTracking()
      throws IOException, ServletException {
    when(contentProvider.get(request)).thenThrow(new NullPointerException("no event"));
    filter.init(mock(FilterConfig.class));

    filter.doFilter(request, response, chain);

    verify(chain).doFilter(request, response);
    assertThat(servedPage(), is(PAGE));
    verify(logger).error(anyString(), any(Object[].class), any(NullPointerException.class));
  }

  @Test
  void aPageWhoseTrackingScriptCannotBeBuiltIsServedUnchanged()
      throws IOException, ServletException {
    when(contentProvider.get(request)).thenReturn(aTrackedContent());
    filter.init(mock(FilterConfig.class));

    try (MockedStatic<MatomoScriptBuilder> builder = mockStatic(MatomoScriptBuilder.class)) {
      builder.when(() -> MatomoScriptBuilder.build(any(), any(), any(), any(), any()))
          .thenThrow(new NullPointerException("no space"));
      filter.doFilter(request, response, chain);
    }

    assertThat(servedPage(), is(PAGE));
    verify(logger).error(anyString(), any(Object[].class), any(NullPointerException.class));
  }

  @Test
  void theTrackingIsDisabledWhenItsConfigurationCannotBeRead()
      throws IOException, ServletException {
    try (MockedStatic<ResourceLocator> locator = mockStatic(ResourceLocator.class)) {
      locator.when(() -> ResourceLocator.getSettingBundle(anyString()))
          .thenThrow(new IllegalStateException("no settings"));
      filter.init(mock(FilterConfig.class));
    }

    filter.doFilter(request, response, chain);

    verify(chain).doFilter(request, response);
    assertThat(servedPage(), is(PAGE));
    verify(contentProvider, never()).get(any());
    verify(logger).error(anyString(), any(IllegalStateException.class));
  }

  @Test
  void anErrorInTheProcessingOfATrackedRequestIsPropagated() throws IOException, ServletException {
    when(contentProvider.get(request)).thenReturn(aTrackedContent());
    filter.init(mock(FilterConfig.class));
    ServletException error = new ServletException("business error");
    doThrow(error).when(chain).doFilter(any(), any());

    ServletException thrown =
        assertThrows(ServletException.class, () -> filter.doFilter(request, response, chain));

    assertThat(thrown, is(error));
  }

  @Test
  void anErrorInTheProcessingOfAnUntrackedRequestIsPropagated()
      throws IOException, ServletException {
    when(contentProvider.get(request)).thenReturn(new TrackableContent());
    filter.init(mock(FilterConfig.class));
    ServletException error = new ServletException("business error");
    doThrow(error).when(chain).doFilter(request, response);

    ServletException thrown =
        assertThrows(ServletException.class, () -> filter.doFilter(request, response, chain));

    assertThat(thrown, is(error));
  }

  /**
   * Gets the page served, whether it is written by the filter into the output stream of the
   * response or directly by the request processing into the writer of the response.
   * @return the page served.
   */
  private String servedPage() {
    return output.toString(StandardCharsets.UTF_8) + writerOutput;
  }

  private static TrackableContent aTrackedContent() {
    TrackableContent content = new TrackableContent();
    content.setContent(true);
    content.setContentType("Publication");
    content.setContentId("128");
    return content;
  }

  private static ServletOutputStream outputStreamTo(ByteArrayOutputStream output) {
    return new ServletOutputStream() {
      @Override
      public boolean isReady() {
        return true;
      }

      @Override
      public void setWriteListener(WriteListener writeListener) {
        // the output is written synchronously
      }

      @Override
      public void write(int b) {
        output.write(b);
      }
    };
  }
}
